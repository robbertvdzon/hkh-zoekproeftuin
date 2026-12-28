-- Zelfde schrijfwijze voor clubnamen in alle proefschema's. Geen toegang tot tabellen.
-- Houd de woordgrenzen tussen gewone woorden en de scheiding tussen datumdelen intact.
CREATE FUNCTION public.hkh_spelling(value text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
    SELECT regexp_replace(lower(value), '([[:alpha:]])[[:space:]’‘''.-]+([[:digit:]])', '\1\2', 'g')
$$;

-- Houd ook letterlijke deelteksten vindbaar, bijvoorbeeld een losse apostrof.
CREATE FUNCTION public.hkh_contains(haystack text, needle text) RETURNS boolean
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
    SELECT strpos(lower(haystack), lower(needle)) > 0 OR
        (needle ~ '[[:alpha:]]' AND needle ~ '[[:digit:]]'
         AND strpos(public.hkh_spelling(haystack), public.hkh_spelling(needle)) > 0)
$$;
