import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import check_duplicate_types as c  # noqa: E402


def write(root: pathlib.Path, module: str, name: str, text: str) -> None:
    path = root / module / "src" / "main" / "kotlin" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


class DuplicateTypesTest(unittest.TestCase):
    def test_le_defaut_reel_est_vu(self):
        # Run 37032602751 : un object du moteur et une entite Room du meme nom.
        with tempfile.TemporaryDirectory() as d:
            root = pathlib.Path(d)
            write(root, "engine-core", "A.kt", "package com.programmesport\n\nobject JournalSearch {\n}\n")
            write(root, "data-local", "B.kt", "package com.programmesport\n\n@Entity(tableName = \"x\")\ndata class JournalSearch(val payload: String)\n")
            self.assertEqual(c.duplicates(root), ["com.programmesport.JournalSearch : data-local, engine-core"])

    def test_paquetages_differents_et_types_imbriques_ne_comptent_pas(self):
        with tempfile.TemporaryDirectory() as d:
            root = pathlib.Path(d)
            write(root, "engine-core", "A.kt", "package com.programmesport\n\nobject Guard {\n    enum class Kind { A }\n}\n")
            write(root, "app-ui", "B.kt", "package com.programmesport.adaptive\n\nobject Guard\n\nclass X {\n    enum class Kind { B }\n}\n")
            self.assertEqual(c.duplicates(root), [])

    def test_le_depot_est_propre(self):
        self.assertEqual(c.duplicates(), [])


if __name__ == "__main__":
    unittest.main()
