"""Toon alleen totalen voor de oorspronkelijke 30 toetsvragen, zonder brontekst of namen."""
from collections import defaultdict
import json
from statistics import median

from judge import PRIVATE


def read(name):
    return json.loads((PRIVATE / name).read_text())


def evaluate(rows, chosen):
    expected = [set(row['refs']) for row in rows]
    if len(chosen) != len(expected):
        raise ValueError('Onvolledige meting')
    return {
        'gekozen': sum(map(len, chosen)),
        'verwacht': sum(map(len, expected)),
        'gevonden': sum(len(ref & hits) for ref, hits in zip(expected, chosen)),
        'onterecht_gevuld': sum(1 for ref, hits in zip(expected, chosen) if not ref and hits)
    }


def report(rows, name, records):
    decisions = defaultdict(set)
    elapsed = defaultdict(int)
    for record in records:
        i = record['position'] - 1
        elapsed[i] += record['ms']
        if 'doc' in record:
            if record['answer']['label'] == 'direct':
                decisions[i].add(record['doc'])
        else:
            decisions[i].update(record['direct'])
    chosen = [decisions[i] for i in range(len(rows))]
    print(name, evaluate(rows, chosen), 'mediaan_ms_per_beoordeelde_vraag', median(elapsed.values()))
    return chosen


if __name__ == '__main__':
    rows = read('p29/test.json')
    for field in ['summary', 'compressed']:
        report(rows, field, read('p30/'+field+'.json'))
    normal = report(rows, 'samen', read('p32/results.json'))
    reverse = report(rows, 'omgekeerd', read('p33/results.json'))
    pairs = list(zip(normal, reverse))
    print('andere directe selectie', sum(a != b for a, b in pairs))
    print('beide', evaluate(rows, [a & b for a, b in pairs]))
    print('minstens één', evaluate(rows, [a | b for a, b in pairs]))
    report(read('p31/new.json'), 'jaartallen', read('p34/results.json'))
