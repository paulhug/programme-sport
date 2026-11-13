#!/usr/bin/env python3
"""Tests du controle de qualite visuelle V2.

Deux familles :
  · des fixtures Kotlin courtes, une par comportement (signale / ne signale pas) ;
  · la validation sur le code REEL de Work, lu en lecture seule par git : la regle doit trouver
    les defauts connus a l'ancien commit et se taire la ou Work les a corriges.

Ce fichier est volontairement hors du `unittest discover -s tools` de la CI (pas de __init__.py
dans tools/v2) : lancer `python3 tools/v2/quality/test_gate.py`.
"""
from __future__ import annotations

import json
import hashlib
import pathlib
import subprocess
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import gate  # noqa: E402

REGISTRY = gate.load_registry()
ADAPTIVE = "app-ui/src/main/kotlin/com/programmesport/adaptive/"


class FakeTree(gate.Tree):
    def __init__(self, files: dict[str, str]):
        self.root = gate.ROOT
        self.ref = None
        self.sha = None
        self._files = files
        self._cache = {}

    def files(self, prefix: str) -> list[str]:
        return sorted(p for p in self._files if p.startswith(prefix.rstrip("/") + "/"))

    def read(self, path: str) -> str:
        return self._files[path]


def run(code: str, rules=gate.RULES, registry=None, extra: dict[str, str] | None = None) -> list[gate.Finding]:
    files = {ADAPTIVE + "Fixture.kt": code}
    files.update(extra or {})
    return gate.run(FakeTree(files), registry or REGISTRY, rules)


def rules_of(findings) -> list[tuple[str, str, int]]:
    return [(f.rule, f.severity, f.line) for f in findings]


def has_ref(ref: str) -> bool:
    return subprocess.run(["git", "-C", str(gate.ROOT), "cat-file", "-e", f"{ref}^{{commit}}"],
                          capture_output=True).returncode == 0


class KotlinReading(unittest.TestCase):
    def test_masks_comments_and_strings_but_keeps_positions(self):
        text = 'val a = "x // pas un commentaire" // vrai\n/* /* imbrique */ encore */ val b = \'"\'\nval c = """brut "dedans" """\n'
        src = gate.KotlinSource("F.kt", text)
        self.assertEqual(len(src.code), len(text))
        self.assertNotIn("vrai", src.code)
        self.assertNotIn("imbrique", src.code)
        self.assertNotIn("dedans", src.code)
        self.assertIn("val b", src.code)
        self.assertIn("val c", src.code)
        self.assertEqual([lit.text for lit in src.literals], ["x // pas un commentaire", 'brut "dedans" '])
        self.assertEqual([lit.line for lit in src.literals], [1, 3])

    def test_template_code_stays_visible(self):
        src = gate.KotlinSource("F.kt", 'val s = "a ${if (motion) "b" else "c"} d"\n')
        self.assertIn("if (motion)", src.code)
        self.assertEqual(src.code.count("{"), src.code.count("}"))

    def test_functions_and_calls(self):
        src = gate.KotlinSource("F.kt", "@Composable\nfun A(x: Int,\n  y: () -> Unit = {}): Unit {\n  B(1, name = { go() }) { inner() }\n}\n")
        self.assertEqual([f.name for f in src.functions], ["A"])
        at = src.code.index("B(")
        call = gate.parse_call(src, at, "B", at + 1)
        self.assertEqual([(a.name, a.value) for a in call.args], [(None, "1"), ("name", "{ go() }")])
        self.assertIsNotNone(call.trailing)


