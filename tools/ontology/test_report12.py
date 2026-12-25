import unittest
from report12 import estimate


class EstimateTest(unittest.TestCase):
    def test_collection_weights_and_last_partial_review(self):
        # De tweede collectie gebruikt uitsluitend vaste velden.
        sample = dict(collections=[
            dict(collection='a', n=50, cost=1000000, ms=3600000),
            dict(collection='b', n=50, cost=0, ms=0)],
            usage=[dict(model='astra', cost=400000, ms=360000),
                   dict(model='terra', cost=1000000, ms=3600000)],
            batches=[{}] * 14, elapsedMs=3960000)
        self.assertEqual(dict(n=350, hours=2.1, usd=2.4), estimate(sample, {'a':100,'b':250}))
        self.assertEqual(2.43, estimate(sample, {'a':100,'b':251})['usd'])


if __name__ == '__main__':
    unittest.main()
