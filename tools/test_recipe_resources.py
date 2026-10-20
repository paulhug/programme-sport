"""Actual repository resources in synthetic ZIPs. Packaging coherence, never Android execution."""
from pathlib import Path
import tempfile
import unittest
import warnings
import zipfile
import check_samsung_recipe_apk as recipe

ROOT = Path(__file__).resolve().parent.parent


class RecipeResourcesTest(unittest.TestCase):
    def fixture(self, destination, omit=None, change=None, duplicate=None, extra=None):
        with zipfile.ZipFile(destination, "w") as apk:
            for name in ("base-fr.json", "base-fr.sha256"):
                if name != omit:
                    apk.writestr(name, b"{}" if name == change else (ROOT / "content/src/main/resources" / name).read_bytes())
            for module, folder in (("experience-2027", "pedagogy"), ("exercise-visual-2027", "guides"), ("editorial-2027", "editorial")):
                directory = ROOT / module / "src/main/resources" / folder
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

    def test_all_203_and_the_bounded_editorial_are_exact_and_optional_coached_is_kept(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "fixture.zip"
            self.fixture(path)
            result = recipe.check_resources(path)
            self.assertEqual((203, 197, 5, 58, 664), tuple(result[k] for k in
                ("catalogueIds", "essentialSheets", "fullGuides", "coachedTrue", "editorialEntries")))
            self.assertTrue(result["byteExactPackaging"])
            self.assertFalse(result["pedagogicalReview"])

    def test_missing_full_guide_essential_index_or_unicode_change_is_refused(self):
        for name in ("base-fr.json", "base-fr.sha256", "guides/back_squat.json", "pedagogy/walk.json", "pedagogy/index.txt", "editorial/originals-2.jsonl"):
            for operation in ("omit", "change"):
                with self.subTest(name=name, operation=operation), tempfile.TemporaryDirectory() as temp:
                    path = Path(temp) / "fixture.zip"
                    self.fixture(path, **{operation: name})
                    with self.assertRaises(ValueError):
                        recipe.check_resources(path)

    def test_duplicate_index_and_future_unconverged_corpus_are_refused(self):
        for args in ({"duplicate": "pedagogy/index.txt"}, {"extra": "editorial/sourced-moralistes.jsonl"}):
            with self.subTest(args=args), tempfile.TemporaryDirectory() as temp:
                path = Path(temp) / "fixture.zip"
                self.fixture(path, **args)
                with self.assertRaises(ValueError):
                    recipe.check_resources(path)


if __name__ == "__main__":
    unittest.main()
