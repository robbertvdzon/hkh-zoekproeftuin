"""Vergelijk modeluitvoer, zonder brongegevens in de publieke samenvatting."""
import json
import re
from collections import Counter
from pathlib import Path
from run import MODELS, OUT, parse

NAMES = dict(gpt='GPT-5.4', nano='GPT-5.4 nano', opus='Claude Opus 5.6', mistral='Mistral Small 3.2')
# De controlepunten zijn gekozen voor de vergelijking. Varianten zijn achteraf gegroepeerd.
EQUIVALENTS = {
    'organisatie': 'organisatie belangengroep bedrijf bakkerij winkel bank makelaarskantoor warenhuis gemeente',
    'gebouw': 'gebouw huis woning flat ziekenhuis bouwwerk',
    'auteurschap': 'schreef geschreven_door is_geschreven_door auteur_van heeft_auteur heeft_als_auteur schrijft schrijven schrijven_van is_auteur_van',
    'uitgever': 'uitgegeven_door is_uitgegeven_door gaf_uit heeft_uitgever',
    'voertuig': 'voertuig bakfiets paard_wagen',
    'locatie': 'locatie plaats landgoed park weiland',
    'fotograaf': 'vervaardigd_door gefotografeerd_door heeft_fotograaf',
    'geboorteplaats': 'wordt_geboren_in geboren_in geboren_te',
    'overlijdensplaats': 'overlijdt_in overleden_in overleden_te',
    'bouwwerk': 'gebouw kasteel huis burcht bouwwerk',
    'voorwerp': 'voorwerp object tas munitietasje zeepbakje bakje zeep_borstelbakje',
    'afbeelding': 'prent afbeelding',
    'afbeeldt': 'toont beeldt_af afbeeldt',
    'koop': 'koop verkoop aankoop koop_verkoop koopovereenkomst',
    'perceel': 'landperceel grondperceel perceel',
    'hypotheek': 'hypotheek hypotheekvestiging hypotheekverlening hypotheek_custing',
}


def matches(labels, concept):
    return bool(set(labels).intersection(EQUIVALENTS.get(concept,concept).split()))


def checks(records):
    scores = []
    for line in Path(__file__).with_name('checks.txt').read_text().splitlines():
        c, n, category, concept = line.split()
        found = matches(records[c+'-1'][n][category], concept)
        scores.append([c, int(n), category, concept, found])
    return scores


def field_tests(records, batches):
    totals, found = Counter(), Counter()
    for batch, rows in batches.items():
        c = batch.split('-')[0]
        for i, (_, text) in enumerate(rows,1):
            values = records[batch][str(i)]
            cases = []
            if c == 'bidprent':
                cases.append(('overlijden','G'))
                if 'Geboren' in text:
                    cases.append(('geboorte','G'))
            if c == 'transcripties' and '(Ver-)koopakte' in text:
                cases.append(('koop','G'))
            if c == 'transcripties' and '(hypotheek)' in text:
                cases.append(('hypotheek','G'))
            if c in ('artikelen','library') and 'Auteur(s):' in text:
                cases.append(('auteurschap','R'))
            for concept, category in cases:
                totals[concept] += 1
                found[concept] += matches(values[category], concept)
    return {k:[found[k],n] for k,n in totals.items()}


def model_result(alias, sample, directory=OUT, models=MODELS, names=NAMES):
    attempts = [json.loads(p.read_text()) for p in sorted(directory.glob(f'call-{alias}-*.json'))]
    success = {a['batch']:a for a in attempts if a['ok']}
    assert set(success) == set(sample['batches']), alias
    labels = {key: Counter() for key in 'EGR'}
    records = {}
    invalid = 0
    for batch, call in success.items():
        records[batch] = parse(call['answer'])
        for record in records[batch].values():
            for kind in labels:
                values = {s.lower().strip().replace(' ','_') for s in record[kind]}
                record[kind] = sorted(values)
                labels[kind].update(sorted(values))
                invalid += len(values) > 6
    costs = {}
    for c, size in sample['totals'].items():
        paid = sum(v['cost'] for b,v in success.items() if b.startswith(c+'-'))
        costs[c] = round(paid*size/50,5)
    usage = [a['answer']['usage'] for a in attempts if 'usage' in a.get('answer',{})]
    return dict(name=names[alias], model=models[alias][0], rates=models[alias][1:],
                labels=labels, checks=checks(records), fields=field_tests(records,sample['batches']),
                overLimit=invalid, calls=len(attempts), costs=costs,
                estimate=round(sum(costs.values()),4), sample=round(sum(a['cost'] for a in attempts if a.get('error') != 400),7),
                input=sum(u['prompt_tokens'] for u in usage),
                output=sum(u['completion_tokens'] for u in usage))


if __name__ == '__main__':
    sample = json.loads((OUT/'sample.json').read_text())
    models = [model_result(alias, sample) for alias in MODELS]
    (OUT/'full.json').write_text(json.dumps(models,ensure_ascii=False))
    for model in models:
        print(model['name'],model['sample'],model['estimate'],model['input'],model['output'],
              sum(x[-1] for x in model['checks']), model['fields'],model['overLimit'])
        for kind,counts in model['labels'].items():
            print(kind, len(counts), counts.most_common(5))
    # Bekijk de lijst handmatig voordat een versie naar docs gaat.
    for kind in 'EGR':
        for model in models:
            model.setdefault('counts',{})[kind] = len(model['labels'][kind])
            model['labels'][kind] = {k:v for k,v in model['labels'][kind].items()
                if v>=2 and k != 'plan_de_maer' and re.fullmatch('[a-zéëïäöüè_]+', k)}
    (OUT/'summary.json').write_text(json.dumps(models, ensure_ascii=False, indent=2)+'\n')
