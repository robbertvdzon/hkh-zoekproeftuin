"""Maak het openbare veldprofiel. Geen bronwaarden, vrije modeltekst of bronsleutels."""
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).parent
COLLECTIONS = {"archief", "artikelen", "beeldbank", "bidprent", "library", "objecten", "transcripties"}


def query(sql):
    result = subprocess.check_output(["tools/sql", "nieuw", "-Atq", "-c", sql], cwd=ROOT, text=True)
    return json.loads(result)


def profile():
    counts = query((HERE / "collection_fields.sql").read_text())
    together = query((HERE / "collection_pairs.sql").read_text())
    layout = query("""
        select json_object_agg(collection, valid) from (
            select collection,count(distinct header)=1 and
                bool_and(cardinality(string_to_array(header,chr(9)))=35 and
                         cardinality(string_to_array(raw_line,chr(9)))=35) as valid
            from source_record group by collection
        ) x
    """)
    if set(layout) != COLLECTIONS or not all(layout.values()):
        raise ValueError("Controleer de zeven exportindelingen opnieuw")
    # Alleen handmatig beoordeelde kolomnamen, zonder variabele exportstempels.
    labels = json.loads((HERE / "field_names.json").read_text())
    headers = query("""select json_object_agg(collection,names) from (
        select distinct collection,(string_to_array(header,chr(9)))[1:34] as names
        from source_record
    ) x""")
    report = {}
    for key in sorted(COLLECTIONS):
        if headers[key] != labels[key]:
            raise ValueError(f"Kolomnamen gewijzigd in {key}")
        rows = [r for r in counts if r["collection"] == key]
        if [r["col"] for r in rows] != list(range(35)):
            raise ValueError("Onvolledige veldtelling")
        data = dict(total=rows[0]["total"], described=rows[0]["described"], together=together[key], fields=[])
        for r, label in zip(rows, labels[key] + ["34:Exportversie"], strict=True):
            if not (0 <= r["markers"] <= r["used"] <= r["filled"] <= data["total"]
                    and r["used"] <= data["described"] and r["variants"] <= r["used"]):
                raise ValueError("Ongeldige telling")
            field = dict(name=label.split(":", 1)[-1], index=r["col"])
            for name in ("filled", "used", "variants", "markers", "dates", "years", "with_year"):
                field[name] = r[name]
            data["fields"].append(field)
        report[key] = data
    return report


if __name__ == "__main__":
    print("const collections = " + json.dumps(profile(), ensure_ascii=False, indent=2) + ";")
