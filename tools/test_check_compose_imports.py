#!/usr/bin/env python3
"""Regressions du detecteur de symboles non importes.

Les deux premiers cas reproduisent litteralement les deux defauts qui ont
traverse un gate vert et n'ont ete vus que par le build signe (cycles 0.35 et
0.36). Les suivants fixent les formes que le detecteur doit laisser passer,
parce que chacune produisait un faux positif pendant sa mise au point.
"""

import unittest

from check_compose_imports import find_import_requiring_use, strip_comments_and_strings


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


if __name__ == "__main__":
    unittest.main()
