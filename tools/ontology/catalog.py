"""Reproduceer de vaste V18-lijst uit de gepubliceerde resultaten van proef 14 en 15."""
import json
from pathlib import Path

resources = Path("beheer/src/main/resources")
tables = {"E": "entity_type", "G": "event_type", "R": "relation_type"}


def result(name):
    js = Path(f"docs/{name}.js").read_text()
    return json.loads(js.split(" = ", 1)[1].strip().rstrip(";"))


def catalog():
    # Alleen de omschrijving en leesrichting van exact dezelfde hoofdterm hergebruiken.
    original = [json.loads(line) for line in (resources / "startlist.jsonl").read_text().splitlines()]
    notes = {(r["kind"], r["name"]): r for r in original}
    groups = {kind: [] for kind in tables}
    for name, aliases, count, _ in result("controle15")["types"]:
        groups["E"].append((name, aliases, count, []))
    for kind, name, aliases, counts, _, inverse in result("uitkomst14")["rows"]:
        if kind != "E":
            groups[kind].append((name, aliases, sum(counts), inverse))
    assert [len(rows) for rows in groups.values()] == [580, 255, 40]
    for kind, rows in groups.items():
        assert len({name.lower() for name, *_ in rows}) == len(rows)
        for number, (name, aliases, count, inverse) in enumerate(rows, 1):
            note = notes.get((kind, name), {})
            yield dict(id=f"{kind}{number:03}", kind=kind, name=name,
                       aliases=aliases, definition=note.get("definition"),
                       direction=note.get("direction"), inverse=inverse,
                       trial=15 if kind == "E" else 14, sourceCount=count)


def literal(value):
    if value is None:
        return "NULL"
    if isinstance(value, int):
        return str(value)
    if isinstance(value, list):
        return "ARRAY[" + ", ".join(map(literal, value)) + "]::text[]"
    return "'" + value.replace("'", "''") + "'"


def migration(rows):
    yield """-- Bewaar oude proefdata intact. Alleen de drie nieuwe tabellen zijn actief.
ALTER SCHEMA ontology RENAME TO ontology_history;
CREATE SCHEMA ontology;"""
    for kind, name in tables.items():
        extra = ",\n    direction text,\n    inverse text[] NOT NULL" if kind == "R" else ""
        yield f"""
CREATE TABLE ontology.{name} (
    id text PRIMARY KEY CHECK (id ~ '^{kind}[0-9]+$'),
    name text NOT NULL UNIQUE,
    aliases text[] NOT NULL,
    definition text,
    trial integer NOT NULL,
    source_count integer NOT NULL CHECK (source_count >= 0){extra}
);
"""
        columns = ["id", "name", "aliases", "definition", "trial", "sourceCount"]
        if kind == "R":
            columns.extend(["direction", "inverse"])
        yield f"INSERT INTO ontology.{name} VALUES"
        values = ["(" + ", ".join(literal(row[c]) for c in columns) + ")" for row in rows if row["kind"] == kind]
        yield ",\n".join(values) + ";"


if __name__ == "__main__":
    rows = list(catalog())
    target = resources / "db/migration/ontology/V18__type_catalog.sql"
    target.write_text("\n".join(migration(rows)) + "\n")
    data = ",\n".join(json.dumps(r, ensure_ascii=False) for r in rows)
    Path("docs/typenlijst-data.js").write_text("const typen = [\n" + data + "\n];\n")
