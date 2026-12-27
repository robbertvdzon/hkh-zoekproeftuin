"""Herbereken de vindbaarheid en bepaal de bronselectie voor de antwoordproef."""
from quality39 import ROOT, read
from quality44 import selections

FOLDER = ROOT/'prive/p45'


def rankings(n):
    raw = read(FOLDER/f'r{n}.json')
    routes = {route['method']: [h['documentId'] for h in route['hits']] for route in raw['rankings']}
    for method in ('baseline', 'combined'):
        routes[method] = [h['documentId'] for h in raw[method]]
    return routes


def candidates(routes):
    """Drie per methode. Sorteer eerst op de gecombineerde rang, daarna op ID."""
    ids = selections([], routes)[3]
    rank = {key: i for i, key in enumerate(routes['combined'])}
    return sorted(ids, key=lambda doc: (rank.get(doc, 50), doc))


def report():
    cases = read(FOLDER/'cases.json')
    rows = [(row, rankings(i)) for i, row in enumerate(cases, 1)]
    for method in ('exact', 'fuzzy', 'graph', 'vector', 'baseline', 'combined', 'selection'):
        def scores(size, limit):
            matches = []
            for row, ranks in rows:
                if len(row['refs']) == size:
                    ids = candidates(ranks) if method == 'selection' else ranks[method][:limit]
                    matches.append(len(set(ids).intersection(row['refs'])))
            return sum(m == size for m in matches), sum(m > 0 for m in matches)
        print(method, scores(1, 1)[0], scores(1, 10)[0], scores(2, 10))


if __name__ == '__main__':
    report()
