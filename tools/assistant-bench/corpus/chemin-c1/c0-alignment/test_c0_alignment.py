#!/usr/bin/env python3
"""Tests : rapport de migration C1 → C0 et calculateur de sceau sur les formats RÉELS #226.

Les mutations « approbation hypothétique » sont faites EN MÉMOIRE sur une copie de
l'instantané et sont étiquetées SYNTHETIC-DERIVED : elles ne sont écrites nulle part et
n'approuvent aucun périmètre. Elles servent seulement à prouver que le calculateur lit
correctement les formats réels (PROXY, protocol_ids vs associated_protocol_ids, rôles M5,
adapts_to, named_test M6, audit) le jour où Claude approuvera quelque chose.
Usage : python3 test_c0_alignment.py   (unittest)
"""
from __future__ import annotations

import copy
import hashlib
import json
import shutil
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
CORPUS = HERE.parent
sys.path.insert(0, str(CORPUS))
sys.path.insert(0, str(HERE))
import seal_calc as S  # noqa: E402
import validate_alignment as V  # noqa: E402
import replay_c0_snapshot as RP  # noqa: E402

SNAP = HERE / "snapshot-c0-4b9a9944"
FLAT = "energy.aerobic_base:flat_running_performance:modality_run"
FIELD = "energy.aerobic_base:field_running_proxy:modality_run"
HANG = "muscle.grip_endurance:bodyweight_dead_hang"
GRIPS = "muscle.grip_strength:bodyweight_dead_hang"
PLANK = "muscle.core_stability:front_plank_hold"
FEAS = "energy.aerobic_base:running_feasibility:modality_run"
PULLUP = "muscle.pull_strength:first_pullup_assessment"
RUN_TEST = "engine-core/src/test/kotlin/com/programmesport/RunningProgramsTest.kt"
RUN_NAME = "EveryRunningGoalGetsSpecificWorkOnlyFromItsOwnStandardizedResult"


def case(scope_id, cap, facets, ceiling="CONSTRUIT"):
    return {"id": "probe", "sealCeiling": ceiling, "requiredScopes": [
        {"capacityId": cap, "facets": facets, "scopeId": scope_id, "registration": "registered", "determining": True}]}


def hypothetical(regs, *approve):
    """SYNTHETIC-DERIVED : copie mémoire, statuts modifiés pour la sonde seulement."""
    r = copy.deepcopy(regs)
    r["source"] = "SYNTHETIC-DERIVED from " + regs["source"]
    for sid in approve:
        r["scopes"][sid]["status"] = S.APPROVED
    return r


def supports(regs, scope_id):
    return [(so, sp) for so in regs["solvers"]["solvers"] for sp in so.get("supports", []) if sp.get("scope_id") == scope_id]


def seal(regs, c):
    return S.compute_seal_from_case(c, registries=regs)["computedSeal"]


