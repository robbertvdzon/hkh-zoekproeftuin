"""Vergelijk twee lokale graphmetingen op dezelfde geordende vragen, zonder tekst af te drukken."""
import json
from pathlib import Path
from statistics import median
import sys


def read(path):
    return json.loads(Path(path).read_text())


def score(cases, results, limit):
    """Tel vragen met minstens één gewenste bron en nieuwe verwijzingen buiten de top k."""
    if len(cases) != len(results) or not cases:
        raise ValueError("Vragen en metingen moeten even lang en gevuld zijn")
    direct, expanded, extra = set(), set(), set()
    for number, (case, (_, hits)) in enumerate(zip(cases, results, strict=True)):
        selected = hits[:limit]
        documents = {hit["documentId"] for hit in selected}
        related = {doc for hit in selected for doc in hit["relatedDocumentIds"]} - documents
        extra.update((number, doc) for doc in related)
        if documents.intersection(case["ids"]):
            direct.add(number)
        if related.intersection(case["ids"]):
            expanded.add(number)
    return dict(direct=len(direct), extra_questions=len({n for n, _ in extra}),
                extra_pairs=len(extra), newly_answered=len(expanded - direct))


def main(folder, variants):
    cases = read(folder / "cases")
    for variant in variants:
        rows = read(folder / (variant + ".hits"))
        print(variant, "mediaan in ms", round(median(ms for ms, _ in rows), 1))
        for k in (1, 10, 50):
            print(k, score(cases, rows, k))


if __name__ == "__main__":
    main(Path(sys.argv[1]), sys.argv[2:])
