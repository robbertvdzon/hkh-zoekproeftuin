-- Controleer onafhankelijk welke tekst daadwerkelijk is verstuurd, zonder waarden te tonen.
with expected as (
    select q.position, s.collection, q.completed,
        case when s.collection='bidprent' then ''
             else concat_ws(chr(10),
                nullif(trim(regexp_replace(split_part(s.raw_line,chr(9),6),'<br\s*/?>',' ','gi')),''),
                nullif(trim(regexp_replace(split_part(s.raw_line,chr(9),7),'<br\s*/?>',' ','gi')),'')
             ) end as body
    from ontology_queue q join source_record s on s.id=q.source_id
), sent as (
    select position,(request->'messages'->1->>'content')::jsonb as payload
    from ontology_call where model like '%terra'
)
select collection,count(*) as sources,
    count(*) filter(where body='') as local_only,
    count(payload) as requests,
    count(*) filter(where
        case when body='' then payload is not null
        else (payload->>'text') is distinct from body or (payload - 'types' - 'text') <> '{}'::jsonb end
    ) as mismatches
from expected left join sent using(position) where completed
group by collection order by collection;
