import unittest

from evidence40 import decode, literal_label, verified_label


class EvidenceTest(unittest.TestCase):
    def test_requires_all_passages_in_the_supplied_text(self):
        result = decode('{"label":"direct","quotes":["De club","in mei"]}')
        self.assertEqual('direct', verified_label(result,'De club opende in mei.'))
        self.assertEqual('nee', verified_label(result,'De club opende in juni.'))

    def test_no_normalization_or_empty_quotes(self):
        for quotes in ([], [' '], ['club'], ['a']*4, ['a'*451]):
            self.assertEqual('nee', verified_label(dict(label='direct', quotes=quotes), 'Club '+'a'*451))

    def test_length_is_separate_from_literal_accuracy(self):
        quote = 'a'*451
        self.assertEqual('direct', literal_label(dict(label='direct', quotes=[quote]), quote))

    def test_context_is_never_promoted(self):
        self.assertEqual('context',verified_label(dict(label='context',quotes=['club']),'de club'))

    def test_invalid_format_is_not_a_valid_judgment(self):
        with self.assertRaises(ValueError):
            decode('{"label":"direct","quotes":"tekst"}')
