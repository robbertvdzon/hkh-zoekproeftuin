"""Vergelijk twee voltooide proeven lokaal. Alleen tellingen gaan naar Pages."""
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
KINDS = "EGR"


def query(database, sql):
    return subprocess.check_output(
        ["tools/sql", database, "-Atq", "-c", sql], cwd=ROOT, text=True
    ).strip()


def check_pair():
    signature = """
        select position,md5(source_id),md5(raw_line),md5(header)
        from ontology_queue join source_record on source_id=id
        where completed order by position
    """
    baseline = query("nieuw", signature)
    if len(baseline.splitlines()) != 100 or baseline != query("proef09", signature):
        raise ValueError("De honderd bronregels of hun volgorde verschillen")
    for database in ("nieuw", "proef09"):
        if query(database, "select state from ontology_run") != "DONE":
            raise ValueError("De eindcontrole ontbreekt")


def hits(database):
    """Eén sleutel per positie en oorspronkelijk type, vóór samenvoegen."""
    channel = "'tekst'" if database == "nieuw" else "case when h.field is null then 'tekst' else 'veld' end"
    sql = f"""
        select distinct position,t.kind,t.id,{channel}
        from ontology_evidence h join ontology_type t on h.type_id=t.id
        join ontology_queue q using(source_id)
    """
    rows = [row.split("|") for row in query(database, sql).splitlines()]
    return {key: {(int(p), k, int(i)) for p, k, i, channel in rows if channel == key}
            for key in ("tekst", "veld")}


def coverage(keys, positions):
    selected = {(p, kind) for p, kind, _ in keys if p in positions}
    result = {k: sum(kind == k for _, kind in selected) for k in KINDS}
    result["all"] = sum(all((p, k) in selected for k in KINDS) for p in positions)
    return result


def compare_collections(before, fields, text):
    rows = query("proef09", """
        select collection,position from ontology_queue join source_record on source_id=id
    """).splitlines()
    groups = {"alle": set()}
    for row in rows:
        collection, position = row.split("|")
        groups.setdefault(collection, set()).add(int(position))
        groups["alle"].add(int(position))
    channels = dict(before=before, fields=fields, text=text, combined=fields | text)
    return {name: dict(n=len(positions), **{key: coverage(hits, positions)
                                           for key, hits in channels.items()})
            for name, positions in sorted(groups.items())}


def measurements():
    # Gebruik voor alle kanalen exact de zes oorspronkelijke controles van proef 08.
    sql = Path(__file__).with_name("outcome.sql").read_text()
    # Deze lokale projectie overschrijft uitsluitend binnen de query de tabel met modeltreffers.
    def with_evidence(condition):
        prefix = f"with ontology_hit as (select * from ontology_evidence where {condition}),"
        if "\nwith\n" not in sql:
            raise ValueError("Controleer de bronselectie van outcome.sql")
        return sql.replace("\nwith\n", "\n" + prefix + "\n", 1)

    data = json.loads(query("proef09", with_evidence("true")))
    # Deze database bevat alleen de steekproef. Extrapolaties zouden daardoor misleiden.
    result = {key: data[key] for key in ("categories", "usage", "invalid", "elapsed", "checks", "actions")}
    for channel, condition in [("fields", "is not null"), ("text", "is null")]:
        channel_sql = with_evidence("field " + condition)
        for check in json.loads(query("proef09", channel_sql))["checks"]:
            row = next(item for item in result["checks"] if item["label"] == check["label"])
            row[channel] = check["found"]
    return result


def compare():
    check_pair()
    audit = query("proef09", Path(__file__).with_name("audit_input.sql").read_text())
    rows = [line.split("|") for line in audit.splitlines()]
    if sum(int(row[1]) for row in rows) != 100 or any(int(row[4]) for row in rows):
        raise ValueError("De verstuurde tekst wijkt af van de verwachte vrije velden")
    result = measurements()
    result["localOnly"] = sum(int(row[2]) for row in rows)
    before = hits("nieuw")["tekst"]
    after = hits("proef09")
    fields, text = after["veld"], after["tekst"]
    result["coverage"] = compare_collections(before, fields, text)
    result["channels"] = {
        "before": len(before), "fieldsOnly": len(fields - text), "both": len(fields & text),
        "textOnly": len(text - fields), "combined": len(text | fields)
    }
    # Vergelijk uitsluitend de gedeelde starttypen. Nieuwe typen kunnen andere ID's krijgen.
    initial = set(map(int, query("proef09", "select id from ontology_type where origin is null").split()))
    # Alleen deze vaste, vooraf bekende typebenamingen kunnen in het publieke rapport komen.
    ids = query("proef09", """
        select id,name from ontology_type where origin is null
        and name in ('Persoon','Akte','Krant','Krantenartikel','Plaats','Organisatie')
        order by name
    """)
    result["examples"] = []
    for row in ids.splitlines():
        type_id, name = row.split("|")
        old = {p for p, _, i in before if i == int(type_id)}
        new = {p for p, _, i in fields | text if i == int(type_id)}
        result["examples"].append(dict(name=name, old=len(old), new=len(new),
                                       lost=len(old - new), gained=len(new - old)))
    for kind in KINDS:
        def fixed(keys):
            return {key for key in keys if key[1] == kind and key[2] in initial}
        old, new = fixed(before), fixed(fields | text)
        result.setdefault("retention", {})[kind] = dict(
            kept=len(old & new), lost=len(old - new), gained=len(new - old)
        )
    if sum(item["matches"] for item in result["categories"]) != len(fields | text):
        raise ValueError("De totalen per bron en categorie sluiten niet aan")
    return result


if __name__ == "__main__":
    print("const repeat = " + json.dumps(compare(), indent=2, ensure_ascii=False) + ";")
