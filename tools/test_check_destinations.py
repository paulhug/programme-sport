"""Tests de check_destinations, y compris sur le defaut reel de l'historique."""

import importlib.util
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
SPEC = importlib.util.spec_from_file_location("check_destinations", ROOT / "tools/check_destinations.py")
CHECK = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CHECK)

ROUTING = '''
    val selectFeature: (String) -> Unit = { feature ->
        moreOpen = false
        when (feature) {
            "coach" -> coachOpen = true
            "settings" -> settingsOpen = true
            else -> vm.message.value = "Destination inconnue."
        }
    }
    val other: (String) -> Unit = { kind ->
        when (kind) {
            "pain" -> modal = "pain"
        }
    }
'''


class RoutedIdentifiers(unittest.TestCase):
    def test_reads_the_feature_branches(self):
        self.assertEqual({"coach", "settings"}, CHECK.routed_ids(ROUTING))

    def test_a_later_when_is_not_confused_with_the_routing_one(self):
        # Le `when (kind)` plus bas ne doit pas fournir de fausses destinations.
        self.assertNotIn("pain", CHECK.routed_ids(ROUTING))

    def test_an_else_branch_is_detected(self):
        self.assertTrue(CHECK.has_else_branch(ROUTING))

    def test_a_missing_else_branch_is_detected(self):
        self.assertFalse(CHECK.has_else_branch(ROUTING.replace(
            '            else -> vm.message.value = "Destination inconnue."\n', "")))


class DeclaredIdentifiers(unittest.TestCase):
    def test_reads_the_destination_list(self):
        declaration = '''
    val all: List<Destination> = listOf(
        Destination("coach", "Coach multisport", "Trajectoire"),
        Destination("goal-projects", "Programmes", "Regrouper"),
    )
'''
        self.assertEqual({"coach", "goal-projects"}, CHECK.declared_ids(declaration))


class TheRealRepository(unittest.TestCase):
    def test_the_current_tree_agrees_with_itself(self):
        declared = CHECK.declared_ids(CHECK.DECLARATION.read_text(encoding="utf-8"))
        routing = CHECK.ROUTING.read_text(encoding="utf-8")
        self.assertEqual(declared, CHECK.routed_ids(routing))
        self.assertTrue(CHECK.has_else_branch(routing))

    def test_settings_is_both_declared_and_routed(self):
        # Le defaut reel : sur l'arbre 0.36, « settings » etait route sans etre declare, donc
        # les Parametres etaient introuvables par le chercheur de fonctions.
        declared = CHECK.declared_ids(CHECK.DECLARATION.read_text(encoding="utf-8"))
        routed = CHECK.routed_ids(CHECK.ROUTING.read_text(encoding="utf-8"))
        self.assertIn("settings", declared)
        self.assertIn("settings", routed)


if __name__ == "__main__":
    unittest.main()
