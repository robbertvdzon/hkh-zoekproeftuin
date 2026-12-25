-- Behoud de sleutel. Terra kan specifiekere soorten voorstellen zodra er bewijs is.
update ontology_type
set name = 'Water', definition = 'Een herkenbaar water in het landschap, stilstaand of stromend.'
where id = 16 and name = 'Waterloop';
