"""Vergelijk de bevroren invoer met de laatste lokale databaseversies, zonder broninhoud te loggen."""
from collections import Counter
from hashlib import sha256
from pathlib import Path

from full_archive import audit, ROOT


def latest(folder):
    main = folder / (folder.name + ".txt")
    header, *lines = main.read_bytes().splitlines()
    updates = folder / "updates.txt"
    if updates.exists():
        lines.extend(updates.read_bytes().splitlines())
    records = {}
    for raw in lines:
        if not raw.strip():
            continue
        fields = raw.split(b"\t")
        key = fields[2].decode("ascii")
        timestamp = fields[34].split(b"|")[0]
        if key not in records or timestamp >= records[key][0]:
            records[key] = (timestamp, raw)
    for key, (_, raw) in records.items():
        yield key, header, raw


def check():
    folders = ROOT / "invoer"
    sources = {(folder.name, number): (header, raw)
               for folder in folders.iterdir() if folder.is_dir()
               for number, header, raw in latest(folder)}
    totals = Counter()
    for collection, number, header, line, metadata, ocr, encoding, digest in audit.rows("""
        SELECT json_build_array(r.collection,r.number,d.raw_header,d.raw_line,d.metadata_hash,
                                d.ocr,d.ocr_encoding,d.ocr_hash)
        FROM source.record r JOIN source.document d ON d.record_id=r.id
        WHERE NOT EXISTS (SELECT FROM source.document n WHERE n.record_id=r.id AND n.version>d.version)
    """):
        expected = sources.pop((collection, number), None)
        if expected != (header.encode("cp1252"), line.encode("cp1252")) or sha256(b"\n".join(expected)).hexdigest() != metadata:
            raise ValueError("Afwijkende metadata in " + collection)
        file = folders / collection / "ocr" / (number + ".txt")
        if file.exists():
            data = file.read_bytes()
            if sha256(data).hexdigest() != digest or data.decode(encoding) != ocr:
                raise ValueError("Afwijkende OCR in " + collection)
            totals["ocr"] += 1
        elif any(value is not None for value in (ocr, encoding, digest)):
            raise ValueError("Onverwachte OCR in " + collection)
        totals["records"] += 1
    if sources or not totals["records"]:
        raise ValueError("Niet alle bronnen zijn geïmporteerd")
    return dict(totals)


if __name__ == "__main__":
    print(check())
