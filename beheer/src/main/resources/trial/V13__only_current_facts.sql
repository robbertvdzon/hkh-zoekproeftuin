-- Bewaar bronversies en de boekhouding van de lezing. Een oud feit verdwijnt
-- tegelijk met zijn bewijs, beoordeling en verwijzingen, of helemaal niet.
CREATE FUNCTION extraction.retire_document(old_id bigint) RETURNS void
LANGUAGE plpgsql AS $$
BEGIN
    LOCK TABLE graph.match IN SHARE ROW EXCLUSIVE MODE;
    DELETE FROM graph.connection WHERE document_id=old_id;
    DELETE FROM graph.fact WHERE document_id=old_id;
    DELETE FROM graph.match WHERE document_id=old_id;

    -- Een lokale identiteit kan inmiddels ook andere bronnen vertegenwoordigen.
    DELETE FROM graph.node n USING extraction.entity e
    WHERE e.document_id=old_id AND n.id=e.id
      AND NOT EXISTS (SELECT FROM graph.match m WHERE m.node_id=n.id)
      AND NOT EXISTS (SELECT FROM graph.fact f WHERE f.node_id=n.id)
      AND NOT EXISTS (SELECT FROM graph.connection c WHERE n.id IN (c.from_node,c.to_node));

    DELETE FROM extraction.adjustment WHERE document_id=old_id;
    DELETE FROM extraction.assessment WHERE document_id=old_id;
    DELETE FROM extraction.anecdote WHERE document_id=old_id;
    DELETE FROM extraction.participant WHERE document_id=old_id;
    DELETE FROM extraction.claim WHERE document_id=old_id;
    DELETE FROM extraction.entity WHERE document_id=old_id;
    UPDATE extraction.run SET status='vervangen' WHERE document_id=old_id AND status='gekozen';
    UPDATE summary.run SET status='vervangen' WHERE document_id=old_id AND status='gekozen';
END
$$;

CREATE FUNCTION extraction.on_new_version() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    PERFORM extraction.retire_document(d.id)
      FROM source.document d
     WHERE d.record_id=NEW.record_id AND d.version<NEW.version
     ORDER BY d.version DESC LIMIT 1;
    RETURN NEW;
END
$$;

CREATE TRIGGER retire_previous AFTER INSERT ON source.document
FOR EACH ROW WHEN (NEW.version > 1) EXECUTE FUNCTION extraction.on_new_version();

-- Een trage lezer mag geen verwijderde feiten terugplaatsen nadat de bron wijzigde.
-- De import vergrendelt dezelfde recordsleutel vóór hij de nieuwe versie toevoegt.
CREATE FUNCTION extraction.require_current() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    source_key bigint;
BEGIN
    SELECT r.id INTO STRICT source_key FROM source.record r
        JOIN source.document d ON d.record_id=r.id WHERE d.id=NEW.document_id FOR UPDATE OF r;
    IF NEW.document_id <> (SELECT id FROM source.document WHERE record_id=source_key ORDER BY version DESC LIMIT 1) THEN
        RAISE EXCEPTION 'Documentversie is inmiddels vervangen';
    END IF;
    RETURN NEW;
END
$$;

CREATE TRIGGER current_reading BEFORE INSERT ON extraction.run
FOR EACH ROW EXECUTE FUNCTION extraction.require_current();

SELECT extraction.retire_document(d.id) FROM source.document d
WHERE EXISTS (SELECT FROM source.document newer WHERE newer.record_id=d.record_id AND newer.version>d.version);