class RealFormatProbes(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.regs = S.load_snapshot_registries(SNAP)

    def test_snapshot_is_real_and_read_only(self):
        self.assertEqual(len(self.regs["scopes"]), 47)
        self.assertEqual(self.regs["provenance"]["sourceCommit"][:8], "4b9a9944")
        self.assertFalse(self.regs["provenance"]["integratesC0"])
        with tempfile.TemporaryDirectory() as t:
            dst = Path(t) / "snap"
            shutil.copytree(SNAP, dst)
            p = dst / "proposals/le-chemin/c0-v1/scopes.proposal.json"
            p.write_text(p.read_text(encoding="utf-8").replace("PROPOSED", "APPROVED_BY_CLAUDE", 1), encoding="utf-8")
            with self.assertRaises(ValueError):
                S.load_snapshot_registries(dst)

    def test_all_47_real_scopes_are_hors_champ(self):
        for sid, sc in self.regs["scopes"].items():
            with self.subTest(sid):
                self.assertEqual(seal(self.regs, case(sid, sc["capacity_id"], sc["facets"])), "HORS_CHAMP")

    def test_flat_running_proxy_plus_protocol_gives_adapte_only_when_approved(self):
        r = hypothetical(self.regs, FLAT)
        self.assertEqual(seal(r, case(FLAT, "energy.aerobic_base", {"modality": "run"})), "ADAPTE")
        self.assertEqual(seal(r, case(FLAT, "energy.aerobic_base", {})), "HORS_CHAMP", "facette absente ≠ toutes modalités")
        self.assertEqual(seal(r, case(FLAT, "energy.aerobic_base", {"modality": "swim"})), "HORS_CHAMP", "D3")
        self.assertEqual(seal(r, case(FLAT, "energy.threshold", {"modality": "run"})), "HORS_CHAMP")

    def test_accompagne_ceiling_is_not_coverage(self):
        r = hypothetical(self.regs, FLAT)
        out = S.compute_seal_from_case(case(FLAT, "energy.aerobic_base", {"modality": "run"}, ceiling="ACCOMPAGNE"), registries=r)
        self.assertEqual(out["computedSeal"], "ACCOMPAGNE")
        self.assertEqual(out["coverageSeal"], "ADAPTE")
        out = S.compute_seal_from_case(case(FIELD, "energy.aerobic_base", {"modality": "run"}, ceiling="ACCOMPAGNE"), registries=r)
        self.assertEqual(out["computedSeal"], "HORS_CHAMP", "un plafond ne crée aucune couverture")

    def test_proposed_adapts_to_is_refused_and_approved_one_reads_real_format(self):
        r = hypothetical(self.regs, FLAT, FIELD)
        self.assertEqual(seal(r, case(FIELD, "energy.aerobic_base", {"modality": "run"})), "HORS_CHAMP")
        r["scopes"][FLAT]["adapts_to"][0]["status"] = S.APPROVED
        self.assertEqual(seal(r, case(FIELD, "energy.aerobic_base", {"modality": "run"})), "ADAPTE")

    def test_grip_strength_dead_hang_stays_hors_champ_and_grip_endurance_adapte(self):
        r = hypothetical(self.regs, GRIPS, HANG)
        self.assertEqual(r["scopes"][GRIPS]["protocol_ids"], [])
        self.assertEqual(seal(r, case(GRIPS, "muscle.grip_strength", {})), "HORS_CHAMP", "associated_protocol_ids ne qualifie pas")
        self.assertEqual(seal(r, case(HANG, "muscle.grip_endurance", {})), "ADAPTE")
        self.assertEqual(seal(r, case(HANG, "muscle.grip_strength", {})), "HORS_CHAMP", "D1 : capacité différente")

    def test_scopes_without_method_stay_hors_champ(self):
        r = hypothetical(self.regs, PLANK, FEAS, PULLUP)
        self.assertEqual(supports(r, PLANK), [])
        self.assertEqual(seal(r, case(PLANK, "muscle.core_stability", {})), "HORS_CHAMP")
        self.assertEqual(seal(r, case(FEAS, "energy.aerobic_base", {"modality": "run"})), "HORS_CHAMP", "lecteur/porte ≠ méthode")
        self.assertEqual(seal(r, case(PULLUP, "muscle.pull_strength", {})), "HORS_CHAMP", "évaluation ≠ méthode")

    def _qualify(self, r, test_obj, in_audit):
        for so, sp in supports(r, FLAT):
            if so["id"] == "legacy.running_programs":
                sp["support_kind"] = "QUALIFIED_SCOPED"
                sp["qualification_tests"] = [test_obj]
        for so, sp in supports(r, FLAT):
            if so["id"] == "legacy.run_on_demand":
                sp["support_kind"] = "STRUCTURAL"  # isole le chemin CONSTRUIT
        r["audit"] = copy.deepcopy(r["audit"])
        r["audit"]["technical_qualifications"] = [copy.deepcopy(test_obj)] if in_audit else []

    def _named(self, body):
        return {"id": "probe.run", "path": RUN_TEST, "name": RUN_NAME, "scope_id": FLAT,
                "capacity_id": "energy.aerobic_base", "facets": {"modality": "run"},
                "protocol_ids": ["run_5k"], "body_sha256": body, "relevance_fr": "sonde SYNTHETIC-DERIVED"}

    def test_construit_requires_real_named_test_in_audit_with_real_body_hash(self):
        body = S._test_body_digest(str(S.REPO), RUN_TEST, RUN_NAME)
        self.assertIsNotNone(body)
        demand = case(FLAT, "energy.aerobic_base", {"modality": "run"})
        for label, obj, audit, want in [
            ("nom de fichier", RUN_TEST, True, "HORS_CHAMP"),
            ("chemin seul", {"path": RUN_TEST}, True, "HORS_CHAMP"),
            ("absent de l'audit", self._named(body), False, "HORS_CHAMP"),
            ("empreinte périmée", self._named("0" * 64), True, "HORS_CHAMP"),
            ("complet + audit + corps réel", self._named(body), True, "CONSTRUIT"),
        ]:
            with self.subTest(label):
                r = hypothetical(self.regs, FLAT)
                self._qualify(r, obj, audit)
                self.assertEqual(seal(r, demand), want)


class AlignmentReport(unittest.TestCase):
    def test_validator_passes(self):
        rep = V.validate()
        self.assertTrue(rep["ok"], rep["errors"])
        self.assertEqual(rep["rows"], 583)

    def test_validator_rejects_corruptions(self):
        doc = json.loads((HERE / "ALIGNMENT.json").read_text(encoding="utf-8"))
        muts = {
            "ligne manquante": lambda d: d["rows"].pop(3),
            "statut approuvé": lambda d: d["rows"][0].__setitem__("status", "APPROVED_BY_CLAUDE"),
            "périmètre inventé": lambda d: d["rows"][0].__setitem__("m4Candidate", "energy.aerobic_base:invented"),
            "approval": lambda d: d["rows"][1].__setitem__("approval", "CLAUDE"),
            "texte source": lambda d: d["rows"][2].__setitem__("sourceTextFr", "x"),
            "grip_strength aligné": lambda d: next(r for r in d["rows"] if r["retainedCapacityId"] == "muscle.grip_strength").update(
                {"status": "ALIGNE", "nature": "CANDIDAT_SEMANTIQUE", "m4Candidate": GRIPS}),
            "offre comme candidat": lambda d: next(r for r in d["rows"] if r["status"] == "NON_ENREGISTRE" and r["retainedCapacityId"] == "energy.aerobic_base" and r["retainedFacets"] == {"modality": "run"}).update(
                {"status": "A_REVOIR", "nature": "AMBIGUITE", "m4Candidate": FEAS}),
        }
        for label, m in muts.items():
            with self.subTest(label):
                d = copy.deepcopy(doc)
                m(d)
                self.assertFalse(V.validate(d, check_files=False)["ok"])

    def test_real_replay_all_hors_champ(self):
        regs = S.load_snapshot_registries(SNAP)
        rows = json.loads((HERE / "ALIGNMENT.json").read_text(encoding="utf-8"))["rows"]
        amb = RP.ambitions()
        self.assertEqual(len(amb), 200)
        for statuses in (set(), {"ALIGNE"}, {"ALIGNE", "A_REVOIR"}):
            res = RP.run(regs, RP.apply(amb, rows, statuses))
            self.assertEqual({r["computedSeal"] for r in res}, {"HORS_CHAMP"})

    def test_corpus_not_rewritten(self):
        man = json.loads((CORPUS / "manifest.json").read_text(encoding="utf-8"))
        self.assertEqual(hashlib.sha256((CORPUS / "ambitions.jsonl").read_bytes()).hexdigest(), man["ambitionsSha256"])
        self.assertEqual(hashlib.sha256((CORPUS / "adverses.jsonl").read_bytes()).hexdigest(), man["adversesSha256"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
