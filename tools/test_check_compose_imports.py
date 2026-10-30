#!/usr/bin/env python3
"""Regressions du detecteur de symboles non importes.

Les deux premiers cas reproduisent litteralement les deux defauts qui ont
traverse un gate vert et n'ont ete vus que par le build signe (cycles 0.35 et
0.36). Les suivants fixent les formes que le detecteur doit laisser passer,
parce que chacune produisait un faux positif pendant sa mise au point.
"""

import unittest

import check_compose_imports as checker
from check_compose_imports import (
    find_import_requiring_use,
    internal_import_verdict,
    strip_comments_and_strings,
)


class FindImportRequiringUse(unittest.TestCase):
    def test_flags_extension_called_on_capitalised_receiver(self):
        """Cycle 0.35, SettingsScreen.kt : `Unresolved reference 'padding'`."""
        code = "Text(label, modifier = Modifier.padding(horizontal = 12.dp))"
        self.assertIsNotNone(find_import_requiring_use(code, "padding"))

    def test_flags_top_level_call_without_receiver(self):
        """Cycle 0.36, RawModelSmokeTestScreen.kt : `Unresolved reference 'rememberSaveable'`."""
        code = "var prompt by rememberSaveable { mutableStateOf(\"\") }"
        self.assertIsNotNone(find_import_requiring_use(code, "rememberSaveable"))

    def test_ignores_fully_qualified_name(self):
        code = "kotlinx.coroutines.withTimeout(28_000L) { remoteClient.interpret(s, r) }"
        self.assertIsNone(find_import_requiring_use(code, "withTimeout"))

    def test_ignores_member_call_on_local_variable(self):
        code = "val tail = points.drop(1)"
        self.assertIsNone(find_import_requiring_use(code, "drop"))

    def test_ignores_property_access_without_call(self):
        code = "val count = activities.size"
        self.assertIsNone(find_import_requiring_use(code, "size"))

    def test_flags_trailing_lambda_form(self):
        code = "LaunchedEffect(Unit) { load() }"
        self.assertIsNotNone(find_import_requiring_use(code, "LaunchedEffect"))


class StripCommentsAndStrings(unittest.TestCase):
    def test_mention_in_a_comment_is_not_a_use(self):
        code = strip_comments_and_strings("// pense a Modifier.padding(8.dp) ici\nval a = 1")
        self.assertIsNone(find_import_requiring_use(code, "padding"))

    def test_mention_in_a_user_facing_string_is_not_a_use(self):
        code = strip_comments_and_strings('val message = "appelle rememberSaveable(x)"')
        self.assertIsNone(find_import_requiring_use(code, "rememberSaveable"))

    def test_block_comment_is_removed(self):
        code = strip_comments_and_strings("/* Modifier.padding(4.dp) */\nval a = 1")
        self.assertIsNone(find_import_requiring_use(code, "padding"))

    def test_code_after_a_comment_is_still_seen(self):
        code = strip_comments_and_strings("// note\nColumn { Text(\"x\") }")
        self.assertIsNotNone(find_import_requiring_use(code, "Column"))


class ExplicitSerializerMembers(unittest.TestCase):
    def test_explicit_serializer_members_need_no_extension_import(self):
        for name in ("decodeFromString", "encodeToString"):
            code = f"Json.{name}(HealthArchiveTicket.serializer(), value)"
            self.assertIsNone(find_import_requiring_use(code, name, serializer_receivers={"Json"}))

    def test_one_argument_extensions_are_still_reported(self):
        for name in ("decodeFromString", "encodeToString"):
            self.assertIsNotNone(find_import_requiring_use(f"Json.{name}(value)", name, serializer_receivers={"Json"}))

    def test_alias_and_unrelated_receiver_are_distinguished(self):
        code = "Wire.decodeFromString(Ticket.serializer(), value)"
        self.assertIsNone(find_import_requiring_use(code, "decodeFromString", serializer_receivers={"Wire"}))
        self.assertIsNotNone(find_import_requiring_use(code, "decodeFromString", serializer_receivers={"Json"}))

    def test_a_later_missing_extension_is_not_hidden_by_an_earlier_member(self):
        code = "Json.decodeFromString(Ticket.serializer(), value); Json.decodeFromString(other)"
        self.assertIsNotNone(find_import_requiring_use(code, "decodeFromString", serializer_receivers={"Json"}))

    def test_explicit_gesture_receiver_does_not_excuse_an_unqualified_coroutine_call(self):
        self.assertIsNone(find_import_requiring_use("this.withTimeoutOrNull(20) { work() }", "withTimeoutOrNull"))
        self.assertIsNotNone(find_import_requiring_use("withTimeoutOrNull(20) { work() }", "withTimeoutOrNull"))


