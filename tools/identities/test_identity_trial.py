from unittest import TestCase
from score import score
from render import render


class TrialTest(TestCase):
    def test_links_are_unique_per_question(self):
        rows = [[1, [{"documentId": 1, "relatedDocumentIds": [1, 2, 2, 3]},
                     {"documentId": 2, "relatedDocumentIds": [3]}]]]
        self.assertEqual(score([{"ids": [3]}], rows, 2),
                         dict(direct=0, extra_questions=1, extra_pairs=1, newly_answered=1))
        self.assertEqual(score([{"ids": [1, 3]}], rows, 2)["newly_answered"], 0)

    def test_incomplete_measurement(self):
        with self.assertRaises(ValueError):
            score([{"ids": [2]}], [], 1)

    def test_source_cannot_close_script(self):
        self.assertNotIn("</script><script>", render([{"name": "</script><script>"}]))

    def test_last_slot_can_gain_and_lose_an_expected_source(self):
        from shortlist import evaluate
        before = [[0, [{"documentId": doc} for doc in range(10)]]] * 2
        cases = [{"ids": [10]}, {"ids": [9]}]
        self.assertEqual(evaluate(cases, before, {0: [10], 1: [10]}, 1),
                         dict(slots=2, gains=1, losses=1, successes=1))
        with self.assertRaises(ValueError):
            evaluate(cases, before, {0: [9]}, 1)

    def test_rank_rare_words_before_common_names(self):
        from shortlist import suggestions
        entities = [{"facts": [[1, "", "Lentekerk"]]}, {"facts": [[2, "", "Lentekerk Havenlaan"]]}, {"facts": [[3, "", "Park"]]}]
        links = [[0, i, "", [], [q]] for i, q in enumerate(["Lentekerk", "Havenlaan", "Onbekend"])]
        self.assertEqual(suggestions(entities, [{"question": "Lentekerk Havenlaan"}], links), {0: [1, 0]})
