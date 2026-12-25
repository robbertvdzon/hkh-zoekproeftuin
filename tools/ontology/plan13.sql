-- Voer op proef 12 uit. De uitvoer bevat lokale bronsleutels.
select json_build_object(
    'collectionRules',true, 'flatList',true, 'batchReview',true,
    'budgetUsd',:budget, 'size',350, 'interval',350,
    'replayIds',json_agg(source_id order by position))
from ontology_queue where completed having count(*)=350;