class StickFigures(unittest.TestCase):
    HELPER = """
fun Canvas.Sketch(body: Pose) {
    fun line(a: Offset, b: Offset, width: Float = .02f) { drawLine(ink, at(a), at(b), width, StrokeCap.Round) }
%s
}
"""

    def test_four_limbs_between_keypoints_is_a_stick_figure(self):
        calls = "\n".join(f"    line({a}, {b})" for a, b in
                          [("body.shoulder", "body.elbow"), ("body.elbow", "body.hand"), ("leftHip", "body.knee"), ("body.knee", "body.foot")])
        found = run(self.HELPER % calls, rules=["figures"])
        self.assertEqual([(f.rule, f.severity) for f in found], [("figures.stick", "error")])
        self.assertIn("4 traits", found[0].message)

    def test_three_limbs_is_not_enough(self):
        calls = "\n".join(f"    line({a}, {b})" for a, b in
                          [("body.shoulder", "body.elbow"), ("body.elbow", "body.hand"), ("leftHip", "body.knee")])
        self.assertEqual(run(self.HELPER % calls, rules=["figures"]), [])

    def test_equipment_and_offsets_are_not_limbs(self):
        calls = "\n".join([
            "    line(body.hand, p(89, 52))", "    line(p(4, 91), p(96, 91))",
            "    line(body.head + Offset(.03f, 0f), body.head)", "    line(body.foot, body.foot + Offset(.04f, 0f))",
            "    line(body.shoulder, body.elbow)",
        ])
        self.assertEqual(run(self.HELPER % calls, rules=["figures"]), [])

    def test_volumetric_segments_are_accepted(self):
        code = """
fun DrawScope.Athlete(b: Pose) {
    fun segment(a: Offset, z: Offset, bulge: Float) {
        val q = path { moveTo(0f, 0f); cubicTo(1f, 1f, 2f, 2f, 3f, 3f) }
        drawPath(q, skin)
        drawLine(light, at(a), at(z), 1f, StrokeCap.Round)
    }
    segment(b.shoulder, b.elbow, .03f); segment(b.elbow, b.hand, .02f)
    segment(b.hip, b.knee, .04f); segment(b.knee, b.foot, .03f)
}
"""
        self.assertEqual(run(code, rules=["figures"]), [])

    def test_named_limb_helper_with_round_caps(self):
        code = """
fun DrawScope.Map() {
    fun limb(ax: Float, ay: Float, bx: Float, by: Float, w: Float) { drawLine(c, p(ax, ay), p(bx, by), w, StrokeCap.Round) }
    limb(.5f, .1f, .5f, .2f, 4f); limb(.5f, .2f, .6f, .3f, 4f); limb(.6f, .3f, .6f, .4f, 4f); limb(.5f, .5f, .5f, .9f, 4f)
}
"""
        self.assertEqual([f.rule for f in run(code, rules=["figures"])], ["figures.stick"])

    def test_direct_draw_lines_between_keypoints(self):
        code = "fun DrawScope.F(body: Pose) {\n" + "\n".join(
            f"    drawLine(ink, at(body.{a}), at(body.{b}), 3f)" for a, b in
            [("shoulder", "elbow"), ("elbow", "hand"), ("hip", "knee"), ("knee", "foot")]) + "\n}\n"
        self.assertEqual([f.rule for f in run(code, rules=["figures"])], ["figures.stick"])


