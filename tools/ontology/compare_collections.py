"""Vergelijk de woordenlijsten na Astra en het terugvinden van starttypen vóór Astra."""
import json
from pathlib import Path

from compare_fields import ROOT, coverage, hits, query

HERE = Path(__file__).resolve().parent
DATABASES = ("nieuw", "proef09", "proef11")
PROMPTS = ROOT / "beheer/src/main/resources/prompts"


def validate_trials():
    """Dezelfde 100 rijen, volgorde en starttypen. Geen sleutels in het rapport."""
    sources = """
        select position,md5(source_id),md5(raw_line),md5(header)
        from ontology_queue join source_record on source_id=id
        where completed order by position
    """
    initial = "select id,kind,name from ontology_type where origin is null order by id"
    expected_sources = query("nieuw", sources)
    expected_types = query("nieuw", initial)
    assert len(expected_sources.splitlines()) == 100
    assert len(expected_types.splitlines()) == 105
    for db in DATABASES:
        assert query(db, "select state from ontology_run where reviewed=100") == "DONE"
        assert query(db, sources) == expected_sources
        assert query(db, initial) == expected_types
    assert query("proef11", "select collection_rules and separate_fields from ontology_run") == "t"


def check_inputs():
    audit = query("proef11", (HERE / "audit_input.sql").read_text())
    rows = [line.split("|") for line in audit.splitlines()]
    assert len(rows) == 7 and all(int(row[-1]) == 0 for row in rows)
    assert sum(int(row[1]) for row in rows) == 100
    # Vergelijk de verzonden systeemtekst letterlijk met de twee promptbestanden.
    sent = json.loads(query("proef11", """
        select json_object_agg(collection,prompt) from (
            select distinct collection,request->'messages'->0->>'content' prompt
            from ontology_call join ontology_queue using(position)
            join source_record s on s.id=source_id where model like '%terra'
        ) p
    """))
    for name, _, _, calls, _ in rows:
        if int(calls):
            suffix = (PROMPTS / "collections" / (name + ".txt")).read_text()
            assert sent[name] == (PROMPTS / "terra.txt").read_text() + "\n" + suffix
    return sum(int(row[2]) for row in rows)


def type_counts(db):
    """Alleen generieke, vooraf gecontroleerde namen worden publiek getoond."""
    rows = json.loads(query(db, """
        select json_agg(t) from (
            select kind, name, origin is null as initial, sources
            from ontology_counts where status='ACTIVE'
        ) t
    """))
    return {(r["kind"], r["name"]): r for r in rows}


def inventory(tables):
    allowed = set((HERE / "reviewed_labels.txt").read_text().splitlines())
    output = []
    for key in sorted(set.union(*(set(t) for t in tables))):
        kind, name = key
        values = [t.get(key) for t in tables]
        initial = any(v and v["initial"] for v in values)
        if not initial and name not in allowed:
            raise ValueError("Beoordeel nieuwe labels lokaal voor publicatie")
        counts = [v["sources"] if v else None for v in values]
        output.append(dict(kind=kind, name=name, initial=initial, counts=counts))
    return output


def metrics(db):
    # Gebruik voor alle drie de proeven dezelfde controlevelden. Tel dubbel bewijs één keer.
    sql = (HERE / "outcome.sql").read_text()
    sql = sql.replace("from ontology_hit h join ontology_type", "from ontology_evidence h join ontology_type")
    data = json.loads(query(db, sql))
    keep = ("categories", "usage", "elapsed", "checks", "invalid", "actions", "proposedAliases")
    return {key: data[key] for key in keep}


def group_positions():
    rows = query("nieuw", """
        select collection,position from ontology_queue join source_record on source_id=id
        order by position
    """)
    groups = {"alle": set()}
    for line in rows.splitlines():
        name, position = line.split("|")
        groups.setdefault(name, set()).add(int(position))
        groups["alle"].add(int(position))
    return groups


def positions_for_type(runs, kind, type_id):
    return [{p for p, k, i in run if k == kind and i == type_id} for run in runs]


def recognition(runs):
    # Dezelfde type-ID heeft alleen bij de startlijst in elke proef dezelfde betekenis.
    rows = query("nieuw", "select id,kind,name from ontology_type where origin is null order by id")
    output = []
    for line in rows.splitlines():
        type_id, kind, name = line.split("|")
        first, second, third = positions_for_type(runs, kind, int(type_id))
        lost = first - second
        output.append(dict(kind=kind, name=name, counts=[len(first),len(second),len(third)],
                           lost=len(lost), recovered=len(lost & third), added=len(third - first)))
    return output


def compare():
    validate_trials()
    local_only = check_inputs()
    labels = inventory([type_counts(db) for db in DATABASES])
    trials = [metrics(db) for db in DATABASES]
    by_channel = [hits(db) for db in DATABASES]
    runs = [r["veld"] | r["tekst"] for r in by_channel]
    for trial, keys in zip(trials, runs):
        assert sum(c["matches"] for c in trial["categories"]) == len(keys)
        assert sum(c["n"] for c in trial["checks"]) == 73
    collections = {}
    for key, positions in group_positions().items():
        collections[key] = dict(n=len(positions), runs=[coverage(r, positions) for r in runs],
                                fields=coverage(by_channel[-1]["veld"], positions),
                                text=coverage(by_channel[-1]["tekst"], positions))
    channels = by_channel[-1]
    people = json.loads(query("proef11", (HERE / "audit_people.sql").read_text()))
    original, second, current = positions_for_type(runs, "E", 1)
    assert len(current) == people["total"]
    independent = set(map(int, query("proef11", """
        select distinct position from ontology_evidence h join ontology_queue q using(source_id)
        where type_id=1 and (field is null or field not in ('9:Uitgever','24:Uitgever'))
    """).split()))
    people["recoveredWithoutPublisher"] = len((original - second) & independent)
    return dict(localOnly=local_only, trials=trials, labels=labels, people=people, recognition=recognition(runs),
                collections=collections, both=len(channels["veld"] & channels["tekst"]),
                onlyText=len(channels["tekst"] - channels["veld"]),
                onlyFields=len(channels["veld"] - channels["tekst"]))


if __name__ == "__main__":
    print("const comparison = " + json.dumps(compare(), ensure_ascii=False, indent=2) + ";")
