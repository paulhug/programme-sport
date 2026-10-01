#!/usr/bin/env python3
"""Tests de `check_workflow_self_trigger`.

Le cas central est le premier : la forme EXACTE qui a produit 196 runs en six
minutes le 1er octobre 2026 — `on: push` avec un filtre `paths` seul, dans un
workflow qui ecrit des references. Si ce test cesse de passer, le controle a
cesse de proteger de l'incident qui l'a fait ecrire.
"""

from __future__ import annotations

import os
import tempfile
import unittest

import check_workflow_self_trigger as check


def info(text: str) -> dict:
    with tempfile.TemporaryDirectory() as d:
        path = os.path.join(d, "w.yml")
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(text)
        return check.parse(path)


def verdict(text: str, name: str = "w.yml") -> list[str]:
    return check.failures(name, info(text))


LOOPED = """\
name: sonde
on:
  workflow_dispatch:
  push:
    paths:
      - '.github/workflows/diagnostic-droits.yml'
permissions:
  contents: write
jobs:
  droits:
    runs-on: ubuntu-latest
    steps:
      - run: echo mesure
"""

CORRIGE = """\
name: sonde
on:
  workflow_dispatch:
  push:
    branches:
      - 'claude/**'
    paths:
      - '.github/workflows/diagnostic-droits.yml'
permissions:
  contents: write
concurrency:
  group: diagnostic-droits-${{ github.ref }}
  cancel-in-progress: true
jobs:
  droits:
    runs-on: ubuntu-latest
    steps:
      - run: echo mesure
"""


class TestIncident(unittest.TestCase):
    def test_la_forme_qui_a_boucle_est_refusee(self):
        out = verdict(LOOPED)
        self.assertTrue(out, "la forme de l'incident doit etre refusee")
        self.assertTrue(any("non borne" in m for m in out), out)

    def test_paths_seul_ne_compte_pas_comme_une_borne(self):
        self.assertEqual(info(LOOPED)["push_filters"], set())

    def test_la_forme_corrigee_passe(self):
        self.assertEqual(verdict(CORRIGE), [])


class TestBornes(unittest.TestCase):
    def test_branches_borne_le_push(self):
        text = "on:\n  push:\n    branches: [main]\npermissions:\n  contents: read\n"
        self.assertEqual(verdict(text), [])

    def test_tags_borne_le_push(self):
        text = "on:\n  push:\n    tags: ['v*']\npermissions:\n  contents: read\n"
        self.assertEqual(verdict(text), [])

    def test_push_nu_est_refuse(self):
        text = "on:\n  push:\njobs:\n  a:\n    runs-on: ubuntu-latest\n"
        self.assertTrue(any("non borne" in m for m in verdict(text)))

    def test_push_en_ligne_est_refuse(self):
        self.assertTrue(any("en ligne" in m for m in verdict("on: push\n")))

    def test_push_en_liste_est_refuse(self):
        out = verdict("on: [push, pull_request]\n")
        self.assertTrue(any("non borne" in m for m in out), out)

    def test_sans_push_rien_n_est_exige(self):
        text = "on:\n  workflow_dispatch:\npermissions:\n  contents: write\n"
        self.assertEqual(verdict(text), [])


class TestEcriture(unittest.TestCase):
    def test_ecriture_et_push_exigent_concurrency(self):
        text = "on:\n  push:\n    branches: [main]\npermissions:\n  contents: write\n"
        out = verdict(text)
        self.assertTrue(any("concurrency" in m for m in out), out)

    def test_lecture_seule_n_exige_pas_concurrency(self):
        text = "on:\n  push:\n    branches: [main]\npermissions:\n  contents: read\n"
        self.assertEqual(verdict(text), [])

    def test_ecriture_au_niveau_d_un_job_compte(self):
        text = (
            "on:\n  push:\n    branches: [main]\n"
            "jobs:\n  a:\n    permissions:\n      contents: write\n    runs-on: ubuntu-latest\n"
        )
        self.assertTrue(info(text)["can_write"])
        self.assertTrue(any("concurrency" in m for m in verdict(text)))

    def test_exclusion_seule_refusee_pour_un_workflow_qui_ecrit(self):
        text = (
            "on:\n  push:\n    branches-ignore: [main]\n"
            "permissions:\n  contents: write\nconcurrency:\n  group: g\n"
        )
        out = verdict(text)
        self.assertTrue(any("exclusion" in m for m in out), out)

    def test_exclusion_acceptee_en_lecture_seule(self):
        text = "on:\n  push:\n    branches-ignore: [main]\npermissions:\n  contents: read\n"
        self.assertEqual(verdict(text), [])


class TestLecture(unittest.TestCase):
    def test_un_commentaire_ne_cree_pas_de_filtre(self):
        text = (
            "on:\n  workflow_dispatch:\n  push:\n"
            "    # branches: [main]  <- en commentaire, donc inactif\n"
            "    paths: ['a']\npermissions:\n  contents: read\n"
        )
        self.assertEqual(info(text)["push_filters"], set())
        self.assertTrue(any("non borne" in m for m in verdict(text)))

    def test_un_filtre_d_un_autre_evenement_ne_compte_pas_pour_push(self):
        text = (
            "on:\n  push:\n    paths: ['a']\n"
            "  pull_request:\n    branches: [main]\npermissions:\n  contents: read\n"
        )
        self.assertEqual(info(text)["push_filters"], set())
        self.assertTrue(any("non borne" in m for m in verdict(text)))

    def test_contents_write_entre_quotes_est_vu(self):
        text = "on:\n  push:\n    branches: [main]\npermissions:\n  contents: 'write'\n"
        self.assertTrue(info(text)["can_write"])


class TestDepotReel(unittest.TestCase):
    def test_les_workflows_du_depot_passent(self):
        racine = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
        dossier = os.path.join(racine, check.WORKFLOW_DIR)
        self.assertTrue(os.path.isdir(dossier), dossier)
        problemes = []
        for nom in sorted(os.listdir(dossier)):
            if nom.endswith((".yml", ".yaml")):
                problemes.extend(check.failures(nom, check.parse(os.path.join(dossier, nom))))
        self.assertEqual(problemes, [], problemes)


if __name__ == "__main__":
    unittest.main()
