#!/usr/bin/env python3
"""Regressions du detecteur de `when` non exhaustifs.

Le premier cas reproduit le defaut reel du cycle 0.37 : l'ajout d'une variante
a `AssistantIntent` a ete signale immediatement pour les deux `when`
d'engine-core, et seulement par le gate CI pour le troisieme, dans app-ui —
couche que le banc local ne compile pas.

Les cas `Enumerations` reproduisent celui du cycle 0.38 : `GoalStatus` compte six
valeurs et un `when` en couvrait cinq. Meme famille, meme cout — un tour de CI —
et le controle ne couvrait alors que les hierarchies scellees.
"""

import contextlib
import io
import pathlib
from unittest.mock import patch
import check_sealed_when as checker
import tempfile
import unittest

from check_sealed_when import (
    AMBIGUOUS,
    ELSE_RE,
    ENUM_LABEL_RE,
    IS_LABEL_RE,
    branch_conditions,
    collapse,
    enum_families,
    main,
    strip_comments_and_strings,
    when_blocks,
)


class WhenBlocks(unittest.TestCase):
    def test_extracts_a_balanced_block(self):
        code = "val label = when (intent) { is A -> f(1) ; is B -> g(2) }\nval x = 1"
        blocks = list(when_blocks(code))
        self.assertEqual(1, len(blocks))
        self.assertTrue(blocks[0][1].endswith("}"))
        self.assertNotIn("val x", blocks[0][1])

    def test_nested_braces_do_not_end_the_block_early(self):
        code = "when (x) { is A -> { if (y) { z() } } ; is B -> w() }"
        block = list(when_blocks(code))[0][1]
        self.assertIn("is B", block)

    def test_parentheses_in_the_subject_are_balanced(self):
        code = "when (f(g(h))) { is A -> 1 ; is B -> 2 }"
        blocks = list(when_blocks(code))
        self.assertEqual(1, len(blocks))
        self.assertIn("is A", blocks[0][1])

    def test_a_subjectless_when_is_not_a_hierarchy_cover(self):
        # `when { cond -> ... }` has no subject and no `is` labels to group.
        self.assertEqual([], list(when_blocks("when { a -> 1 }")))


class Labels(unittest.TestCase):
    def test_qualified_and_bare_labels_both_yield_the_simple_name(self):
        found = set(IS_LABEL_RE.findall("is AssistantIntent.PainReport -> x; is FreeGoal -> y"))
        self.assertEqual({"PainReport", "FreeGoal"}, found)

    def test_an_else_branch_is_detected(self):
        self.assertTrue(ELSE_RE.search("is A -> 1 else -> 2"))

    def test_a_word_ending_in_else_is_not_an_else_branch(self):
        self.assertIsNone(ELSE_RE.search("orelse -> 2"))


class Stripping(unittest.TestCase):
    def test_a_when_quoted_in_a_comment_is_not_scanned(self):
        code = strip_comments_and_strings("// when (x) { is A -> 1 }\nval a = 1")
        self.assertEqual([], list(when_blocks(code)))

    def test_a_brace_inside_a_string_does_not_unbalance_the_block(self):
        code = strip_comments_and_strings('when (x) { is A -> "}" ; is B -> 2 }')
        block = list(when_blocks(code))[0][1]
        self.assertIn("is B", block)


