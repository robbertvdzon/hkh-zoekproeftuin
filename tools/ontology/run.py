"""Uitvoering vanuit de projectroot. Ruwe antwoorden en kosten blijven in prive/o4."""
import argparse
import concurrent.futures
import fcntl
import json
import os
import threading
import time
import urllib.error
import urllib.request
from pathlib import Path
from sample import OUT

# Standaardtarieven in USD per miljoen tokens op de meetdatum.
MODELS = {
    'gpt': ('gpt-5.4', 2.5, 15),
    'nano': ('gpt-5.4-nano', .2, 1.25),
    'opus': ('anthropic/claude-opus-5.6', 4, 20),
    'mistral': ('mistralai/mistral-small-3.2-24b-instruct', .075, .2),
}
PROMPT = Path(__file__).with_name('prompt.txt').read_text()
LIMIT = 1700
LOCK = threading.Lock()


def payload(alias, batch, rows):
    model = MODELS[alias][0]
    content = {'collectie': batch.split('-')[0], 'bronnen': {str(i): text for i, (_, text) in enumerate(rows, 1)}}
    body = dict(model=model, messages=[dict(role='system', content=PROMPT),
                dict(role='user', content=json.dumps(content, ensure_ascii=False))],
                response_format={'type': 'json_object'})
    if '/' in model:
        body['max_tokens'] = LIMIT
        if alias == 'opus':
            body['reasoning'] = {'effort': 'low'}
        else:
            body['temperature'] = 0
    else:
        body.update(max_completion_tokens=LIMIT, reasoning_effort='low' if alias=='sol' else 'none', store=False)
    return json.dumps(body, ensure_ascii=False).encode()


def request(alias, data):
    direct = '/' not in MODELS[alias][0]
    url = 'https://api.openai.com/v1' if direct else 'https://openrouter.ai/api/v1'
    key = os.environ['OPENAI_API_KEY' if direct else 'OPENROUTER_TOKEN']
    req = urllib.request.Request(url + '/chat/completions', data,
        {'Authorization': 'Bearer ' + key, 'Content-Type': 'application/json'})
    with urllib.request.urlopen(req, timeout=300) as response:
        return json.load(response)


def parse(answer):
    choice = answer['choices'][0]
    if choice['finish_reason'] != 'stop':
        raise ValueError('incomplete')
    records = json.loads(choice['message']['content'])['records']
    if set(records) != set(map(str, range(1,11))):
        raise ValueError('ids')
    for record in records.values():
        for key in 'EGR':
            labels = record[key]
            if not isinstance(labels, list) or not all(isinstance(s, str) and s.strip() for s in labels):
                raise ValueError('schema')
    return records


def charge(alias, answer):
    usage = answer['usage']
    if usage.get('cost') is not None:
        return float(usage['cost'])
    _, price_in, price_out = MODELS[alias]
    return (usage['prompt_tokens'] * price_in + usage['completion_tokens'] * price_out) / 1e6


def save(path, item):
    temp = path.with_suffix('.tmp')
    temp.write_text(json.dumps(item, ensure_ascii=False))
    temp.replace(path)


def run(job):
    alias, batch, rows, budget, attempts = job
    data = payload(alias, batch, rows)
    _, rate_in, rate_out = MODELS[alias]
    reserve = ((len(data) + 500)*rate_in + LIMIT*rate_out)*1.1/1e6
    with LOCK:
        files = sorted(OUT.glob('call-*.json'))
        previous = [p for p in files if p.name.startswith(f'call-{alias}-{batch}-')]
        if any(json.loads(p.read_text()).get('ok') for p in previous) or len(previous) >= attempts:
            return
        spent = sum(json.loads(p.read_text())['cost'] for p in files)
        if spent + reserve > budget:
            print('budgetstop', alias, batch, flush=True)
            return
        path = OUT/f'call-{alias}-{batch}-{len(previous)+1}.json'
        item = dict(alias=alias, batch=batch, cost=reserve, ok=False)
        save(path, item)
    start = time.monotonic()
    try:
        answer = request(alias, data)
        item['answer'] = answer
        item['cost'] = charge(alias, answer)
        parse(answer)
        item['ok'] = True
    except urllib.error.HTTPError as error:
        item['error'] = error.code
        if error.code == 400:
            detail = json.loads(error.read()).get("error", {})
            item["param"] = detail.get("param")
            item["code"] = detail.get("code")
            item["cost"] = 0
    except Exception as error:
        item['error'] = type(error).__name__
    item['seconds'] = round(time.monotonic()-start, 2)
    with LOCK:
        save(path, item)
        print(alias, batch, item.get('error', 'ok'), round(item['cost'],5), flush=True)


if __name__ == '__main__':
    args = argparse.ArgumentParser()
    args.add_argument('--budget', required=True, type=float)
    args.add_argument('--batches', type=int, default=1)
    args.add_argument('--attempts', type=int, default=1)
    args.add_argument('--output-limit', type=int, choices=[1700,3000], default=1700)
    options = args.parse_args()
    LIMIT = options.output_limit
    if not 0 < options.budget <= 5:
        raise SystemExit('Limiet buiten afspraak')
    os.umask(0o077)
    lock = (OUT/'lock').open('w')
    fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    sample = json.loads((OUT/'sample.json').read_text())
    manifest = OUT/'config.json'
    config = json.dumps(dict(models=MODELS, prompt=PROMPT, sample=sample), ensure_ascii=False)
    if manifest.exists() and manifest.read_text() != config:
        raise SystemExit('Meetronde gewijzigd. Gebruik een nieuwe map.')
    if not manifest.exists():
        if any(OUT.glob('call-*.json')):
            raise SystemExit('Bestaande antwoorden zonder configuratie. Controleer eerst de meetronde.')
        manifest.write_text(config)
    jobs = [(a,b,rows,options.budget,options.attempts) for b,rows in
            sorted(sample['batches'].items(),key=lambda x:x[0][-1])[:options.batches] for a in MODELS]
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        list(pool.map(run,jobs))
