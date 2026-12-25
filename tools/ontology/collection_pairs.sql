-- De posities in de export zijn nulgebaseerd. PostgreSQL telt arrayposities vanaf 1.
with rows as (
    select collection, string_to_array(raw_line,chr(9)) as f
    from source_record where described
), pairs as (
    select collection, case collection
        when 'archief' then array[3,9]
        when 'artikelen' then array[7,8,22]
        when 'beeldbank' then array[12,14]
        when 'bidprent' then array[11,28]
        when 'library' then array[7,8,9]
        when 'objecten' then array[7,8,9]
        when 'transcripties' then array[3,4,7,8]
    end as cols, f from rows
)
select json_object_agg(collection,n) from (
    select collection,count(*) as n from pairs
    where not exists (
        select from unnest(cols) i where
        nullif(btrim(regexp_replace(f[i+1],'<br\s*/?>',' ','gi'), E' \r\n\t'),'') is null
    ) group by collection
) as combined;
