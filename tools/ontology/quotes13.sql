-- Vergelijk het citaat van elke voorgestelde treffer met alle teksten van haar groep.
with calls as (
    select id, (request->'messages'->1->>'content')::jsonb->'sources' as sources,
        (response->'choices'->0->'message'->>'content')::jsonb->'results' as results
    from ontology_call where status='DONE' and model like '%terra'
), proposals as (
    select id, sources, result->>'position' as pos, hit->>'quote' as quote
    from calls, jsonb_array_elements(results) result, jsonb_array_elements(result->'hits') hit
), checked as (
    select *, exists(select from jsonb_array_elements(sources) s
        where s->>'position'=pos and strpos(s->>'text',quote)>0) as own,
        exists(select from jsonb_array_elements(sources) s
        where s->>'position'<>pos and strpos(s->>'text',quote)>0) as other
    from proposals where length(quote)>0
)
select count(*), count(*) filter(where not own), count(*) filter(where not own and other) from checked;
