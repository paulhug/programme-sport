#!/usr/bin/env python3
"""Tests de check_journal_kinds, dont le defaut reel de la beta 0.38 qui l'a motive."""
from __future__ import annotations

import unittest

import check_journal_kinds as checker


JOURNAL = '''
object Journal {
    val kinds =
        setOf(
            "activity",
            "goal",
            // un commentaire ne declare rien : "piege"
            "settings",
        )
'''


class JournalKindsTest(unittest.TestCase):
    def test_the_real_defect_is_reported(self) -> None:
        """Le compte rendu de synchronisation de la 0.38, reproduit tel quel.

        `AppModel.recordSyncRun` ecrivait « sync_run » ; `Journal.kinds` ne le declarait pas.
        `append` jetait, l'exception remontait le `scope.launch` du Centre de synchronisation,
        et Android fermait l'application a chaque « Verifier maintenant ».
        """
        sources = {
            "app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt": '''
    internal suspend fun recordSyncRun(entry: SyncRun) {
        repo.put("sync_run", entry.connectorId, Codec.json.encodeToString(entry), entry.at)
    }
''',
        }
        problems = checker.problems_in(checker.declared_kinds(JOURNAL), checker.written_kinds(sources))
        self.assertEqual(1, len(problems), problems)
        self.assertIn("sync_run", problems[0])

    def test_declared_kinds_ignores_commented_literals(self) -> None:
        self.assertEqual({"activity", "goal", "settings"}, checker.declared_kinds(JOURNAL))

    def test_a_declared_kind_passes(self) -> None:
        sources = {"engine-core/src/main/kotlin/com/programmesport/X.kt": 'repo.put("goal", id, payload)'}
        self.assertEqual([], checker.problems_in(checker.declared_kinds(JOURNAL), checker.written_kinds(sources)))

    def test_string_builders_and_json_objects_are_not_journal_writes(self) -> None:
        """L'angle mort a eviter, constate au premier jet : sans cette restriction le controle
        signalait vingt faux positifs — `StringBuilder.append("notes")`, `put("rpe", ...)` d'un
        objet JSON — et un controle qui crie a tort n'est plus lu."""
        sources = {
            "engine-core/src/main/kotlin/com/programmesport/AssistantOrchestrator.kt":
                'builder.append("zone"); obj.put("revision", 3); line.append("data")',
            "app-ui/src/main/kotlin/com/programmesport/adaptive/Forms.kt": 'fields.put("rpe", value)',
        }
        self.assertEqual([], checker.problems_in(checker.declared_kinds(JOURNAL), checker.written_kinds(sources)))

    def test_the_store_own_append_is_read(self) -> None:
        """Dans LocalStore.kt, `append(` sans receveur EST l'ecriture au journal."""
        sources = {checker.STORE: 'val entry = append("mystere", entity, payload, at)'}
        problems = checker.problems_in(checker.declared_kinds(JOURNAL), checker.written_kinds(sources))
        self.assertEqual(1, len(problems), problems)
        self.assertIn("mystere", problems[0])

    def test_the_repository_as_shipped_is_consistent(self) -> None:
        """Le depot reel, pas un cas construit : ce test echoue si un cycle futur ecrit un
        `kind` sans le declarer."""
        declared = checker.declared_kinds(checker.JOURNAL.read_text(encoding="utf-8"))
        self.assertEqual([], checker.problems_in(declared, checker.written_kinds(checker.sources())))


if __name__ == "__main__":
    unittest.main()
