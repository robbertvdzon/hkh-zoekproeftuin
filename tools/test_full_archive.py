import unittest
from full_archive import forecast


class BudgetTest(unittest.TestCase):
    def test_wait_for_measurable_difference(self):
        old = [{"processed": 100, "used": 25, "reset": 1000}]
        self.assertIsNone(forecast({"usedPercent": 26, "resetsAt": 1000}, 400, 900, old))
        self.assertIsNone(forecast({"usedPercent": 30, "resetsAt": 5000}, 400, 900, old))

    def test_same_week_with_rounding_in_reset_time(self):
        old = [{"processed": 100, "used": 25, "reset": 1000}]
        window = {"usedPercent": 30, "resetsAt": 999}
        self.assertTrue(forecast(window, 300, 500, old)["fits"])
        self.assertFalse(forecast(window, 300, 5000, old)["fits"])


class ReaderTest(unittest.TestCase):
    def test_expired_experiment_reverts_to_seven(self):
        from full_archive import reader_count
        from pathlib import Path
        from tempfile import TemporaryDirectory
        with TemporaryDirectory() as folder:
            path = Path(folder) / "readers.json"
            self.assertEqual(7, reader_count(path))
            path.write_text('{"readers":14}')
            self.assertEqual(14, reader_count(path))
            path.write_text('{"readers":14,"until":1}')
            self.assertEqual(7, reader_count(path))
            path.write_text('{"readers":21}')
            with self.assertRaises(ValueError):
                reader_count(path)


class ReserveTest(unittest.TestCase):
    def test_limit_during_group_stops_once_and_blocks_restart(self):
        import full_archive as archive
        from pathlib import Path
        from tempfile import TemporaryDirectory
        from unittest.mock import patch
        running = {"state": "RUNNING"}
        with TemporaryDirectory() as folder, patch.object(archive, "ROOT", Path(folder)), \
                patch.object(archive.audit, "get", side_effect=[running]*3 + [{"state": "PAUSED"}]), \
                patch.object(archive.time, "sleep"), patch.object(archive, "post") as post, \
                patch.object(archive, "limits", side_effect=[
                    [{"usedPercent": 59}], [{"usedPercent": 10}, {"usedPercent": 60}]
                ]):
            archive.wait_for_group()
            post.assert_called_once_with("readings/pause")
            self.assertTrue((Path(folder) / "pause").exists())


class CollectionTest(unittest.TestCase):
    def test_only_remaining_articles_then_stop(self):
        import full_archive as archive
        from pathlib import Path
        from tempfile import TemporaryDirectory
        from unittest.mock import patch

        def status(count):
            return dict(state="PAUSED", processed=20+count, total=100, issue=None, failed=0,
                        collections={"artikelen": dict(processed=count, total=5)}), [{"usedPercent": 50}]

        with TemporaryDirectory() as folder, patch.object(archive, "ROOT", Path(folder)), \
                patch.object(archive, "verify"), patch.object(archive, "wait_for_group", return_value=status(5)[0]), \
                patch.object(archive, "status", side_effect=[status(3), status(5)]), \
                patch.object(archive.audit, "rows", return_value=iter([23])), patch.object(archive, "post") as post:
            (Path(folder) / "collection").write_text("artikelen")
            archive.run()
            post.assert_called_once_with("readings?limit=2&readers=7&collection=artikelen")

    def test_order_and_budget_between_collections(self):
        import full_archive as archive
        from pathlib import Path
        from tempfile import TemporaryDirectory
        from unittest.mock import patch, call

        def state(articles, records):
            return dict(state="PAUSED", processed=articles+records, total=100, issue=None, failed=0,
                        collections={"artikelen": dict(processed=articles, total=5),
                                     "archief": dict(processed=records, total=10),
                                     "beeldbank": dict(processed=0, total=85)})

        first, second, last = state(4, 7), state(5, 7), state(5, 10)
        for used in (50, 60):
            samples = [(first, [{"usedPercent": 50}]), (second, [{"usedPercent": used}]),
                       (last, [{"usedPercent": 60}])]
            with self.subTest(used=used), TemporaryDirectory() as folder, \
                    patch.object(archive, "ROOT", Path(folder)), patch.object(archive, "verify"), \
                    patch.object(archive, "wait_for_group", side_effect=[first, second, second, last, last]), \
                    patch.object(archive, "status", side_effect=samples), \
                    patch.object(archive.audit, "rows", side_effect=[iter([11]), iter([12])]), \
                    patch.object(archive, "post") as post:
                (Path(folder) / "collection").write_text("artikelen\narchief\n")
                archive.run()
                expected = [call("readings?limit=1&readers=7&collection=artikelen")]
                if used < 60:
                    expected.append(call("readings?limit=3&readers=7&collection=archief"))
                self.assertEqual(expected, post.call_args_list)