class Enumerations(unittest.TestCase):
    """Le defaut reel du cycle 0.38 : six valeurs, cinq branches."""

    ENUM = """enum class GoalStatus {
    ACTIVE,
    MAINTAIN,
    PAUSED,
    COMPLETE,
    ABANDONED,
    ARCHIVED,
}
"""

    DEFECT = """private fun statusLabel(status: GoalStatus): String = when (status) {
    GoalStatus.ACTIVE -> "Actif"
    GoalStatus.MAINTAIN -> "En maintien"
    GoalStatus.PAUSED -> "En pause"
    GoalStatus.COMPLETE -> "Termine"
    GoalStatus.ARCHIVED -> "Archive"
}
"""

    def enums(self, source):
        handle = tempfile.NamedTemporaryFile("w", suffix=".kt", delete=False, encoding="utf-8")
        handle.write(source)
        handle.close()
        return enum_families([pathlib.Path(handle.name)])

    def labels(self, source, family):
        found = set()
        for _position, block in when_blocks(strip_comments_and_strings(source)):
            if ELSE_RE.search(block):
                continue
            for holder, value in ENUM_LABEL_RE.findall(branch_conditions(block)):
                if holder == family:
                    found.add(value)
        return found

    def test_the_six_values_are_read(self):
        self.assertEqual(
            {"ACTIVE", "MAINTAIN", "PAUSED", "COMPLETE", "ABANDONED", "ARCHIVED"},
            self.enums(self.ENUM)["GoalStatus"],
        )

    def test_members_declared_after_the_semicolon_are_not_values(self):
        source = """enum class Kind(val id: String) {
    BARE("brut"),
    FULL("complet");

    companion object {
        fun byId(id: String?) = entries.firstOrNull { it.id == id } ?: BARE
    }
}
"""
        self.assertEqual({"BARE", "FULL"}, self.enums(source)["Kind"])

    def test_the_real_defect_is_reported(self):
        missing = self.enums(self.ENUM)["GoalStatus"] - self.labels(self.DEFECT, "GoalStatus")
        self.assertEqual({"ABANDONED"}, missing)

    def test_the_complete_when_is_clean(self):
        fixed = self.DEFECT.replace(
            '    GoalStatus.ARCHIVED -> "Archive"',
            '    GoalStatus.ABANDONED -> "Abandonne"\n    GoalStatus.ARCHIVED -> "Archive"',
        )
        self.assertEqual(
            set(), self.enums(self.ENUM)["GoalStatus"] - self.labels(fixed, "GoalStatus")
        )

    def test_several_labels_on_one_branch_are_all_read(self):
        # Kotlin accepte « A,\n B -> corps ». Ne lire que la derniere ligne signalerait A
        # comme manquante et ferait crier le controle sur du code correct.
        source = """when (kind) {
    PlanEditKind.ADD,
    PlanEditKind.REPLACE -> apply()
    PlanEditKind.REMOVE -> remove()
}
"""
        self.assertEqual({"ADD", "REPLACE", "REMOVE"}, self.labels(source, "PlanEditKind"))

    def test_a_value_cited_in_a_branch_body_is_not_a_label(self):
        # Defaut du premier jet de cette extension : un `when (e.kind)` sur des chaines etait
        # signale comme un `when` incomplet sur HealthCategory, parce qu'une valeur de cette
        # enumeration apparaissait dans le CORPS d'une branche. Un controle qui crie a tort
        # est un controle qu'on finit par ignorer.
        source = """when (e.kind) {
    "health_deletion" -> {
        require(d.category == HealthCategory.SLEEP)
    }
    "autre" -> Unit
}
"""
        self.assertEqual(set(), self.labels(source, "HealthCategory"))

    def test_a_multiline_branch_body_does_not_hide_the_next_label(self):
        source = """when (a.kind) {
    ActionKind.EDIT_PLAN -> apply(s, a)
    ActionKind.VALIDATE -> {
        require(current != null) {
            "Etape inactive"
        }
        next(s)
    }
    ActionKind.FINISH -> finish(s)
}
"""
        self.assertEqual({"EDIT_PLAN", "VALIDATE", "FINISH"}, self.labels(source, "ActionKind"))

    def test_the_real_repository_is_clean(self):
        self.assertEqual(0, main())


