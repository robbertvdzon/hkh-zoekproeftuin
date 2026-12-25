-- Geen bronsleutels of citaten. Controleer alle nieuwe namen lokaal vóór publicatie.
with added as (
    select type_id, after_value -> 'aliases' ->> -1 as alias
    from ontology_change where action='ALIAS'
), decisions as (
    select type_id,action,before_value ->> 'name' as original
    from ontology_change where action not in ('ALIAS','SKIP','CHECK')
), labels as (
    select t.kind,t.name,t.sources,t.status,c.position,d.action,
        case when d.action='RENAME' then d.original end as original,
        target.name as target,
        array(select alias from added where type_id=t.id order by alias) as aliases,
        (select count(distinct source_id) from ontology_evidence where type_id=t.id) as direct
    from ontology_counts t
    left join ontology_call c on c.id=t.origin
    left join ontology_type target on target.id=t.merged_into
    left join decisions d on d.type_id=t.id
    order by t.kind, t.name
), usage as (
    select model, count(*) as calls, sum(tokens_in) as input, sum(tokens_out) as output,
        sum(cost) as cost, sum(duration_ms) as ms
    from ontology_call where position > :after group by model order by model
), batches as (
    select g.position,g.types,g.aliases,
        count(*) filter(where c.model like '%astra') as reviews,
        sum(c.cost) as cost, sum(c.duration_ms) as ms,
        round(avg(c.tokens_in) filter(where c.model like '%terra')) as input
    from ontology_growth g join ontology_call c
        on c.position between g.position-24 and g.position
    where g.position > :after and g.position%25=0 group by g.position order by g.position
), collections as (
    select s.collection, count(*) as n, count(c.id) as calls,
        (select count(*) from ontology_type t join ontology_call first_call on t.origin=first_call.id
            join ontology_queue first_source using(position)
            join source_record r on r.id=first_source.source_id
            where t.status='ACTIVE' and r.collection=s.collection and first_call.position > :after) as introduced,
        coalesce(sum(c.cost),0) as cost, coalesce(sum(c.duration_ms),0) as ms,
        count(*) filter(where exists(
            select from ontology_evidence e join ontology_type t on e.effective_id=t.id
            where e.source_id=q.source_id and t.status='ACTIVE'
        )) as matched
    from ontology_queue q join source_record s on s.id=q.source_id
    left join ontology_call c on q.position=c.position and c.model like '%terra'
    where q.completed and q.position > :after group by s.collection order by s.collection
)
select json_build_object(
    'labels',(select json_agg(labels) from labels),
    'usage',(select json_agg(usage) from usage),
    'batches',(select json_agg(batches) from batches),
    'collections',(select json_agg(collections) from collections),
    'invalid',(select count(*) from ontology_invalid),
    'invalidSources',(select count(distinct call_id) from ontology_invalid),
    'hits',(select count(*) from ontology_hit),
    'fields',(select count(*) from ontology_field_hit),
    'elapsedMs',(select round(extract(epoch from
        max(created_at+duration_ms * interval '1 ms')-min(created_at))*1000) from ontology_call where position > :after)
);
