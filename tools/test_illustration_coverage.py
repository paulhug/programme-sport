import copy
import unittest
from check_illustration_coverage import audit


class IllustrationCoverageTest(unittest.TestCase):
    def setUp(self):
        self.historical = {"version": "snapshot", "entries": {"reviewed": {"show": "AUTHORED"}}}
        self.catalogue = {"exercises": [{"id": "reviewed"}, {"id": "new"}]}
        self.declarations = {"historicalVersion": "snapshot", "entries": {
            "new": {"reasonFr": "Aucune image admise", "catalogueReference": "fixture"}}}

    def check(self, declarations=None, historical=None, catalogue=None):
        return audit(historical or self.historical, catalogue or self.catalogue,
                     self.declarations if declarations is None else declarations)

    def test_explicit_addition_never_changes_history(self):
        before = copy.deepcopy(self.historical)
        self.assertEqual([], self.check())
        self.assertEqual(before, self.historical)

    def test_missing_declaration_is_an_error(self):
        self.declarations["entries"].clear()
        self.assertTrue(any("new" in issue for issue in self.check()))

    def test_missing_historical_entry_is_an_error(self):
        self.historical["entries"].clear()
        self.assertTrue(any("reviewed" in issue for issue in self.check()))

    def test_duplicate_declaration_cannot_override_review(self):
        self.declarations["entries"]["reviewed"] = copy.deepcopy(self.declarations["entries"]["new"])
        self.assertTrue(any("superposée" in issue for issue in self.check()))

    def test_a_fake_admission_or_review_date_is_rejected(self):
        for field in ("show", "reviewed", "verdict047"):
            changed = copy.deepcopy(self.declarations)
            changed["entries"]["new"][field] = "AUTHORED"
            self.assertTrue(any("verdict graphique" in issue for issue in self.check(changed)))

    def test_blank_reason_and_missing_reference_are_rejected(self):
        for field in ("reasonFr", "catalogueReference"):
            changed = copy.deepcopy(self.declarations)
            changed["entries"]["new"][field] = " "
            self.assertTrue(any("justification" in issue for issue in self.check(changed)))

    def test_orphan_declaration_and_wrong_snapshot_are_rejected(self):
        self.catalogue["exercises"].pop()
        self.assertTrue(any("absente du catalogue" in issue for issue in self.check()))
        self.declarations["historicalVersion"] = "different"
        self.assertTrue(any("snapshot" in issue for issue in self.check()))


if __name__ == "__main__":
    unittest.main()
