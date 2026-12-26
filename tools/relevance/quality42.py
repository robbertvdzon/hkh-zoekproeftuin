"""Herbereken de drie varianten op bewaarde ranglijsten en oordelen. Geen externe modelcalls."""
import json
from collections import Counter
from statistics import median
from quality39 import ROOT, TRIAL, METHODS, read, load_search
from quality41 import judgments, reviews, combine

FOLDER = ROOT/'prive/p42'


def merge(a,b):
    """Eén stem per variant op basis van positie. Bij gelijke scores wint het laagste document-ID."""
    scores = Counter()
    for ranking in (a,b):
        for rank,doc in enumerate(ranking,1):
            scores[doc] += 1/(5+rank)
    return sorted(scores,key=lambda d:(-scores[d],d))[:50]


def queries(folder=FOLDER, search_folder=TRIAL):
    for row in load_search(search_folder):
        n = row['id']+1
        data = read(folder/f'b{n}.json')
        a = row['ranks']
        b = {r['method']:[hit['documentId'] for hit in r['hits']] for r in data['rankings']}
        c = {m:merge(a[m],b[m]) for m in METHODS}
        original = row['choices']['union']
        rewritten = list(dict.fromkeys(data['selectedIds']+b['vector'][:3]))
        both = list(dict.fromkeys(original+rewritten))
        yield dict(n=n,question=row['question'],group=row['group'],target=row['target'],
                   ranks=[a,b,c], choices=[original,rewritten,both])


def missing(rows):
    existing = judgments(2,read(ROOT/'prive/p26/docs.json'))
    return [(r['n'],d) for r in rows for d in r['choices'][2] if (r['n'],d) not in existing]


def results(rows):
    docs = read(ROOT/'prive/p26/docs.json')
    answers = judgments(2,docs)
    for n,d in missing(rows):
        attempts = [read(f) for f in sorted((FOLDER/'judge').glob(f'{n}-{d}-*.json'))]
        answers[n,d] = combine(attempts,docs[str(d)]['compressed'])
    return answers


def metrics(rows,answers,audit,variant):
    counts = Counter()
    for r in rows:
        n = r['n']
        target = r['target']
        choices = r['choices'][variant]
        selected = [d for d in choices if answers[n,d]['label']=='direct']
        counts['candidates'] += len(choices)
        counts['passed'] += target in choices
        counts['found'] += target in selected
        counts['control'] += target is None and bool(selected)
        for d in selected:
            if d!=target:
                counts[audit[n,d]] += 1
    scores = {m:[sum(r['target'] in r['ranks'][variant][m][:k] for r in rows)
                 for k in (1,3,10)] for m in METHODS}
    return dict(routes=scores, **{k:counts[k] for k in ['passed','candidates','found','control','direct','context','nee']})


def usage(kind):
    calls = [read(f) for f in (FOLDER/kind).glob('*.json')]
    if any(c.get('pending') for c in calls):
        raise ValueError('Open reservering')
    totals = {k:sum(c.get(k,0) for c in calls) for k in ('input','output','cost','estimated')}
    return dict(calls=len(calls),**totals)


def report(rows,answers,audit):
    data = {}
    for group in ('all','naam','fout','feit','vrij','leeg'):
        group_rows = [r for r in rows if group=='all' or group==r['group']]
        data[group] = [metrics(group_rows,answers,audit,v) for v in range(3)]
    data['usage'] = {kind:usage(kind) for kind in ('analysis','vector','judge')}
    for v in range(3):
        times = []
        cost = 0
        for r in rows:
            n = r['n']
            calls = [answers[n,d] for d in r['choices'][v]]
            if v:
                calls.extend(read(f) for f in (FOLDER/'analysis').glob(f'{n}-*.json'))
                calls.extend(read(f) for f in (FOLDER/'vector').glob(f'{n}-*.json'))
            times.append(sum(c['ms'] for c in calls))
            cost += sum(c['cost'] for c in calls)
        data['all'][v].update(ms=median(times),cost=round(cost,7))
    return data


if __name__ == '__main__':
    rows = list(queries())
    audit = reviews()
    for line in (FOLDER/'review').read_text().splitlines():
        key,label,_ = line.split(' ',2)
        pair = tuple(map(int,key.split('/')))
        assert pair not in audit and label in ('direct','context','nee')
        audit[pair] = label
    data = report(rows,results(rows),audit)
    (ROOT/'docs/meting42.js').write_text('const quality42 = '+json.dumps(data)+'\n')
