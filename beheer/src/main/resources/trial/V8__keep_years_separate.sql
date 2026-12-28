-- Een clubnaam zoals VV ’20 blijft één zoekterm. Een jaartal in "in 1980" blijft zelfstandig.
CREATE OR REPLACE FUNCTION public.hkh_spelling(value text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
    SELECT regexp_replace(lower(value), '([[:alpha:]])[[:space:]’‘''.-]+([[:digit:]])(?![[:digit:]]{3})', '\1\2', 'g')
$$;
