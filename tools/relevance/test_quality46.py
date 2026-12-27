import unittest
from quality44 import selections
from quality46 import answer, supported


class TestArchive(unittest.TestCase):
    def test_duplicates_and_empty_routes(self):
        ranks = dict(exact=[2,4,5,6], fuzzy=[1,4], graph=[], vector=[4])
        self.assertEqual([[2], [2], [2,1], [2,4,5,1]], selections([2], ranks))

    def test_quote_requires_right_source_and_one_field(self):
        item = answer('{"status":"deels","zinnen":[{"tekst":"A B","bewijs":[{"id":2,"citaat":"A B"}]}]}')
        self.assertFalse(supported(item, {1:{'title':'A B'},2:{'title':'A ', 'ocr':'B'}}))
        self.assertTrue(supported(item, {2:{'ocr':'X A B'}}))

    def test_abstention_is_not_evidence(self):
        self.assertFalse(supported(answer('{"status":"onbekend","zinnen":[]}'), {}))
        with self.assertRaises(ValueError):
            answer('{"status":"volledig","zinnen":[]}')

    def test_fragment_round_trip_and_wrong_id(self):
        from quality46 import sections, resolve
        text = 'Jan las de krant.\n' * 40
        parts = sections({'ocr':text})
        self.assertEqual(text, ''.join(parts.values()))
        reply = '{"status":"deels","zinnen":[{"tekst":"Jan las.","bewijs":[{"id":2,"fragment":"ocr_0"}]}]}'
        self.assertTrue(supported(resolve(reply,{2:parts}), {2:{'ocr':text}}))
        with self.assertRaises(KeyError):
            resolve(reply,{1:parts})
