"""Vergelijk lokale zoekresultaten met korte en uitgebreide teksten. Alleen lokale Ollama."""
import hashlib
import json
from pathlib import Path
import time
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[2]
PRIVATE = ROOT / 'prive'
MODEL = 'qwen3.5:9b-q4_K_M'
PROMPT = Path(__file__).with_name('prompt.txt').read_text()
LABELS = ['direct', 'context', 'nee']


def ask(prompt, content, schema, cache, limit=32):
    payload = dict(model=MODEL, stream=False, think=False, format=schema,
                   options=dict(temperature=0, seed=29, num_ctx=8192, num_predict=limit),
                   messages=[dict(role='system', content=prompt),
                             dict(role='user', content=json.dumps(content, ensure_ascii=False))])
    data = json.dumps(payload).encode()
    file = cache / (hashlib.sha256(data).hexdigest() + '.json')
    if file.exists():
        return json.loads(file.read_text())
    start = time.monotonic()
    request = Request('http://127.0.0.1:11434/api/chat', data, {'Content-Type': 'application/json'})
    with urlopen(request, timeout=180) as response:
        result = json.load(response)
    ms = round(1000 * (time.monotonic() - start))
    if result['done_reason'] != 'stop' or result['prompt_eval_count'] >= 8192 - limit:
        raise ValueError('Controleer contextlengte of uitvoerlimiet')
    record = dict(answer=json.loads(result['message']['content']), ms=ms,
                  load_ms=round(result['load_duration']/1e6),
                  tokens_in=result['prompt_eval_count'], tokens_out=result['eval_count'])
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(record))
    return record


def classify(question, text, cache):
    schema = dict(type='object', required=['label'], properties=dict(label=dict(type='string', enum=LABELS)))
    record = ask(PROMPT, dict(vraag=question, bron=text), schema, cache)
    if record['answer']['label'] not in LABELS:
        raise ValueError('Onbekend oordeel')
    return record


def compare(rows, documents, folder):
    cache = folder / 'cache'
    classify('Voorbeeldclub', 'De vereniging werd opgericht in 1910.', cache)
    for field in ['summary', 'compressed']:
        results = []
        for position, row in enumerate(rows, 1):
            for doc_id in row['selectedIds']:
                text = documents[str(doc_id)][field]
                result = classify(row['question'], text, cache)
                results.append(dict(position=position, doc=doc_id, **result))
            print(field, position, len(results), flush=True)
        (folder / (field+'.json')).write_text(json.dumps(results))


if __name__ == '__main__':
    compare(json.loads((PRIVATE/'p29/test.json').read_text()),
            json.loads((PRIVATE/'p26/docs.json').read_text()), PRIVATE/'p30')
