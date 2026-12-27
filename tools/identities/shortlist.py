"""Herhaal de lokale vergelijking met maximaal één, twee of vijf extra bronnen in de top tien."""
import json
import math
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

from score import read

IGNORED = set("""welke wanneer waren werd wordt waarom welk waar waarmee hoeveel geschiedenis rond
vroegere vroeger werden heemskerk heemskerkse kasteel straat gemeente dorp gebouw organisatie
vereniging stichting historische kring school heeft over eerste laatste tweede stond staat worden
afbeelding getekend locatie achter""".split())


def tokens(text):
    return set(re.findall(r"[a-zà-ÿ0-9]{4,}", text.lower())) - IGNORED


def suggestions(entities, cases, links):
    """Tel een gedeeld woord eenmaal. Zeldzaamheid is gemeten per lokale knoop."""
    frequency = Counter(word for node in entities
                        for word in tokens(" ".join(q or "" for _, _, q in node["facts"])))
    ranked = defaultdict(list)
    for question, doc, _, _, fragments in links:
        common = tokens(cases[question]["question"]) & tokens(" ".join(fragments))
        weight = sum(math.log((len(entities) + 1) / (frequency[word] + 1)) for word in sorted(common))
        if weight > 0:
            ranked[question].append((-weight, doc))
    return {i: [doc for _, doc in sorted(row)] for i, row in ranked.items()}


def evaluate(cases, results, related, limit):
    """Behoud de kop van de lijst en vervang maximaal limit laatste plaatsen door nieuwe bronnen."""
    gains = losses = slots = successes = 0
    for i, (case, (_, hits)) in enumerate(zip(cases, results, strict=True)):
        before = [hit["documentId"] for hit in hits[:10]]
        extra = related.get(i, [])[:limit]
        if set(extra).intersection(before) or len(set(extra)) != len(extra):
            raise ValueError("Alleen unieke aanvullende bronnen zijn toegestaan")
        after = before[:10 - len(extra)] + extra
        was = bool(set(before).intersection(case["ids"]))
        now = bool(set(after).intersection(case["ids"]))
        slots += len(extra)
        gains += now and not was
        losses += was and not now
        successes += now
    return dict(slots=slots, gains=gains, losses=losses, successes=successes)


if __name__ == "__main__":
    folder = Path(sys.argv[1])
    entities = list(map(json.loads, (folder / "rows").read_text().splitlines()))
    cases = read(folder / "cases")
    related = suggestions(entities, cases, read(folder / "full.extra"))
    for limit in (0, 1, 2, 5):
        print(limit, evaluate(cases, read(folder / "full.hits"), related, limit))