class Motion(unittest.TestCase):
    def training_source(self):
        return gate.Tree(gate.ROOT, '72192b95').read(ADAPTIVE + 'Training2027.kt')

    def training_motion(self, text):
        return gate.run(FakeTree({}), REGISTRY, rules=['motion'], sources=[gate.KotlinSource(ADAPTIVE + 'Training2027.kt', text)])

    def test_private_chained_outputs_are_frozen_at_every_actual_caller_and_visible_leaf(self):
        self.assertEqual(self.training_motion(self.training_source()), [])

    def test_private_chained_output_rejects_unresolved_or_ungated_callers(self):
        source = self.training_source()
        for changed in [source.replace('breathe = breathe && motion', 'breathe = breathe'),
                        source.replace('private fun TimeRing(', 'fun TimeRing('),
                        source + '\nval escapedClock = ::TimeRing\n']:
            found = self.training_motion(changed)
            self.assertEqual([(f.rule, f.severity) for f in found], [('motion.ungated', 'warning')])

    def test_ambiguous_generic_parameter_positions_cannot_prove_a_private_flag(self):
        code = '@Composable private fun Clock(data: Map<String, Int>, breathe: Boolean = false) {\n    val pulse by rememberInfiniteTransition().animateFloat(0f, 1f)\n    Canvas { draw(if (breathe) pulse else 0f) }\n}\n@Composable fun Caller(data: Map<String, Int>) {\n    val motion = rememberSportMotion()\n    Clock(data, true)\n}'
        self.assertEqual(rules_of(run(code, rules=['motion'])), [('motion.ungated', 'warning', 2)])

    def test_an_unbraced_if_cannot_guard_a_second_statement_on_the_next_line(self):
        code = '@Composable fun A(motion: Boolean) {\n    val progress = remember { Animatable(0f) }\n    LaunchedEffect(Unit) { progress.animateTo(1f) }\n    Canvas {\n        if (motion)\n            draw(0f); draw(progress.value)\n    }\n}'
        self.assertEqual(rules_of(run(code, rules=['motion'])), [('motion.ungated', 'warning', 3)])

    def test_private_clock_aliases_reject_visible_escapes_and_unknown_effects(self):
        source = self.training_source()
        for changed in [source.replace('val inhale = cycle < .4f', 'val inhale = cycle < .4f\n    Canvas { draw(cycle) }'),
                        source.replace('val lung = if (inhale) cycle / .4f else 1f - (cycle - .4f) / .6f', 'val lung = arbitrary(cycle)'),
                        source.replace('if (breathe && motion && hapticsOn && seconds != null && seconds > 0 && previousInhale != inhale)', 'if (previousInhale != inhale)'),
                        source.replace('previousInhale = inhale\n    }', 'externalState = inhale\n    }')]:
            found = self.training_motion(changed)
            self.assertEqual([(f.rule, f.severity) for f in found], [('motion.ungated', 'warning')])

    def deferred_sites(self):
        registry = json.loads(json.dumps(REGISTRY))
        sources = []
        registry['d56_v2_motion'] = []
        tree = gate.Tree(gate.ROOT, '72192b95')
        for filename, line, primitive in [('Ask2027.kt', 216, 'AnimatedVisibility'), ('Brief2027.kt', 157, 'AnimatedVisibility'), ('Chapters2027.kt', 163, 'AnimatedContent'), ('Surfaces2027.kt', 105, 'AnimatedContent')]:
            path = ADAPTIVE + filename
            text = tree.read(path)
            sources.append(gate.KotlinSource(path, text))
            registry['d56_v2_motion'].append(dict(path=path, line=line, primitive=primitive,
                source_sha256=hashlib.sha256(text.encode()).hexdigest(), reason='D-56, V2',
                basis='Explicit reviewed fixture', review_url='https://github.com/paulhug/programme-sport/pull/285#issuecomment-6693216950'))
        return registry, sources

    def test_four_exact_reviewed_motion_sites_remain_visible_as_info(self):
        registry, sources = self.deferred_sites()
        found = gate.run(FakeTree({}), registry, rules=['motion'], sources=sources)
        self.assertEqual(len(found), 4)
        self.assertTrue(all(f.severity == gate.INFO and 'D-56, V2' in f.message and '6693216950' in f.message for f in found))

    def test_motion_deferral_does_not_cover_other_bytes_path_line_or_primitive(self):
        registry, sources = self.deferred_sites()
        for index, source in enumerate(sources):
            for mutation in ['bytes', 'path', 'line', 'primitive']:
                changed = json.loads(json.dumps(registry))
                text, path = source.text, source.path
                if mutation == 'bytes': text += '\n'
                if mutation == 'path': path += '.other.kt'
                if mutation == 'line': changed['d56_v2_motion'][index]['line'] += 1
                if mutation == 'primitive': changed['d56_v2_motion'][index]['primitive'] = 'Crossfade'
                found = gate.run(FakeTree({}), changed, rules=['motion'], sources=[gate.KotlinSource(path, text)])
                self.assertEqual(len(found), 1, (source.path, mutation))
                self.assertEqual(found[0].severity, gate.WARNING, (source.path, mutation))

    def test_native_motion_cannot_be_admitted_even_by_an_exact_motion_entry(self):
        text = 'fun A(map: Map) { map.easeCamera(target, 300) }'
        source = gate.KotlinSource(ADAPTIVE + 'Native.kt', text)
        registry = json.loads(json.dumps(REGISTRY))
        registry['d56_v2_motion'] = [dict(path=source.path, line=1, primitive='easeCamera',
            source_sha256=hashlib.sha256(text.encode()).hexdigest(), reason='D-56, V2',
            basis='Synthetic rejection', review_url='https://github.com/paulhug/programme-sport/pull/285#issuecomment-6693216950')]
        self.assertEqual(rules_of(gate.run(FakeTree({}), registry, rules=['motion'], sources=[source])), [('motion.ungated', 'error', 1)])

    def test_inert_animatable_with_gated_operations_is_not_an_animation(self):
        code = """@Composable fun A() {
    val motion = rememberSportMotion()
    val opacity = remember { Animatable(0f) }
    LaunchedEffect(motion) { if (motion) opacity.animateTo(1f) else opacity.snapTo(1f) }
}"""
        self.assertEqual(run(code, rules=["motion"]), [])

    def test_transition_children_or_displayed_values_must_be_gated(self):
        for child, use in [
            ('val phase by if (motion) t.animateFloat(0f, 1f) else remember { mutableFloatStateOf(0f) }', 'Canvas { draw(phase) }'),
            ('val phase by t.animateFloat(0f, 1f)', 'val shown = if (motion) phase else 0f\n    Canvas { draw(shown) }'),
        ]:
            code = '@Composable fun A(motion: Boolean) {\n    val t = rememberInfiniteTransition()\n    ' + child + '\n    ' + use + '\n}'
            self.assertEqual(run(code, rules=["motion"]), [])

    def test_an_unused_gate_or_animated_else_does_not_freeze_a_transition(self):
        for use in ['Canvas { draw(phase) }', 'val shown = if (motion) 0f else phase\n    Canvas { draw(shown) }']:
            code = '@Composable fun A() {\n    val motion = rememberSportMotion()\n    val t = rememberInfiniteTransition()\n    val phase by t.animateFloat(0f, 1f)\n    ' + use + '\n}'
            self.assertEqual(rules_of(run(code, rules=["motion"])), [("motion.ungated", "warning", 3)])

    def test_animation_clock_is_not_visual_motion_only_when_every_value_read_is_frozen(self):
        for shown, expected in [('if (motion) progress.value else 0f', []), ('progress.value', [("motion.ungated", "warning", 4)])]:
            code = '@Composable fun A() {\n    val motion = rememberForegroundMotion()\n    val progress = remember { Animatable(0f) }\n    LaunchedEffect(Unit) { progress.animateTo(1f); tick() }\n    Canvas { draw(' + shown + ') }\n}'
            self.assertEqual(rules_of(run(code, rules=["motion"])), expected)

    def test_other_receivers_and_unprotected_interpolation_or_transition_escape_still_warn(self):
        for tail in ['Text("$phase")', 'register(t)']:
            code = '@Composable fun A(motion: Boolean) {\n    val t = rememberInfiniteTransition()\n    val phase by t.animateFloat(0f, 1f)\n    val shown = if (motion) phase else 0f\n    Canvas { draw(shown) }\n    ' + tail + '\n}'
            self.assertEqual(rules_of(run(code, rules=["motion"])), [("motion.ungated", "warning", 2)])
        code = '@Composable fun A(motion: Boolean, other: Other) {\n    val progress = remember { Animatable(0f) }\n    LaunchedEffect(Unit) { other.progress.animateTo(1f) }\n    Canvas { draw(if (motion) progress.value else 0f) }\n}'
        self.assertEqual(rules_of(run(code, rules=["motion"])), [("motion.ungated", "warning", 3)])

    def test_an_animatable_alias_escape_keeps_the_operation_warning(self):
        code = '@Composable fun A(motion: Boolean) {\n    val progress = remember { Animatable(0f) }\n    val leaked = progress\n    LaunchedEffect(Unit) { progress.animateTo(1f) }\n    Canvas { draw(if (motion) progress.value else 0f); draw(leaked.value) }\n}'
        self.assertEqual(rules_of(run(code, rules=["motion"])), [("motion.ungated", "warning", 4)])

    def test_ungated_compose_animation_is_a_warning(self):
        found = run("@Composable fun A(open: Boolean) {\n    AnimatedVisibility(open) { Text(\"x\") }\n}\n", rules=["motion"])
        self.assertEqual(rules_of(found), [("motion.ungated", "warning", 2)])

    def test_gated_in_arguments(self):
        code = """@Composable fun A(phase: Int) {
    val motion = rememberSportMotion()
    Crossfade(phase, animationSpec = if (motion) tween(220) else snap(), label = "p") { Text("$it") }
    val e by animateFloatAsState(if (phase > 0) 1f else 0f,
        if (motion) tween(240) else snap(), label = "e")
}"""
        self.assertEqual(run(code, rules=["motion"]), [])

    def test_gated_by_enclosing_branch_or_parameter(self):
        code = """@Composable fun A(open: Boolean, reduceMotion: Boolean) {
    val m = rememberSportMotion()
    if (m) {
        AnimatedVisibility(open) { Text("x") }
    }
    Column(Modifier.then(if (!reduceMotion) Modifier.animateContentSize() else Modifier)) {}
}"""
        self.assertEqual(run(code, rules=["motion"]), [])

    def test_native_animation_is_an_error_unless_gated(self):
        code = """fun move(map: Map, motion: Boolean, u: Update) {
    map.easeCamera(u, 280)
    if (motion) map.easeCamera(u, 280) else map.moveCamera(u)
    val a = ValueAnimator.ofFloat(0f, 1f)
    val enabled = ValueAnimator.areAnimatorsEnabled()
}"""
        self.assertEqual(rules_of(run(code, rules=["motion"])), [("motion.ungated", "error", 2), ("motion.ungated", "error", 4)])

    def test_declarations_comments_and_strings_are_ignored(self):
        code = """// AnimatedVisibility(open) ici n'est qu'un commentaire
@Composable fun animateWidthAsState(x: Float) = x
val s = "AnimatedVisibility(open)"
"""
        self.assertEqual(run(code, rules=["motion"]), [])


