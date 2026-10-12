#!/usr/bin/env python3
"""Tests de check_cloud_activation."""
from __future__ import annotations

import unittest

import check_cloud_activation as checker


class CloudActivationTest(unittest.TestCase):
    def test_the_repository_as_shipped_activates_no_cloud_relay(self) -> None:
        self.assertEqual([], checker.production_calls())

    def test_the_call_pattern_matches_a_real_activation(self) -> None:
        self.assertTrue(checker.CALL.search('gateway.configureCloud(until, 5, 1_000_000, setOf(url))'))
        self.assertTrue(checker.CALL.search('    configureCloud(0, 0, 0, emptySet())'))

    def test_the_declaration_is_not_mistaken_for_a_call(self) -> None:
        line = "@Synchronized fun configureCloud(until: Long, requests: Int) {"
        self.assertTrue(checker.DECLARATION.search(line))

    def test_a_similarly_named_symbol_is_not_matched(self) -> None:
        self.assertIsNone(checker.CALL.search("reconfigureCloudLater(state)"))


if __name__ == "__main__":
    unittest.main()
