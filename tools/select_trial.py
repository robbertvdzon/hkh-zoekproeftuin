"""Vergroot de proefselectie zonder de originele ZCBS-export te wijzigen."""
import argparse
import hashlib
import itertools
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
COLLECTIONS = ("archief", "artikelen", "beeldbank", "bidprent", "library", "objecten", "transcripties")
CLUB = re.compile(r"\bado[ ’'`.-]*(19)?20\b", re.I)
CONTACT = re.compile(r"@|www\.|https?://", re.I)


def read_exports(folder):
    master = folder / (folder.name + ".txt")
    updates = folder / "updates.txt"
    main_lines = master.read_bytes().splitlines(keepends=True)
    changes = updates.read_bytes().splitlines(keepends=True) if updates.exists() else []
    latest = {}
    for line in main_lines[1:] + changes:
        fields = line.rstrip(b"\r\n").decode("cp1252").split("\t")
        if len(fields) != 35 or not re.fullmatch("[0-9]{1,32}", fields[2]):
            raise ValueError(f"Ongeldige rij in {folder.name}")
        previous = latest.get(fields[2])
        if not previous or previous[34].split("|")[0] <= fields[34].split("|")[0]:
            latest[fields[2]] = fields
    return main_lines[0], main_lines[1:], changes, latest


def document_text(path):
    if not path.exists():
        return ""
    data = path.read_bytes()
    try:
        return data.decode("utf-8")
    except UnicodeDecodeError:
        return data.decode("cp1252")


def candidates(folder, latest):
    """Een ADO-voorbeeld waar beschikbaar, daarna een vaste trekking per collectie."""
    ranked = []
    for number, fields in latest.items():
        if not re.fullmatch("[1-9][0-9]{3,4}", fields[21]):
            continue
        metadata = " ".join(fields[3:12] + fields[17:18] + fields[22:32])
        if "nog niet beschreven" in metadata.lower() or not (fields[5] or fields[6]):
            continue
        text = document_text(folder / "ocr" / (number + ".txt"))
        if CONTACT.search(metadata) or CONTACT.search(text) or "\0" in text:
            continue
        club = bool(CLUB.search(metadata))
        digest = hashlib.sha256(f"hkh-25/{folder.name}/{number}".encode()).digest()
        ranked.append((bool(text.strip()), club, len(text), digest, number))
    # De eerste bron moet ook het OCR-pad testen als die collectie OCR heeft.
    first = min(ranked, key=lambda x: (not x[0], not x[1], abs(x[2] - 2000), x[3]))
    yield folder.name, first[-1]
    for item in sorted(ranked, key=lambda x: (not x[1], x[3])):
        if item != first:
            yield folder.name, item[-1]


def write_rows(path, header, lines, numbers):
    with path.open("wb") as target:
        target.write(header)
        for line in lines:
            if line.split(b"\t", 3)[2].decode("ascii") in numbers:
                target.write(line)


def complete_collection(name, rows, existing, target):
    """Behoud de oude selectie en vul deze tot een tiende van de collectie aan."""
    selected = {row for row in existing if row[0] == name}
    if len(selected) > target:
        raise ValueError(f"{name} bevat al meer dan tien procent")
    return itertools.islice((row for row in rows if row not in selected), target - len(selected))


def select(count, source, target):
    manifest = target / "selectie.json"
    if target.exists() and not manifest.is_file():
        raise ValueError("Onbekende doelmap, bestaande bestanden blijven ongemoeid")
    existing = [tuple(row) for row in json.loads(manifest.read_text())] if manifest.exists() else []
    exports = {name: read_exports(source / name) for name in COLLECTIONS}
    lists = [candidates(source / name, export[3]) for name, export in exports.items()]
    if count == "10%":
        targets = {name: (len(data[3]) + 5) // 10 for name, data in exports.items()}
        count = sum(targets.values())
        lists = [complete_collection(name, rows, existing, targets[name])
                 for name, rows in zip(COLLECTIONS, lists)]
    if len(existing) > count:
        raise ValueError("Selectie verkleinen zou eerder gekozen bronnen verwijderen")
    ordered = (key for group in itertools.zip_longest(*lists) for key in group if key)
    chosen = list(dict.fromkeys(itertools.chain(existing, ordered)))[:count]
    if len(chosen) != count or any(number not in exports[name][3] for name, number in chosen):
        raise ValueError("Onvoldoende bronnen of een eerdere sleutel ontbreekt")
    for name, (header, rows, changes, _) in exports.items():
        folder = target / name
        (folder / "ocr").mkdir(parents=True, exist_ok=True)
        numbers = {number for collection, number in chosen if collection == name}
        write_rows(folder / (name + ".txt"), header, rows, numbers)
        write_rows(folder / "updates.txt", b"", changes, numbers)
        copied = 0
        for number in numbers:
            ocr = source / name / "ocr" / (number + ".txt")
            if ocr.is_file():
                (folder / "ocr" / ocr.name).write_bytes(ocr.read_bytes())
                copied += 1
        print(f"{name}: {len(numbers)} bronnen, {copied} OCR-bestanden")
    manifest.write_text(json.dumps(chosen, indent=2) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("count", choices=["7", "250", "750", "2500", "10%"])
    size = parser.parse_args().count
    select(int(size) if size.isdigit() else size, ROOT / "zcbs-archief", ROOT / "zcbs-proeftuin")