class FakeButtons(unittest.TestCase):
    def test_empty_actions_are_errors(self):
        code = """@Composable fun A() {
    Button(onClick = {}) { Text("Valider") }
    Button({}) { Text("Ok") }
    TextButton(onClick = { /* plus tard */ }) { Text("Plus tard") }
    IconButton(onClick = { Unit }) { Icon(i, "Menu") }
    DropdownMenuItem(text = { Text("Copier") }, onClick = {})
    Box(Modifier.clickable { })
    Box(Modifier.clickable(onClick = {}))
}"""
        found = run(code, rules=["buttons"])
        self.assertEqual([(f.rule, f.line) for f in found],
                         [("buttons.fake", n) for n in (2, 3, 4, 5, 6, 7, 8)])

    def test_real_or_disabled_actions_pass(self):
        code = """@Composable fun A() {
    Button(onClick = { go() }) { Text("Valider") }
    Button(onClick = {}, enabled = false) { Text("Indisponible : aucune donnee") }
    Box(Modifier.clickable { open() })
    Box(Modifier.clickable(enabled = false) {})
    RadioButton(selected = true, onClick = null)
}"""
        self.assertEqual(run(code, rules=["buttons"]), [])

    def test_long_press_only_is_a_warning(self):
        code = "@Composable fun A() {\n    Surface(Modifier.combinedClickable(onClick = {}, onLongClick = { menu = true })) {}\n}\n"
        self.assertEqual(rules_of(run(code, rules=["buttons"])), [("buttons.empty-primary", "warning", 2)])


