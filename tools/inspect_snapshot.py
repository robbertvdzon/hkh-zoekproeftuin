"""Maak een lokale, vervangbare leesversie uit de proefdatabase van proef 23."""
import argparse
import json
import os
import re
import sqlite3
import subprocess
import tempfile
from datetime import datetime
from pathlib import Path

DESTINATION = Path(__file__).resolve().parents[1] / "prive" / "inspectie.sqlite"
TABLES = {
    "source.record": "select * from source.record",
    "source.document": "select * from source.document",
    "ontology.type": "select * from ontology.type",
    "ontology.alias": "select * from ontology.alias",
    "summary.run": "select * from summary.run",
    "summary.summary": "select * from summary.summary",
    "extraction.run": """
        select r.*, a.body input_snapshot, null raw_result, null duration_ms, null error,
               case when a.id is null then 'proef 21' else 'archief' end origin, a.id original_run_id
        from extraction.run r left join audit.key k on k.id=r.id
        left join audit.archive_document a on a.id=k.k""",
    "extraction.entity": """
        select e.*, old.type original_type,
               case when p.ok=p.n then 'volledig' when p.ok>0 then 'onvolledig' else 'ontbreekt' end proof_status,
               p.passages, old.local_id source_key, old.reason
        from extraction.entity e join audit.e old using(id)
        left join audit.p p on p.document_id=e.document_id and p.owner='e'||old.ordinal""",
    "extraction.claim": """
        select c.id,c.document_id,c.run_id,c.type_id,null description,c.time_text,c.modality,
               c.confidence,c.passages,
               case when left(c.type_id,1)='R' then 'relatie'
                    when left(c.type_id,1)='G' then 'gebeurtenis'
                    when f.predicate like '@%' and f.literal is not null then 'kenmerk'
                    when f.predicate='Gaat over' then 'onderwerp' else 'voorstel' end kind,
               f.predicate original_type, f.literal value_text,
               case when c.time_text ~ '^[0-9]{2}-[0-9]{2}-[0-9]{4}$'
                    then to_date(c.time_text,'DD-MM-YYYY') end date,
               case when p.ok=p.n then 'volledig' when p.ok>0 then 'onvolledig' else 'ontbreekt' end proof_status,
               f.reason, 'f'||f.idx source_key, 'te beoordelen' status
        from extraction.claim c join audit.f f using(id)
        left join audit.p p on p.document_id=c.document_id and p.owner='f'||f.idx""",
    "extraction.participant": "select * from extraction.participant",
    "extraction.anecdote": "select *, null proof_status from extraction.anecdote",
    "graph.node": "select * from graph.node",
    "graph.match": """select *, null confidence, 'proef 23' decided_by, null decided_at,
                             null superseded_at from graph.match""",
    "graph.connection": "select * from graph.connection",
}
REFERENCES = {
    "record_id": "source.record", "document_id": "source.document", "type_id": "ontology.type",
    "entity_id": "extraction.entity", "claim_id": "extraction.claim",
    "node_id": "graph.node", "from_node": "graph.node", "to_node": "graph.node",
}


def rows(database, query):
    command = ["docker", "compose", "exec", "-T", "-e", "PGOPTIONS=-c default_transaction_read_only=on",
               "database", "psql", "-XAt", "-v", "ON_ERROR_STOP=1", "-U", "proeftuin", "-d", database,
               "-c", f"select row_to_json(r) from ({query}) r order by id"]
    result = subprocess.run(command, cwd=DESTINATION.parents[1], check=True, stdout=subprocess.PIPE)
    return [json.loads(line) for line in result.stdout.splitlines()]


def definition(table, key):
    target = REFERENCES.get(key)
    if key == "run_id":
        target = table.split(".")[0] + ".run"
    sql_type = "text" if key == "type_id" or table == "ontology.type" else "integer"
    if key == "id":
        return f'"id" {sql_type} primary key'
    if target:
        return f'"{key}" {sql_type} references "{target}"(id)'
    return f'"{key}" text'


def value(field):
    if isinstance(field, (list, dict)):
        return json.dumps(field, ensure_ascii=False, indent=2)
    return field


def copy_table(db, name, records):
    if not records:
        raise ValueError(f"Geen proefdata voor {name}")
    keys = list(records[0])
    if not all(re.fullmatch("[a-z_0-9]+", key) for key in keys):
        raise ValueError(name)
    columns = ", ".join(definition(name, key) for key in keys)
    db.execute(f'create table "{name}" ({columns})')
    placeholders = ",".join("?" for _ in keys)
    db.executemany(f'insert into "{name}" values ({placeholders})',
                   ([value(row[key]) for key in keys] for row in records))
    for key in keys:
        if key in REFERENCES or key == "run_id":
            db.execute(f'create index "{name}_{key}" on "{name}"("{key}")')
    print(name, len(records))


def export(database):
    DESTINATION.parent.mkdir(exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=DESTINATION.parent, delete=False) as file:
        path = Path(file.name)
    try:
        db = sqlite3.connect(path)
        try:
            db.execute("pragma foreign_keys=on")
            db.execute("create table snapshot(created_at text)")
            db.execute("insert into snapshot values (?)", (datetime.now().astimezone().isoformat(),))
            for name, query in TABLES.items():
                copy_table(db, name, rows(database, query))
            db.commit()
        finally:
            db.close()
        os.replace(path, DESTINATION)
    finally:
        path.unlink(missing_ok=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("database")
    name = parser.parse_args().database
    if not re.fullmatch(r"review23_[0-9]+", name):
        parser.error("Verwacht de naam van een lokale review23-proefdatabase.")
    export(name)