class Homonyms(unittest.TestCase):
    """Le defaut reel du cycle 0.40, reproduit avant d'etre ferme.

    Ajouter `PaceQuestions.Conversion` — nomme `Kind` dans son premier jet — a fait signaler
    trois branches manquantes sur un `when` parfaitement complet de `RawModelSmokeTestScreen`,
    qui porte sur `RawInferencePrompts.Kind`. Le controle identifie une famille par son nom
    simple et unissait les valeurs des homonymes : deux enumerations sans rapport devenaient
    une seule famille portant la somme de leurs valeurs.

    C'est le defaut le plus couteux qu'un controle statique puisse avoir. Un controle qui
    crie a tort cesse d'etre lu, et celui-ci couvre cinquante-six enumerations reelles.
    """

    def setUp(self):
        AMBIGUOUS.clear()

    def test_two_enums_sharing_a_name_are_not_merged(self):
        merged = collapse({"Kind": [{"BARE", "SPORT"}, {"PACE", "DURATION", "DISTANCE"}]})
        self.assertNotIn("Kind", merged)
        self.assertIn("Kind", AMBIGUOUS)

    def test_a_name_declared_once_stays_under_watch(self):
        merged = collapse({"Kind": [{"BARE", "SPORT"}]})
        self.assertEqual({"BARE", "SPORT"}, merged["Kind"])
        self.assertEqual(set(), AMBIGUOUS)

    def test_identical_declarations_are_not_ambiguous(self):
        # Meme nom, memes valeurs : il n'y a rien a confondre, la surveillance est conservee.
        merged = collapse({"Kind": [{"A", "B"}, {"A", "B"}]})
        self.assertEqual({"A", "B"}, merged["Kind"])
        self.assertEqual(set(), AMBIGUOUS)

    def test_the_full_defect_no_longer_reports(self):
        """Les deux fichiers du cycle 0.40, tels quels : aucun signalement."""
        with tempfile.TemporaryDirectory() as folder:
            root = pathlib.Path(folder) / "engine-core" / "src"
            root.mkdir(parents=True)
            (root / "Prompts.kt").write_text(
                "object RawInferencePrompts {\n"
                "    enum class Kind(val id: String) { BARE(\"bare\"), SPORT(\"sport\") }\n"
                "}\n",
                encoding="utf-8",
            )
            (root / "Pace.kt").write_text(
                "object PaceQuestions {\n"
                "    enum class Kind { PACE, DURATION, DISTANCE }\n"
                "}\n",
                encoding="utf-8",
            )
            (root / "Screen.kt").write_text(
                "fun label(k: RawInferencePrompts.Kind) = when (k) {\n"
                "    RawInferencePrompts.Kind.BARE -> 1\n"
                "    RawInferencePrompts.Kind.SPORT -> 2\n"
                "}\n",
                encoding="utf-8",
            )
            paths = sorted(str(p) for p in root.glob("*.kt"))
            families = enum_families(paths)
            self.assertNotIn("Kind", families)
            self.assertIn("Kind", AMBIGUOUS)


