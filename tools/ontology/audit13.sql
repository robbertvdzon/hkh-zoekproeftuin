-- Controleer posities en tekst zonder de broninhoud te exporteren.
with sent as (
    select id, (request->'messages'->1->>'content')::jsonb as payload
    from ontology_call where model like '%terra' and status='DONE'
), expected as (
    select position, collection, case when collection='bidprent' then ''
        else concat_ws(chr(10),
            nullif(trim(regexp_replace(split_part(s.raw_line,chr(9),6),'<br\s*/?>',' ','gi')),''),
            nullif(trim(regexp_replace(split_part(s.raw_line,chr(9),7),'<br\s*/?>',' ','gi')),'')
        ) end as body
    from ontology_queue q join source_record s on s.id=q.source_id where q.completed
), actual as (
    select id, idx, (item->>'position')::int as position, item->>'collection' as collection,
        item->>'text' as body, item - 'position' - 'collection' - 'text' as extra
    from sent, jsonb_array_elements(payload->'sources') with ordinality as x(item,idx)
), ordered as (
    select *, lag(position) over(order by id,idx) as previous from actual
)
select count(*) as texts, count(distinct o.position), count(distinct o.id),
    count(*) filter(where e.position is null or o.position is null or e.collection<>o.collection
        or o.body is distinct from e.body or o.extra <> '{}'::jsonb or o.position<=o.previous) as differences,
    (select count(*) from sent where jsonb_array_length(payload->'sources')<>20
        or payload - 'sources' - 'types' - 'instructions' <> '{}'::jsonb) as wrong_batches
from (select * from expected where body <> '') e full join ordered o using(position);
