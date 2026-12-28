create view archive_catalog as
select d.id,d.collection,d.number,
       coalesce(nullif(d.metadata->>'Titel artikel',''),
                nullif(d.metadata->>'Titel',''),
                nullif(trim(concat_ws(' ',d.metadata->>'Voorna(a)m(en) overledene',
                                          d.metadata->>'Achternaam overledene')),''),
                nullif(substring(d.body from ' 5=([^=]+?)(?: [0-9]+=|$)'),''),
                d.collection||' '||d.number) as title,
       (select count(*) from archive_fact f where f.document=d.id) as facts
from archive_document d;

-- Houd persoonsnamen gescheiden. Voor verenigingen zijn leestekens en spaties
-- vaak schrijfvarianten. Ook dan is de overeenkomst uitsluitend een zoektip.
create view archive_named_node as
select document,type,name,
       case when type='Vereniging' then regexp_replace(lower(name),'[^[:alnum:]]','','g')
            else lower(trim(name)) end as match_name
from archive_node where node like 'e/%' and length(trim(name))>=3;
