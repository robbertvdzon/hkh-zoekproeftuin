"""Vergelijk twee voltooide proeven. Alleen goedgekeurde typen en tellingen verlaten de werkmap."""
import json
from pathlib import Path
from compare_fields import query, ROOT
from sizing13 import sizing

HERE = Path(__file__).parent
OLD, NEW = 'proef12', 'proef13'


def rows(db, sql):
    return [line.split('|') for line in query(db, sql).splitlines()]


def check_pair():
    signature = """select position,md5(source_id),md5(raw_line),md5(header)
        from ontology_queue join source_record on source_id=id where completed order by position"""
    fields = """select position,kind,name,field,md5(value) from ontology_field_hit h
        join ontology_type t on h.type_id=t.id join ontology_queue q using(source_id)
        order by 1,2,3,4,5"""
    seed = """select (request->'messages'->1->>'content')::jsonb->'types'
        from ontology_call where model like '%terra' order by id limit 1"""
    for sql, size in [(signature,350),(fields,1701),(seed,1)]:
        reference = query(OLD,sql)
        assert len(reference.splitlines()) == size and reference == query(NEW,sql)
    assert query(NEW, """select state,reviewed,budget,flat_list,batch_review,collection_rules,
        (select count(*) from ontology_call where status<>'DONE')
        from ontology_run""") == 'DONE|350|10000000|t|t|t|0'
    assert query(NEW, (HERE/'audit13.sql').read_text()) == '300|300|15|0|0'
    assert query(OLD, """select count(*) from ontology_call where status='DONE'""") == '314'
    assert all(r[-1]=='0' for r in rows(OLD,(HERE/'audit_input.sql').read_text()))


def evidence(db, initial_only):
    # Voor de vaste lijst vergelijken we Terra rechtstreeks, vóór wijzigingen door de beoordelaar.
    target = 'e.type_id' if initial_only else 'e.effective_id'
    condition = 't.origin is null and e.field is null' if initial_only else "t.status='ACTIVE'"
    result = rows(db, f"""select distinct q.position,t.kind,t.name
        from ontology_evidence e join ontology_type t on t.id={target}
        join ontology_queue q using(source_id) where {condition}""")
    return {(int(pos),kind,name) for pos,kind,name in result}


def overlap(left, right):
    return dict(old=len(left), new=len(right), shared=len(left & right),
                lost=len(left - right), gained=len(right - left))


def by_kind(left, right):
    return {kind: overlap({r for r in left if r[1]==kind}, {r for r in right if r[1]==kind})
            for kind in 'EGR'}


def compare_types():
    start = [json.loads(s) for s in (ROOT/'beheer/src/main/resources/startlist.jsonl').read_text().splitlines()]
    allowed = set((HERE/'reviewed12.txt').read_text().splitlines())
    allowed.update((HERE/'reviewed13.txt').read_text().splitlines())
    allowed.update(t['name'] for t in start)
    names = [set(map(tuple,rows(db, "select kind,name from ontology_type where status='ACTIVE'")))
             for db in [OLD,NEW]]
    left,right = [evidence(db,False) for db in [OLD,NEW]]
    labels = []
    for kind,name in sorted(names[0] | names[1]):
        if name not in allowed:
            raise ValueError('Controleer de nieuwe typen eerst lokaal')
        a,b = [{pos for pos,k,n in hits if (k,n)==(kind,name)} for hits in [left,right]]
        labels.append(dict(kind=kind, name=name, old=name_if_present(names[0],kind,name,a),
                           new=name_if_present(names[1],kind,name,b), shared=len(a & b)))
    return dict(labels=labels, counts=overlap(left,right), types=overlap(*names))


def name_if_present(names,kind,name,positions):
    return len(positions) if (kind,name) in names else None


def compare_text():
    a,b = [evidence(db,True) for db in [OLD,NEW]]
    collections = rows(OLD, """select q.position,s.collection from ontology_queue q
        join source_record s on s.id=q.source_id order by q.position""")
    groups = {}
    for pos,c in collections:
        if c!='bidprent':
            groups.setdefault(c,set()).add(int(pos))
    def subset(positions):
        return overlap({r for r in a if r[0] in positions}, {r for r in b if r[0] in positions})
    sent = sorted(set.union(*groups.values()))
    assert len(sent)==300
    bands = [subset(set(p for i,p in enumerate(sent) if i%20//5==band)) for band in range(4)]
    return dict(total=overlap(a,b), byKind=by_kind(a,b), bands=bands,
                byCollection={c:subset(ids) for c,ids in groups.items()})


def usage(db):
    result = rows(db, """select model,count(*),sum(tokens_in),sum(tokens_out),sum(cost),sum(duration_ms)
        from ontology_call group by model order by model""")
    models = [dict(model=m, calls=int(n), input=int(i), output=int(o), cost=int(c), ms=int(ms))
              for m,n,i,o,c,ms in result]
    elapsed = query(db, """select round(extract(epoch from
        max(created_at+duration_ms * interval '1 ms')-min(created_at))*1000) from ontology_call""")
    decisions = rows(db, "select action,count(*) from ontology_change group by action order by action")
    invalid = rows(db, "select reason,count(*) from ontology_invalid group by reason order by reason")
    return dict(models=models, elapsed=int(elapsed), cost=sum(m['cost'] for m in models),
                decisions={k:int(n) for k,n in decisions}, invalid=sum(int(n) for _,n in invalid))


def report():
    check_pair()
    old,new = usage(OLD),usage(NEW)
    assert new['cost'] <= 10000000
    assert {m['model']:m['calls'] for m in new['models']} == {'gpt-6.1-terra':15,'claude-fable-5-2':1}
    proposals, missing, crossed = map(int, query(NEW, (HERE/'quotes13.sql').read_text()).split('|'))
    return dict(old=old, new=new, text=compare_text(), final=compare_types(), sizing=sizing(),
                proposals=proposals, missing=missing, crossed=crossed)


if __name__ == '__main__':
    print("const trial13 = " + json.dumps(report(),ensure_ascii=False,indent=2) + ";")
