"""Tests de check_internal_exposure, dont le defaut reel qui a coute un tour de CI."""

import importlib.util
import pathlib
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
SPEC = importlib.util.spec_from_file_location(
    "check_internal_exposure", ROOT / "tools/check_internal_exposure.py"
)
CHECK = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CHECK)

# Le defaut reel : DataManagementScreen etait `fun` (public) et prenait un type `internal`.
REAL_DEFECT = '''package com.programmesport.adaptive

@Composable
fun DataManagementScreen(
    vm: AppModel,
    state: Snapshot,
    protectedAction: ProtectedActionAuthentication,
    back: () -> Unit,
) {
}
'''

FIXED = REAL_DEFECT.replace("fun DataManagementScreen(", "internal fun DataManagementScreen(")


def write(text: str) -> pathlib.Path:
    handle = tempfile.NamedTemporaryFile("w", suffix=".kt", delete=False, encoding="utf-8")
    handle.write(text)
    handle.close()
    return pathlib.Path(handle.name)


class TheRealDefect(unittest.TestCase):
    def test_the_defect_is_reported(self):
        found = CHECK.offences(write(REAL_DEFECT), {"ProtectedActionAuthentication"})
        self.assertEqual(1, len(found))
        line, declaration, exposed = found[0]
        self.assertEqual("DataManagementScreen", declaration)
        self.assertEqual("ProtectedActionAuthentication", exposed)

    def test_declaring_it_internal_clears_the_report(self):
        self.assertEqual([], CHECK.offences(write(FIXED), {"ProtectedActionAuthentication"}))


class Scanning(unittest.TestCase):
    def test_internal_types_are_collected(self):
        source = write(
            "internal class AppLockController\n"
            "internal data class LockState(val x: Int)\n"
            "internal object InferenceProtocol\n"
            "internal enum class LockAction { A }\n"
            "class PublicThing\n"
        )
        self.assertEqual(
            {"AppLockController", "LockState", "InferenceProtocol", "LockAction"},
            CHECK.internal_types([source]),
        )

    def test_a_multiline_signature_is_read_whole(self):
        source = write(
            "fun screen(\n"
            "    a: Int,\n"
            "    b: LockControls,\n"
            ") {\n"
            "}\n"
        )
        self.assertEqual(1, len(CHECK.offences(source, {"LockControls"})))

    def test_a_name_that_merely_contains_the_type_is_not_flagged(self):
        source = write("fun screen(a: LockStateHolder) {}\n")
        self.assertEqual([], CHECK.offences(source, {"LockState"}))

    def test_an_internal_declaration_is_not_flagged(self):
        source = write("internal fun screen(a: LockControls) {}\n")
        self.assertEqual([], CHECK.offences(source, {"LockControls"}))

    def test_a_private_declaration_is_not_flagged(self):
        source = write("private fun screen(a: LockControls) {}\n")
        self.assertEqual([], CHECK.offences(source, {"LockControls"}))

    def test_an_annotated_public_declaration_is_still_scanned(self):
        source = write("@Composable\nfun screen(a: LockControls) {}\n")
        self.assertEqual(1, len(CHECK.offences(source, {"LockControls"})))


class TheRealRepository(unittest.TestCase):
    def test_the_tree_is_clean(self):
        self.assertEqual(0, CHECK.main())


if __name__ == "__main__":
    unittest.main()
