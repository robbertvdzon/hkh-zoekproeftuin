"""Vergelijk twee onafhankelijke indelingen en bewaar elk oorspronkelijk label."""
import json
from collections import defaultdict
from itertools import combinations
from statistics import mean

from cleanup import inventory, OUT, TYPES
from run import parse


def growth():
    """Elke ronde bevat per collectie één batch van tien. Middel over alle rondevolgordes."""
    rounds = [{k:set() for k in TYPES} for _ in range(5)]
    for file in OUT.with_name('o4').glob('call-opus-*.json'):
        call = json.loads(file.read_text())
        if call['ok']:
            group = rounds[int(call['batch'][-1])-1]
            for record in parse(call['answer']).values():
                for kind in TYPES:
                    group[kind].update(t.strip().lower().replace(' ','_') for t in record[kind])
    for k in TYPES:
        assert set.union(*(r[k] for r in rounds)) == set(inventory()[k])
    return [[round(mean(len(set.union(*(r[k] for r in subset))) for subset in combinations(rounds,n)),1)
             for k in TYPES] for n in range(1,6)]


def read(model, category, length):
    data = json.loads((OUT/f'{model}-{category}.json').read_text())
    answer = data['answer']
    if model=='opus':
        text = '\n'.join(block['text'] for block in answer['content'] if block['type']=='text')
    else:
        text = answer['choices'][0]['message']['content']
    return parse_groups(text, length)


def parse_groups(text, length):
    proposals = defaultdict(list)
    for line in text.splitlines():
        if not line.strip() or line.startswith('```'):
            continue
        kind, parent, label, numbers, reason = map(str.strip,line.split('|'))
        if kind not in ('E','G','R','A','F','X','?'):
            raise ValueError('Onbekende categorie')
        for token in numbers.split(','):
            i = int(token)
            if not 0 < abs(i) <= length:
                raise ValueError('Onbekend labelnummer')
            proposals[abs(i)].append([kind,parent,label,i<0,reason])
    return proposals


def compare():
    result = []
    for category, counts in inventory().items():
        models = [read(m,category,len(counts)) for m in ['opus','gpt']]
        for i,(label,n) in enumerate(sorted(counts.items()),1):
            result.append([category,label,n,models[0][i],models[1][i]])
    return result


if __name__=='__main__':
    print(growth())
    data = compare()
    for model in [3,4]:
        print('Ontbrekend of dubbel',[(r[0],r[1],len(r[model])) for r in data if len(r[model])!=1])
        for kind in 'EGR':
            names = {p[2] for r in data for p in r[model] if p[0]==kind}
            print(kind, len(names))
    (OUT/'comparison.json').write_text(json.dumps(data,ensure_ascii=False))
    # Alleen generieke groepen en korte redenen. Controleer vóór publicatie.
    rows = (json.dumps(row,ensure_ascii=False) for row in data)
    (OUT/'voorstellen.js').write_text('const proposals = [\n'+',\n'.join(rows)+'\n];\n')
