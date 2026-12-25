-- Geen namen of citaten in het overzicht. Alleen geschikt voor de lokale proeftuin.
SELECT collection, count(*) AS records, count(*) FILTER (WHERE described) AS beschreven,
       count(DISTINCT document_text) FILTER (WHERE described) AS verschillende_leesteksten
FROM source_record GROUP BY collection ORDER BY collection;

SELECT method, version, count(DISTINCT r.id) AS analyses, count(c.id) AS beweringen,
       count(DISTINCT r.id) FILTER (WHERE c.id IS NOT NULL) AS met_bewering,
       count(*) FILTER (WHERE status='FIELD') AS datumveld,
       count(*) FILTER (WHERE status='QUOTED') AS citaat,
       count(*) FILTER (WHERE status='REVIEW') AS nakijken
FROM extraction_run r LEFT JOIN claim c ON c.run_id=r.id
GROUP BY method, version ORDER BY method, version;

SELECT status, reason, count(*) FROM claim GROUP BY status, reason ORDER BY status, reason;

-- PostgreSQL telt vanaf 1. De oorspronkelijke Windows-1252-tekens hebben één UTF-16-code-eenheid.
SELECT count(*) AS totaal, count(field_index) AS met_vindplaats,
       count(*) FILTER (WHERE field_index IS NOT NULL AND
          substr(split_part(s.raw_line,chr(9),field_index+1),start_offset+1,length(evidence))
          IS DISTINCT FROM evidence) AS foutieve_vindplaats
FROM claim c JOIN extraction_run r ON r.id=c.run_id JOIN source_record s ON s.id=r.source_id;
