import unittest
from quality41 import combine, compare, sample


class ModelComparisonTest(unittest.TestCase):
    def test_same_sample_with_four_per_group(self):
        self.assertEqual(len(sample()), 20)
        self.assertEqual([sum(20*k<n<=20*k+20 for n in sample()) for k in range(5)], [4]*5)

    def test_a_failed_attempt_costs_money_and_time(self):
        calls = [dict(cost=.01,estimated=True,ms=12),
                 dict(cost=.02,ms=100,valid=True,text='{"label":"direct","quotes":["rood"]}')]
        result = combine(calls,'blauw')
        self.assertEqual('nee',result['literal'])
        self.assertEqual('direct',result['label'])
        self.assertEqual(112,result['ms'])
        self.assertAlmostEqual(.03,result['cost'])
        self.assertAlmostEqual(.01,result['estimated'])

    def test_multiple_false_hits_count_as_one_control_question(self):
        result = combine([dict(valid=True,text='{"label":"direct","quotes":["brug"]}')],'brug')
        rows = [dict(id=0, target=None, choices={'union':[1,2]})]
        score = compare(rows, {(1,1):result,(1,2):result}, {(1,1):'nee',(1,2):'nee'}, 'label')
        self.assertEqual((score['wrong'],score['falseQuestions']),(2,1))


if __name__ == '__main__':
    unittest.main()
