"""Simuleer groepen in de volgorde van proef 12, zonder een model aan te roepen."""
from compare_fields import query


def pack(entries, max_chars, max_count):
    groups = []
    group = []
    size = 0
    for chars, output in entries:
        if group and (len(group) == max_count or size + chars > max_chars):
            groups.append(group)
            group, size = [], 0
        group.append((chars, output))
        size += chars
    if group:
        groups.append(group)
    return groups


def summarize(groups):
    sizes = [sum(n for n, _ in group) for group in groups]
    outputs = [sum(o for _, o in group) for group in groups]
    return dict(calls=len(groups), maxCount=max(map(len, groups)), maxChars=max(sizes),
                maxOutput=max(outputs), minChars=min(sizes))


def sizing():
    lines = query('proef12', """
        select collection, length((request->'messages'->1->>'content')::jsonb->>'text'),tokens_out
        from ontology_call join ontology_queue using(position)
        join source_record on source_id=source_record.id
        where model like '%terra' order by position
    """).splitlines()
    rows = [line.split('|') for line in lines]
    assert len(rows) == 300
    result = {}
    for key in ['alle', 'artikelen', 'beeldbank', 'library', 'archief', 'objecten', 'transcripties']:
        entries = [(int(n),int(o)) for c,n,o in rows if key in ['alle',c]]
        result[key] = dict(avgChars=round(sum(n for n,_ in entries)/len(entries)),
                           avgOutput=round(sum(o for _,o in entries)/len(entries)),
                           fixed=summarize(pack(entries, float('inf'), 20)),
                           variable=summarize(pack(entries, 5000, 30)))
    return result


if __name__ == '__main__':
    for name, result in sizing().items():
        print(name, result)
