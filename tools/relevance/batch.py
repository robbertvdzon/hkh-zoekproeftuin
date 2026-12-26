"""Vergelijk de tien kandidaten van proef 29 vóór de selectie, één lokale aanroep per vraag."""
from pathlib import Path
import argparse
import json
from judge import PRIVATE, ask

PROMPT = Path(__file__).with_name('batch.txt').read_text()
CATEGORIES = ['direct', 'context']


def select(question, sources, cache):
    numbers = dict(type='array', items=dict(type='integer', enum=list(range(1, len(sources) + 1))))
    schema = dict(type='object', required=CATEGORIES, properties=dict.fromkeys(CATEGORIES, numbers))
    result = ask(PROMPT, dict(vraag=question, bronnen=sources), schema, cache, 128)
    answer = result['answer']
    indices = [i for key in CATEGORIES for i in answer[key]]
    if any(type(i) is not int or not 1 <= i <= len(sources) for i in indices):
        raise ValueError('Ongeldig bronnummer')
    # Een direct resultaat hoeft niet nog eens bij de achtergrond te staan.
    result['duplicates'] = len(indices) - len(set(indices))
    return result


def compare(rows, documents, folder, reverse=False):
    cache = folder / 'cache'
    select('Voorbeeldclub', [dict(nummer=1, titel='Voorbeeldclub', tekst='Een vereniging.')], cache)
    results = []
    for position, row in enumerate(rows, 1):
        ids = [hit['documentId'] for hit in row['rankings'][0]['hits'][:10]]
        if reverse:
            ids.reverse()
        docs = [documents[str(i)] for i in ids]
        sources = [dict(nummer=i, titel=d['title'], tekst=d['summary']) for i, d in enumerate(docs, 1)]
        record = select(row['question'], sources, cache)
        direct = set(record['answer']['direct'])
        context = set(record['answer']['context']) - direct
        results.append(dict(position=position, direct=[ids[i-1] for i in sorted(direct)],
                            context=[ids[i-1] for i in sorted(context)], **record))
        print(position, flush=True)
    (folder/'results.json').write_text(json.dumps(results))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    group = parser.add_mutually_exclusive_group()
    group.add_argument('--years', action='store_true', help='Gebruik de jaartalvragen van proef 31')
    group.add_argument('--reverse', action='store_true', help='Keer de tien kandidaten om voor proef 33')
    args = parser.parse_args()
    source = 'p31/new.json' if args.years else 'p29/test.json'
    target = 'p34' if args.years else ('p33' if args.reverse else 'p32')
    compare(json.loads((PRIVATE/source).read_text()),
            json.loads((PRIVATE/'p26/docs.json').read_text()), PRIVATE/target, args.reverse)
