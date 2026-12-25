"""Eén vaste proef met twee onafhankelijke beoordelingen van de Opus-labels."""
import concurrent.futures
import json
import os
import time
import urllib.request
from pathlib import Path

OUT = Path('prive/o5')
TARIFF = {'gpt': (2.5, 15), 'opus': (4, 20)}
TYPES = dict(E='entiteiten', G='gebeurtenissen', R='relaties')
LIMIT = 12500


def inventory():
    models = json.loads(Path('prive/o4/full.json').read_text())
    return next(m['labels'] for m in models if m['name']=='Claude Opus 5.6')


def prompt(category):
    rows = sorted(inventory()[category].items())
    lines = [f'{i} {label} ({count})' for i,(label,count) in enumerate(rows,1)]
    return Path(__file__).with_name('cleanup.txt').read_text() + TYPES[category] + '\n' + '\n'.join(lines)


def call(model, text):
    messages = [dict(role='user', content=text)]
    if model=='opus':
        url = 'https://api.anthropic.com/v1/messages'
        headers = {'x-api-key':os.environ['PNF_ANTHROPIC_API_KEY'], 'anthropic-version':'2023-06-01'}
        body = dict(model='claude-opus-5-6', max_tokens=LIMIT, messages=messages)
    else:
        url = 'https://api.openai.com/v1/chat/completions'
        headers = {'Authorization':'Bearer '+os.environ['OPENAI_API_KEY']}
        body = dict(model='gpt-5.4', max_completion_tokens=LIMIT, reasoning_effort='low', store=False, messages=messages)
    headers['Content-Type'] = 'application/json'
    request = urllib.request.Request(url,json.dumps(body).encode(),headers)
    with urllib.request.urlopen(request,timeout=300) as response:
        return json.load(response)


def run(job):
    model, category = job
    text = prompt(category)
    path = OUT/f'{model}-{category}.json'
    if path.exists():
        assert json.loads(path.read_text())['prompt']==text
        return
    # Reserveer vooraf. Ook na een time-out nooit stilzwijgend opnieuw betalen.
    with path.open('x') as out:
        json.dump({'prompt':text}, out)
    start = time.monotonic()
    answer = call(model,text)
    usage = answer['usage']
    tokens = (usage.get('input_tokens',usage.get('prompt_tokens')),
              usage.get('output_tokens',usage.get('completion_tokens')))
    cost = sum(a*b for a,b in zip(tokens,TARIFF[model]))/1e6
    result = dict(prompt=text,answer=answer,seconds=round(time.monotonic()-start,1),tokens=tokens,cost=cost)
    path.write_text(json.dumps(result,ensure_ascii=False))
    print(model,category,tokens,cost,flush=True)


if __name__=='__main__':
    import sys
    if sys.argv[1:] != ['--paid']:
        raise SystemExit('Expliciete toestemming voor de betaalde proef nodig.')
    os.umask(0o077)
    OUT.mkdir(exist_ok=True, parents=True)
    jobs = [(m,c) for m in TARIFF for c in TYPES]
    bound = sum((len(prompt(c).encode())+500)*TARIFF[m][0]+LIMIT*TARIFF[m][1] for m,c in jobs)/1e6
    if bound > 2:
        raise SystemExit('Reservering boven US$ 2')
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        list(pool.map(run,jobs))
