-- De oorspronkelijke tekst blijft de autoriteit. Eén actuele extractie per lokale bron.
create table archive_document (
    id text primary key,
    collection text not null,
    number text not null,
    version text not null,
    header text not null,
    body text not null,
    metadata jsonb not null,
    model text not null,
    selection text not null,
    status text not null,
    notes text not null,
    stamp text not null,
    unique (collection, number)
);

create table archive_entity (
    document text references archive_document on delete cascade,
    local_id text not null,
    ordinal integer not null,
    type text not null,
    name text not null,
    confidence text not null,
    reason text not null,
    primary key (document, local_id),
    unique (document, ordinal)
);

create table archive_fact (
    document text references archive_document on delete cascade,
    idx integer not null,
    subject text not null,
    predicate text not null,
    target text,
    literal text,
    dating text not null,
    confidence text not null,
    reason text not null,
    primary key (document, idx),
    foreign key (document, subject) references archive_entity,
    foreign key (document, target) references archive_entity,
    check (target is null or literal is null)
);

create table archive_evidence (
    document text references archive_document on delete cascade,
    owner text not null,
    seq integer not null,
    fragment integer not null,
    quote text not null,
    start_at integer not null,
    end_at integer not null,
    primary key (document, owner, seq),
    check (start_at >= 0 and end_at > start_at)
);

-- Eén gerichte verbinding per bewering. Waarden en losse dateringen krijgen
-- een eigen eindknoop. De sleutel is altijd de combinatie document + knoop.
create view archive_node as
select document, 'e/' || local_id as node, name, type, 'e' || ordinal as owner
from archive_entity
union all
select document, 'v/' || idx, coalesce(literal, dating),
       case when literal is null then 'Datering' else 'Waarde' end, 'f' || idx
from archive_fact where target is null;

create view archive_edge as
select document, idx, 'e/' || subject as origin,
       coalesce('e/' || target, 'v/' || idx) as destination, predicate, dating, confidence
from archive_fact;
