-- E = entiteit, G = gebeurtenis, R = relatie. De rubrieken op Pages zijn geen typen.
alter table ontology_type
    add column kind text not null default 'E' check(kind in ('E','G','R')),
    add column direction text,
    add column reverse_terms text[] not null default '{}',
    add constraint ontology_flat_categories check(kind='E' or parent is null),
    add constraint ontology_relation_direction check((kind='R')=(direction is not null)),
    add constraint ontology_kind_key unique(id,kind),
    add constraint ontology_parent_kind foreign key(parent,kind) references ontology_type(id,kind),
    add constraint ontology_merge_kind foreign key(merged_into,kind) references ontology_type(id,kind);

drop index ontology_name;
create unique index ontology_name on ontology_type(kind,lower(name));
alter table ontology_hit add column reversed boolean not null default false;
create table ontology_invalid (
    call_id bigint not null references ontology_call,
    item int not null, reason text not null, primary key(call_id,item)
);

-- De bestaande view bevat de kolommen van V3. Voeg de nieuwe velden achteraan toe.
create or replace view ontology_evidence as
select h.id,h.source_id,h.type_id,h.term,h.evidence,h.proposed_alias,h.call_id,
       coalesce(t.merged_into,t.id) as effective_id,h.reversed
from ontology_hit h join ontology_type t on h.type_id=t.id;

create or replace view ontology_counts as
select t.id,t.parent,t.name,t.aliases,t.definition,t.status,t.merged_into,t.origin,
       (select count(distinct e.source_id) from ontology_evidence e where e.effective_id=t.id) as sources,
       t.kind,t.direction,t.reverse_terms
from ontology_type t;

