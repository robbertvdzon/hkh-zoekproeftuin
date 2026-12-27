Object.assign(relaties, {
  "trial-extraction": [
    "extraction_adjustment (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_adjustment (claim_id) → extraction_claim (id)",
    "extraction_adjustment (entity_id, document_id, run_id) → extraction_entity (id, document_id, run_id)",
    "extraction_adjustment (entity_id) → extraction_entity (id)",
    "extraction_adjustment (run_id) → extraction_run (id)",
    "extraction_anecdote (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_anecdote (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_assessment (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_assessment (claim_id) → extraction_claim (id)",
    "extraction_assessment (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_assessment (run_id) → extraction_run (id)",
    "extraction_claim (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_entity (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_participant (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_participant (entity_id, document_id, run_id) → extraction_entity (id, document_id, run_id)",
    "extraction_participant (run_id, document_id) → extraction_run (id, document_id)"
  ],
  "trial-graph": [
    "graph_connection (from_node) → graph_node (id)",
    "graph_connection (to_node) → graph_node (id)",
    "graph_fact (node_id) → graph_node (id)",
    "graph_match (node_id) → graph_node (id)"
  ],
  "trial-ontology": [
    "ontology_alias (type_id) → ontology_type (id)"
  ],
  "trial-source": [
    "source_document (record_id) → source_record (id)"
  ],
  "trial-summary": [
    "summary_summary (run_id, document_id) → summary_run (id, document_id)"
  ],
  "trial-vector": [
    "vector_embedding (chunk_id) → vector_chunk (id)"
  ],
  "trial-all": [
    "extraction_adjustment (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_adjustment (claim_id) → extraction_claim (id)",
    "extraction_adjustment (document_id) → source_document (id)",
    "extraction_adjustment (entity_id, document_id, run_id) → extraction_entity (id, document_id, run_id)",
    "extraction_adjustment (entity_id) → extraction_entity (id)",
    "extraction_adjustment (run_id) → extraction_run (id)",
    "extraction_anecdote (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_anecdote (document_id) → source_document (id)",
    "extraction_anecdote (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_assessment (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_assessment (claim_id) → extraction_claim (id)",
    "extraction_assessment (document_id) → source_document (id)",
    "extraction_assessment (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_assessment (run_id) → extraction_run (id)",
    "extraction_claim (document_id) → source_document (id)",
    "extraction_claim (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_claim (type_id) → ontology_type (id)",
    "extraction_entity (document_id) → source_document (id)",
    "extraction_entity (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_entity (type_id) → ontology_type (id)",
    "extraction_participant (claim_id, document_id, run_id) → extraction_claim (id, document_id, run_id)",
    "extraction_participant (document_id) → source_document (id)",
    "extraction_participant (entity_id, document_id, run_id) → extraction_entity (id, document_id, run_id)",
    "extraction_participant (run_id, document_id) → extraction_run (id, document_id)",
    "extraction_run (document_id) → source_document (id)",
    "graph_connection (claim_id) → extraction_claim (id)",
    "graph_connection (claim_id, type_id) → extraction_claim (id, type_id)",
    "graph_connection (document_id) → source_document (id)",
    "graph_connection (from_node) → graph_node (id)",
    "graph_connection (to_node) → graph_node (id)",
    "graph_connection (type_id) → ontology_type (id)",
    "graph_fact (claim_id) → extraction_claim (id)",
    "graph_fact (claim_id, type_id) → extraction_claim (id, type_id)",
    "graph_fact (document_id) → source_document (id)",
    "graph_fact (node_id) → graph_node (id)",
    "graph_fact (type_id) → ontology_type (id)",
    "graph_match (claim_id) → extraction_claim (id)",
    "graph_match (document_id) → source_document (id)",
    "graph_match (entity_id) → extraction_entity (id)",
    "graph_match (node_id) → graph_node (id)",
    "graph_node (type_id) → ontology_type (id)",
    "ontology_alias (type_id) → ontology_type (id)",
    "source_document (record_id) → source_record (id)",
    "summary_run (document_id) → source_document (id)",
    "summary_summary (document_id) → source_document (id)",
    "summary_summary (run_id, document_id) → summary_run (id, document_id)",
    "vector_chunk (document_id) → source_document (id)",
    "vector_embedding (chunk_id) → vector_chunk (id)"
  ]
})
