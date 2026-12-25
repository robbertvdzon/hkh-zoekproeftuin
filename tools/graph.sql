-- Een lokale momentopname van module 3. Behoud de richting en afzonderlijke bronverwijzingen.
SELECT json_build_object(
    'nodes', (SELECT json_agg(e ORDER BY e.name, e.id) FROM graaf.entities e),
    'edges', (SELECT json_agg(r ORDER BY r.id) FROM graaf.relations r),
    'evidence', (SELECT json_agg(b ORDER BY b.document_id) FROM graaf.relation_evidence b)
);
