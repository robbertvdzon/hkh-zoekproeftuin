"""Maak lokale samenvattingen voor proef 06. Controleer labels vóór publicatie."""
import json
import re
from statistics import median

import cleanup
import compare
import report
from generation import OUT, MODELS

NAMES = dict(luna='GPT-6 Luna', terra='GPT-6.1 Terra', sol='GPT-6.2 Sol')


def timed_calls(directory, alias):
    calls = [json.loads(p.read_text()) for p in directory.glob(f'call-{alias}-*.json')]
    return round(median(c['seconds'] for c in calls if c['ok']),2)


def sample_report():
    sample = json.loads((OUT/'config.json').read_text())['sample']
    models = []
    for alias in MODELS:
        m = report.model_result(alias, sample, OUT, MODELS, NAMES)
        m['counts'] = {k:len(v) for k,v in m['labels'].items()}
        print(alias, sum(row[-1] for row in m['checks']),m['counts'],m['fields'],
              m['input'],m['output'],m['sample'],m['estimate'],m['overLimit'])
        for key, counts in m['labels'].items():
            m['labels'][key] = {k:v for k,v in counts.items() if v>=2 and k!='plan_de_maer'
                                and re.fullmatch('[a-zéëïäöüè_]+',k)}
        models.append(m)
    times = [timed_calls(report.OUT,a) for a in report.MODELS]+[timed_calls(OUT,a) for a in MODELS]
    print('Mediaan per batch',times)
    (OUT/'extra.js').write_text('models.push(...'+json.dumps(models,ensure_ascii=False,indent=2)+');\n'
                                +'const seconds = '+json.dumps(times)+';\n')


def order_report():
    rows = compare.compare()
    totals = []
    for alias in ['opus','gpt',*MODELS]:
        cost = duration = inp = out = 0
        pos = 0
        for category, counts in cleanup.inventory().items():
            old = alias not in MODELS
            path = (cleanup.OUT/f'{alias}-{category}.json' if old else OUT/f'order-{alias}-{category}.json')
            call = json.loads(path.read_text())
            assert call['prompt']==cleanup.prompt(category)
            cost += call['cost']
            duration += call['seconds']
            if old:
                i,o = call['tokens']
            else:
                choice = call['answer']['choices'][0]
                assert choice['finish_reason']=='stop', (alias,category)
                usage = call['answer']['usage']
                i,o = usage['prompt_tokens'],usage['completion_tokens']
                groups = compare.parse_groups(choice['message']['content'],len(counts))
                for n in range(1,len(counts)+1):
                    rows[pos].append(groups[n])
                    pos += 1
            inp += i
            out += o
        totals.append([inp,out,round(cost,7),round(duration,1)])
        print(alias,totals[-1])
    for n in range(3,8):
        items = [p for row in rows for p in row[n]]
        print(n,[len({p[2] for p in items if p[0]==k}) for k in 'EGR'],
              'gaten/dubbel',sum(not r[n] for r in rows),sum(len(r[n])>1 for r in rows))
    # Originele voorstellen staan al op de site. Publiceer alleen de nieuwe groepen.
    extra = [row[5:] for row in rows]
    (OUT/'groepen.js').write_text('const orderUsage = '+json.dumps(totals)+';\nconst groups = [\n'
        +',\n'.join(json.dumps(row,ensure_ascii=False) for row in extra)+'\n];\n')


if __name__=='__main__':
    sample_report()
    order_report()
