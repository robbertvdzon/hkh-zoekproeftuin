"""Lokale bundelproef en vervolg op de selectie Artikelen, Archief. Alleen via het abonnement."""
import concurrent.futures as futures
import fcntl
import json
import os
import random
import re
import time
import urllib.error
import urllib.request

import full_archive as archive

ROOT = archive.ROOT
CACHE = ROOT / "bundles"
BASE = "http://127.0.0.1:8875/api/trial/bundles"
GUIDED = BASE.replace(":8875/", ":8876/") if os.getenv("HKH_GUIDED_URL") else BASE
COLLECTIONS = ("beeldbank", "library")
SIZES = (5, 10, 20)
WORKERS = 14
log = archive.log


def request(query, ids=None, base=BASE):
    data = json.dumps(ids).encode() if ids else None
    req = urllib.request.Request(base + "?" + query, data=data,
                                 headers={"X-HKH": "local", "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=600) as response:
        return json.load(response)


def available(collection, pilot):
    return request(f"collection={collection}&pilot={str(pilot).lower()}")


def guard():
    if (ROOT / "pause").exists():
        raise SystemExit("Handmatig gepauzeerd")
    windows = archive.limits()
    if archive.stop_for_budget(windows):
        raise SystemExit("Abonnementsreserve bereikt")
    return archive.remaining(windows)


def save(path, data):
    tmp = path.with_suffix(".tmp")
    tmp.write_text(json.dumps(data))
    tmp.replace(path)


def groups(ids, size, lengths):
    part, length = [], 0
    for key in ids:
        if part and (len(part) >= size or length + lengths[key] > 19000):
            yield part
            part, length = [], 0
        part.append(key)
        length += lengths[key]
    if part:
        yield part


def run_calls(parts, pilot, folder, guided=False):
    """Geen nieuwe groep na het bereiken van de reserve. Reeds gestarte aanroepen lopen uit."""
    folder.mkdir(parents=True, exist_ok=True)
    results, pending = [], {}
    queue = list(reversed(parts))
    failures = set()
    with futures.ThreadPoolExecutor(max_workers=WORKERS) as pool:
        while queue or pending:
            left = guard()
            capacity = WORKERS if left > 7 else 1
            while queue and len(pending) < capacity:
                ids = queue.pop()
                path = folder / ("-".join(map(str, ids)) + ".json")
                if pilot and path.exists():
                    results.append(json.loads(path.read_text()))
                    continue
                query = f"pilot={str(pilot).lower()}&guided={str(guided).lower()}"
                call = pool.submit(request, query, ids, GUIDED if guided else BASE)
                pending[call] = (path, ids)
            if not pending:
                continue
            done, _ = futures.wait(pending, timeout=12, return_when=futures.FIRST_COMPLETED)
            for call in done:
                path, ids = pending.pop(call)
                try:
                    result = call.result()
                except urllib.error.HTTPError as error:
                    if error.code != 500 or path in failures:
                        raise
                    failures.add(path)
                    guard()
                    if not pilot:
                        # Eerdere transacties in dezelfde groep kunnen al klaar zijn.
                        done_ids = set(archive.audit.get("readings/completed"))
                        ids = [key for key in ids if key not in done_ids]
                    if ids:
                        queue.append(ids)
                    continue
                save(path, result)
                results.append(result)
                log(phase=folder.name, ms=result["durationMs"], accepted=len(result["accepted"]),
                    rejected=len(result["rejected"]), input=result["inputTokens"],
                    cached=result["cachedTokens"], output=result["outputTokens"])
    return results


def references(ids):
    keys = ",".join(str(int(k)) for k in ids)
    sql = f"""select json_build_array(r.document_id, r.input_tokens,r.output_tokens,r.duration_ms,
           (select count(*) from extraction.claim where run_id=r.id),
           (select json_agg(name) from extraction.entity where run_id=r.id),
           s.summary,s.compressed_text)
           from extraction.run r join summary.summary s on s.document_id=r.document_id
           join summary.run sr on sr.id=s.run_id and sr.status='gekozen'
           where r.status='gekozen' and r.document_id in ({keys})"""
    return {key: values for key, *values in archive.audit.rows(sql)}


def words(text):
    return set(re.findall(r"\b\w{4,}\b", text.casefold()))


def coverage(old, new):
    return len(old & new) / len(old) if old else 1


def evaluate(size, refs, results):
    """Vergelijk per ID met de individuele lezing. Tel de kosten van losse herlezingen mee."""
    items = {item["id"]: item for result in results for item in result["accepted"]}
    missed = set(refs) - set(items)
    def cost(i, o):
        return i + 5 * o
    original = sum(cost(row[0], row[1]) for row in refs.values())
    spent = sum(cost(x["inputTokens"], x["outputTokens"]) for x in results)
    spent += sum(cost(refs[k][0], refs[k][1]) for k in missed)
    ms = sum(x["durationMs"] for x in results) + sum(refs[k][2] for k in missed)
    old_claims = sum(refs[k][3] for k in items)
    claims = sum(x["claims"] for x in items.values())
    complete = sum(x["complete"] for x in items.values())
    names, compact, summary = [], [], []
    for key, item in items.items():
        row = refs[key]
        names.append(coverage(words(" ".join(row[4] or [])), words(" ".join(item["entities"]))))
        compact.append(coverage(words(row[6]), words(item["compressed"])))
        summary.append(coverage(words(row[5]), words(item["summary"])))
    def avg(values):
        return round(sum(values) / max(1, len(values)), 3)
    return dict(size=size, sample=len(refs), accepted=len(items), fallback=len(missed),
                inputTokens=sum(x["inputTokens"] for x in results),
                cachedTokens=sum(x.get("cachedTokens") or 0 for x in results),
                outputTokens=sum(x["outputTokens"] for x in results),
                claims=claims, originalClaims=old_claims, complete=complete, names=avg(names),
                compressed=avg(compact), summary=avg(summary), seconds=round(ms/1000/len(refs), 2),
                oldSeconds=round(sum(row[2] for row in refs.values())/1000/len(refs), 2),
                relativeCost=round(spent/original, 3))


def select(scores):
    suitable = [s for s in scores if s["accepted"] >= .85*s["sample"]
                and s["claims"] >= .90*s["originalClaims"] and s["complete"] == s["claims"]
                and s["names"] >= .80 and s["compressed"] >= .70 and s["summary"] >= .50
                and s["relativeCost"] < 1]
    return min(suitable, key=lambda s: s["relativeCost"], default=None)


def experiment(collection):
    path = CACHE / collection
    path.mkdir(parents=True, exist_ok=True)
    sample = path / "sample.json"
    if not sample.exists():
        ids = sorted(available(collection, True))
        save(sample, random.Random(64).sample(ids, min(len(ids), 100 if collection == "beeldbank" else 40)))
    ids = json.loads(sample.read_text())
    refs = references(ids)
    if set(refs) != set(ids):
        raise ValueError("Onvolledige referenties")
    lengths = input_lengths(ids)
    scores = []
    for size in SIZES:
        results = run_calls(list(groups(ids, size, lengths)), True, path / f"pilot-{size}")
        score = evaluate(size, refs, results)
        log(collection=collection, measurement=score)
        scores.append(score)
        save(path / "scores.json", scores)
    choice = select(scores)
    if choice:
        return choice
    # Een extra controleprompt op dezelfde bronnen. Verklein alleen indien nodig.
    for size in (5, 2):
        results = run_calls(list(groups(ids, size, lengths)), True, path / f"guided-{size}", guided=True)
        score = dict(evaluate(size, refs, results), guided=True)
        scores.append(score)
        save(path / "scores.json", scores)
        log(collection=collection, measurement=score)
        choice = select(scores)
        if choice:
            return choice
    # Controleer een afzonderlijke strategie voor korte invoer. Lange records blijven individueel.
    short = [key for key in ids if lengths[key] <= 500]
    if len(short) >= 20 and len(short) != len(ids):
        results = run_calls(list(groups(short, 5, lengths)), True, path / "short-5", guided=True)
        short_refs = {key: refs[key] for key in short}
        score = dict(evaluate(5, short_refs, results), guided=True, maxLength=500)
        scores.append(score)
        save(path / "scores.json", scores)
        log(collection=collection, measurement=score)
        if select([score]):
            long_time = sum(refs[k][2] for k in ids if k not in short_refs) / 1000
            return dict(score, seconds=(len(short) * score["seconds"] + long_time)/len(ids))
    return None


def planned_groups(batch, lengths, choice):
    maximum = choice.get("maxLength", 19000)
    small = [k for k in batch if lengths[k] <= maximum]
    yield from groups(small, choice["size"], lengths)
    for k in batch:
        if lengths[k] > maximum:
            yield [k]


def input_lengths(ids):
    # Meet de hele gepubliceerde invoer. De server hanteert daarnaast een harde grens.
    return {key: len(json.dumps(archive.audit.get(f"sources/{key}")["fields"], ensure_ascii=False)) + 100
            for key in ids}


def process(collection, choice):
    ids = available(collection, False)
    if not ids:
        log(collection=collection, remaining=0)
        return
    if not choice:
        log(stop="Geen bundel voldoet aan de kwaliteitsgrenzen", collection=collection)
        return False
    log(collection=collection, chosen=choice["size"], remaining=len(ids),
        estimatedHours=round(len(ids)*choice["seconds"]/WORKERS/3600, 2))
    window = max(100, choice["size"] * WORKERS)
    for offset in range(0, len(ids), window):
        batch = ids[offset:offset+window]
        lengths = input_lengths(batch)
        pieces = list(planned_groups(batch, lengths, choice))
        folder = CACHE / collection / f"run-{time.time_ns()}"
        results = run_calls(pieces, False, folder, guided=choice.get("guided", False))
        rejected = [k for result in results for k in result["rejected"]]
        if rejected:
            retries = run_calls([[k] for k in rejected], False, folder / "los")
            if any(r["rejected"] for r in retries):
                raise ValueError("Ongeldige losse herlezing")
        archive.verify()
        state, _ = archive.status(save=True)
        log(collection=collection, progress=state["collections"][collection])
        if len(rejected) > max(3, len(batch)*.20):
            raise ValueError("Te veel losse herlezingen")
    if available(collection, False):
        raise ValueError("Nog openstaande bronnen")
    return True


def pilot():
    """Vergelijk alleen al verwerkte bronnen. Draait naast de gewone lezer."""
    global WORKERS
    WORKERS = 7
    for collection in COLLECTIONS:
        guard()
        choice = experiment(collection)
        left = len(available(collection, False))
        estimate = round(left * choice["seconds"] / 14 / 3600, 2) if choice else None
        log(collection=collection, choice=choice, estimatedHours=estimate)
    log(done="pilot")


def run():
    guard()
    state = archive.audit.get("readings")
    if state["state"] == "RUNNING" or any(state["collections"][c]["processed"] != state["collections"][c]["total"]
                                          for c in ("artikelen", "archief")):
        raise RuntimeError("Eerst Artikelen en Archief afronden")
    archive.verify()
    choices = {c: experiment(c) for c in COLLECTIONS}
    held = [c for c in COLLECTIONS if process(c, choices[c]) is False]
    log(stop="kwaliteitscontrole nodig" if held else "bundeltraject afgerond", pending=held)


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run", action="store_true", help="Verwerk nieuwe bronnen na de proef")
    args = parser.parse_args()
    if not args.run:
        pilot()
        raise SystemExit
    with (ROOT / "worker.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        run()
