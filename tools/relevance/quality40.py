"""Vergelijk drie beslissingen per kandidaat zonder externe aanroepen."""
import json
from collections import Counter

from evidence40 import decode, literal_label, verified_label
from quality39 import ROOT, TRIAL, add_labels, load_search, read, selection

FOLDER = ROOT/'prive/p40'
STAGES = ['before', 'requested', 'literal', 'verified']


def judgment(number, doc, source):
    files = sorted((FOLDER/'calls').glob(f'{number}-{doc}-*.json'))
    attempts = [read(path) for path in files]
    if not attempts or not attempts[-1].get('valid'):
        raise ValueError(f'Onvolledige meting {number}/{doc}')
    answer = decode(attempts[-1]['text'])
    usage = {key: sum(a.get(key, 0) for a in attempts) for key in ('input', 'output', 'cost', 'ms')}
    usage['estimated'] = sum(a['cost'] for a in attempts if a.get('estimated'))
    usage['unknown'] = sum(bool(a.get('estimated')) for a in attempts)
    return dict(**usage, attempts=len(attempts), quotes=answer['quotes'],
                literal=literal_label(answer, source), requested=answer['label'], label=verified_label(answer, source))


def comparisons():
    docs = read(ROOT/'prive/p26/docs.json')
    for row in load_search():
        add_labels(row)
        before = row.pop('labels')
        after = {d: judgment(row['id']+1, d, docs[str(d)]['compressed']) for d in before}
        requested = {d: dict(result, label=result['requested']) for d, result in after.items()}
        literal = {d: dict(result, label=result['literal']) for d, result in after.items()}
        yield dict(**row, literal=literal, before=before, requested=requested, verified=after)


def scores(rows, strategy):
    return [selection([dict(row, labels=row[stage]) for row in rows], strategy) for stage in STAGES]


def extras(rows, stage):
    return {f"{r['id']+1}/{d}" for r in rows for d in r['choices']['union']
            if d != r['target'] and r[stage][d]['label']=='direct'}


def audit(rows):
    review = {line.split()[0]: line.split()[1] for line in (TRIAL/'review').read_text().splitlines()}
    assert set(review) == extras(rows, 'before')
    added = {line.split()[0]: line.split()[1] for line in (FOLDER/'review').read_text().splitlines()}
    assert set(added) == extras(rows, 'requested') - set(review)
    review.update(added)
    return [dict(Counter(review[key] for key in extras(rows, stage))) for stage in STAGES]


def report(rows):
    results = [v for r in rows for v in r['verified'].values()]
    assert len(results) == 434
    totals = {key: sum(v[key] for v in results) for key in ('attempts', 'input', 'output', 'cost', 'estimated', 'unknown')}
    totals['cost'] = round(totals['cost'], 9)
    totals['invalidDirect'] = sum(v['requested']=='direct' and v['literal']!='direct' for v in results)
    totals['rawDirect'] = sum(v['requested']=='direct' for v in results)
    data = dict(usage=totals, audit=audit(rows))
    for group in ('all','naam','fout','feit','vrij','leeg'):
        subset = [r for r in rows if group == 'all' or r['group'] == group]
        data[group] = {s:scores(subset,s) for s in rows[0]['choices']}
    return data


if __name__ == '__main__':
    data = report(list(comparisons()))
    (ROOT/'docs/meting40.js').write_text('const quality40 = '+json.dumps(data,ensure_ascii=False)+'\n')
