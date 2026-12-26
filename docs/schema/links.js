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
    "article_reading (reused_from) → article_reading (version_id)",
    "article_reading (version_id) → zcbs_version (id)",
    "claim (run_id) → extraction_run (id)",
    "extraction_run (source_id) → source_record (id)"
  ],
  "ontology": [],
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