class Drilldown(unittest.TestCase):
    def test_contract(self):
        code = """@Composable fun A(v: String) {
    SummaryTile("Sante", "→", null, "Tendances") { navigate("health") }
    SummaryTile("Pas", v, null, "Aujourd'hui") {}
    SummaryTile("Distance", "12,4", "km", "Semaine") { open("distance") }
    SummaryTile("Sommeil", "—", null, "Aucune nuit importee") { open("sleep") }
    SummaryTile(label = "Pouls", value = "$v", unit = "bpm", detail = "", onClick = { open("hr") })
}
@Composable internal fun SummaryTile(label: String, value: String, unit: String?, detail: String, onClick: () -> Unit) {}
"""
        self.assertEqual(rules_of(run(code, rules=["drilldown"])),
                         [("drilldown.fake", "error", 3), ("drilldown.no-value", "warning", 2)])


class Placeholders(unittest.TestCase):
    def test_visible_texts(self):
        code = """@Composable fun A() {
    Text("Lorem ipsum dolor")
    Text("Bientôt disponible")
    Text("TODO")
    // TODO : un commentaire n'est pas visible
    Text("Repère à compléter")
    val f = DateTimeFormatter.ofPattern("HH:mm XXX")
    Text("Le mode sombre suit le téléphone")
}"""
        self.assertEqual([(f.rule, f.line) for f in run(code, rules=["placeholders"])],
                         [("placeholders.text", 2), ("placeholders.text", 3), ("placeholders.text", 4)])

    def test_asset_names(self):
        extra = {
            "app-ui/src/main/res/drawable/placeholder_hero.png": "",
            "app-ui/src/main/res/drawable/hero-tmp.webp": "",
            "app-ui/src/main/res/drawable/ic_launcher.xml": "",
            "app-ui/src/main/res/drawable/template_card.xml": "",
            "app-ui/src/main/assets/third-party/MapLibre-NOTICES.md": "",
        }
        found = run("val x = 1\n", rules=["placeholders"], extra=extra)
        self.assertEqual(sorted(f.path.rsplit("/", 1)[-1] for f in found), ["hero-tmp.webp", "placeholder_hero.png"])


