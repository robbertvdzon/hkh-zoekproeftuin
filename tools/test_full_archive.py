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
