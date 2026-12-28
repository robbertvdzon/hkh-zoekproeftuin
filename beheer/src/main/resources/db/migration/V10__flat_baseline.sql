-- Herstel uitsluitend het oude nulpunt van een al gestarte platte proef.
-- De eerste modelaanvraag bevat de startlijst van vóór alle modelvoorstellen.
with first_list as (
    select (request->'messages'->1->>'content')::jsonb->'types' as items
    from ontology_call where model like '%terra' order by id limit 1
)
update ontology_growth
set types = jsonb_array_length(items),
    aliases = (select sum(coalesce(jsonb_array_length(item->'aliases'),0))
               from jsonb_array_elements(items) item)
from first_list
where position=0 and (select flat_list from ontology_run) and items is not null;
