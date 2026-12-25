-- Alleen tellingen per veld. Er komt geen archiefwaarde of vrije tekst in de uitvoer.
with fields as (
    select collection,described,idx-1 as col,
        nullif(btrim(regexp_replace(value,'<br\s*/?>',' ','gi'), E' \r\n\t'), '') as v
    from source_record
    cross join lateral unnest(string_to_array(raw_line,chr(9))) with ordinality as x(value,idx)
), counts as (
    select collection,col,count(*) as total,count(*) filter(where described) as described,
        count(v) as filled,count(v) filter(where described) as used,
        count(distinct v) filter(where described) as variants,
        count(*) filter(where described and v ~* '^(onbekend|anoniem|geen|n[.]?v[.]?t[.]?|diverse|div[.]|z[.]u[.]?|[-?.,;[:space:]]+)$') as markers,
        count(*) filter(where described and v ~ '^[0-9]{2}-[0-9]{2}-[0-9]{4}$') as dates,
        count(*) filter(where described and v ~ '^[0-9]{4}$') as years,
        count(*) filter(where described and v ~ '[0-9]{4}') as with_year
    from fields group by collection,col
)
select json_agg(counts order by collection,col) from counts;
