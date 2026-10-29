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
import semantics as S  # noqa: E402
import build_snapshots as BSNAP  # noqa: E402
import build_summary as BSUM  # noqa: E402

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
        self.assertGreaterEqual(len(files), 70)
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
        for script in ("build_snapshots.py", "build_matrix.py", "build_summary.py"):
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


EXPECTED_UNKNOWN = ["diag26-checkpoint-eliminatory", "diag27-all", "mdp27-course", "mdp27-time-limit",
                    "mdp27-medical", "im-generic-cutoffs", "hx-top100-threshold", "hx-doubles-relay"]
MOD = {"modality": ["run", "walk", "bike", "swim", "hyrox"]}
AXIS = {"axis": ["abduction", "flexion", "extension", "rotation"]}


class SemanticsTests(unittest.TestCase):
    """Contre-tests discriminants sur les règles (facette absente = inconnue)."""

    def cls(self, capf, want, have, prop=None):
        return S.classify(S.facet_reasons(capf, want, have, prop))

    def test_absent_facet_is_not_hyrox(self):
        self.assertEqual(self.cls(MOD, {"modality": "hyrox"}, {}), S.CAND)
        self.assertNotEqual(self.cls(MOD, {"modality": "hyrox"}, {}), S.EXACT)
        self.assertEqual(self.cls(MOD, {"modality": "hyrox"}, {}, {"modality": "combat"}), S.INCOMP)
        self.assertEqual(self.cls(MOD, {}, {}), S.CAND)

    def test_run_is_not_swim_or_bike(self):
        for other in ("swim", "bike"):
            self.assertEqual(self.cls(MOD, {"modality": "run"}, {"modality": other}), S.INCOMP)
        self.assertEqual(self.cls(MOD, {"modality": "run"}, {"modality": "run"}), S.EXACT)

    def test_flexion_is_not_abduction(self):
        self.assertEqual(self.cls(AXIS, {"axis": "flexion"}, {"axis": "abduction"}), S.INCOMP)
        self.assertEqual(self.cls(AXIS, {"axis": "flexion"}, {}), S.CAND)

    def test_supposed_relation_is_not_proof(self):
        self.assertEqual(S.classify(S.basis_reasons({"relation": "SUPPOSE"})), S.CAND)
        self.assertEqual(S.classify(S.basis_reasons({"relation": "NON_DOCUMENTE"})), S.CAND)

    def test_discipline_transfer(self):
        self.assertEqual(S.classify(S.discipline_reasons(["trail", "run"], ["unmapped:ski_alpin"])), S.INCOMP)
        self.assertEqual(S.classify(S.discipline_reasons(["trail", "run"], ["general"])), S.CAND)
        self.assertEqual(S.classify(S.discipline_reasons(["trail", "run"], ["trail"])), S.EXACT)

    def test_review_never_upgrades(self):
        cls, _ = S.apply_review(S.CAND, [], {"class": S.EXACT, "reasonFr": "x"})
        self.assertEqual(cls, S.CAND)


class RealSemanticTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        d = ROOT / "docs/chemin/c5/preuves"
        cls.mx = json.loads((d / "MATRIX.json").read_text(encoding="utf-8"))
        cls.rows = {r["rowId"]: r for r in cls.mx["rows"]}
        cls.events = json.loads((d / "events.json").read_text(encoding="utf-8"))

    def test_fourteen_rows_all_with_protocol_status(self):
        self.assertEqual(len(self.rows), 14)
        for r in self.rows.values():
            self.assertIn(r["protocolStatus"], {"PROTOCOLE_RATTACHE", "AUCUN_PROTOCOLE_VALIDE"})
            if not r["c5ProtocolIds"]:
                self.assertTrue(r["noValidProtocolReasonFr"])

    def test_hyrox_row_has_no_false_exact(self):
        r = self.rows["c5m-11"]
        self.assertEqual(r["c1RequirementIds"], [])
        cls = {x["id"]: x["class"] for x in r["c1Links"]}
        for rid in ("c1-amb-058#4", "c1-amb-061#0", "c1-amb-127#0"):
            self.assertEqual(cls[rid], S.INCOMP)

    def test_no_flexion_protocol_on_abduction(self):
        r = self.rows["c5m-02"]
        self.assertEqual(r["facets"], {"axis": "abduction"})
        self.assertNotIn("proto:slr_passive_bilateral", r["c5ProtocolIds"])
        self.assertEqual(r["protocolStatus"], "AUCUN_PROTOCOLE_VALIDE")

    def test_no_blanket_protocols(self):
        seen = {}
        for r in self.rows.values():
            for p in r["c5ProtocolIds"]:
                seen.setdefault((r["methodId"], p), []).append(r["rowId"])
        self.assertTrue(all(len(v_) == 1 for v_ in seen.values()), seen)

    def test_scopes_and_proposals_never_exact(self):
        for r in self.rows.values():
            self.assertEqual(r["c0ScopeIds"], [])
            for x in r["c0ScopeLinks"] + r["scopeProposalLinks"]:
                self.assertNotEqual(x["class"], S.EXACT)

    def test_supposed_rows_have_no_exact(self):
        for r in self.rows.values():
            if r["methodRelation"] != "DOCUMENTE":
                for k in ("c1Links", "archetypeLinks"):
                    self.assertFalse([x for x in r[k] if x["class"] == S.EXACT], r["rowId"])

    def test_eight_unknown_preserved(self):
        unk = [f for f in self.events["figures"] if f["status"] == "UNKNOWN"]
        self.assertEqual([f["id"] for f in unk], EXPECTED_UNKNOWN)
        self.assertTrue(all(f["value"] is None for f in unk))
        summary = BSUM.compute(ROOT)
        self.assertEqual(summary["events"]["figuresByStatus"], {"VERIFIED": 44, "CORRIGE": 9, "UNKNOWN": 8})

    def test_summary_text_guard(self):
        summary = BSUM.compute(ROOT)
        rep = v.Report()
        v.check_text_counts("pr", "61 chiffres : 44 VERIFIED, 9 CORRIGE, 6 UNKNOWN.", summary, rep)
        self.assertEqual(rep.codes(), {"E_SUMMARY_MISMATCH"})
        rep = v.Report()
        v.check_text_counts("pr", "61 chiffres : 9 CORRIGE, 8 UNKNOWN ; édition 2027 UNKNOWN.", summary, rep)
        self.assertEqual(rep.errors, [])

    def test_summary_up_to_date(self):
        r = subprocess.run([sys.executable, str(HERE / "build_summary.py"), "--check"], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_pinned_sources_verified_and_modification_detected(self):
        prov = json.loads((HERE / "snapshot/PROVENANCE.json").read_text(encoding="utf-8"))
        try:
            self.assertEqual(BSNAP.verify_pins(prov), [])
        except subprocess.CalledProcessError:
            self.skipTest("objets épinglés indisponibles")
        path = next(iter(prov["pins"]["c1"]["files"]))
        prov["pins"]["c1"]["files"][path] = "0" * 64
        self.assertTrue(BSNAP.verify_pins(prov))

    def test_snapshot_file_modification_detected(self):
        with tempfile.TemporaryDirectory() as d:
            dst = Path(d) / "snapshot"
            shutil.copytree(HERE / "snapshot", dst)
            p = dst / "archetypes.json"
            p.write_text(p.read_text(encoding="utf-8").replace('"run"', '"swim"', 1), encoding="utf-8")
            rep = v.Report()
            v.check_snapshot_integrity(dst, rep)
        self.assertIn("E_SNAPSHOT_TAMPERED", rep.codes())


if __name__ == "__main__":
    unittest.main(verbosity=2)
