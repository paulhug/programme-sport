"""Byte preservation and unchanged production-resource gate; synthetic ZIP, never an APK claim."""
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import zipfile

import check_samsung_recipe_apk as gate

ROOT = Path(__file__).resolve().parents[1]
RESERVE = ROOT / "proposals/pedagogy-packaging-reserve-20261102"


class PedagogyPackagingReserveTest(unittest.TestCase):
    def test_every_archived_file_keeps_its_original_bytes_and_git_object_identity(self):
        manifest = json.loads((RESERVE / "manifest.json").read_text())
        self.assertEqual(20, len(manifest["files"]))
        for row in manifest["files"]:
            with self.subTest(path=row["oldPath"]):
                data = (ROOT / row["archivePath"]).read_bytes()
                self.assertFalse((ROOT / row["oldPath"]).exists())
                self.assertEqual(row["bytes"], len(data))
                self.assertEqual(row["sha256"], hashlib.sha256(data).hexdigest())
                self.assertEqual(row["gitBlob"], hashlib.sha1(
                    b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest())

    def test_current_production_resources_pass_the_unmodified_gate_and_reserve_reentry_is_refused(self):
        sheets = ROOT / "experience-2027/src/main/resources/pedagogy"
        guides = ROOT / "exercise-visual-2027/src/main/resources/guides"
        editorial = ROOT / "editorial-2027/src/main/resources/editorial"
        files = [("pedagogy/" + p.name, p) for p in sheets.iterdir() if p.is_file()]
        files += [("guides/" + p.name, p) for p in guides.glob("*.json")]
        shards = [s.strip() for s in (editorial / "shards.txt").read_text().splitlines()
                  if s.strip() and not s.lstrip().startswith("#")]
        files += [("editorial/shards.txt", editorial / "shards.txt")]
        files += [("editorial/" + s, editorial / s) for s in shards]
        files += [(name, ROOT / "content/src/main/resources" / name)
                  for name in ("base-fr.json", "base-fr.sha256")]
        with tempfile.TemporaryDirectory() as directory:
            archive = Path(directory) / "SYNTHETIC-resource-contract.zip"
            for extra in (None, RESERVE / "pedagogy/bar_rdl.json", RESERVE / "guides/bear_crawl.json"):
                with zipfile.ZipFile(archive, "w") as z:
                    for name, source in files:
                        z.writestr(name, source.read_bytes())
                    if extra is not None:
                        z.writestr(extra.parent.name + "/" + extra.name, extra.read_bytes())
                if extra is None:
                    result = gate.check_resources(archive, ROOT)
                    self.assertEqual((203, 191, 11), (result["catalogueIds"], result["essentialSheets"], result["fullGuides"]))
                else:
                    with self.assertRaisesRegex(ValueError, "unexpected pedagogy/guide/editorial resources"):
                        gate.check_resources(archive, ROOT)


if __name__ == "__main__":
    unittest.main()
