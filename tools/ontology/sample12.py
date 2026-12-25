"""Loting voor proef 12. Alleen de lokale REST-aanvraag bevat bronsleutels."""
import json
import random
import subprocess
from pathlib import Path
from sample import sample_pool

def plan():
    old = json.loads(Path("prive/o4/sample.json").read_text())["batches"]
    exclude = {key for batch in old.values() for key, _ in batch}
    previous = subprocess.check_output([
        "tools/sql", "proef11", "-Atq", "-c", "select source_id from ontology_queue"
    ], text=True).splitlines()
    exclude.update(previous)
    assert len(exclude) == 450
    rng = random.Random(12026)
    queues = []
    for collection, entries in sorted(sample_pool()[0].items()):
        eligible = [key for key, _ in entries if key not in exclude]
        print(collection, len(entries), len(eligible))
        queues.append(rng.sample(eligible, 50))
    ids = [key for group in zip(*queues, strict=True) for key in group]
    assert len(set(ids)) == 350 and not exclude.intersection(ids)
    return dict(collectionRules=True, flatList=True, size=350, interval=25, budgetUsd=10, replayIds=ids)

if __name__ == "__main__":
    request = plan()
    with Path("prive/o12/plan.json").open("x") as output:
        json.dump(request, output)
