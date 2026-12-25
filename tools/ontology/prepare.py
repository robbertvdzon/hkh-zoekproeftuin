"""Plan na goedkeuring een lokale proef. Verstuurt niets en start geen verwerking."""
import argparse
import json
import random
import re
import subprocess
from decimal import Decimal
from sample import OUT, QUERY, public_text


def select_sources(lines, excluded, size):
    groups = {}
    for line in lines:
        collection, key, header, raw = json.loads(line)
        if key in excluded:
            continue
        row = raw.split('\t')
        if not re.fullmatch('[1-9][0-9]{3,4}',row[21]):
            continue
        text = public_text(collection,header.split('\t'),row)
        if text and not re.search(r'@|https?://|www\.',text,re.I):
            groups.setdefault(collection,[]).append(key)
    rng = random.Random(72026)
    for group in groups.values():
        rng.shuffle(group)
    result = []
    while len(result)<size:
        if not any(groups.values()):
            raise ValueError('Onvoldoende publieke bronnen')
        for group in groups.values():
            if group and len(result)<size:
                result.append(group.pop())
    return result


def plan(ids, interval, budget):
    if not all(re.fullmatch('[a-z]+/[a-zA-Z0-9_.-]+',key) for key in ids):
        raise ValueError('Onverwachte sleutel')
    values = ','.join(f"({i},'{key}')" for i,key in enumerate(ids,1))
    return f"""
    begin;
    lock table ontology_run in exclusive mode;
    do $$ begin
        if not exists(select from ontology_run where state='DRAFT') then
            raise exception 'Proef al gepland';
        end if;
    end $$;
    insert into ontology_queue(position,source_id) values {values};
    update ontology_run set state='PAUSED', every_n={interval},budget={budget};
    commit;
    """


if __name__=='__main__':
    args = argparse.ArgumentParser()
    args.add_argument('--approved',action='store_true',required=True)
    args.add_argument('--usd',type=Decimal,required=True)
    args.add_argument('--size',type=int,default=100)
    args.add_argument('--interval',type=int,default=100)
    options = args.parse_args()
    budget = int(options.usd*1_000_000)
    if min(budget,options.size,options.interval)<1:
        raise SystemExit('Positief budget, aantal en interval nodig')
    previous = json.loads((OUT/'sample.json').read_text())['batches']
    excluded = {key for batch in previous.values() for key,_ in batch}
    rows = subprocess.check_output(['tools/sql','nieuw','-Atq','-c',QUERY]).decode().splitlines()
    ids = select_sources(rows,excluded,options.size)
    subprocess.run(['docker','compose','exec','-T','database','psql','-X','-v','ON_ERROR_STOP=1',
                    '-U','proeftuin','-d','proeftuin'], input=plan(ids,options.interval,budget),
                   text=True,check=True)
