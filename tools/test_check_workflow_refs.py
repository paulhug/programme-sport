#!/usr/bin/env python3
"""Regressions du controle des references par defaut.

Le premier cas reproduit litteralement le defaut qui a fait passer pour vertes,
pendant deux cycles, des validations portant sur un autre arbre.
"""

import unittest

from check_workflow_refs import offending_inputs


class OffendingInputs(unittest.TestCase):
    def test_flags_the_real_defect(self):
        """validate-cycle.yml, cycles 0.35 et 0.36."""
        text = (
            "on:\n"
            "  workflow_dispatch:\n"
            "    inputs:\n"
            "      source_ref:\n"
            "        description: Branche ou commit a valider\n"
            "        required: true\n"
            "        default: cycle/mega-beta-90\n"
        )
        self.assertEqual([("source_ref", 7, "cycle/mega-beta-90")], offending_inputs(text))

    def test_accepts_a_required_input_without_a_default(self):
        text = (
            "    inputs:\n"
            "      source_ref:\n"
            "        description: Branche, tag ou commit a valider\n"
            "        required: true\n"
        )
        self.assertEqual([], offending_inputs(text))

    def test_a_default_on_another_input_is_none_of_its_business(self):
        """`publish_release: default: false` est legitime et doit passer."""
        text = (
            "    inputs:\n"
            "      source_ref:\n"
            "        required: true\n"
            "      publish_release:\n"
            "        type: boolean\n"
            "        default: false\n"
        )
        self.assertEqual([], offending_inputs(text))

    def test_the_default_of_a_later_input_is_not_attributed_to_the_ref(self):
        """Sans suivi de l'indentation, le `default:` suivant serait impute a source_ref."""
        text = (
            "    inputs:\n"
            "      publish_release:\n"
            "        default: false\n"
            "      source_ref:\n"
            "        required: true\n"
            "      verbose:\n"
            "        default: true\n"
        )
        self.assertEqual([], offending_inputs(text))

    def test_a_commented_default_is_not_a_default(self):
        text = (
            "    inputs:\n"
            "      source_ref:\n"
            "        # default: cycle/mega-beta-90 — retire volontairement\n"
            "        required: true\n"
        )
        self.assertEqual([], offending_inputs(text))

    def test_other_ref_shaped_inputs_are_covered_too(self):
        text = "    inputs:\n      branch:\n        default: main\n"
        self.assertEqual([("branch", 3, "main")], offending_inputs(text))


if __name__ == "__main__":
    unittest.main()
