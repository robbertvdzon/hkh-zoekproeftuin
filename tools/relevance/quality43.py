"""Herhaal de drie zoekvarianten met dezelfde vragen op de uitgebreide selectie.

Alleen lokale bestanden. Een oud oordeel is bruikbaar als vraag én compacte tekst gelijk zijn.
"""
import json
from collections import defaultdict

import quality39 as base
import quality42 as previous
from quality39 import ROOT, METHODS, read
from quality41 import combine, reviews

FOLDER = ROOT / 'prive/p43'


def queries():
    if (FOLDER/'questions').read_bytes() != (base.TRIAL/'questions').read_bytes():
        raise ValueError('De referentievragen zijn gewijzigd')
    return previous.queries(FOLDER, FOLDER)


def cached():
    old = read(ROOT/'prive/p26/docs.json')
    docs = read(FOLDER/'docs.json')
    answers = previous.results(list(previous.queries()))
    return {pair: answer for pair, answer in answers.items()
            if old[str(pair[1])]['compressed'] == docs[str(pair[1])]['compressed']}


def missing(rows):
    existing = cached()
    return [(r['n'], d) for r in rows for d in r['choices'][2] if (r['n'], d) not in existing]


def results(rows):
    docs = read(FOLDER/'docs.json')
    answers = cached()
    groups = defaultdict(list)
    for path in sorted((FOLDER/'judge').glob('*.json')):
        number, doc, _ = map(int, path.stem.split('-'))
        groups[number, doc].append(read(path))
    for row in rows:
        for doc in row['choices'][2]:
            key = row['n'], doc
            if key not in answers:
                answers[key] = combine(groups[key], docs[str(doc)]['compressed'])
    return answers


def audit():
    labels = reviews()
    for folder in (previous.FOLDER, FOLDER):
        for line in (folder/'review').read_text().splitlines():
            key, label, _ = line.split(' ', 2)
            pair = tuple(map(int, key.split('/')))
            if pair in labels or label not in ('direct', 'context', 'nee'):
                raise ValueError('Ongeldige beoordeling')
            labels[pair] = label
    return labels


if __name__ == '__main__':
    rows = list(queries())
    answers = results(rows)
    labels = audit()
    data = {}
    for group in ('all', 'naam', 'fout', 'feit', 'vrij', 'leeg'):
        subset = [r for r in rows if group == 'all' or group == r['group']]
        data[group] = [previous.metrics(subset, answers, labels, v) for v in range(3)]
    (FOLDER/'metrics.json').write_text(json.dumps(data, indent=2))
