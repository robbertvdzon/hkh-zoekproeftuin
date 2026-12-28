"""Publiceer alleen gecontroleerde soortnamen en metingen, nooit bronsleutels of bewijs."""
import json
import math
from pathlib import Path

from compare_fields import ROOT, query
from sample import sample_pool

HERE = Path(__file__).resolve().parent
DB = "proef12"


def validate_sample():
    state = query(DB, """select state,reviewed,every_n,budget,flat_list,collection_rules,
        (select count(*) from ontology_queue where completed),
        (select count(*) from ontology_type where parent is not null),
        (select count(*) from ontology_call where status <> 'DONE')
        from ontology_run""")
    assert state == 'DONE|350|25|10000000|t|t|350|0|0', state
    audit = query(DB, (HERE / 'audit_input.sql').read_text()).splitlines()
    assert len(audit) == 7
    for line in audit:
        _, n, local, calls, mismatches = line.split('|')
        assert int(n) == int(local) + int(calls) == 50 and mismatches == '0'
    ids = query(DB, 'select source_id from ontology_queue order by position').splitlines()
    assert ids == json.loads((ROOT / 'prive/o12/plan.json').read_text())['replayIds']
    previous = query('proef11', 'select source_id from ontology_queue').splitlines()
    batches = json.loads((ROOT / 'prive/o4/sample.json').read_text())['batches']
    assert set(ids).isdisjoint(previous)
    assert set(ids).isdisjoint(key for batch in batches.values() for key, _ in batch)


def validate_labels(data):
    initial = [json.loads(row) for row in (ROOT / 'beheer/src/main/resources/startlist.jsonl').read_text().splitlines()]
    names = {(t['kind'], t['name']) for t in initial}
    rows = data['labels']
    assert len(names) == 119 and names == {(r['kind'], r['name']) for r in rows if not r['position']}
    assert sum(group['introduced'] for group in data['collections']) == sum(
        1 for row in rows if row['position'] and row['status'] == 'ACTIVE')
    assert len(rows) == len({(r['kind'], r['name']) for r in rows})
    assert data['batches'][-1]['types'] == sum(r['status'] == 'ACTIVE' for r in rows)
    assert data['batches'][-1]['aliases'] == sum(len(t['aliases']) for t in initial + rows)
    allowed = set((HERE / 'reviewed12.txt').read_text().splitlines())
    for row in rows:
        words = [row['original'], row['target'], *row['aliases']]
        if row['position']:
            words.append(row['name'])
        if any(word and word not in allowed and (row['kind'], word) not in names for word in words):
            raise ValueError('Controleer eerst de nieuwe termen lokaal')


def estimate(data, population):
    """Weeg Terra per collectie, Astra per blok en lokale verwerking per bron."""
    groups = data['collections']
    count = sum(population.values())
    reviews = next(row for row in data['usage'] if row['model'].endswith('astra'))
    overhead = data['elapsedMs'] - sum(row['ms'] for row in data['usage'])

    sample_size = sum(g["n"] for g in groups)

    def project(field):
        terra = sum(population[g['collection']] * g[field] / g['n'] for g in groups)
        astra = math.ceil(count / 25) * reviews[field] / len(data['batches'])
        return terra + astra

    return dict(n=count, hours=round((project('ms') + overhead * count / sample_size) / 3600000, 1),
                usd=round(project('cost') / 1e6, 2))


def measurements(after):
    sql = (HERE / 'growth12.sql').read_text().replace(':after', str(after))
    return json.loads(query(DB, sql))


def report():
    validate_sample()
    data = measurements(0)
    validate_labels(data)
    assert [b['position'] for b in data['batches']] == list(range(25, 351, 25))
    assert sum(b['cost'] for b in data['batches']) == sum(m['cost'] for m in data['usage']) <= 10000000
    pool, described = sample_pool()
    eligible = {c: len(entries) for c, entries in pool.items()}
    for group in data['collections']:
        group['eligible'] = eligible[group['collection']]
    data['eligible'] = estimate(data, eligible)
    data['described'] = estimate(data, described)
    recent = measurements(250)
    assert sum(group['n'] for group in recent['collections']) == 100
    data['recent'] = estimate(recent, eligible)
    data['recentDescribed'] = estimate(recent, described)
    return data


if __name__ == '__main__':
    print("const trial12 = " + json.dumps(report(), ensure_ascii=False, indent=2) + ";")