class InternalImportVerdict(unittest.TestCase):
    """Cycle 0.37, ProgramsHubScreen.kt : `Unresolved reference 'Snapshot'`.

    Le nom existait bien dans le projet — dans un autre paquet. Une premiere
    version de ce controle, qui ne verifiait que le nom, laissait donc passer
    exactement le defaut qu'elle visait.
    """

    packages = {
        "Snapshot": {"com.programmesport.adaptive"},
        "TrainingPrograms": {"com.programmesport"},
    }

    def test_the_right_name_in_the_wrong_package_does_not_resolve(self):
        resolved, known = internal_import_verdict("com.programmesport.Snapshot", self.packages)
        self.assertFalse(resolved)
        self.assertEqual(["com.programmesport.adaptive"], known)

    def test_the_right_name_in_the_right_package_resolves(self):
        resolved, _ = internal_import_verdict("com.programmesport.adaptive.Snapshot", self.packages)
        self.assertTrue(resolved)

    def test_an_unknown_name_is_reported_with_no_candidate_package(self):
        resolved, known = internal_import_verdict("com.programmesport.Inexistant", self.packages)
        self.assertFalse(resolved)
        self.assertEqual([], known)

    def test_a_nested_member_import_is_out_of_scope_rather_than_wrongly_flagged(self):
        resolved, _ = internal_import_verdict("com.programmesport.AssistantIntent.PainReport", self.packages)
        self.assertTrue(resolved)

    def test_imports_outside_the_project_are_not_judged_here(self):
        resolved, _ = internal_import_verdict("androidx.compose.material3.Text", self.packages)
        self.assertTrue(resolved)


if __name__ == "__main__":
    unittest.main()


class ExtensionOnlyPackagesTest(unittest.TestCase):
    """Le defaut reel du cycle 0.39, reproduit tel quel.

    `compose.onAllNodesWithTag(...)` dans un fichier de test neuf : le controle l'ignorait
    parce que le recepteur est en minuscule, donc lu comme un appel de membre. Ces symboles
    sont pourtant des extensions, et c'est la forme normale de tous les parcours du depot.
    Deux occurrences ont traverse le controle et coute un tour de CI de sept minutes.
    """

    def test_a_lowercase_receiver_still_needs_the_import_for_an_extension_only_package(self) -> None:
        code = 'compose.onAllNodesWithTag("measure-action-delete").fetchSemanticsNodes()'
        self.assertIsNone(checker.find_import_requiring_use(code, "onAllNodesWithTag"))
        self.assertIsNotNone(
            checker.find_import_requiring_use(code, "onAllNodesWithTag", extension_only=True)
        )

    def test_an_ordinary_member_call_is_still_ignored(self) -> None:
        """Sans quoi le controle signalerait chaque appel de methode du projet."""
        code = "points.drop(1)"
        self.assertIsNone(checker.find_import_requiring_use(code, "drop"))

    def test_junit_assertions_are_watched(self) -> None:
        """`assertFalse` manquant a coute le meme tour de CI."""
        self.assertTrue("org.junit.Assert.assertFalse".startswith(checker.WATCHED_PREFIXES))

    def test_compose_test_is_the_only_extension_only_package(self) -> None:
        """Elargir cet ensemble a un paquet contenant des membres produirait du bruit."""
        self.assertEqual(("androidx.compose.ui.test.",), checker.EXTENSION_ONLY_PREFIXES)
