alter table ontology_run add column separate_fields boolean not null default false;

-- Veldbewijs heeft geen modelaanvraag. De oorspronkelijke kolom blijft controleerbaar.
create table ontology_field_hit (
    id bigint generated always as identity primary key,
    source_id text not null references ontology_queue(source_id),
    type_id bigint not null references ontology_type,
    field text not null,
    value text not null,
    unique(source_id,type_id,field)
);

create or replace view ontology_evidence as
select h.id,h.source_id,h.type_id,h.term,h.evidence,h.proposed_alias,h.call_id,
       coalesce(t.merged_into,t.id) as effective_id,h.reversed,null::text as field
from ontology_hit h join ontology_type t on h.type_id=t.id
union all
select -id,source_id,type_id,value,value,null,null,type_id,false,field
from ontology_field_hit;
