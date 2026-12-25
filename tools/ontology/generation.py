"""Herhaal proef 04 en 05 met dezelfde invoer, apart van de oude meetbestanden."""
import argparse
import concurrent.futures
import fcntl
import json
import os
import time
from pathlib import Path

import cleanup
import run

OUT = Path('prive/o6')
MODELS = {
    'luna': ('gpt-6-luna', .1, .5),
    'terra': ('gpt-6.1-terra', 1, 5),
    'sol': ('gpt-6.2-sol', 2, 10),
}
# US$ 2,1617225 al gebruikt in proef 04 en 05. Reserveer de rest ruim.
BUDGET = 2.80


def setup():
    sample = json.loads((run.OUT/'sample.json').read_text())
    original = json.loads((run.OUT/'config.json').read_text())
    if original['sample'] != sample or original['prompt'] != run.PROMPT:
        raise ValueError('Steekproef of prompt wijkt af')
    run.OUT = OUT
    run.MODELS = MODELS
    return sample


def cleanup_job(job):
    alias, category = job
    path = OUT/f'order-{alias}-{category}.json'
    if path.exists():
        return
    text = cleanup.prompt(category)
    model, rate_in, rate_out = MODELS[alias]
    body = dict(model=model, messages=[dict(role='user', content=text)],
                max_completion_tokens=cleanup.LIMIT, reasoning_effort='low', store=False)
    data = json.dumps(body,ensure_ascii=False).encode()
    reserve = ((len(data)+500)*rate_in + cleanup.LIMIT*rate_out)*1.1/1e6
    with run.LOCK:
        spent = sum(json.loads(p.read_text())['cost'] for p in OUT.glob('*-*.json'))
        if spent + reserve > BUDGET:
            raise ValueError('Budgetstop')
        result = dict(prompt=text, cost=reserve)
        run.save(path,result)
    start = time.monotonic()
    answer = run.request(alias,data)
    result.update(answer=answer, seconds=round(time.monotonic()-start,2),cost=run.charge(alias,answer))
    with run.LOCK:
        run.save(path,result)
        print(alias,category,answer['choices'][0]['finish_reason'],result['cost'],flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('stage', choices=['pilot','sample','retry','cleanup'])
    args = parser.parse_args()
    os.umask(0o077)
    OUT.mkdir(exist_ok=True)
    lock = (OUT/'lock').open('w')
    fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    sample = setup()
    config = dict(models=MODELS, sample=sample, prompt=run.PROMPT,
                  cleanup=[cleanup.prompt(k) for k in cleanup.TYPES])
    manifest = OUT/'config.json'
    if manifest.exists() and manifest.read_text()!=json.dumps(config):
        raise ValueError('Gewijzigde meetopzet')
    manifest.write_text(json.dumps(config))
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        if args.stage=='cleanup':
            list(pool.map(cleanup_job,[(a,k) for k in cleanup.TYPES for a in MODELS]))
            return
        batches = sorted(sample['batches'].items(),key=lambda x:x[0][-1])
        if args.stage=='pilot':
            batches = batches[:1]
        retry = args.stage=='retry'
        if retry:
            run.LIMIT = 3000
        remaining = BUDGET - sum(json.loads(p.read_text())['cost'] for p in OUT.glob('order-*.json'))
        # Afgewezen instellingsproeven tellen niet als inhoudelijke poging.
        jobs = []
        for batch,rows in batches:
            for alias in MODELS:
                previous = OUT.glob(f'call-{alias}-{batch}-*.json')
                rejected = sum(json.loads(p.read_text()).get('error')==400 for p in previous)
                attempts = rejected + (2 if retry else 1)
                jobs.append((alias,batch,rows,remaining,attempts))
        list(pool.map(run.run,jobs))


if __name__=='__main__':
    main()
