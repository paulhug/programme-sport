#!/usr/bin/env python3
"""Regressions du controle « un champ chiffre declare son clavier ».

Les cas reproduisent le defaut reel du cycle 0.40 : la moitie des champs
numeriques de l'application laissaient le `keyboardType` par defaut, c'est-a-dire
un clavier AZERTY complet pour taper « 12 ». Le motif existait deja ailleurs
(`EquipmentLoadField`, `DecimalField`, `ExerciseGoalForm`), donc ce n'etait pas
une decision : c'etait une inconstance.
"""

import pathlib
import tempfile
import unittest

from check_field_keyboards import QUANTITY, call_text, findings_for, first_string, main


class Labels(unittest.TestCase):
    def test_units_are_recognised(self):
        for label in [
            "Repos entre séries en secondes",
            "Distance effectuée en mètres",
            "Charge portée en kg · facultatif",
            "Durée en minutes · facultatif",
            "Dénivelé positif relevé · mètres · facultatif",
            "Fréquence cardiaque maximale relevée · bpm · facultative",
            "Distance souhaitée (km)",
            "Vitesse prévue (km/h)",
            "Nombre de séries",
            "Répétitions par côté",
            "RPE · facultatif (0–10)",
        ]:
            self.assertTrue(QUANTITY.search(label), label)

    def test_free_text_is_not_flagged(self):
        for label in [
            "Rechercher un test",
            "Nom de la séance",
            "Nom de l’objectif",
            "Météo · facultative",
            "Conditions à reproduire",
            "Date et heure locales",
            "Motif de la correction",
            "Mes objectifs en une phrase",
            "Que cherchez-vous ?",
        ]:
            self.assertIsNone(QUANTITY.search(label), label)


class Calls(unittest.TestCase):
    def test_a_balanced_call_includes_its_lambda(self):
        source = 'Field(\n  "Repos en secondes",\n  rest,\n  { rest = it },\n)\nval x = 1\n'
        call = call_text(source, source.index("("))
        self.assertIn("rest = it", call)
        self.assertNotIn("val x", call)

    def test_the_label_is_the_first_literal(self):
        self.assertEqual(
            "Repos en secondes",
            first_string('Field(\n  "Repos en secondes",\n  rest,\n  { rest = it },\n)'),
        )


class Detection(unittest.TestCase):
    def test_the_real_defect_is_reported(self):
        source = 'Field("Repos entre séries en secondes", rest, { rest = it })\n'
        self.assertEqual([(1, "Repos entre séries en secondes")], findings_for("x.kt", source))

    def test_a_declared_keyboard_clears_it(self):
        source = (
            'Field("Repos entre séries en secondes", rest, { rest = it },\n'
            "    keyboardType = KeyboardType.Number)\n"
        )
        self.assertEqual([], findings_for("x.kt", source))

    def test_any_declaration_counts_including_text(self):
        """Le controle exige une DECISION, pas une valeur.

        Une latitude porte bien une grandeur, mais un signe moins est
        indispensable et aucun clavier numerique de Compose ne l'offre de facon
        fiable. Imposer `Number` aurait casse la saisie d'une longitude negative
        ou reclame une liste d'exceptions — et une liste d'exceptions pourrit,
        alors qu'une decision ecrite dans le code se relit.
        """
        source = (
            'Field("Latitude du départ · degrés", lat, { lat = it },\n'
            "    keyboardType = KeyboardType.Text)\n"
        )
        self.assertEqual([], findings_for("x.kt", source))

    def test_a_multiline_call_whose_keyboard_comes_last_is_not_flagged(self):
        """Le faux positif que ce controle devait eviter, et qu'un grep ligne a
        ligne produisait : trois champs du planificateur de parcours declaraient
        deja leur clavier, plusieurs lignes plus bas que leur libelle."""
        source = (
            'Field(\n'
            '    "Distance souhaitée (km)",\n'
            "    kilometres,\n"
            "    {\n        kilometres = it\n        invalidate()\n    },\n"
            '    "Ex. : 15",\n'
            "    keyboardType = KeyboardType.Decimal,\n"
            ")\n"
        )
        self.assertEqual([], findings_for("x.kt", source))

    def test_the_definition_is_not_a_call(self):
        source = (
            "fun Field(\n"
            "    label: String,\n"
            "    keyboardType: KeyboardType = KeyboardType.Text,\n"
            ") {\n}\n"
        )
        self.assertEqual([], findings_for("x.kt", source))

    def test_the_real_repository_is_clean(self):
        self.assertEqual(0, main())


if __name__ == "__main__":
    unittest.main()
