#!/usr/bin/env python3
"""Tests de check_gradle_scripts, dont le defaut reel qui l'a motive."""
from __future__ import annotations

import unittest

import check_gradle_scripts as checker


class GradleScriptsTest(unittest.TestCase):
    def test_the_real_defect_is_reported(self) -> None:
        """La ligne exacte qui a coute un tour de CI a ce cycle."""
        source = "tasks.withType<Test>().configureEach {\n timeout.set(java.time.Duration.ofMinutes(40))\n}\n"
        found = checker.offending_lines(source)
        self.assertEqual(1, len(found), found)
        self.assertEqual(2, found[0][0])

    def test_the_imported_form_is_accepted(self) -> None:
        source = "import java.time.Duration\n\ntimeout.set(Duration.ofMinutes(40))\n"
        self.assertEqual([], checker.offending_lines(source))

    def test_a_comment_explaining_the_rule_is_not_a_violation(self) -> None:
        """Sans quoi ce controle interdirait d'ecrire sa propre justification."""
        source = "// `java.time.Duration` ne resout pas ici : `java` est l'extension Gradle.\nval x = 1\n"
        self.assertEqual([], checker.offending_lines(source))

    def test_a_line_comment_does_not_swallow_the_rest_of_the_file(self) -> None:
        """Le premier jet combinait `re.DOTALL` et `//.*$` : tout ce qui suivait le premier
        commentaire etait efface, donc le controle ne signalait plus rien — y compris le
        defaut reel qu'il venait d'etre ecrit pour attraper."""
        source = "// une explication\ntimeout.set(java.time.Duration.ofMinutes(40))\n"
        found = checker.offending_lines(source)
        self.assertEqual(1, len(found), found)
        self.assertEqual(2, found[0][0])

    def test_javax_is_not_affected(self) -> None:
        source = "val a = javax.inject.Inject::class\n"
        self.assertEqual([], checker.offending_lines(source))

    def test_a_qualified_name_in_another_package_is_not_affected(self) -> None:
        source = "exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL\n"
        self.assertEqual([], checker.offending_lines(source))

    def test_a_string_containing_the_pattern_is_not_a_violation(self) -> None:
        source = 'jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")\n'
        self.assertEqual([], checker.offending_lines(source))

    def test_a_property_access_ending_in_java_is_not_a_violation(self) -> None:
        """`kotlin.sourceSets.main.java.srcDir(...)` n'est pas le paquet `java`."""
        source = "sourceSets.main.java.srcDirs.add(file(\"gen\"))\n"
        self.assertEqual([], checker.offending_lines(source))


if __name__ == "__main__":
    unittest.main()
