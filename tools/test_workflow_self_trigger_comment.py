#!/usr/bin/env python3
"""Cas synthetiques issue_comment ; contrat de delegation #308, sans appel reseau."""

from __future__ import annotations

import contextlib
import io
import os
import tempfile
import unittest
from unittest.mock import patch

import check_workflow_self_trigger as check
from test_check_workflow_self_trigger import CORRIGE, LOOPED, verdict


SAFE = """\
name: Delegation controlee
on:
  issue_comment:
    types: [created]
permissions:
  contents: read
jobs:
  assign:
    if: >-
      github.repository == 'paulhug/programme-sport' &&
      github.event.issue.pull_request == null &&
      github.event.comment.user.login == 'paulhug' &&
      github.event.comment.body == '/copilot-start'
    runs-on: ubuntu-latest
    steps:
      - uses: actions/github-script@sha
        with:
          github-token: ${{ secrets.COPILOT_ASSIGNMENT_PAT }}
          script: |
            const base_branch = 'codex/convergence-experience-20261102';
            const issue = await github.rest.issues.get({owner, repo, issue_number});
            if (issue.data.assignees.length) {
              return;
            }
            await github.request(
              'POST /repos/{owner}/{repo}/issues/{issue_number}/assignees',
              {
                owner, repo, issue_number,
                assignees: ['copilot-swe-agent[bot]'],
                agent_assignment: {
                  target_repo: owner + '/' + repo,
                  base_branch,
                  custom_instructions: 'Jamais main. Aucune fusion automatique.',
                },
              }
            );
"""

AUTHOR = "      github.event.comment.user.login == 'paulhug' &&\n"
COMMAND = "github.event.comment.body == '/copilot-start'"
BASE = "const base_branch = 'codex/convergence-experience-20261102';"


