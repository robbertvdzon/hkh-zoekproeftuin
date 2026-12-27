"""Vergelijk voorselecties op dezelfde ranglijsten. Geen modelaanroepen."""
from quality39 import METHODS


def selections(original, ranks):
    """Eén kandidaat per document, in volgorde van eerste selectie."""
    def unique(ids):
        return list(dict.fromkeys(ids))

    graph = unique(original + ranks['graph'][:1])
    fuzzy = unique(graph + ranks['fuzzy'][:1])
    three = unique([doc for method in METHODS[:-1] for doc in ranks[method][:3]])
    return [original, graph, fuzzy, three]


def report():
    from statistics import median
    from evidence40 import literal_label
    from quality43 import FOLDER, queries, read

    docs = read(FOLDER/'docs.json')
    folder = FOLDER.parent/'p44'
    rows = list(queries())
    for variant in range(4):
        counts = dict(candidates=0, passed=0, direct=0, literal=0, control=0, extra=0)
        times = []
        for row in rows:
            selected = selections(row['choices'][2],row['ranks'][2])[variant]
            counts['candidates'] += len(selected)
            counts['passed'] += row['target'] in selected
            duration = 0
            direct = []
            for doc in selected:
                result = read(folder/f"j{row['n']}-{doc}.json")
                duration += result['ms']
                item = result['parsed']
                if item['label'] == 'direct':
                    direct.append(doc)
                    if doc == row['target']:
                        counts['literal'] += literal_label(item, docs[str(doc)]['compressed']) == 'direct'
            counts['direct'] += row['target'] in direct
            counts['extra'] += len(set(direct) - {row['target']})
            counts['control'] += row['target'] is None and bool(direct)
            times.append(duration)
        print('ABCD'[variant], counts, 'mediaan_ms_serieel', median(times))


if __name__ == '__main__':
    report()
