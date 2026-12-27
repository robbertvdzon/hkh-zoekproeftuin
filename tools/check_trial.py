"""Controleer de lokale proef na de lezing. Toon uitsluitend totalen, nooit brontekst."""
import json
import subprocess
import urllib.request
from collections import Counter

BASE = "http://127.0.0.1:8598/api/trial/"


DATABASE = "hkh_trial25"


def rows(query):
    command = [
        "docker", "compose", "exec", "-T", "database", "psql", "-XAtq",
        "-U", "proeftuin", "-d", DATABASE, "-v", "ON_ERROR_STOP=1",
        "-c", "BEGIN READ ONLY; " + query + "; ROLLBACK",
    ]
    with subprocess.Popen(command, stdout=subprocess.PIPE) as process:
        for line in process.stdout:
            yield json.loads(line)
        if process.wait():
            raise RuntimeError("De databasecontrole kon niet worden afgerond.")


def get(path):
    with urllib.request.urlopen(BASE + path, timeout=30) as response:
        return json.load(response)


def current_documents():
    status = get("readings")
    if status["state"] != "DONE":
        raise RuntimeError("Wacht tot de volledige selectie is gelezen.")
    docs = {}
    for offset in range(0, status["total"], 100):
        for doc in get(f"sources?offset={offset}"):
            docs[doc["id"]] = doc["fields"]
    if len(docs) != status["total"]:
        raise ValueError("Niet alle actuele bronnen zijn via de zoekfunctie bereikbaar.")
    return docs


def check_inputs(docs, counts, since=0):
    runs = set()
    for doc_id, run_id, raw in rows(f"""
            SELECT json_build_array(document_id,id,(input_snapshot->>'input')::jsonb)
            FROM extraction.run WHERE status='gekozen' AND id>{int(since)}"""):
        if doc_id not in docs:
            continue
        if len(raw) != 1 or raw[0]["id"] != doc_id or raw[0]["fields"] != docs[doc_id]:
            raise ValueError(f"Afwijkende modelinvoer voor document {doc_id}")
        runs.add(run_id)
        counts["velden"] += len(docs[doc_id])
        ocr = docs[doc_id].get("ocr", "")
        counts["ocr"] += bool(ocr)
        counts["ocrTekens"] += len(ocr)
    digests = {key for key, in rows("""
        SELECT json_build_array(s.document_id) FROM summary.summary s
        JOIN summary.run r ON s.run_id=r.id
        WHERE r.status='gekozen' AND btrim(s.summary)<>'' AND btrim(s.compressed_text)<>''""")}
    if len(runs) != len(docs) or not docs.keys() <= digests:
        raise ValueError("Ontbrekende lezing, samenvatting of ingekorte tekst.")
    return runs


def check_quote(fields, passage):
    # Kotlin telt UTF-16-code-eenheden, Python telt Unicode-codepunten.
    start, end = passage["start"], passage["end"]
    raw = fields[passage["column_name"]].encode("utf-16-le")
    return (0 <= start < end <= len(raw) // 2 and
            raw[2 * start:2 * end] == passage["quote"].encode("utf-16-le"))


def check_evidence(docs, runs, counts, since=0):
    for table in ("entity", "claim", "anecdote"):
        for doc, run, fragments, status in rows(f"""
                SELECT json_build_array(document_id,run_id,passages,proof_status)
                FROM extraction.{table} WHERE run_id>{int(since)}"""):
            if run not in runs:
                continue
            if status == "volledig" and not fragments:
                raise ValueError(f"Lege bewijsset in {table} voor document {doc}")
            counts[table] += 1
            counts[table + "Volledig"] += status == "volledig"
            for fragment in fragments:
                if not check_quote(docs[doc], fragment):
                    raise ValueError(f"Afwijkend citaat in {table} voor document {doc}")
                counts["fragmenten"] += 1


if __name__ == "__main__":
    documents = current_documents()
    totals = Counter(documenten=len(documents))
    chosen = check_inputs(documents, totals)
    check_evidence(documents, chosen, totals)
    print(json.dumps(totals, indent=2))