class TestCommentContract(unittest.TestCase):
    def assertRule(self, text, rule):
        messages = verdict(text, "dispatch.yml")
        self.assertTrue(any(f"[{rule}]" in m for m in messages), messages)
        self.assertTrue(all(m.startswith("dispatch.yml :") for m in messages), messages)

    def test_contrat_308(self):
        self.assertEqual(verdict(SAFE), [])

    def test_auteur_obligatoire_et_commentaire_inoperant(self):
        self.assertRule(SAFE.replace(AUTHOR, ""), "auteur")
        self.assertRule(SAFE.replace(AUTHOR, "      # " + AUTHOR.strip() + "\n"), "auteur")

    def test_identite_non_litterale_ou_bot_refusee(self):
        for author in ("github.repository_owner", "'copilot-swe-agent[bot]'"):
            with self.subTest(author=author):
                self.assertRule(SAFE.replace("== 'paulhug'", "== " + author), "auteur")

    def test_commande_unique_exacte(self):
        for command in (
            "contains(github.event.comment.body, '/copilot-start')",
            "startsWith(github.event.comment.body, '/copilot-start')",
            "github.event.comment.body != ''",
            "github.event.comment.body == '/copilot-*'",
            COMMAND + " || github.event.comment.body == '/again'",
        ):
            with self.subTest(command=command):
                self.assertRule(SAFE.replace(COMMAND, command), "commande")

    def test_disjonction_ne_garantit_pas_l_auteur(self):
        self.assertRule(SAFE.replace("== 'paulhug' &&", "== 'paulhug' ||"), "auteur")

    def test_parentheses_et_wrapper_expression(self):
        condition = (
            "${{ (github.actor == 'paulhug') && "
            "(github.event.comment.body == '/copilot-start') }}"
        )
        start = SAFE.index("    if:")
        end = SAFE.index("    runs-on:")
        self.assertEqual(verdict(SAFE[:start] + "    if: " + condition + "\n" + SAFE[end:]), [])

    def test_garde_d_un_autre_job_ou_etape_ne_compte_pas(self):
        no_guard = SAFE[0:SAFE.index("    if:")] + SAFE[SAFE.index("    runs-on:"):]
        fake = (
            "  harmless:\n"
            "    if: github.actor == 'paulhug' && " + COMMAND + "\n"
            "    steps:\n"
            "      - run: echo ok\n"
        )
        self.assertRule(no_guard + fake, "auteur")
        self.assertRule(no_guard.replace("      - uses:", "      - if: " + COMMAND + "\n        uses:"),
                        "commande")

    def test_types_created_uniquement(self):
        for types in ("[*]", "['*']", "[created, edited]", "[edited]", "[]", ""):
            with self.subTest(types=types):
                self.assertRule(SAFE.replace("[created]", types), "types")
        self.assertRule(SAFE.replace("    types: [created]\n", ""), "types")

    def test_types_liste_bloc_et_on_quote(self):
        text = SAFE.replace("on:", "'on':", 1).replace(
            "types: [created]", "types:\n      - 'created'"
        )
        self.assertEqual(verdict(text), [])

    def test_declencheurs_en_ligne_sont_bornes(self):
        for trigger in ("on: issue_comment", "on: [issue_comment, workflow_dispatch]",
                        "on: {issue_comment: {types: [created]}}"):
            with self.subTest(trigger=trigger):
                self.assertRule(SAFE.replace("on:\n  issue_comment:\n    types: [created]", trigger),
                                "types")

    def test_pull_request_target_interdit(self):
        self.assertRule(SAFE.replace("  issue_comment:", "  pull_request_target:\n  issue_comment:"),
                        "source")

    def test_base_main_omise_dynamique_ou_wildcard(self):
        for base in ("main", "refs/heads/main", "codex/*", "${{ github.event.comment.body }}"):
            with self.subTest(base=base):
                self.assertRule(SAFE.replace("codex/convergence-experience-20261102", base), "base")
        self.assertRule(SAFE.replace("                  base_branch,\n", ""), "base")
        self.assertRule(SAFE.replace(BASE, "const base_branch = context.payload.issue.body;"), "base")

    def test_base_litterale_dans_le_payload(self):
        text = SAFE.replace(BASE, "").replace("                  base_branch,",
                                              "                  base_branch: 'codex/safe',")
        self.assertEqual(verdict(text), [])

    def test_commentaire_ou_erreur_ne_prouve_pas_la_base(self):
        for fake in ("// " + BASE, "throw new Error(\"" + BASE + "\");"):
            with self.subTest(fake=fake):
                self.assertRule(SAFE.replace(BASE, fake), "base")
        self.assertRule(SAFE.replace("                  base_branch,",
                                    "                  // base_branch,"), "base")

    def test_constante_inutilisee_ne_prouve_pas_le_payload(self):
        self.assertRule(SAFE.replace("                  base_branch,",
                                    "                  base_branch: context.payload.base,"), "base")
        self.assertRule(SAFE.replace("await github.request(", "const unused = example("), "base")

    def test_payload_duplique_et_spread_refuses(self):
        for extra in ("base_branch: 'main',", "...context.payload,"):
            with self.subTest(extra=extra):
                self.assertRule(SAFE.replace("                  base_branch,",
                                            "                  base_branch, " + extra), "base")
        self.assertRule(SAFE.replace("                owner, repo, issue_number,",
                                    "                ...context.payload, owner, repo, issue_number,"),
                        "base")

    def test_affectation_sans_pat_est_controlee(self):
        text = SAFE.replace("secrets.COPILOT_ASSIGNMENT_PAT", "github.token")
        self.assertEqual(verdict(text), [])
        self.assertRule(text.replace(AUTHOR, ""), "auteur")
        self.assertRule(text.replace("                  base_branch,\n", ""), "base")

    def test_pat_sans_affectation_exige_aussi_les_gardes(self):
        text = SAFE[:SAFE.index("          script:")] + "          script: core.info('ok');\n"
        self.assertEqual(verdict(text), [])
        self.assertRule(text.replace(AUTHOR, ""), "auteur")
        self.assertRule(text.replace("COPILOT_ASSIGNMENT_PAT", "API_TOKEN").replace(AUTHOR, ""),
                        "auteur")
        self.assertRule(text.replace("secrets.COPILOT_ASSIGNMENT_PAT",
                                     "secrets['API_TOKEN']").replace(AUTHOR, ""), "auteur")

    def test_secret_global_applique_a_chaque_job(self):
        text = SAFE.replace("jobs:", "env:\n  GH_TOKEN: ${{ secrets.API_TOKEN }}\njobs:")
        text += "  other:\n    steps:\n      - run: echo ok\n"
        self.assertRule(text, "auteur")

    def test_fusion_automatique_interdite(self):
        for merge in (
            "await github.rest.pulls.merge({owner, repo, pull_number});",
            "await github.graphql('mutation { enablePullRequestAutoMerge(input: {}) { clientMutationId } }');",
            "await github.request('PUT /repos/{owner}/{repo}/pulls/{pull_number}/merge', {});",
        ):
            with self.subTest(merge=merge):
                self.assertRule(SAFE + "            " + merge + "\n", "fusion")
        self.assertRule(SAFE + "      - run: gh pr merge --auto 42\n", "fusion")
        self.assertRule(SAFE + "      - uses: owner/enable-auto-merge@sha\n", "fusion")

    def test_alias_et_mapping_en_ligne_non_verifiables(self):
        self.assertRule(SAFE.replace("if: >-", "if: &guard >-"), "syntaxe")
        self.assertRule(SAFE.replace("  assign:", "  assign:\n    <<: *guard"), "syntaxe")
        self.assertRule(SAFE.replace("  assign:", "  assign: {if: true}"), "syntaxe")

    def test_regles_push_historiques_et_autres_workflows_inchanges(self):
        self.assertTrue(any("non borne" in m for m in verdict(LOOPED)))
        self.assertEqual(verdict(CORRIGE), [])
        self.assertEqual(verdict("on: [issues, workflow_dispatch]\njobs:\n  a:\n"
                                 "    env:\n      GH_TOKEN: ${{ secrets.API_TOKEN }}\n"), [])
        self.assertEqual(verdict("on: issue_comment\njobs:\n  a:\n    steps:\n"
                                 "      - uses: actions/github-script@sha\n"
                                 "        with:\n          github-token: ${{ secrets.GITHUB_TOKEN }}\n"
                                 "          script: core.info('hello');\n"), [])

    def test_diagnostic_cli_sans_ecriture(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "unsafe.yml")
            text = SAFE.replace(AUTHOR, "")
            with open(path, "w", encoding="utf-8") as stream:
                stream.write(text)
            output = io.StringIO()
            with patch.object(check, "WORKFLOW_DIR", directory), contextlib.redirect_stderr(output):
                self.assertEqual(check.main(), 1)
            self.assertIn("unsafe.yml : issue_comment [auteur]", output.getvalue())
            self.assertEqual(os.listdir(directory), ["unsafe.yml"])
            with open(path, encoding="utf-8") as stream:
                self.assertEqual(stream.read(), text)


if __name__ == "__main__":
    unittest.main()
