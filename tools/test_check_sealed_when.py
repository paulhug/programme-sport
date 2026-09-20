#!/usr/bin/env python3
"""Regressions du detecteur de `when` non exhaustifs.

Le premier cas reproduit le defaut reel du cycle 0.37 : l'ajout d'une variante
a `AssistantIntent` a ete signale immediatement pour les deux `when`
d'engine-core, et seulement par le gate CI pour le troisieme, dans app-ui —
couche que le banc local ne compile pas.
"""

import unittest

from check_sealed_when import (
    ELSE_RE,
    IS_LABEL_RE,
    strip_comments_and_strings,
    when_blocks,
)


class WhenBlocks(unittest.TestCase):
    def test_extracts_a_balanced_block(self):
        code = "val label = when (intent) { is A -> f(1) ; is B -> g(2) }\nval x = 1"
        blocks = list(when_blocks(code))
        self.assertEqual(1, len(blocks))
        self.assertTrue(blocks[0][1].endswith("}"))
        self.assertNotIn("val x", blocks[0][1])

    def test_nested_braces_do_not_end_the_block_early(self):
        code = "when (x) { is A -> { if (y) { z() } } ; is B -> w() }"
        block = list(when_blocks(code))[0][1]
        self.assertIn("is B", block)

    def test_parentheses_in_the_subject_are_balanced(self):
        code = "when (f(g(h))) { is A -> 1 ; is B -> 2 }"
        blocks = list(when_blocks(code))
        self.assertEqual(1, len(blocks))
        self.assertIn("is A", blocks[0][1])

    def test_a_subjectless_when_is_not_a_hierarchy_cover(self):
        # `when { cond -> ... }` has no subject and no `is` labels to group.
        self.assertEqual([], list(when_blocks("when { a -> 1 }")))


class Labels(unittest.TestCase):
    def test_qualified_and_bare_labels_both_yield_the_simple_name(self):
        found = set(IS_LABEL_RE.findall("is AssistantIntent.PainReport -> x; is FreeGoal -> y"))
        self.assertEqual({"PainReport", "FreeGoal"}, found)

    def test_an_else_branch_is_detected(self):
        self.assertTrue(ELSE_RE.search("is A -> 1 else -> 2"))

    def test_a_word_ending_in_else_is_not_an_else_branch(self):
        self.assertIsNone(ELSE_RE.search("orelse -> 2"))


class Stripping(unittest.TestCase):
    def test_a_when_quoted_in_a_comment_is_not_scanned(self):
        code = strip_comments_and_strings("// when (x) { is A -> 1 }\nval a = 1")
        self.assertEqual([], list(when_blocks(code)))

    def test_a_brace_inside_a_string_does_not_unbalance_the_block(self):
        code = strip_comments_and_strings('when (x) { is A -> "}" ; is B -> 2 }')
        block = list(when_blocks(code))[0][1]
        self.assertIn("is B", block)


if __name__ == "__main__":
    unittest.main()