class Legacy(unittest.TestCase):
    def test_deprecated_and_registry(self):
        code = """@Deprecated("Remplace par ListRow")
@Composable
fun OldRow(t: String) {}
@Composable fun A() {
    OldRow("x")
    Panel("Titre") {}
}"""
        registry = json.loads(json.dumps(REGISTRY))
        registry["legacy_components"] = [{"name": "Panel", "replacement": "SectionHeader"}]
        found = run(code, rules=["legacy"], registry=registry)
        self.assertEqual([(f.rule, f.line) for f in found], [("legacy.deprecated", 5), ("legacy.registry", 6)])
        self.assertIn("SectionHeader", found[1].message)
        self.assertEqual(run(code.replace("@Deprecated(\"Remplace par ListRow\")\n", ""), rules=["legacy"]), [])


class States(unittest.TestCase):
    def registry(self, name):
        registry = json.loads(json.dumps(REGISTRY))
        registry["screens_with_states"] = [{"composable": name, "states": ["loading", "empty", "error"]}]
        return registry

    def test_missing_and_present_evidence(self):
        code = """@Composable fun Partial(s: S) {
    if (s.items.isEmpty()) EmptyState("Rien", "Importer")
}
@Composable fun Complete(s: S) {
    if (s.busy) CircularProgressIndicator()
    else if (s.items.isEmpty()) EmptyState("Rien", "Importer")
    s.error?.let { Text(it, Modifier.testTag("complete-error")) }
}"""
        found = run(code, rules=["states"], registry=self.registry("Partial"))
        self.assertEqual(len(found), 1)
        self.assertIn("loading, error", found[0].message)
        self.assertEqual(run(code, rules=["states"], registry=self.registry("Complete")), [])
        self.assertIn("introuvable", run(code, rules=["states"], registry=self.registry("Absent"))[0].message)


class Inventory(unittest.TestCase):
    def test_tiers(self):
        files = {
            ADAPTIVE + "A.kt": "@Composable fun A() { SignatureSurface {}; Panel {} }",
            ADAPTIVE + "B.kt": "@Composable fun B() { ProductHero(\"a\", \"b\") {} }",
            ADAPTIVE + "C.kt": "@Composable fun C() { ListRow(\"a\") }",
            ADAPTIVE + "D.kt": "@Composable fun D() { Panel(\"x\") { Empty(\"rien\") } }",
            ADAPTIVE + "E.kt": "@Composable fun E() { Text(\"x\") }",
            ADAPTIVE + "F.kt": "fun pure() = 1",
        }
        tree = FakeTree(files)
        rows = gate.inventory(gate.load_sources(tree, REGISTRY), REGISTRY, None)
        self.assertEqual({r.path.rsplit("/", 1)[-1]: r.tier for r in rows}, {
            "A.kt": "signature V2", "B.kt": "produit (Run52)", "C.kt": "systeme de conception",
            "D.kt": "conteneurs seuls", "E.kt": "aucun composant partage"})


