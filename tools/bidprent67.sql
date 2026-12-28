-- Alleen lokale proefgegevens. Stuur de uitvoer rechtstreeks naar de afgeschermde testinvoer.
BEGIN READ ONLY;
WITH readings AS (
    SELECT id, (input_snapshot->>'input')::jsonb->0 AS doc
    FROM extraction.run WHERE status='gekozen'
      AND (input_snapshot->>'input')::jsonb->0->>'collection'='bidprent'
), facts AS (
    SELECT c.run_id, c.id, jsonb_build_object(
        'type',c.original_type,'time',c.time_text,'value',c.value_text,'text',c.description,
        'names',jsonb_agg(e.name),'notes',c.passages @> '[{"column_name":"notes"}]'::jsonb
    ) AS fact
    FROM extraction.claim c JOIN readings r ON r.id=c.run_id
    JOIN extraction.participant p ON p.claim_id=c.id
    JOIN extraction.entity e ON e.id=p.entity_id
    GROUP BY c.id
)
SELECT jsonb_build_object('fields',r.doc->'fields','claims',coalesce(
    jsonb_agg(f.fact ORDER BY f.id) FILTER (WHERE f.id IS NOT NULL),'[]'::jsonb))
FROM readings r LEFT JOIN facts f ON f.run_id=r.id
GROUP BY r.id,r.doc ORDER BY r.id;
ROLLBACK;
