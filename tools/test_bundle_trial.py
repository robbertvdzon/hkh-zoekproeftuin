import unittest
from unittest.mock import patch
from tempfile import TemporaryDirectory
from pathlib import Path
import bundle_trial as b


class Bundles(unittest.TestCase):
    def test_limit_by_size_or_count_without_truncating(self):
        lengths = {1: 12000, 2: 8000, 3: 300, 4: 350, 5: 29000}
        self.assertEqual([[1], [2, 3], [4], [5]], list(b.groups(list(lengths), 2, lengths)))

    def test_bad_quality_excluded_even_if_cheaper(self):
        refs = {1: [20000, 800, 20000, 2, ["Molen"], "Molen", "Molen in het dorp"]}
        item = dict(id=1, claims=2, complete=2, entities=["Molen"], summary="Molen", compressed="Molen in het dorp")
        result = dict(accepted=[item], inputTokens=5000, outputTokens=800, durationMs=17000)
        good = b.evaluate(5, refs, [result])
        self.assertEqual(good, b.select([good, dict(good, relativeCost=.1, names=.2)]))
        result["accepted"] = []
        bad = b.evaluate(10, refs, [result])
        self.assertGreater(bad["relativeCost"], 1)
        self.assertIsNone(b.select([bad]))

    def test_do_not_write_before_both_collections_complete(self):
        with patch.object(b, "guard"), patch.object(b.archive.audit, "get", return_value={
                "state":"IDLE", "collections":{"archief":{"processed":2,"total":3},
                                               "artikelen":{"processed":4,"total":4}}}), \
                patch.object(b, "process") as process:
            with self.assertRaises(RuntimeError):
                b.run()
            process.assert_not_called()

    def test_reserve_blocks_even_first_request(self):
        with TemporaryDirectory() as folder, patch.object(b, "ROOT", Path(folder)), \
                patch.object(b.archive, "ROOT", Path(folder)), patch.object(b.archive, "limits",
                return_value=[{"usedPercent":95}]), patch.object(b, "request") as request:
            with self.assertRaises(SystemExit):
                b.run_calls([[2,3]], False, Path(folder))
            request.assert_not_called()

    def test_short_strategy_keeps_long_records_separate(self):
        plan = {"size": 5, "maxLength": 500}
        self.assertEqual([[2, 4], [1], [3]], list(b.planned_groups(
            [1, 2, 3, 4], {1:1200, 2:110, 3:520, 4:499}, plan)))

    def test_pilot_cannot_dispatch_new_records(self):
        with patch.object(b, "WORKERS", 7), patch.object(b, "guard"), \
                patch.object(b, "available", return_value=[]), patch.object(b, "experiment", return_value=None), \
                patch.object(b, "process") as process:
            b.pilot()
            process.assert_not_called()
