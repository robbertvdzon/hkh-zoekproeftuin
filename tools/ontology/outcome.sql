-- Alleen aggregaten. Geen ids van bronnen, citaten, aliasteksten of vrije modeluitvoer.
with
sources as (
    select q.position,q.source_id,s.collection,s.raw_line
    from ontology_queue q join source_record s on s.id=q.source_id where q.completed
),
hits as (
    select distinct h.source_id,t.kind,t.id,t.name
    from ontology_hit h join ontology_type t on t.id=h.type_id
),
coverage as (
    select s.position,s.collection,s.source_id,
        bool_or(h.kind='E') as e,bool_or(h.kind='G') as g,bool_or(h.kind='R') as r
    from sources s left join hits h using(source_id)
    group by s.position,s.collection,s.source_id
),
collections as (
    select collection,count(*) as n,count(*) filter(where e) as e,count(*) filter(where g) as g,
        count(*) filter(where r) as r,count(*) filter(where e and g and r) as all_three
    from coverage group by collection order by collection
),
categories as (
    select t.kind,count(*) filter(where origin is null) as initial,
        count(*) filter(where origin is not null) as proposed,
        count(*) filter(where status='ACTIVE') as active,
        count(*) filter(where origin is not null and status='ACTIVE') as accepted,
        count(*) filter(where origin is not null and status='REVIEW') as pending,
        count(*) filter(where origin is not null and status='MERGED') as merged,
        count(*) filter(where origin is not null and status in ('ATTRIBUTE','REJECTED')) as excluded,
        count(*) filter(where origin is not null and
            (select count(distinct source_id) from ontology_hit where type_id=t.id)=1) as once,
        (select count(*) from hits h where h.kind=t.kind) as matches,
        (select count(distinct source_id) from hits h where h.kind=t.kind) as documents
    from ontology_type t group by t.kind order by t.kind
),
usage as (
    select model,count(*) as calls,sum(tokens_in) as input,sum(tokens_out) as output,
        sum(cost) as micro_usd,sum(duration_ms) as ms
    from ontology_call group by model order by model
),
estimates as (
    select s.collection,avg(c.cost) as avg_cost,avg(c.duration_ms) as avg_ms,
       (select count(*) from source_record r where r.described and r.collection=s.collection) as records
    from sources s join ontology_call c using(position)
    where c.model='gpt-6.1-terra' and c.status='DONE' group by s.collection
),
growth as (
    select n, count(*) filter(where t.kind='E') as e,count(*) filter(where t.kind='G') as g,
        count(*) filter(where t.kind='R') as r
    from generate_series(0,(select count(*) from sources),10) n
    cross join ontology_type t left join ontology_call c on t.origin=c.id
    where t.origin is null or c.position<=n group by n order by n
),
-- De velden zijn controlepunten, geen handmatig beoordeelde referentieantwoorden.
anchors as (
    select s.source_id,f.kind,f.label from sources s
    cross join lateral (values
        ('G','Geboorte',collection='bidprent' and trim(split_part(raw_line,chr(9),9))<>''),
        ('G','Overlijden',collection='bidprent' and trim(split_part(raw_line,chr(9),23))<>''),
        ('R','Geschreven door',collection in ('artikelen','library') and trim(split_part(raw_line,chr(9),8))<>''),
        ('R','Uitgegeven door',collection='library' and trim(split_part(raw_line,chr(9),10))<>''),
        ('G','Verkoop',collection='transcripties' and raw_line like '%(Ver-)koopakte%'),
        ('G','Hypotheekvestiging',collection='transcripties' and raw_line like '%(hypotheek)%')
    ) f(kind,label,expected) where expected
),
checks as (
    select label,count(*) as n,count(h.id) as found from anchors a
    left join hits h on h.source_id=a.source_id and h.kind=a.kind and h.name=a.label
    group by label order by label
),
actions as (
    select action,count(*) as n from ontology_change group by action order by action
)
select json_build_object(
    'state',(select state from ontology_run),
    'processed',(select count(*) from sources),
    'categories',(select json_agg(categories) from categories),
    'collections',(select json_agg(collections) from collections),
    'growth',(select json_agg(growth) from growth),
    'usage',(select json_agg(usage) from usage),
    'checks',(select json_agg(checks) from checks),
    'actions',(select json_agg(actions) from actions),
    'invalid',(select count(*) from ontology_invalid),
    'proposedAliases',(select count(distinct (type_id,proposed_alias)) from ontology_hit where proposed_alias is not null),
    'reversed',(select count(*) from ontology_hit where reversed),
    'records',(select sum(records) from estimates),
    'estimateUsd',(select round(sum(avg_cost*records)/1000000,2) from estimates),
    'estimateHours',(select round(sum(avg_ms*records)/3600000,2) from estimates),
    'elapsed',(select round(extract(epoch from max(created_at+duration_ms*interval '1 millisecond')-min(created_at))) from ontology_call)
);
