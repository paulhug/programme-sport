#!/usr/bin/env python3
"""Tests de check_modal_routes, dont le defaut reel du cycle 0.37 qui l'a motive."""
from __future__ import annotations

import unittest

import check_modal_routes as checker


PREAMBLE = 'fun Root() {\n    var modal by rememberSaveable { mutableStateOf<String?>(null) }\n'


class ModalRoutesTest(unittest.TestCase):
    def test_the_real_defect_is_reported(self) -> None:
        """Le Centre de synchronisation du cycle 0.37, reproduit tel quel.

        Ses deux actions posaient une valeur qu'aucune branche ne traitait ; elles
        refermaient le centre sans rien ouvrir.
        """
        source = PREAMBLE + """
    SyncHubScreen(
        onOpenHealthConnect = { syncHubOpen = false; modal = "health-connect" },
        onOpenFileImport = { syncHubOpen = false; modal = "file-import" },
    )
    when (modal) {
        "pain" -> PainForm({ modal = null })
        "navigate" -> FeatureFinder({ modal = null })
    }
}
"""
        problems = checker.problems_in(source)
        self.assertEqual(2, len(problems), problems)
        self.assertTrue(any("health-connect" in p for p in problems), problems)
        self.assertTrue(any("file-import" in p for p in problems), problems)

    def test_a_routed_value_is_not_reported(self) -> None:
        source = PREAMBLE + """
    Button { modal = "pain" }
    when (modal) {
        "pain" -> PainForm({ modal = null })
    }
}
"""
        self.assertEqual([], checker.problems_in(source))

    def test_a_value_handled_by_a_comparison_elsewhere_is_not_reported(self) -> None:
        """`modal == "calibration"` traite la valeur sans branche : ce n'est pas un defaut."""
        source = PREAMBLE + """
    val label = if (modal == "calibration") "Retour aux reperes" else "Retour"
    Button { modal = "calibration" }
    when (modal) {
        "pain" -> PainForm({ modal = null })
    }
}
"""
        self.assertEqual([], checker.problems_in(source))

    def test_a_nested_when_does_not_lend_its_branches(self) -> None:
        """Le decoupage s'arrete a la fermeture du `when (modal)`, pas du fichier."""
        source = PREAMBLE + """
    Button { modal = "reset" }
    when (modal) {
        "pain" -> PainForm({ modal = null })
    }
    when (other) {
        "reset" -> Unit
    }
}
"""
        problems = checker.problems_in(source)
        self.assertEqual(1, len(problems), problems)
        self.assertIn("reset", problems[0])

    def test_a_branch_inside_a_multiline_body_is_still_read(self) -> None:
        source = PREAMBLE + """
    Button { modal = "body" }
    when (modal) {
        "pain" -> PainForm(
            dismiss = { modal = null },
        )
        "body" -> BodyOverview({ modal = null })
    }
}
"""
        self.assertEqual([], checker.problems_in(source))

    def test_a_missing_when_is_an_error_rather_than_a_silent_pass(self) -> None:
        with self.assertRaises(SystemExit):
            checker.routed_values("fun Root() { }")


if __name__ == "__main__":
    unittest.main()
