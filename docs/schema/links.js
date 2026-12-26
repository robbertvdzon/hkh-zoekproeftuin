const relaties = {
  "graph": [
    "archive_catalog leest archive_document",
    "archive_catalog leest archive_fact",
    "archive_edge leest archive_fact",
    "archive_named_node leest archive_node",
    "archive_node leest archive_entity",
    "archive_node leest archive_fact"
  ],
  "archive": [
    "archive_entity (document) → archive_document (id)",
    "archive_evidence (document) → archive_document (id)",
    "archive_fact (document) → archive_document (id)",
    "archive_fact (document, subject) → archive_entity (document, local_id)",
    "archive_fact (document, target) → archive_entity (document, local_id)"
  ],
  "extraction": [
    "claim (run_id) → extraction_run (id)",
    "extraction_run (source_id) → source_record (id)"
  ],
  "ontology": [
    "ontology_call (position) → ontology_queue (position)",
    "ontology_change (call_id) → ontology_call (id)",
    "ontology_change (type_id) → ontology_type (id)",
    "ontology_counts leest ontology_evidence",
    "ontology_counts leest ontology_type",
    "ontology_evidence leest ontology_field_hit",
    "ontology_evidence leest ontology_hit",
    "ontology_evidence leest ontology_type",
    "ontology_field_hit (source_id) → ontology_queue (source_id)",
    "ontology_field_hit (type_id) → ontology_type (id)",
    "ontology_hit (call_id) → ontology_call (id)",
    "ontology_hit (source_id) → ontology_queue (source_id)",
    "ontology_hit (type_id) → ontology_type (id)",
    "ontology_invalid (call_id) → ontology_call (id)",
    "ontology_queue (source_id) → source_record (id)",
    "ontology_type (merged_into, kind) → ontology_type (id, kind)",
    "ontology_type (parent, requires_root) → ontology_type (id, is_root)",
    "ontology_type (parent, kind) → ontology_type (id, kind)",
    "ontology_type (merged_into) → ontology_type (id)",
    "ontology_type (origin) → ontology_call (id)",
    "ontology_type (parent) → ontology_type (id)"
  ],
  "source": [],
  "sqlite": [
    "entities (key) → runs (key)",
    "evidence (key) → runs (key)",
    "facts (key, object) → entities (key, localId)",
    "facts (key, subject) → entities (key, localId)",
    "facts (key) → runs (key)",
    "inspect leest facts",
    "inspect leest entities",
    "inspect leest evidence",
    "inspect leest runs",
    "runs (key) → sources (key)"
  ]
};
