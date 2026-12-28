"""Eenmalige verwerking via de lokale trial-app. Zonder --run uitsluitend status."""
import argparse
import fcntl
import json
import subprocess
import time
from threading import Timer
import urllib.request
from collections import Counter
from datetime import datetime
from pathlib import Path

import check_trial as audit

audit.DATABASE = "hkh_full"
audit.BASE = "http://127.0.0.1:8875/api/trial/"
ROOT = Path("prive/full")
MARK = ROOT / "verified"
RESERVE = 25


def log(**fields):
    print(json.dumps(dict(time=datetime.now().isoformat(timespec="seconds"), **fields)), flush=True)


def limits():
    for attempt in range(3):
        try:
            return read_limits()
        except RuntimeError:
            if attempt == 2:
                raise
            time.sleep(2)


def read_limits():
    # Alleen de twee limietvensters, nooit inloggegevens of modelberichten.
    with subprocess.Popen(["codex", "app-server"], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                          stderr=subprocess.DEVNULL, text=True) as proc:
        # Een vastgelopen CLI mag de budgetbewaking niet onbeperkt blokkeren.
        timeout = Timer(10, proc.kill)
        timeout.start()
        try:
            def call(method, params, number=None):
                message = dict(method=method, params=params)
                if number is not None:
                    message["id"] = number
                print(json.dumps(message), file=proc.stdin, flush=True)
                if number is not None:
                    for line in proc.stdout:
                        reply = json.loads(line)
                        if reply.get("id") == number:
                            if "result" not in reply:
                                raise RuntimeError("Geen limietgegevens")
                            return reply["result"]
                    raise RuntimeError("Geen limietgegevens")
            call("initialize", {"clientInfo": {"name": "hkh_monitor", "version": "1.0"}}, 1)
            call("initialized", {})
            result = call("account/rateLimits/read", {}, 2)["rateLimitsByLimitId"]["codex"]
            return [result[k] for k in ("primary", "secondary") if result.get(k)]
        finally:
            timeout.cancel()
            proc.terminate()


def forecast(window, processed, total, history):
    """Schat in procentpunten. De teller omvat ook ander Codex-gebruik op het account."""
    for old in history:
        if abs(old["reset"] - window["resetsAt"]) > 60:
            continue
        count = processed - old["processed"]
        delta = window["usedPercent"] - old["used"]
        if count >= 200 and delta >= 2:
            needed = (total - processed) * delta / count
            return dict(sample=count, estimatedPercentNeeded=round(needed, 1),
                        fits=needed <= 100 - RESERVE - window["usedPercent"])
    return None


def measure(windows, state, save):
    path = ROOT / "limits.jsonl"
    previous = [json.loads(line) for line in path.read_text().splitlines()] if path.exists() else []
    for window in windows:
        estimate = forecast(window, state["processed"], state["total"], previous)
        if save:
            with path.open("a") as out:
                print(json.dumps(dict(processed=state["processed"], used=window["usedPercent"],
                                      reset=window["resetsAt"])), file=out)
        if estimate:
            log(minutes=window["windowDurationMins"], **estimate)


def status(save=False):
    state = audit.get("readings")
    windows = limits()
    if not windows:
        raise RuntimeError("Codex-limiet onbekend")
    log(state=state["state"], processed=state["processed"], total=state["total"],
        failed=state["failed"], collections=state["collections"], windows=windows)
    measure(windows, state, save)
    return state, windows


def inspect(since):
    # Gebruik alleen na afloop van een groep, terwijl er geen schrijvers actief zijn.
    chosen = list(audit.rows(f"""SELECT json_build_array(id,document_id)
        FROM extraction.run x WHERE status='gekozen' AND EXISTS (
            SELECT FROM ingestion.job j WHERE j.document_id=x.document_id AND j.status='DONE'
        ) AND id>{int(since)} ORDER BY id"""))
    if not chosen:
        return since
    docs = {key: audit.get(f"sources/{key}")["fields"] for _, key in chosen}
    counts = Counter(documents=len(docs))
    runs = audit.check_inputs(docs, counts, since)
    audit.check_evidence(docs, runs, counts, since)
    if len(runs) != len(chosen):
        raise ValueError("Afwijkende telling gekozen documenten")
    errors, = audit.rows(f"""SELECT count(*) FROM extraction.claim c JOIN extraction.run r ON c.run_id=r.id
        WHERE r.status='gekozen' AND r.id>{int(since)} AND
        ((c.proof_status<>'volledig' AND c.status<>'te beoordelen') OR NOT EXISTS
        (SELECT FROM extraction.participant p WHERE p.claim_id=c.id))""")
    log(checked=dict(counts), violations=errors, lastRun=max(runs))
    if errors or (counts["claim"] >= 100 and counts["claimVolledig"] < .80 * counts["claim"]):
        raise ValueError("Controleer deelnemers en bewijs")
    return max(runs)


def verify():
    previous = int(MARK.read_text()) if MARK.exists() else 0
    last = inspect(previous)
    if last != previous:
        tmp = MARK.with_suffix(".tmp")
        tmp.write_text(str(last))
        tmp.replace(MARK)


def post(path):
    request = urllib.request.Request(audit.BASE + path, headers={"X-HKH": "local"}, method="POST")
    with urllib.request.urlopen(request, timeout=600) as response:
        return json.load(response)


