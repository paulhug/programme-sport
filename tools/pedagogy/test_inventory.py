import copy
import csv
import io
import json
from pathlib import Path
import tempfile
import unittest

import build_pedagogy_inventory as inventory
from validate import validate, cycles


class PedagogyInventoryTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.root = inventory.ROOT
        cls.pack = json.loads((cls.root / inventory.PACK).read_text())
        cls.guides = [json.loads(p.read_text()) for p in sorted((cls.root / inventory.GUIDES).glob("*.json"))]
        cls.probe = json.loads((inventory.DEFAULT_OUTPUT / "runtime-facts.json").read_text())
        cls.platform = json.loads((inventory.DEFAULT_OUTPUT / "android-sketches.json").read_text())
        cls.media = json.loads((cls.root / inventory.MEDIA).read_text())

    def setUp(self):
        self.p = copy.deepcopy(self.pack)
        self.g = copy.deepcopy(self.guides)
        self.r = copy.deepcopy(self.probe)
        self.m = copy.deepcopy(self.media)

    def codes(self):
        return {i["code"] for i in validate(self.p, self.g, self.r, self.m, self.root)}

    def facts(self):
        return inventory.build_facts(self.root, self.p, self.g, self.r, self.platform)

    def test_existing_five_guides_and_real_mappings_are_compatible(self):
        self.assertEqual(set(), self.codes())
        self.assertEqual({"bench","deadlift","pullup","pushup","back_squat"}, {g["exerciseId"] for g in self.g})
        self.assertTrue(all(g["parsed"] and g["timeline"] and g["accessible_scene"] for g in self.r["guides"]))

    def test_essential_coverage_is_reported_separately_from_the_five_full_guides(self):
        data = self.facts()[0]
        self.assertEqual(196, data["totals"]["essential_sheets"])
        self.assertEqual(201, data["totals"]["pedagogy_covered"])
        self.assertEqual(5, sum(r["coverage"]["pedagogy_tier"] == "FULL" for r in data["exercises"]))
        self.assertEqual(196, sum(r["coverage"]["essential_sheet"] for r in data["exercises"]))
        self.assertTrue(next(r for r in data["exercises"] if r["exercise_id"] == "kb_swing")["coverage"]["coached"])

    def test_two_full_assemblies_are_byte_identical(self):
        args = (self.root, inventory.DEFAULT_OUTPUT / "runtime-facts.json", inventory.DEFAULT_OUTPUT / "android-sketches.json")
        self.assertEqual(inventory.outputs(*args)[0], inventory.outputs(*args)[0])

    def test_every_canonical_id_is_preserved_in_inventory_graph_and_csv(self):
        data, graph, _, _, _ = self.facts()
        ids = {e["id"] for e in self.p["exercises"]}
        self.assertEqual(ids, {r["exercise_id"] for r in data["exercises"]})
        self.assertEqual(ids, {r["exercise_id"] for r in graph})
        rows = list(csv.DictReader(io.StringIO((inventory.DEFAULT_OUTPUT / "coverage.csv").read_text())))
        self.assertEqual(ids, {r["exercise_id"] for r in rows})

    def test_source_references_never_count_as_programme_frequency(self):
        data, graph, _, _, _ = self.facts()
        for r in data["exercises"]:
            templates = [u for u in graph if u["exercise_id"] == r["exercise_id"] and u["kind"] == "template_step"]
            self.assertEqual(len({u["container"] for u in templates}), r["usage"]["template_count"])
            self.assertEqual(len(templates), r["usage"]["template_step_occurrences"])

    def test_current_static_constructor_references_resolve(self):
        selectors, issues = inventory.source_selectors(self.root, inventory.source_files(self.root))
        self.assertEqual([], issues)
        self.assertTrue(any(r["source"].endswith("LiveSuggestions.kt") for r in selectors))

    def test_unknown_literal_constructor_is_detected_but_comment_is_ignored(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder)
            (root/"content/src/main/resources").mkdir(parents=True)
            (root/inventory.PACK).write_text(json.dumps(self.p))
            text='// Step("ignored", "not-an-id", Block.MAIN)\nval s = Step("chosen", "not-an-id", Block.MAIN)'
            (root/"probe.kt").write_text(text)
            _, issues=inventory.source_selectors(root,["probe.kt"])
            self.assertEqual(1,len(issues));self.assertEqual("UNKNOWN_SOURCE_EXERCISE",issues[0]["code"])

    def test_known_anatomy_zone_discrepancies_are_exported_without_rewriting_restrictions(self):
        self.assertEqual(71,len(self.r["catalogue_zone_discrepancies"]))
        self.assertTrue(any(d["exercise_id"]=="push_press" and d["missing_legacy_zone"]=="coude" for d in self.r["catalogue_zone_discrepancies"]))
        original={e["id"]:e["zones"] for e in self.p["exercises"]}
        self.facts()
        self.assertEqual(original,{e["id"]:e["zones"] for e in self.p["exercises"]})

    def test_private_history_and_active_session_are_unknown(self):
        for row in self.facts()[0]["exercises"]:
            self.assertIsNone(row["usage"]["observed_active_session"])
            self.assertIsNone(row["usage"]["observed_private_history"])

    def test_declared_english_alias_is_certain_and_shared_sport_alias_is_ambiguous(self):
        data = self.facts()[2]
        bench = next(r for r in data["certain"] if r["exercise_id"] == "bench")
        self.assertIn("Barbell bench press", bench["declared_labels"])
        crossfit = next(r for r in data["ambiguous"] if r["normalized_label"] == "crossfit")
        self.assertGreater(len(crossfit["exercise_ids"]), 1)

    def test_equipment_and_laterality_differences_never_merge_ids(self):
        groups = self.facts()[2]["distinct"]
        squat = next(g for g in groups if g["pattern"] == "SQUAT")
        rows = {r["exercise_id"]:r for r in squat["exercises"]}
        self.assertNotEqual(rows["squat"]["equipment_ids"], rows["back_squat"]["equipment_ids"])
        self.assertEqual("EXERCICES DISTINCTS", squat["classification"])

    def test_normalization_is_conservative(self):
        self.assertEqual(inventory.normalize("Épaules ’"), inventory.normalize("epaules '"))
        self.assertNotEqual(inventory.normalize("pull-up"), inventory.normalize("chin-up"))
        self.assertNotEqual(inventory.normalize("pompe"), inventory.normalize("pompes"))

    def test_lexer_skips_nested_comments_chars_and_interpolated_literals(self):
        text = '''// "run"\n/* "squat" /* "bench" */ */ val x="pullup"; val y='"'; val z="${run}"; val ids="squat bench"'''
        self.assertEqual(["pullup","squat bench"], [t[0] for t in inventory.kotlin_strings(text)])

    def test_duplicate_id_is_rejected(self):
        self.p["exercises"].append(copy.deepcopy(self.p["exercises"][0]))
        self.assertIn("DUPLICATE_ID", self.codes())

    def test_unknown_exercise_in_prescription_is_rejected(self):
        self.p["templates"][0]["steps"][0]["exercise"] = "not-in-catalogue"
        self.assertIn("UNKNOWN_EXERCISE", self.codes())

    def test_nullable_test_guidance_remains_supported(self):
        self.p["tests"][0]["guided"] = None
        self.assertEqual(set(), self.codes())
        data = self.facts()[0]
        self.assertIn(self.p["tests"][0]["id"], {t["protocol_id"] for t in data["unlinked_protocols"]})

    def test_unknown_exercise_in_anatomy_is_rejected(self):
        self.r["anatomy_mapping_ids"].append("not-in-catalogue")
        self.assertIn("UNKNOWN_EXERCISE", self.codes())

    def test_unknown_equipment_is_rejected(self):
        self.p["exercises"][0]["equipment"] = ["not-in-equipment"]
        self.assertIn("UNKNOWN_EQUIPMENT", self.codes())

    def test_unknown_anatomy_is_rejected(self):
        self.g[0]["muscleRolesFr"]["muscle:not-in-taxonomy"] = ""
        self.assertIn("UNKNOWN_ANATOMY", self.codes())

    def test_undrawable_anatomy_is_detected_without_confusing_regional_fallback(self):
        sid = next(iter(next(r for r in self.r["anatomy"] if r["mapped"])["muscles"]))
        self.r["structure_drawability"][sid] = {"ANTERIOR":dict(shape_count=0, via_region=False)}
        self.assertIn("UNDRAWABLE_ANATOMY", self.codes())

    def test_phase_orphan_is_detected(self):
        self.g[0]["cues"][0]["stages"] = ["nonexistent-phase"]
        self.assertIn("ORPHAN_PHASE", self.codes())

    def test_bad_phase_index_is_detected(self):
        self.g[0]["cues"][0]["phaseIndex"] = len(self.g[0]["phases"])
        self.assertIn("INVALID_PHASE_INDEX", self.codes())

    def test_installation_sentinel_remains_compatible_but_arbitrary_negative_phase_is_rejected(self):
        self.assertNotIn("INVALID_RIG_PHASE", self.codes())
        self.g[0]["phases"][0]["rigAt"] = -2
        self.assertIn("INVALID_RIG_PHASE", self.codes())

    def test_non_finite_annotation_is_detected(self):
        self.g[0]["annotations"] = [dict(x=float("nan"), y=float("inf"))]
        self.assertIn("NON_FINITE", self.codes())

    def test_invalid_tempo_is_detected(self):
        self.g[0]["tempo"]["eccentricS"] = [-1, 2]
        self.assertIn("INVALID_TEMPO", self.codes())

    def test_missing_check_anchor_is_detected_before_actual_rig_dereferences_it(self):
        cue = next(c for c in self.g[0]["setup"] + self.g[0]["cues"] if c.get("check"))
        cue["check"].pop("b", None)
        self.assertIn("MISSING_CHECK_ANCHOR", self.codes())

    def test_self_variant_is_detected(self):
        self.g[0]["variants"][0]["catalogId"] = self.g[0]["exerciseId"]
        self.assertIn("SELF_VARIANT", self.codes())

    def test_unknown_variant_is_detected(self):
        self.g[0]["variants"][0]["catalogId"] = "not-in-catalogue"
        self.assertIn("UNKNOWN_VARIANT", self.codes())

    def test_variant_cycle_is_reported_for_review_not_silently_merged(self):
        a,b=self.g[:2]
        a["variants"][0]["catalogId"] = b["exerciseId"]
        b["variants"][0]["catalogId"] = a["exerciseId"]
        result=validate(self.p,self.g,self.r,self.m,self.root)
        cycle=next(i for i in result if i["code"]=="VARIANT_CYCLE")
        self.assertEqual("REVIEW",cycle["severity"])
        self.assertEqual([["a","b","c"]],cycles({"a":{"b"},"b":{"c"},"c":{"a"},"d":set()}))

    def test_off_catalogue_variant_is_supported(self):
        self.g[0]["variants"][0]["catalogId"] = None
        self.assertNotIn("UNKNOWN_VARIANT", self.codes())

    def test_accessible_text_fallback_has_no_arbitrary_length_or_view_requirement(self):
        g = self.g[0]
        # Existing text reused: this test creates no pedagogical advice.
        g.update(setup=[], cues=[], errors=[], phases=[], variants=[], tempo={}, muscleRolesFr={}, joints=[])
        self.assertNotIn("NO_ACCESSIBLE_FALLBACK", self.codes())
        g["summaryFr"] = ""
        self.assertIn("NO_ACCESSIBLE_FALLBACK", self.codes())

    def asset(self, **extra):
        a = dict(id="integrity-fixture",exerciseIds=["bench"],anatomyOverlay=[],
            provenance=dict(createdBy="fixture",createdOn="2026-10-09"),license=dict(spdx="LicenseRef-ProgrammeSport-Generated"),
            accessibility=dict(altFr=self.g[0]["summaryFr"]),renditions=[])
        a.update(extra);self.m["assets"]=[a];return a

    def test_missing_media_file_is_detected(self):
        self.asset(renditions=[dict(location=dict(type="bundled",path="no-such-media.svg"))])
        self.assertIn("MISSING_MEDIA", self.codes())

    def test_media_path_escape_is_rejected(self):
        self.asset(renditions=[dict(location=dict(type="bundled",path="../outside.svg"))])
        self.assertIn("UNSAFE_MEDIA_PATH", self.codes())

    def test_missing_media_provenance_is_detected(self):
        self.asset(provenance={})
        self.assertIn("MISSING_MEDIA_PROVENANCE", self.codes())

    def test_missing_still_fallback_and_unknown_media_overlay_are_detected(self):
        self.asset(stillFallbackId="absent",anatomyOverlay=["muscle:absent"])
        self.assertTrue({"MISSING_STILL_FALLBACK","UNKNOWN_ANATOMY"}.issubset(self.codes()))

    def test_stale_android_registry_is_rejected(self):
        data=copy.deepcopy(self.platform)
        key=next(iter(data["source_sha256"]));data["source_sha256"][key]="0"*64
        with tempfile.TemporaryDirectory() as folder:
            p=Path(folder)/"platform.json";p.write_text(json.dumps(data))
            with self.assertRaisesRegex(RuntimeError,"périmée"):
                inventory.read_platform(self.root,p)

    def test_prescription_fields_survive_real_codec(self):
        self.assertTrue(all(self.r["prescription_shape"].values()))
        self.assertEqual(len(self.p["exercises"]),len(self.r["selector_capabilities"]))


if __name__ == "__main__":
    unittest.main()
