-- Proef 20. Alleen tellingen, geen namen, bronnummers of citaten in de uitvoer.
begin transaction isolation level repeatable read read only;

select count(*) as bronnen from archive_document;
select count(*) as beweringen, count(target) as naar_entiteit,
       count(literal) as naar_waarde, count(*) filter (where confidence='hoog') as hoog
from archive_fact;

select count(*) as fragmenten,
       count(*) filter (where substring(d.body from p.start_at+1 for p.end_at-p.start_at)
                             is distinct from p.quote) as afwijkende_citaten
from archive_evidence p join archive_document d on d.id=p.document;

select count(*) as zonder_bewijs from archive_fact f
where not exists (select from archive_evidence p
                  where p.document=f.document and p.owner='f'||f.idx);

-- Een entiteit kan een bruikbare bronvermelding zijn zonder dat er een relatie bekend is.
with verbonden as (
    select document,subject as local_id from archive_fact
    union
    select document,target from archive_fact where target is not null
)
select coalesce(d.collection,'Totaal') as collectie, count(*) as entiteiten,
       count(*) filter (where v.local_id is null) as zonder_relatie
from archive_entity e join archive_document d on d.id=e.document
left join verbonden v using(document,local_id)
group by rollup(d.collection) order by grouping(d.collection),d.collection;

with kenmerken as (
    select predicate,count(*) as aantal from archive_fact
    where predicate like '@%' group by predicate
)
select sum(aantal) as kenmerken,count(*) as labels,
       count(*) filter (where aantal=1) as eenmalig
from kenmerken;

-- Gelijke pijlen zijn aanleiding voor controle. Twee giften kunnen dezelfde partijen hebben.
select count(*) as te_beoordelen_groepen from (
    select document,subject,predicate,target,literal,dating from archive_fact
    group by document,subject,predicate,target,literal,dating having count(*)>1
) groepen;

-- Verkennende zoekproef. Naamvarianten leveren kandidaten op, nooit een identiteitsbesluit.
with clubs as (
    select document,local_id,'e'||ordinal as owner from archive_entity
    where type='Vereniging'
      and regexp_replace(lower(name),'[^a-z0-9]','','g') in ('ado','ado20','ado1920')
), dekking as (
    select c.document,
           exists(select from archive_fact f where f.document=c.document
                  and c.local_id in (f.subject,f.target)) as direct,
           exists(select from archive_evidence e join archive_evidence b using(document,fragment)
                  where e.document=c.document and e.owner=c.owner and b.owner like 'f%') as gedeeld
    from clubs c
)
select count(distinct document) as kandidaten,
       count(distinct document) filter (where direct) as met_relatie,
       count(distinct document) filter (where direct or gedeeld) as inclusief_fragment
from dekking;
rollback;