insert into ontology_type(kind,name,definition,aliases,direction,reverse_terms) values
('G','Geboorte','Een persoon wordt geboren. De geboorteplaats kan apart worden vastgelegd.',array[]::text[],null,array[]::text[]),
('G','Huwelijk','Twee personen trouwen. Een vermelding van een echtgenoot bewijst op zichzelf geen huwelijksdatum.',array['huwelijkssluiting']::text[],null,array[]::text[]),
('G','Overlijden','Een persoon sterft. Houd overlijden en begraven uit elkaar.',array['sterfte']::text[],null,array[]::text[]),
('G','Verhuizing','Een persoon of organisatie verandert van adres of vestigingsplaats.',array[]::text[],null,array[]::text[]),
('G','Aanleg','Een weg, park, watergang of andere voorziening wordt aangelegd.',array[]::text[],null,array[]::text[]),
('G','Bouw','Een nieuw bouwwerk ontstaat.',array['woningbouw']::text[],null,array[]::text[]),
('G','Verbouwing','Een bestaand gebouw verandert van vorm of indeling.',array[]::text[],null,array[]::text[]),
('G','Restauratie','Een gebouw of voorwerp wordt in een eerdere staat teruggebracht.',array[]::text[],null,array[]::text[]),
('G','Sloop','Een bestaand bouwwerk wordt geheel of gedeeltelijk afgebroken.',array['afbraak','slopen']::text[],null,array[]::text[]),
('G','Brand','Een plek, voorwerp of gebouw wordt door vuur getroffen.',array[]::text[],null,array[]::text[]),
('G','Naamswijziging','Een bestaande plek of instelling krijgt een andere naam.',array['straatnaamwijziging']::text[],null,array[]::text[]),
('G','Verkoop','Eén transactie met koper, verkoper en het verkochte goed.',array['koop','aankoop','grondverkoop']::text[],null,array[]::text[]),
('G','Schenking','Een goed of bedrag wordt zonder tegenprestatie overgedragen.',array[]::text[],null,array[]::text[]),
('G','Lening','Iemand verstrekt of ontvangt een lening. Alleen een geldbedrag is onvoldoende bewijs.',array['geldlening']::text[],null,array[]::text[]),
('G','Hypotheekvestiging','Een hypotheekrecht wordt gevestigd. De bron moet het onderpand of het recht duidelijk maken.',array[]::text[],null,array[]::text[]),
('G','Oprichting','Een organisatie wordt in het leven geroepen.',array[]::text[],null,array[]::text[]),
('G','Opening','Een gebouw of voorziening gaat voor het eerst open.',array['schoolopening']::text[],null,array[]::text[]),
('G','Jubileum','Een bestaansduur of jaarlijkse mijlpaal staat centraal.',array['jubileumviering']::text[],null,array[]::text[]),
('G','Bezoek','Een persoon of groep bezoekt een plek of instelling.',array[]::text[],null,array[]::text[]),
('G','Tentoonstelling','Werk of voorwerpen worden tijdens een expositie getoond.',array['tentoonstelling houden','expositie']::text[],null,array[]::text[]),
('G','Bezetting','Een gebied komt onder controle van een bezettingsmacht.',array[]::text[],null,array[]::text[]),
('G','Bevrijding','Een plaats of gebied wordt van een bezettingsmacht bevrijd.',array[]::text[],null,array[]::text[]),
('G','Vervaardiging','Een voorwerp of kunstwerk wordt gemaakt.',array[]::text[],null,array[]::text[]),
('G','Vondst','Een voorwerp of spoor wordt aangetroffen.',array[]::text[],null,array[]::text[]),
('G','Oogst','Een gewas wordt binnengehaald.',array[]::text[],null,array[]::text[]),
('G','Publicatie','Een werk verschijnt. Het boek of artikel zelf is een entiteit.',array[]::text[],null,array[]::text[]),
('R','Ouder van','De eerste persoon is een ouder van de tweede.',array[]::text[],'Persoon → Persoon',array['kind van','is kind van']::text[]),
('R','Gehuwd met','Beide personen zijn volgens de bron met elkaar getrouwd.',array['is gehuwd met','is getrouwd met']::text[],'Persoon ↔ Persoon',array[]::text[]),
('R','Erfgenaam van','De eerste erft van de tweede. Dit bewijst geen familieband.',array[]::text[],'Persoon → Persoon',array[]::text[]),
('R','Geboren in','Verbindt iemand met de geboorteplaats.',array['geboren te','wordt geboren in']::text[],'Persoon → Plaats',array[]::text[]),
('R','Overleden in','Verbindt iemand met de plaats van overlijden.',array['overleden te','overlijdt in']::text[],'Persoon → Plaats',array[]::text[]),
('R','Woont in','Een persoon woont op deze plek.',array['woonachtig in']::text[],'Persoon → Woning',array['bewoond door']::text[]),
('R','Gevestigd in','Een organisatie heeft hier een vestiging.',array['is gevestigd in']::text[],'Organisatie → Plaats',array[]::text[]),
('R','Ligt in','De locatie ligt binnen een groter gebied.',array['gelegen in','bevindt zich in']::text[],'Gebouw → Wijk',array[]::text[]),
('R','Ligt aan','Een gebouw of terrein ligt direct aan een weg of water.',array['gelegen aan']::text[],'Gebouw → Straat',array[]::text[]),
('R','Grenst aan','Twee gebieden delen een grens. Nabijheid alleen is onvoldoende.',array[]::text[],'Perceel ↔ Perceel',array[]::text[]),
('R','Onderdeel van','Het eerste is een deel van het tweede.',array['deel van','maakt deel uit van']::text[],'Gebouw → Landgoed',array[]::text[]),
('R','Lid van','De bron noemt een lidmaatschap.',array['is lid van']::text[],'Persoon → Vereniging',array[]::text[]),
('R','Werkt bij','De bron verbindt een persoon aan een werkgever.',array['werkte bij']::text[],'Persoon → Bedrijf',array[]::text[]),
('R','Bestuurt','De eerste heeft een bestuurlijke functie bij de tweede.',array[]::text[],'Persoon → Organisatie',array[]::text[]),
('R','Eigenaar van','De bron noemt eigendom. Bewoning alleen volstaat niet.',array[]::text[],'Persoon → Perceel',array['eigendom van','behoort toe aan']::text[]),
('R','Koopt','De koper verwerft het goed bij een verkoop.',array[]::text[],'Persoon → Perceel',array[]::text[]),
('R','Verkoopt','De verkoper draagt het goed bij een verkoop over.',array[]::text[],'Persoon → Perceel',array[]::text[]),
('R','Leent van','De lener staat vooraan, de uitlener achteraan.',array[]::text[],'Persoon → Persoon',array['leent aan']::text[]),
('R','Geschreven door','De tweede is de auteur van het werk.',array[]::text[],'Artikel → Persoon',array['schrijft','schreef']::text[]),
('R','Uitgegeven door','De tweede is de uitgever van de publicatie.',array[]::text[],'Boek → Organisatie',array['geeft uit','gaf uit']::text[]),
('R','Gepubliceerd in','Het artikel verscheen in deze uitgave.',array[]::text[],'Artikel → Krant',array[]::text[]),
('R','Gaat over','Het tweede is onderwerp van het eerste.',array['beschrijft','heeft betrekking op']::text[],'Document → Persoon',array[]::text[]),
('R','Beeldt af','Het onderwerp is zichtbaar op de afbeelding.',array['toont']::text[],'Foto → Gebouw',array['afgebeeld op']::text[]),
('R','Gemaakt door','De tweede vervaardigde het eerste.',array['vervaardigd door']::text[],'Voorwerp → Persoon',array['maakt']::text[]),
('R','Gefotografeerd door','De tweede maakte de opname.',array[]::text[],'Foto → Persoon',array[]::text[]),
('R','Gebouwd door','De tweede bouwde het eerste.',array[]::text[],'Gebouw → Bedrijf',array[]::text[]),
('R','Vindt plaats in','De gebeurtenis speelt zich hier af.',array['vond plaats in']::text[],'Gebeurtenis → Locatie',array[]::text[]),
('R','Neemt deel aan','De eerste was deelnemer aan de gebeurtenis.',array[]::text[],'Persoon → Gebeurtenis',array[]::text[]);
update ontology_growth set (types,aliases)=(
  select count(*),sum(cardinality(aliases)) from ontology_type
) where position=0;
