"""Verwerk alleen de bewaarde beoordelingen uit proef 37. Geen modelaanroepen."""
from collections import Counter
import json
from pathlib import Path
from statistics import median

ROOT = Path(__file__).resolve().parents[2]
TRIAL = ROOT / 'prive/p37'
MODELS = ['Gemini 2.5 Flash Lite', 'GPT-4.1', 'Claude Sonnet 4.6']
FIELDS = ['summary', 'compressed']


def read_decisions(folder, field, questions):
    for number, row in enumerate(questions, 1):
        for doc in row['selectedIds']:
            record = json.loads((folder/f'{field}-{number}-{doc}.json').read_text())
            if record.get('estimated') or record.get('label') not in ('direct', 'context', 'nee'):
                raise ValueError('Onvolledige beoordeling of onbekende kosten')
            yield number, doc, record


def evaluate(records, questions):
    times = Counter()
    direct = set()
    context = set()
    expected = {(n, i) for n, row in enumerate(questions, 1) for i in row['refs']}
    for n, doc, record in records:
        times[n] += record['ms']
        if record['label'] == 'direct':
            direct.add((n, doc))
        if record['label'] == 'context':
            context.add((n, doc))
    empty = {n for n, row in enumerate(questions, 1) if not row['refs']}
    return dict(
        direct=len(direct & expected), extra=len(direct - expected),
        context=len(context & expected), extraContext=len(context - expected),
        falseQuestions=len(empty & {n for n, _ in direct}),
        medianMs=median(times.values()), maxMs=max(times.values()),
        input=sum(record['input'] for _, _, record in records),
        output=sum(record['output'] for _, _, record in records),
        cost=round(sum(record['cost'] for _, _, record in records), 9)
    )


def results(questions):
    for idx, model in enumerate(MODELS):
        for field in FIELDS:
            records = list(read_decisions(TRIAL/f'm{idx}', field, questions))
            yield dict(model=model, field=field, **evaluate(records, questions))


if __name__ == '__main__':
    questions = json.loads((ROOT/'prive/p29/test.json').read_text())
    data = list(results(questions))
    (ROOT/'docs/meting37.js').write_text('const results37 = '+json.dumps(data, indent=2)+'\n')
