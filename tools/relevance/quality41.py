"""Vergelijk vaste vraag-bronparen uit proef 40, zonder externe aanroepen."""
import json
import random
from collections import Counter
from statistics import median

from evidence40 import decode, literal_label
from quality39 import ROOT, TRIAL, load_search, read

FOLDER = ROOT/'prive/p41'
BASE = ROOT/'prive/p40'
MODELS = ['GPT-4.1 mini', 'Claude Haiku 5.5', 'GPT-6 Luna', 'Gemini 3.5 Flash Lite',
          'GPT-4.1', 'Claude Sonnet 4.6', 'Gemini 2.5 Flash Lite']
FULL = [6, 0, 1, 2, 3]
SMALL = FULL + [4, 5]


def sample():
    """Vier vragen uit elk van de vijf opeenvolgende groepen van twintig."""
    rng = random.Random(41)
    return {n for k in range(5) for n in rng.sample(range(1+k*20,21+k*20),4)}


def judgments(index, docs):
    folder = BASE/'calls' if index == 6 else FOLDER/f'm{index}'
    grouped = {}
    for path in sorted(folder.glob('*.json')):
        number, doc, _ = map(int, path.stem.split('-'))
        attempt = read(path)
        if attempt.get('pending'):
            raise ValueError('Open reservering')
        grouped.setdefault((number,doc), []).append(attempt)
    return {key:combine(attempts, docs[str(key[1])]['compressed']) for key,attempts in grouped.items()}


def combine(attempts, source):
    if not attempts[-1].get('valid') or any(a.get('valid') for a in attempts[:-1]):
        raise ValueError('Ontbrekend of dubbel oordeel')
    result = decode(attempts[-1]['text'])
    usage = {k:sum(a.get(k,0) for a in attempts) for k in ('ms','cost','input','output')}
    estimated = [a for a in attempts if a.get('estimated')]
    return dict(**result, **usage, literal=literal_label(result,source), calls=len(attempts),
                estimated=sum(a['cost'] for a in estimated), unknown=len(estimated),
                extended=sum(a.get('limit',384)>384 for a in attempts))


def usage(records):
    totals = {k:sum(a[k] for a in records) for k in ('cost','estimated','unknown','input','output','calls','extended')}
    for k in ('cost','estimated'):
        totals[k] = round(totals[k],9)
    return totals


def reviews():
    audit = {}
    for folder in (TRIAL, BASE, FOLDER):
        for line in (folder/'review').read_text().splitlines():
            key, label, _ = line.split(' ',2)
            pair = tuple(map(int,key.split('/')))
            if pair in audit or label not in ('direct','context','nee'):
                raise ValueError('Ongeldige beoordeling')
            audit[pair] = label
    return audit


def compare(rows, answers, audit, stage):
    counts = Counter()
    times = []
    used = []
    for r in rows:
        number = r['id']+1
        elapsed = 0
        selected = set()
        for doc in r['choices']['union']:
            a = answers[number,doc]
            elapsed += a['ms']
            used.append(a)
            if a[stage]=='direct':
                selected.add(doc)
                if doc != r['target']:
                    counts[audit[number,doc]] += 1
        counts['found'] += r['target'] in selected
        counts['falseQuestions'] += r['target'] is None and bool(selected)
        times.append(elapsed)
    return dict(found=counts['found'], good=counts['direct'], background=counts['context'],
                wrong=counts['nee'], falseQuestions=counts['falseQuestions'],
                exact=sum(a['literal']=='direct' for a in used), direct=sum(a['label']=='direct' for a in used),
                median=median(times), **usage(used))


def report():
    rows = list(load_search())
    docs = read(ROOT/'prive/p26/docs.json')
    audit = reviews()
    data = {}
    answers = {i:judgments(i,docs) for i in SMALL}
    for scope, ids in [('full', FULL), ('sample', SMALL)]:
        subset = [r for r in rows if scope=='full' or r['id']+1 in sample()]
        pairs = {(r['id']+1,d) for r in subset for d in r['choices']['union']}
        if len(pairs) != (315 if scope=='full' else 61):
            raise ValueError('Afwijkende voorselectie')
        data[scope] = []
        for i in ids:
            data[scope].append(dict(name=MODELS[i], **{
                stage:compare(subset,answers[i],audit,stage) for stage in ('label','literal')
            }))
    if any(set(answers[i]) != set(answers[6]) for i in FULL) or len(answers[6])!=434:
        raise ValueError('Afwijkende kandidaten')
    data['usage'] = [dict(name=MODELS[i],**usage(answers[i].values())) for i in range(6)]
    return data


if __name__ == '__main__':
    (ROOT/'docs/meting41.js').write_text('const quality41 = '+json.dumps(report())+'\n')
