import unittest
from quality39 import ranks_without, selection


class QualityTest(unittest.TestCase):
    def test_removing_vector_changes_the_order(self):
        routes = dict(vector=[22], exact=[11], fuzzy=[], graph=[])
        self.assertEqual([22, 11], ranks_without(routes, None))
        self.assertEqual([11], ranks_without(routes, 'vector'))

    def test_control_counts_questions_and_extra_counts_documents(self):
        direct = dict(label='direct', ms=20, cost=0.01)
        rows = [dict(target=None, choices={'filter':[1, 2]}, labels={1:direct, 2:direct},
                     ms=100, vector={'ms':50}),
                dict(target=3, choices={'filter':[]}, labels={}, ms=100, vector={'ms':50})]
        result = selection(rows, 'filter')
        self.assertEqual(1, result['false'])
        self.assertEqual(2, result['extra'])
        self.assertEqual(0, result['direct'])
        self.assertEqual(170, result['medianMs'])


if __name__ == '__main__':
    unittest.main()
