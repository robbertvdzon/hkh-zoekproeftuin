CREATE SCHEMA archive;
ALTER TABLE public.archive_document SET SCHEMA archive;
ALTER TABLE public.archive_entity SET SCHEMA archive;
ALTER TABLE public.archive_fact SET SCHEMA archive;
ALTER TABLE public.archive_evidence SET SCHEMA archive;
ALTER VIEW public.archive_node SET SCHEMA archive;
ALTER VIEW public.archive_edge SET SCHEMA archive;
ALTER VIEW public.archive_catalog SET SCHEMA archive;
ALTER VIEW public.archive_named_node SET SCHEMA archive;
