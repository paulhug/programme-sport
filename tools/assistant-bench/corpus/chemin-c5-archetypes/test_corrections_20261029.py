#!/usr/bin/env python3
"""Tests documentaires des corrections du 2026-10-29 (écarts relevés par le dossier C5 #236).

Données et textes seulement : aucune capacité ni facette nouvelle, aucune décision CL-xx/P-xx prise.
"""
import json
import subprocess
import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
REG = json.loads((ROOT / "docs/chemin/c5/archetypes/registry.json").read_text(encoding="utf-8"))
A = {a["id"]: a for a in REG["archetypes"]}


def texts(a):
    return [r.get("textFr", "") for r in a.get("requirementsEvent") or []]


class Corrections(unittest.TestCase):
    def test_validator_still_passes(self):
        r = subprocess.run([sys.executable, str(HERE / "validate_archetypes.py")], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertTrue(json.loads(r.stdout)["ok"])

    def test_rowing_row_exposed_not_decided(self):
        a = A["rowing"]
        facets = [c.get("facets") for c in a["capacities"] if c["capacityId"] == "energy.aerobic_base"]
        self.assertEqual(facets, [{"modality": "row"}])  # facette inchangée : la décision reste à Claude
        self.assertTrue(any("CL-06" in u and "row" in u for u in a["unknowns"]))

    def test_marathon_time_limit_dated(self):
        a = A["road_marathon"]
        sourced = [r for r in a["requirementsEvent"] if r["kind"] == "event_sourced" and "6 h" in r["textFr"]]
        self.assertEqual(len(sourced), 1)
        self.assertIn("2026", sourced[0]["textFr"])
        self.assertIn("reglement-semp-26", sourced[0]["provenance"]["source"])
        unk = [r for r in a["requirementsEvent"] if r["kind"] == "event_unknown" and "2027" in r["textFr"]]
        self.assertEqual(len(unk), 1)
        self.assertIn("UNKNOWN", unk[0]["textFr"])
        self.assertTrue(unk[0]["mustNotInvent"])

    def test_diagonale_two_sources(self):
        ev = A["ultra_trail_mountain"]["requirementsEvent"]
        page = [r for r in ev if "10 200 m" in r.get("textFr", "")]
        pdf = [r for r in ev if "10 191 m" in r.get("textFr", "")]
        self.assertEqual(len(page), 1)
        self.assertEqual(len(pdf), 1)
        self.assertIn("la-diagonale-des-fous", page[0]["provenance"]["source"])
        self.assertTrue(pdf[0]["provenance"]["source"].endswith(".pdf"))
        self.assertIn("10 154 m D−", pdf[0]["textFr"])
        self.assertFalse(any("~180" in t for t in texts(A["ultra_trail_mountain"])))

    def test_rom_target_axes_distinct_no_new_facet(self):
        cap = [c for c in A["rom_target"]["capacities"] if c["capacityId"] == "mechanics.hip_mobility"][0]
        self.assertNotIn("facets", cap)
        self.assertIn("flexion", cap["noteFr"])
        self.assertIn("abduction", cap["noteFr"])
        self.assertIn("P-13", cap["noteFr"])
        self.assertIn("non approuvée", cap["noteFr"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