class RealWorkCode(unittest.TestCase):
    """Le controle est juge sur le code reel de Work, lu en lecture seule."""

    OLD = "b771707"   # direction V2 figee : croquis encore en traits
    HEAD = "b8f60a3"  # croquis volumiques, MapLibre, Sante detaillee
    NEXT = "eb058ea"
    LATEST = "98cb4fe"  # dernier HEAD Work observe

    def findings(self, ref):
        if not has_ref(ref):
            self.skipTest(f"commit {ref} absent de ce clone : `git fetch origin chatgpt/samsung-health-android-043`")
        return gate.run(gate.Tree(gate.ROOT, ref), REGISTRY)

    @staticmethod
    def where(findings, rule):
        return sorted((f.path.rsplit("/", 1)[-1], f.line) for f in findings if f.rule == rule)

    def test_old_stick_figures_are_found(self):
        found = self.findings(self.OLD)
        self.assertEqual(self.where(found, "figures.stick"), [("BodyMap.kt", 81), ("ExerciseDetails.kt", 626)])
        self.assertEqual(self.where(found, "motion.ungated"), [], "areAnimatorsEnabled() etait l'interrupteur d'alors")

    def test_head_baseline(self):
        found = self.findings(self.HEAD)
        self.assertEqual([f for f in found if f.severity == gate.ERROR], [])
        self.assertEqual(self.where(found, "figures.stick"), [])
        self.assertEqual(self.where(found, "motion.ungated"), [
            ("AdaptiveRoadmapScreen.kt", 204), ("CoachScreen.kt", 139),
            ("ProductHomeScreens.kt", 103), ("ProductHomeScreens.kt", 126)])
        self.assertEqual(self.where(found, "buttons.empty-primary"), [("AssistantScreen.kt", 472)])
        self.assertEqual(self.where(found, "drilldown.no-value"), [("ProductHomeScreens.kt", 75), ("ProductHomeScreens.kt", 76)])
        self.assertEqual(len(found), 7)

    def test_eb058ea(self):
        """eb058ea : memes sept avertissements, lignes decalees ; aucune regression introduite."""
        found = self.findings(self.NEXT)
        self.assertEqual([f for f in found if f.severity == gate.ERROR], [])
        self.assertEqual(self.where(found, "motion.ungated"), [
            ("AdaptiveRoadmapScreen.kt", 204), ("CoachScreen.kt", 139),
            ("ProductHomeScreens.kt", 100), ("ProductHomeScreens.kt", 123)])
        self.assertEqual(self.where(found, "buttons.empty-primary"), [("AssistantScreen.kt", 500)])
        self.assertEqual(self.where(found, "drilldown.no-value"), [("ProductHomeScreens.kt", 72), ("ProductHomeScreens.kt", 73)])
        self.assertEqual(len(found), 7)

    def test_latest_observed_head(self):
        found = self.findings(self.LATEST)
        self.assertEqual([f for f in found if f.severity == gate.ERROR], [])
        self.assertEqual(self.where(found, "figures.stick"), [])
        self.assertEqual(self.where(found, "motion.ungated"), [
            ("AdaptiveRoadmapScreen.kt", 204), ("CoachScreen.kt", 139),
            ("ProductHomeScreens.kt", 107), ("ProductHomeScreens.kt", 130)])
        self.assertEqual(self.where(found, "buttons.empty-primary"), [("AssistantScreen.kt", 500)])
        self.assertEqual(self.where(found, "drilldown.no-value"), [("ProductHomeScreens.kt", 79), ("ProductHomeScreens.kt", 80)])
        self.assertEqual(len(found), 7)


class Registry(unittest.TestCase):
    def test_decisions_left_to_work_are_empty(self):
        self.assertEqual(REGISTRY["legacy_components"], [])
        self.assertEqual(REGISTRY["screens_with_states"], [])
        self.assertIn("rememberSportMotion", REGISTRY["motion"]["gate_functions"])


if __name__ == "__main__":
    unittest.main()
