"""Actual repository resources in synthetic ZIPs. Packaging coherence, never Android execution."""
from pathlib import Path
import hashlib
import json
import shutil
import tempfile
import unittest
import warnings
import zipfile
import check_samsung_recipe_apk as recipe

ROOT = Path(__file__).resolve().parent.parent
UNCOVERED_D35 = {
    "adductor_straddle_stretch",
    "couch_stretch",
    "downhill_walk",
    "hamstring_stretch",
}


class RecipeResourcesTest(unittest.TestCase):
    def fixture(self, destination, root=ROOT, omit=None, change=None, duplicate=None, extra=None):
        with zipfile.ZipFile(destination, "w") as apk:
            for name in ("base-fr.json", "base-fr.sha256"):
                if name != omit:
                    apk.writestr(name, b"{}" if name == change else (root / "content/src/main/resources" / name).read_bytes())
            for module, folder in (("experience-2027", "pedagogy"), ("exercise-visual-2027", "guides"), ("editorial-2027", "editorial")):
                directory = root / module / "src/main/resources" / folder
                for file in sorted(directory.iterdir()):
                    name = folder + "/" + file.name
                    if name == omit:
                        continue
                    apk.writestr(name, b"{}" if name == change else file.read_bytes())
                    if name == duplicate:
                        with warnings.catch_warnings():
                            warnings.simplefilter("ignore", UserWarning)
                            apk.writestr(name, file.read_bytes())
            if extra:
                apk.writestr(extra, b"{}")

    def resource_root(self, destination):
        for module, folder in (("content", "base-fr.json"), ("content", "base-fr.sha256"),
                               ("experience-2027", "pedagogy"), ("exercise-visual-2027", "guides"),
                               ("editorial-2027", "editorial")):
            source = ROOT / module / "src/main/resources" / folder
            target = destination / module / "src/main/resources" / folder
            if source.is_dir():
                shutil.copytree(source, target)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(source, target)
        catalogue = destination / "content/src/main/resources/base-fr.json"
        data = json.loads(catalogue.read_text())
        index = destination / "experience-2027/src/main/resources/pedagogy/index.txt"
        indexed = {line.strip() for line in index.read_text().splitlines()
                   if line.strip() and not line.lstrip().startswith("#")}
        guide_dir = destination / "exercise-visual-2027/src/main/resources/guides"
        guide_ids = {json.loads(p.read_bytes())["exerciseId"] for p in guide_dir.glob("*.json")}
        covered = indexed | guide_ids | {"swim_freestyle"}
        uncovered = {exercise["id"] for exercise in data["exercises"]} - covered
        # The fixture may remove only the four known D35 gaps before #303 lands.
        # When #303 adds their sheets, the real 207-entry catalogue is retained.
        assert uncovered <= UNCOVERED_D35, f"Unexpected gaps: {sorted(uncovered)}"
        data["exercises"] = [exercise for exercise in data["exercises"]
                             if exercise["id"] not in uncovered]
        content = (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode()
        catalogue.write_bytes(content)
        (catalogue.parent / "base-fr.sha256").write_text(hashlib.sha256(content).hexdigest() + "\n")
        return destination

    def test_complete_synthetic_resources_are_exact_and_optional_coached_is_kept(self):
        with tempfile.TemporaryDirectory() as temp:
            root = self.resource_root(Path(temp) / "resources")
            path = Path(temp) / "fixture.zip"
            self.fixture(path, root=root)
            result = recipe.check_resources(path, root=root)
            catalogue = json.loads((root / "content/src/main/resources/base-fr.json").read_text())
            sheets = root / "experience-2027/src/main/resources/pedagogy"
            indexed = [line.strip() for line in (sheets / "index.txt").read_text().splitlines()
                       if line.strip() and not line.lstrip().startswith("#")]
            guides = root / "exercise-visual-2027/src/main/resources/guides"
            coached = sum(json.loads((sheets / f"{id}.json").read_text()).get("coached", False)
                          for id in indexed)
            self.assertEqual(
                (len(catalogue["exercises"]), len(indexed), len(list(guides.glob("*.json"))), coached, 664),
                tuple(result[k] for k in
                      ("catalogueIds", "essentialSheets", "fullGuides", "coachedTrue", "editorialEntries")))
            self.assertTrue(result["byteExactPackaging"])
            self.assertFalse(result["pedagogicalReview"])

    def test_missing_full_guide_essential_index_or_unicode_change_is_refused(self):
        for name in ("base-fr.json", "base-fr.sha256", "guides/back_squat.json", "pedagogy/walk.json", "pedagogy/index.txt", "editorial/originals-2.jsonl"):
            for operation in ("omit", "change"):
                with self.subTest(name=name, operation=operation), tempfile.TemporaryDirectory() as temp:
                    root = self.resource_root(Path(temp) / "resources")
                    path = Path(temp) / "fixture.zip"
                    self.fixture(path, root=root, **{operation: name})
                    with self.assertRaises(ValueError):
                        recipe.check_resources(path, root=root)

    def test_duplicate_index_and_future_unconverged_corpus_are_refused(self):
        for args in ({"duplicate": "pedagogy/index.txt"}, {"extra": "editorial/sourced-moralistes.jsonl"}):
            with self.subTest(args=args), tempfile.TemporaryDirectory() as temp:
                root = self.resource_root(Path(temp) / "resources")
                path = Path(temp) / "fixture.zip"
                self.fixture(path, root=root, **args)
                with self.assertRaises(ValueError):
                    recipe.check_resources(path, root=root)

    def test_missing_catalogue_only_entry_is_rejected_as_before(self):
        with tempfile.TemporaryDirectory() as temp:
            root = self.resource_root(Path(temp) / "resources")
            catalogue = root / "content/src/main/resources/base-fr.json"
            data = json.loads(catalogue.read_text())
            self.assertTrue(any(exercise["id"] == "swim_freestyle" for exercise in data["exercises"]))
            data["exercises"] = [e for e in data["exercises"] if e["id"] != "swim_freestyle"]
            content = (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode()
            catalogue.write_bytes(content)
            (catalogue.parent / "base-fr.sha256").write_text(hashlib.sha256(content).hexdigest() + "\n")
            path = Path(temp) / "fixture.zip"
            self.fixture(path, root=root)
            with self.assertRaises(ValueError) as raised:
                recipe.check_resources(path, root=root)
            self.assertIn("exercices catalogue-seul absents du catalogue=['swim_freestyle']",
                          str(raised.exception))

    def test_missing_essential_sheet_reports_the_catalogue_exercise_id(self):
        with tempfile.TemporaryDirectory() as temp:
            root = self.resource_root(Path(temp) / "resources")
            index = root / "experience-2027/src/main/resources/pedagogy/index.txt"
            index.write_text("\n".join(line for line in index.read_text().splitlines() if line != "walk") + "\n")
            (index.parent / "walk.json").unlink()
            path = Path(temp) / "fixture.zip"
            self.fixture(path, root=root)
            with self.assertRaises(ValueError) as raised:
                recipe.check_resources(path, root=root)
            self.assertIn("exercices sans fiche pédagogique=['walk']", str(raised.exception))

    def test_orphan_essential_sheet_reports_its_resource(self):
        with tempfile.TemporaryDirectory() as temp:
            root = self.resource_root(Path(temp) / "resources")
            sheets = root / "experience-2027/src/main/resources/pedagogy"
            orphan_id = "not_in_catalogue"
            (sheets / f"{orphan_id}.json").write_text(json.dumps({"exerciseId": orphan_id}) + "\n")
            index = sheets / "index.txt"
            index.write_text(index.read_text() + orphan_id + "\n")
            path = Path(temp) / "fixture.zip"
            self.fixture(path, root=root)
            with self.assertRaises(ValueError) as raised:
                recipe.check_resources(path, root=root)
            self.assertIn(
                f"{orphan_id}.json (ID de fiche={orphan_id!r})",
                str(raised.exception),
            )

    def test_duplicate_index_and_essential_full_guide_conflict_are_reported(self):
        with tempfile.TemporaryDirectory() as temp:
            root = self.resource_root(Path(temp) / "resources")
            sheets = root / "experience-2027/src/main/resources/pedagogy"
            index = sheets / "index.txt"
            index.write_text(index.read_text() + "walk\n")
            guides = root / "exercise-visual-2027/src/main/resources/guides"
            guide = json.loads((guides / "back_squat.json").read_text())
            guide["exerciseId"] = "walk"
            (guides / "conflicting.json").write_text(json.dumps(guide) + "\n")
            duplicate_guide = json.loads((guides / "bar_row.json").read_text())
            (guides / "duplicate.json").write_text(json.dumps(duplicate_guide) + "\n")
            path = Path(temp) / "fixture.zip"
            self.fixture(path, root=root)
            with self.assertRaises(ValueError) as raised:
                recipe.check_resources(path, root=root)
            message = str(raised.exception)
            self.assertIn("index essentiel=['walk']", message)
            self.assertIn("guides complets=['bar_row']", message)
            self.assertIn("conflits fiche essentielle/guide complet=['walk'", message)
            self.assertIn("guide=conflicting.json", message)


if __name__ == "__main__":
    unittest.main()
