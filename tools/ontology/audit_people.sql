-- Controle achteraf. Een uitgeversnaam kan naar een mens, organisatie of titel verwijzen.
-- Tel per bron of er naast dit veld ook ander bewijs voor het type Persoon is.
with people as (
    select h.source_id, h.field, h.evidence
    from ontology_evidence h join ontology_type t on h.type_id=t.id
    where t.kind='E' and t.name='Persoon' and t.origin is null
), evidence as (
    select source_id,
        bool_or(coalesce(field in ('9:Uitgever','24:Uitgever'), false)) as publisher,
        bool_or(field is null or field not in ('9:Uitgever','24:Uitgever')) as other_proof,
        bool_or(field in ('9:Uitgever','24:Uitgever') and
            evidence ~* 'krant|courant|blad|nieuws|week|pers|media|uitgever|drukker|museum|genootschap|uitgaven|boekhandel') as suspicious
    from people group by source_id
)
select json_build_object(
    'total',count(*),
    'publisher',count(*) filter(where publisher),
    'publisherOnly',count(*) filter(where publisher and not other_proof),
    'otherProof',count(*) filter(where other_proof),
    'suspicious',count(*) filter(where suspicious)
) from evidence;
