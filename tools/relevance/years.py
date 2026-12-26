"""Controleer losse jaartallen in openbare velden zonder de ranglijst te veranderen."""
import re
from compare import read


def locations(document, year):
    token = re.compile(r'(?<!\d)' + re.escape(year) + r'(?!\d)')
    return [field for field, text in document['fields'].items() if token.search(text)]


def compare_years(rows, documents, batches):
    if len(rows) != len(batches):
        raise ValueError('Onvolledige meting')
    for row, batch in zip(rows, batches):
        year, = re.findall(r'\b\d{4}\b', row['question'])
        ids = [hit['documentId'] for hit in row['rankings'][0]['hits'][:10]]
        places = {i: locations(documents[str(i)], year) for i in ids}
        found = {i for i in ids if places[i]}
        yield dict(year=year, places=places, expected=set(row['refs']), top=set(ids),
                   selected=set(row['selectedIds']), direct=set(batch['direct']), found=found)


if __name__ == '__main__':
    rows = list(compare_years(read('p31/new.json'), read('p26/docs.json'), read('p34/results.json')))
    for key in ['top', 'selected', 'direct']:
        count = sum(len(row[key]) for row in rows)
        matches = sum(len(row[key] & row['found']) for row in rows)
        refs = sum(len(row[key] & row['found'] & row['expected']) for row in rows)
        print(key, 'kandidaten', count, 'jaartal', matches, 'referenties met jaartal', refs)
    for fields in [{'title', 'description'}, {'title', 'description', 'photo_date'}]:
        pairs = [(r, i) for r in rows for i in r['top'] if fields.intersection(r['places'][i])]
        print(sorted(fields), len(pairs), 'waarvan verwacht', sum(i in r['expected'] for r, i in pairs))
