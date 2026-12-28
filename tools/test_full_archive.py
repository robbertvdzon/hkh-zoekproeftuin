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


class MonitorTest(unittest.TestCase):
    def test_passes_selection_and_stops_when_reserve_reached(self):
        import full_archive as archive
        from pathlib import Path
        from tempfile import TemporaryDirectory
        from unittest.mock import patch

        state = dict(state="PAUSED", processed=20, issue=None, failed=0)
        after = dict(state, processed=22)
        with TemporaryDirectory() as folder, patch.object(archive, "ROOT", Path(folder)), \
                patch.object(archive, "verify"), patch.object(archive, "wait_for_group", return_value=after), \
                patch.object(archive, "status", side_effect=[(state,[{"usedPercent":50}]),(after,[{"usedPercent":60}])]), \
                patch.object(archive.audit, "rows", return_value=iter([20])), \
                patch.object(archive, "post", return_value=dict(limit=2,retry=False)) as post:
            (Path(folder) / "collection").write_text("artikelen archief")
            archive.run()
            post.assert_called_once_with("readings/advance?readers=7&room=10&retried=false&selection=artikelen,archief")
            self.assertTrue((Path(folder) / "pause").exists())


class DailyTest(unittest.TestCase):
    def test_only_changed_exports_rebuild_and_resume(self):
        import full_archive as job
        from unittest.mock import patch
        from tempfile import TemporaryDirectory
        from pathlib import Path

        with TemporaryDirectory() as folder, patch.object(job, "ROOT", Path(folder)), \
                patch.object(job.audit, "get", return_value={"state": "DONE"}) as state, \
                patch.object(job, "limits", return_value=[{"usedPercent": 50}]), \
                patch.object(job, "post", return_value={"changed": 0}) as post, \
                patch.object(job, "run") as process:
            job.daily()
            process.assert_not_called()
            post.return_value = {"changed": 1}
            process.side_effect = RuntimeError("uitval")
            with self.assertRaises(RuntimeError):
                job.daily()
            self.assertTrue((job.ROOT / "daily-pending").exists())
            post.side_effect = [{"changed": 0}, {"indexed": 2, "documents": 2}]
            process.side_effect = None
            job.daily(vectors=True)
            self.assertEqual(2, process.call_count)
            post.assert_called_with("vector")
            self.assertFalse((job.ROOT / "daily-pending").exists())
            state.return_value = {"state": "PAUSED"}
            with self.assertRaises(RuntimeError):
                job.daily()
