-- Behoud alle ID's en bronkoppelingen. Hang elk subtype rechtstreeks onder de wortel.
with recursive tree(id, root) as (
    select id, id from ontology_type where parent is null
    union all
    select child.id, tree.root from ontology_type child join tree on child.parent = tree.id
)
update ontology_type t set parent = tree.root
from tree where t.id = tree.id and t.parent <> tree.root;

-- Ook handmatige wijzigingen mogen een hoofdtype met kinderen niet onder een ander type hangen.
alter table ontology_type
    add column is_root boolean generated always as (parent is null) stored,
    add column requires_root boolean generated always as (true) stored,
    add constraint ontology_root_key unique (id, is_root),
    add constraint ontology_parent_is_root foreign key (parent, requires_root)
        references ontology_type(id, is_root);
