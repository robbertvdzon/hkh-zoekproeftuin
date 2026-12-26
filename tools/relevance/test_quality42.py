import unittest
from quality42 import merge, metrics
from quality39 import METHODS


class QueryComparisonTest(unittest.TestCase):
    def test_shared_hit_scores_twice_and_ties_use_document_id(self):
        self.assertEqual([4,1,2], merge([2,4],[1,4]))
        self.assertEqual([2,4], merge([2,4],[]))

    def test_filter_and_final_selection_are_distinct(self):
        ranks = {k:[5,9] for k in METHODS}
        rows = [dict(n=1,target=9,ranks=[ranks],choices=[[5,9]]),
                dict(n=2,target=None,ranks=[ranks],choices=[[5]])]
        answers = {(1,9):dict(label='context'), (1,5):dict(label='direct'), (2,5):dict(label='direct')}
        score = metrics(rows,answers,{(1,5):'direct',(2,5):'nee'},0)
        self.assertEqual([0,1,1],score['routes']['combined'])
        self.assertEqual(1,score['passed'])
        self.assertEqual(0,score['found'])
        self.assertEqual(1,score['direct'])
        self.assertEqual(1,score['control'])
        self.assertEqual(1,score['nee'])
