"""Lokale selectie. Alleen expliciet gekozen velden gaan naar een model."""
import json
import random
import re
import subprocess
from pathlib import Path

OUT = Path('prive/o4')
FIELDS = dict(archief=[3,5,6,7,8,9,25], artikelen=[5,6,7,8],
              beeldbank=[5,6,7,8,12,14], bidprent=[6,8,22,23],
              library=[5,6,7,8,9], objecten=[5,6,7,8,9],
              transcripties=[3,4,5,6,7,8])
QUERY = """
SELECT json_build_array(collection,id,header,raw_line)
FROM source_record WHERE described ORDER BY collection, line_number
"""


def public_text(collection, header, row):
    parts = []
    for i in FIELDS[collection]:
        value = re.sub(r'<br\s*/?>', ' ', row[i], flags=re.I).strip()
        if value:
            label = header[i].split(':', 1)[1]
            parts.append(f'{label}: {value}')
    return ' | '.join(parts)


def sample_pool():
    totals = {c: 0 for c in FIELDS}
    eligible = {c: [] for c in FIELDS}
    lines = subprocess.check_output(['tools/sql','nieuw','-Atq','-c',QUERY]).decode().splitlines()
    for line in lines:
        collection, key, header, raw = json.loads(line)
        totals[collection] += 1
        row = raw.split('\t')
        # Conservatieve selectie op gevuld internetnummer, geen losse vlag of nul.
        if not re.fullmatch('[1-9][0-9]{3,4}', row[21]):
            continue
        text = public_text(collection, header.split('\t'), row)
        if text and not re.search(r'@|https?://|www\.', text, re.I):
            eligible[collection].append([key, text])
    return eligible, totals


def sample():
    rng = random.Random(42026)
    eligible, totals = sample_pool()
    result = {}
    for c, rows in eligible.items():
        rows.sort(key=lambda r: len(r[1]))
        blocks = [rng.sample(rows[i*len(rows)//10:(i+1)*len(rows)//10], 5) for i in range(10)]
        for i in range(5):
            result[f'{c}-{i+1}'] = [b[i] for b in blocks]
        print(c, totals[c], len(rows), sum(len(x[1]) for x in rows)//len(rows))
    return dict(totals=totals, batches=result)


if __name__ == '__main__':
    OUT.mkdir(exist_ok=True, parents=True)
    if any(OUT.glob('call-*.json')):
        raise SystemExit('Deze meetronde bevat al antwoorden. Gebruik een nieuwe map.')
    with (OUT/'sample.json').open('x') as output:
        json.dump(sample(), output, ensure_ascii=False)
