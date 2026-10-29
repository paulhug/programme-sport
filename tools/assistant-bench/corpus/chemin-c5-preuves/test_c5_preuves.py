#!/usr/bin/env python3
"""Tests unitaires du validateur C5 (fixtures positives et négatives + fichiers réels)."""
from __future__ import annotations

import json
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import validate_c5_preuves as v  # noqa: E402

VALID = HERE / "fixtures" / "valid"
NEG = HERE / "fixtures" / "negative"
ROOT = v.DEFAULT_ROOT
BASE_227 = "858c50b799e23fa30b7050e6c123ef83965a5b28"


def apply_patch(root: Path, patch: list[dict]) -> None:
    for p in patch:
        f = root / p["file"]
        if p["op"] in ("append_text", "replace_text"):
            t = f.read_text(encoding="utf-8")
            t = t + p["value"] if p["op"] == "append_text" else t.replace(p["old"], p["value"])
            f.write_text(t, encoding="utf-8")
            continue
        data = json.loads(f.read_text(encoding="utf-8"))
        cur = data
        for k in p["path"][:-1]:
            cur = cur[k]
        last = p["path"][-1]
        if p["op"] == "set":
            cur[last] = p["value"]
        elif p["op"] == "delete":
            del cur[last]
        else:
            raise ValueError(p["op"])
        f.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")


class FixtureTests(unittest.TestCase):
    def run_on_copy(self, patch):
        with tempfile.TemporaryDirectory() as d:
            dst = Path(d) / "valid"
            shutil.copytree(VALID, dst)
            apply_patch(dst, patch)
            return v.validate(dst, dst / "snapshot")

    def test_valid_fixture_passes(self):
        rep = v.validate(VALID, VALID / "snapshot")
        self.assertEqual(rep.errors, [])

    def test_negative_fixtures(self):
        files = sorted(NEG.glob("*.json"))
        self.assertGreaterEqual(len(files), 30)
        for f in files:
            spec = json.loads(f.read_text(encoding="utf-8"))
            with self.subTest(fixture=f.stem):
                rep = self.run_on_copy(spec["patch"])
                self.assertIn(spec["expectCode"], rep.codes(), f"{f.stem}: {rep.errors}")

    def test_negation_is_not_a_claim(self):
        rep = v.Report()
        v.check_qualification_text("x", "Cette fiche ne prouve pas que la méthode est validée.", rep)
        self.assertEqual(rep.errors, [])
        v.check_qualification_text("x", "La méthode est validée.", rep)
        self.assertEqual(rep.codes(), {"E_QUALIFICATION_CLAIM"})

    def test_safety_ceiling_allowed(self):
        rep = self.run_on_copy([{"file": "docs/chemin/c5/preuves/methods.json", "op": "set",
                                 "path": ["methods", 0, "humanSafetyCeilingHint"], "value": "ACCOMPAGNE"}])
        self.assertEqual(rep.errors, [])


class RealFilesTests(unittest.TestCase):
    def test_real_dossier_passes(self):
        rep = v.validate(ROOT, HERE / "snapshot")
        self.assertEqual(rep.errors, [])
        self.assertEqual({c for c, _ in rep.warnings}, {"W_ARCHETYPE_FACET"})

    def test_snapshots_and_matrix_up_to_date(self):
        for script in ("build_snapshots.py", "build_matrix.py"):
            r = subprocess.run([sys.executable, str(HERE / script), "--check"], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, f"{script}: {r.stdout}{r.stderr}")

    def test_original_227_sheets_are_rejected(self):
        """Les fiches #227 d'origine (avant corrections) doivent être rejetées."""
        names = ["methods/eccentric-tolerance.md", "methods/static-dry-apnea.md", "events/ironman.md"]
        try:
            originals = {n: subprocess.run(["git", "-C", str(ROOT), "show", f"{BASE_227}:docs/chemin/c5/{n}"],
                                           capture_output=True, text=True, check=True).stdout for n in names}
        except (subprocess.CalledProcessError, FileNotFoundError):
            self.skipTest("commit #227 indisponible")
        with tempfile.TemporaryDirectory() as d:
            dst = Path(d)
            shutil.copytree(ROOT / "docs/chemin/c5", dst / "docs/chemin/c5")
            for n, t in originals.items():
                (dst / "docs/chemin/c5" / n).write_text(t, encoding="utf-8")
            rep = v.validate(dst, HERE / "snapshot")
        msgs = " ".join(m for _, m in rep.errors)
        self.assertIn("E_SHEET_CITATION_MISMATCH", rep.codes())
        self.assertIn("ref:coratella2024", msgs)
        self.assertIn("ref:pernett2023", msgs)
        self.assertIn("E_EVENT_SHEET_UNSOURCED_NUMBER", rep.codes())


if __name__ == "__main__":
    unittest.main(verbosity=2)
