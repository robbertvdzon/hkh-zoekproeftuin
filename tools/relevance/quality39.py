"""Vergelijk vaste referenties met de bewaarde zoekresultaten. Doet geen API-aanroepen."""
from collections import defaultdict
from pathlib import Path
from statistics import median
import json

ROOT = Path(__file__).resolve().parents[2]
TRIAL = ROOT / 'prive/p39'
METHODS = ['exact', 'fuzzy', 'graph', 'vector', 'combined']


def read(path):
    return json.loads(path.read_text())


def ranks_without(routes, skip):
    """Herbereken de volledige fusie uit alle vier top-50 lijsten, desgewenst zonder één route."""
    points = defaultdict(float)
    for name in METHODS[:-1]:
        if name == skip:
            continue
        weight = 1.5 if name == 'vector' else 1
        for position, doc in enumerate(routes[name], 1):
            points[doc] += weight / (5 + position)
    return sorted(points, key=lambda doc: (-points[doc], doc))[:50]


def load_search(folder=TRIAL):
    lines = (folder/'questions').read_text().splitlines()
    assert len(lines) == 100
    for i, line in enumerate(lines):
        group, question, target = line.split('|')
        record = read(folder/f'result{i}.json')
        assert not any(route['issue'] for route in record['rankings'])
        ranks = {route['method']: [hit['documentId'] for hit in route['hits']] for route in record['rankings']}
        assert ranks_without(ranks, None) == ranks['combined']
        choices = {'filter': record['selectedIds'], 'top3': ranks['combined'][:3]}
        choices['vector3'] = ranks['vector'][:3]
        choices['union'] = list(dict.fromkeys(choices['filter'] + choices['vector3']))
        yield dict(id=i, group=group, question=question, target=int(target) if target else None,
                   ranks=ranks, choices=choices, ms=record['durationMs'], vector=read(folder/f'q{i}.json'))


def add_labels(row):
    docs = set().union(*row['choices'].values())
    row['labels'] = {doc: read(TRIAL/'m0'/f"compressed-{row['id']+1}-{doc}.json") for doc in docs}
    for doc, result in row['labels'].items():
        result['retry'] = 0
        for path in TRIAL.glob(f"miss-*-compressed-{row['id']+1}-{doc}.json"):
            failed = read(path)
            for key in ('cost','ms','input','output'):
                result[key] += failed[key]
            result['retry'] += 1
        assert result['label'] in ('direct', 'context', 'nee') and not result.get('estimated')


def retrieval(rows, method):
    positive = [r for r in rows if r['target']]
    counts = [sum(r['target'] in r['ranks'][method][:n] for r in positive) for n in (1, 3, 10)]
    without = sum(r['target'] in ranks_without(r['ranks'],method)[:10] for r in positive)
    return dict(first=counts[0], top3=counts[1], top10=counts[2], without=without)


def selection(rows, strategy):
    candidates = direct = background = extra = false = calls = empty = 0
    costs = []
    times = []
    for row in rows:
        ids = row['choices'][strategy]
        selected = {i for i in ids if row['labels'][i]['label']=='direct'}
        target = row['target']
        candidates += target in ids
        direct += target in selected
        background += target in ids and row['labels'][target]['label']=='context'
        extra += len(selected - {target})
        false += not target and bool(selected)
        empty += not target and bool(ids)
        calls += len(ids)
        costs.extend(row['labels'][i]['cost'] for i in ids)
        times.append(row['ms'] + row['vector']['ms'] + sum(row['labels'][i]['ms'] for i in ids))
    return dict(candidates=candidates, direct=direct, background=background, extra=extra, false=false,
                controlCandidates=empty, calls=calls, cost=round(sum(costs),7),
                medianMs=median(times), p95Ms=sorted(times)[int(.95*len(times)+.99999)-1])


def compare(rows):
    return dict(positive=sum(bool(r['target']) for r in rows),
                routes={m:retrieval(rows,m) for m in METHODS},
                strategies={s:selection(rows,s) for s in ('filter','top3','vector3','union')})


def usage(rows):
    vectors = [read(f) for f in TRIAL.glob('c[0-9]*.json')] + [r['vector'] for r in rows]
    labels = [v for r in rows for v in r['labels'].values()]
    return dict(embeddings=sum(v['inputTokens'] for v in vectors),
                embeddingCost=round(sum(v['costUsd'] for v in vectors),8),
                calls=len(labels), retries=sum(v['retry'] for v in labels), input=sum(v['input'] for v in labels), output=sum(v['output'] for v in labels),
                cost=round(sum(v['cost'] for v in labels),8))


if __name__ == '__main__':
    rows = list(load_search())
    for row in rows:
        add_labels(row)
    data = {'all': compare(rows), 'usage': usage(rows)}
    for group in ('naam','fout','feit','vrij','leeg'):
        subset = [r for r in rows if r['group']==group]
        assert len(subset)==20
        data[group] = compare(subset)
    (ROOT/'docs/meting39.js').write_text('const quality39 = '+json.dumps(data,indent=2)+'\n')