def remaining(windows):
    """Gebruik de kleinste resterende ruimte van alle gemelde Codex-vensters."""
    return 100 - max(w["usedPercent"] for w in windows)


def stop_for_budget(windows):
    if remaining(windows) > RESERVE:
        return False
    (ROOT / "pause").touch()
    log(stop="abonnementsreserve", remaining=remaining(windows))
    return True


def wait_for_group():
    stopping = False
    while True:
        state = audit.get("readings")
        if state["state"] != "RUNNING":
            return state
        if not stopping:
            try:
                stopping = (ROOT / "pause").exists() or stop_for_budget(limits())
            except Exception:
                (ROOT / "pause").touch()
                post("readings/pause")
                raise
            if stopping:
                post("readings/pause")
        time.sleep(10)


def reader_count(path):
    """Kies per groep het aantal Codex-lezers. Een tijdelijk experiment vervalt automatisch."""
    if not path.exists():
        return 7
    settings = json.loads(path.read_text())
    readers = settings["readers"]
    if readers not in (7, 14):
        raise ValueError("Kies 7 of 14 lezers")
    if "until" in settings and time.time() >= settings["until"]:
        return 7
    return readers


def selected_collections(path):
    """Eén collectie per regel, in verwerkingsvolgorde. Alleen zonder bestand geldt het hele archief."""
    if not path.exists():
        return []
    names = path.read_text().split()
    if not names or any(not name.isascii() or not name.isalpha() for name in names):
        raise ValueError("Ongeldige collectieselectie")
    return names


def check_current(processed):
    """Alleen actuele versies tellen. Controleer ook de herkomst van de twee teksten."""
    linked, = audit.rows("""SELECT count(*) FROM ingestion.job j
        JOIN extraction.run x ON x.document_id=j.document_id AND x.status='gekozen'
        JOIN summary.run s ON s.extraction_run_id=x.id AND s.status='gekozen'
        JOIN summary.summary t ON t.run_id=s.id WHERE j.status='DONE'""")
    if linked != processed:
        raise RuntimeError("Controleer de actuele lezingen en samenvattingen")


def finish():
    documents = audit.current_documents()
    counts = Counter(documents=len(documents))
    runs = audit.check_inputs(documents, counts)
    audit.check_evidence(documents, runs, counts)
    log(final=dict(counts))
    if not (ROOT / "pause").exists():
        post("graph/rebuild")
        log(graph="rebuilt")


def run():
    plan = selected_collections(ROOT / "collection")
    log(plan=plan or "alle collecties", reserve=RESERVE)
    retried = False
    while True:
        wait_for_group()
        verify()
        state, windows = status(save=True)
        if (ROOT / "pause").exists() or stop_for_budget(windows):
            return
        before = state["processed"]
        check_current(before)
        if not plan and state["state"] == "DONE":
            finish()
            return
        readers = reader_count(ROOT / "readers.json")
        query = f"readings/advance?readers={readers}&room={remaining(windows)-RESERVE}&retried={str(retried).lower()}"
        if plan:
            query += "&selection=" + ",".join(plan)
        if (ROOT / "pause").exists():
            return
        batch = post(query)
        log(readers=readers, before=before, **batch)
        target = batch["limit"]
        if not target:
            return
        retried = batch["retry"]
        current = wait_for_group()
        if current["processed"] == before and (current["issue"] or "").startswith("Ongeldige"):
            log(stop="herhaalde ongeldige lezing")
            return
        if current["processed"] == before and not current["issue"]:
            log(stop="geen voortgang")
            return
        if current["processed"] - before + current["failed"] < target and not current["issue"]:
            verify()
            log(stop="voortijdig gepauzeerd")
            return


def daily(vectors=False):
    """Eén handmatige dagronde. Hervat na uitval met dezelfde opdracht en invoer."""
    pending = ROOT / "daily-pending"
    if (ROOT / "pause").exists() or (ROOT / "collection").exists():
        raise RuntimeError("Hervat eerst de volledige import zonder collectiefilter")
    state = audit.get("readings")["state"]
    if state == "RUNNING" or (state != "DONE" and not pending.exists()):
        raise RuntimeError("Eerste import nog niet afgerond")
    if stop_for_budget(limits()):
        return
    resume = pending.exists()
    pending.touch()
    report = post("sources/daily")
    log(daily=report)
    if resume or report["changed"]:
        run()
        if (ROOT / "pause").exists() or audit.get("readings")["state"] != "DONE":
            return
    if vectors:
        result = post("vector")
        log(vector=result)
        if result["indexed"] != result["documents"]:
            raise RuntimeError("Vectorindex onvolledig")
    pending.unlink()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--run", action="store_true")
    mode.add_argument("--daily", action="store_true")
    parser.add_argument("--vectors", action="store_true")
    mode.add_argument("--verify", action="store_true")
    args = parser.parse_args()
    if args.vectors and not args.daily:
        parser.error("--vectors vereist --daily")
    if args.run or args.verify or args.daily:
        with (ROOT / "worker.lock").open("a") as lock:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            if args.daily:
                daily(args.vectors)
            elif args.run:
                run()
            elif audit.get("readings")["state"] != "RUNNING":
                verify()
            else:
                raise RuntimeError("Wacht tot de groep klaar is.")
    else:
        status()