class QualifiedSealedRegressions(unittest.TestCase):
    TYPES = """internal sealed interface BodySceneState {
    data object Reading : BodySceneState
    data class Read(val scene: BodyLayerScene, val figure: NativeDrawOps?) : BodySceneState
    data class Failed(val reason: String) : BodySceneState
}
internal sealed interface BodyReading {
    data object Reading : BodyReading
    data class Read(val load: BodyLoad2027, val figure: NativeDrawOps?) : BodyReading
    data class Failed(val reason: String) : BodyReading
}
"""

    def scan(self, source):
        with tempfile.TemporaryDirectory() as directory:
            root=pathlib.Path(directory)
            (root/'tools').mkdir();(root/'app-ui/src').mkdir(parents=True)
            (root/'app-ui/src/Example.kt').write_text(source,encoding='utf-8')
            output=io.StringIO()
            with patch.object(checker,'__file__',str(root/'tools/check_sealed_when.py')),contextlib.redirect_stdout(output):
                result=checker.main()
            return result,output.getvalue()

    def test_actual_body_read_failed_and_reading_object_labels_are_exhaustive(self):
        for family in ('BodySceneState','BodyReading'):
            source=self.TYPES+f"""fun describe() = when (val state = reading) {{
    is {family}.Read -> state.figure
    is {family}.Failed -> state.reason
    {family}.Reading -> null
}}
"""
            with self.subTest(family=family): self.assertEqual(0,self.scan(source)[0])

    def test_missing_object_is_reported_only_for_its_qualified_family(self):
        code=self.TYPES+"""fun describe() = when (val state = reading) {
    is BodySceneState.Read -> state.figure
    is BodySceneState.Failed -> state.reason
}
"""
        result,output=self.scan(code)
        self.assertEqual(1,result)
        self.assertIn('BodySceneState.Reading',output)
        self.assertNotIn('`when` sur BodyReading',output)

    def test_actual_capability_object_labels_and_same_line_branches_are_read(self):
        source="""sealed interface CapabilityRequest {
    data object WeekReview:CapabilityRequest
    data object AdoptWeek:CapabilityRequest
    data class ReplaceWeeklyBudget(val minutes:Map<Int,Int>?):CapabilityRequest
    data object Goals:CapabilityRequest
    data object Programs:CapabilityRequest
}
fun id(request:CapabilityRequest):String=when(request) {
    CapabilityRequest.WeekReview -> "read_week"
    CapabilityRequest.AdoptWeek -> "accept_week"
    is CapabilityRequest.ReplaceWeeklyBudget -> "modify_weekly_budget"
    CapabilityRequest.Goals->"read_goals";CapabilityRequest.Programs->"read_programs"
}
"""
        self.assertEqual(0,self.scan(source)[0])
        self.assertEqual(1,self.scan(source.replace('CapabilityRequest.AdoptWeek -> "accept_week"',''))[0])

    def test_actual_capability_branch_bodies_do_not_become_assistant_operation_labels(self):
        source="""enum class AssistantOperation { READ_LOCAL, NAVIGATE, ANALYSE_LOCAL, WRITE_LOCAL, EXPORT, DELETE, CLOUD }
enum class CapabilityEffect { READ, CALCULATE, NAVIGATE, PREPARE }
val operation=when(contract.effect) {
    CapabilityEffect.READ->AssistantOperation.READ_LOCAL;CapabilityEffect.CALCULATE->AssistantOperation.ANALYSE_LOCAL
    CapabilityEffect.NAVIGATE->AssistantOperation.NAVIGATE;CapabilityEffect.PREPARE->AssistantOperation.WRITE_LOCAL
}
"""
        self.assertEqual(0,self.scan(source)[0])
        self.assertEqual(1,self.scan(source.replace('CapabilityEffect.PREPARE->AssistantOperation.WRITE_LOCAL',''))[0])

    def test_an_outer_else_still_covers_the_family_after_label_extraction(self):
        source=self.TYPES+"""fun describe() = when (state) {
    is BodySceneState.Read -> state.figure
    is BodySceneState.Failed -> state.reason
    else -> null
}
"""
        self.assertEqual(0,self.scan(source)[0])

    def test_body_type_checks_and_nested_else_do_not_change_the_outer_labels(self):
        source=self.TYPES+"""fun describe() = when (state) {
    is BodySceneState.Read -> { when (flag) { else -> state.figure } }
    is BodySceneState.Failed -> state.reason
}
"""
        self.assertEqual(1,self.scan(source)[0])
        only_body=self.TYPES+"""fun describe() = when (flag) {
    true -> { require(x is BodySceneState.Read); require(y is BodySceneState.Failed) }
    false -> 0
}
"""
        self.assertEqual(0,self.scan(only_body)[0])

    def test_top_level_subtypes_and_sealed_supertype_labels_remain_checked(self):
        source="""sealed interface Parent
sealed interface Group:Parent
class First:Group
class Second:Group
class Other:Parent
class Last:Parent
fun f(p:Parent)=when(p) { is Group -> 1; is Other -> 2 }
"""
        result,output=self.scan(source)
        self.assertEqual(1,result)
        self.assertIn('Parent.Last',output)
        self.assertEqual(0,self.scan(source.replace('is Other -> 2','is Other -> 2; is Last -> 3'))[0])


if __name__ == "__main__":
    unittest.main()
