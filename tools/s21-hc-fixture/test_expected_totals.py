"""Host oracle checks: counts, unit conversion, calendar boundaries and DST, no Android."""
import importlib.util
from pathlib import Path
import unittest
from datetime import datetime, timezone
from decimal import Decimal

spec = importlib.util.spec_from_file_location("fixture_expected_totals", Path(__file__).with_name("expected-totals.py"))
oracle = importlib.util.module_from_spec(spec)
spec.loader.exec_module(oracle)

def epoch(iso):
    return int(datetime.fromisoformat(iso).replace(tzinfo=timezone.utc).timestamp())

def day(output, name):
    return next(row for row in output["days"] if row["day"] == name)

def value(row, kind):
    return Decimal(row["values"][kind]["value"])

class FixtureExpectedTotalsTest(unittest.TestCase):
    def test_pilot_and_year_counts_cover_exact_durations_without_counting_weights_as_intervals(self):
        end = epoch("2026-11-09T12:00:00")
        pilot = oracle.expected_totals(end, "UTC", "pilot")
        year = oracle.expected_totals(end, "UTC", "year")
        self.assertEqual(5813, pilot["expected_records"])
        self.assertEqual(525653, year["expected_records"])
        self.assertEqual(53, year["weekly_weight_records"])
        self.assertEqual(525600, year["heart_rate_samples"])
        self.assertEqual(4*86400, sum(row["covered_seconds"] for row in pilot["days"]))
        self.assertEqual(365*86400, sum(row["covered_seconds"] for row in year["days"]))
        self.assertEqual(1152, sum(row["intervals_starting_on_day"] for row in pilot["days"]))
        self.assertEqual(105120, sum(row["intervals_starting_on_day"] for row in year["days"]))

    def test_night_current_day_converts_calories_to_kcal_and_remains_partial(self):
        output = oracle.expected_totals(epoch("2026-11-09T06:00:00"), "UTC", "pilot")
        current = day(output, "2026-11-09")
        self.assertEqual(21600, current["covered_seconds"])
        self.assertEqual(Decimal(0), value(current, "StepsRecord"))
        self.assertEqual(Decimal(0), value(current, "ActiveCaloriesBurnedRecord"))
        self.assertEqual(Decimal("374.4"), value(current, "TotalCaloriesBurnedRecord"))
        self.assertEqual("kcal", current["values"]["TotalCaloriesBurnedRecord"]["unit"])
        self.assertEqual("m", current["values"]["DistanceRecord"]["unit"])
        self.assertEqual(["2026-11-09", "2026-11-08", "2026-11-07", "2026-11-06"], output["reference_days"])

    def test_dst_days_have_real_23_and_25_hour_basal_contributions(self):
        cases = [("2026-03-31T12:00:00", "2026-03-29", 82800, "1435.2"),
                 ("2026-10-27T12:00:00", "2026-10-25", 90000, "1560.0")]
        for end, date, seconds, basal in cases:
            with self.subTest(date=date):
                output = oracle.expected_totals(epoch(end), "Europe/Paris", "pilot")
                row = day(output, date)
                self.assertEqual(seconds, row["calendar_day_seconds"])
                self.assertEqual(seconds, row["covered_seconds"])
                self.assertTrue(row["dst_day"])
                self.assertEqual(Decimal(basal), value(row, "TotalCaloriesBurnedRecord")-value(row, "ActiveCaloriesBurnedRecord"))
                self.assertEqual(value(row, "StepsRecord")*Decimal("0.72"), value(row, "DistanceRecord"))

    def test_exact_midnight_does_not_claim_records_in_new_current_day(self):
        output = oracle.expected_totals(epoch("2026-11-09T00:00:00"), "UTC", "pilot")
        self.assertFalse(day(output, "2026-11-09")["fixture_records_present"])
        self.assertEqual(0, day(output, "2026-11-09")["covered_seconds"])
        self.assertIn("NOT_GLOBAL", output["label"])
        with self.assertRaises(ValueError):
            oracle.expected_totals(epoch("2026-11-09T00:00:01"), "UTC", "pilot")

if __name__ == "__main__":
    unittest.main()
