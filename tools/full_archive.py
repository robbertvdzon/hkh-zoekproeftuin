"""Eenmalige verwerking via de lokale trial-app. Zonder --run uitsluitend status."""
import argparse
import fcntl
import json
import subprocess
import time
import urllib.request
from collections import Counter
from datetime import datetime
from pathlib import Path

import check_trial as audit

audit.DATABASE = "hkh_full"
audit.BASE = "http://127.0.0.1:8875/api/trial/"
ROOT = Path("prive/full")
MARK = ROOT / "verified"
BATCH = 100
RESERVE = 40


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
        FROM extraction.run WHERE status='gekozen' AND id>{int(since)} ORDER BY id"""))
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
                stopping = stop_for_budget(limits())
            except Exception:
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


def run():
    plan = selected_collections(ROOT / "collection")
    log(plan=plan or "alle collecties", reserve=RESERVE, stopAtUsed=100 - RESERVE)
    retried = False
    while True:
        wait_for_group()
        verify()
        state, windows = status(save=True)
        if plan:
            collections = state["collections"]
            if any(name not in collections for name in plan):
                raise ValueError("Onbekende collectie in de selectie")
            collection = next((name for name in plan
                               if collections[name]["processed"] < collections[name]["total"]), None)
            if collection is None:
                log(stop="selectie klaar", plan=plan)
                return
            selection = collections[collection]
        else:
            collection = None
            selection = state
        if state["state"] == "DONE":
            documents = audit.current_documents()
            counts = Counter(documents=len(documents))
            audit.check_evidence(documents, audit.check_inputs(documents, counts), counts)
            log(final=dict(counts))
            post("graph/rebuild")
            log(graph="rebuilt")
            return
        if (ROOT / "pause").exists():
            log(stop="handmatig")
            return
        if stop_for_budget(windows):
            return
        retry = state["issue"] == "Codex heeft geen antwoord gegeven" and not retried
        if not retry and state["issue"] and not state["issue"].startswith("Ongeldige"):
            log(stop="Controleer de laatste lezing of de Codex-login")
            return
        if state["failed"] > 10:
            raise RuntimeError("Te veel ongeldige lezingen")
        if state["processed"] != next(audit.rows("SELECT count(*) FROM extraction.run WHERE status='gekozen'")):
            raise RuntimeError("Controleer database en versie van de invoer")
        before = state["processed"]
        retried = retry
        target = min(1 if retry else BATCH, selection["total"] - selection["processed"])
        if target <= 0:
            raise RuntimeError("Controleer de status van de selectie")
        readers = reader_count(ROOT / "readers.json")
        if remaining(windows) <= RESERVE + 1:
            target = min(target, readers)
        log(readers=readers, limit=target, before=before, collection=collection)
        query = f"readings?limit={target}&readers={readers}"
        post(query + (f"&collection={collection}" if collection else ""))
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


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run", action="store_true")
    parser.add_argument("--verify", action="store_true")
    args = parser.parse_args()
    if args.run or args.verify:
        with (ROOT / "worker.lock").open("a") as lock:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            if args.run:
                run()
            elif audit.get("readings")["state"] != "RUNNING":
                verify()
            else:
                raise RuntimeError("Wacht tot de groep klaar is.")
    else:
        status()
