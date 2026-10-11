package com.programmesport.visual.explorer

import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.Point
import com.programmesport.visual.BenchPress
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.guide.Stage
import com.programmesport.visual.guide.TouchTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseExplorerTest {
    private val a = AnatomyV2.default
    private val explorer = ExerciseExplorer(Guides.of("bench")!!, BenchPress, a.taxonomy, a.exercises)
    private fun run(s: ExplorerState, vararg e: ExplorerEvent): Pair<ExplorerState, List<ExplorerEffect>> =
        e.fold(s to emptyList()) { (st, fx), ev -> explorer.reduce(st, ev).let { (n, f) -> n to fx + f } }

    @Test
    fun timelineFollowsTheGuideTempoAndBreathing() {
        val tl = explorer.timeline
        assertEquals(listOf(Stage.ECCENTRIC, Stage.BOTTOM, Stage.CONCENTRIC, Stage.LOCKOUT), tl.segments.map { it.phase.stage })
        assertEquals(2.5f, tl.segments[0].seconds, 1e-3f)
        // Départ bras tendus (phase 0), contact (1) au bout de la descente, retour bras tendus.
        assertEquals(0f, tl.at(0f).rigPhase, 1e-3f)
        assertEquals(1f, tl.at(2.6f).rigPhase, 1e-3f)
        assertEquals(0f, tl.at(tl.segments[2].endS + 0.1f).rigPhase, 1e-3f)
        assertTrue(tl.at(1.25f).rigPhase in 0.4f..0.6f)
        assertEquals("Garder l'air, gainé", tl.at(1f).segment.breathing?.labelFr)
        // Un tempo prescrit remplace les repères.
        val p = tl.withPrescription(4f, 1f, null, 0f)
        assertEquals(4f, p.segments[0].seconds, 1e-3f)
        assertEquals(RepTimeline.MIN_HOLD, p.segments[3].seconds, 1e-3f)
    }

    @Test
    fun theSessionTempoNotationIsReadWithoutGuessing() {
        val t = RepTimeline.parseTempo("3 / 1 / 2")!!
        assertEquals(3f, t.eccentricS); assertEquals(1f, t.bottomS); assertEquals(2f, t.concentricS); assertEquals(0f, t.topS)
        val x = RepTimeline.parseTempo("2,5/0/x/1")!!
        assertNull(x.concentricS); assertEquals(2.5f, x.eccentricS); assertEquals(1f, x.topS); assertEquals("2,5 / 0 / x / 1", x.textFr)
        // Mêmes phases, autres écritures (WC-PEDAGOGY-C02) : compacte des programmes de course, tirets des médias.
        listOf("3111", "3-1-1-1", "3 / 1 / 1 / 1").forEach { n ->
            val c = RepTimeline.parseTempo(n)!!
            assertEquals(n, listOf(3f, 1f, 1f, 1f), listOf(c.eccentricS, c.bottomS, c.concentricS, c.topS))
        }
        assertNull(RepTimeline.parseTempo("20X1")!!.concentricS)
        listOf(null, "", "2 / 1", "X / 1 / 2", "311", "31111", "3-1", "0111", "2 / -1 / 2", "2 / 1 / 2 / 1 / 1", "2 / NaN / 2", "40 / 1 / 2", "0 / 1 / 2", "2 / X / 2").forEach {
            assertNull("illisible : $it", RepTimeline.parseTempo(it))
        }
        // La frise suit la prescription ; la clé d'état sauvegardé change avec elle (autre timeline).
        val tl = explorer.timeline.withPrescription(t)
        assertEquals(3f, tl.segments.first { it.phase.stage == Stage.ECCENTRIC }.seconds, 1e-3f)
        assertEquals(2f, tl.segments.first { it.phase.stage == Stage.CONCENTRIC }.seconds, 1e-3f)
    }

    @Test
    fun reducedMotionRefusesAutoplayButKeepsScrubAndSteps() {
        val (s, fx) = run(ExplorerState(reducedMotion = true), ExplorerEvent.Play, ExplorerEvent.Tick(0.5f))
        assertFalse(s.playing); assertEquals(0f, s.t)
        assertTrue(fx.any { it is ExplorerEffect.Announce })
        val (s2, _) = run(s, ExplorerEvent.ScrubStart(0.5f), ExplorerEvent.ScrubEnd)
        assertTrue(s2.t > 0f)
        val (s3, _) = run(s2, ExplorerEvent.NextStep)
        assertTrue(s3.t != s2.t)
    }

    @Test
    fun hapticsFollowGesturesNotPlayback() {
        val (_, auto) = run(ExplorerState(), ExplorerEvent.Play, *Array(40) { ExplorerEvent.Tick(0.1f) })
        assertTrue("la lecture seule ne vibre pas", auto.none { it is ExplorerEffect.Haptic })
        val (_, scrub) = run(ExplorerState(), ExplorerEvent.ScrubStart(0f), *Array(20) { ExplorerEvent.Scrub(it / 19f) }, ExplorerEvent.ScrubEnd)
        val boundaries = scrub.count { it == ExplorerEffect.Haptic(HapticKind.PHASE_BOUNDARY) }
        assertEquals("une vibration par étape franchie", explorer.timeline.segments.size - 1, boundaries)
    }

    @Test
    fun tappingAMarkerOpensItsCuesAndTappingEmptySpaceClears() {
        val s0 = ExplorerState(t = 2.6f)
        val scene = explorer.scene(s0)
        val m = scene.markers.first { it.anchor == Anchor.CHEST_CONTACT }
        val (s1, fx) = run(s0, ExplorerEvent.Tap(m.badge))
        assertEquals(Selection.Marker(Anchor.CHEST_CONTACT), s1.selection)
        assertTrue(fx.contains(ExplorerEffect.Haptic(HapticKind.SELECTION)))
        val card = explorer.info(s1.selection!!)
        assertTrue(card.lines.any { "bas des pectoraux" in it.first })
        assertTrue("le rebond est lié au point de contact", card.errors.any { it.id == "err-bounce" })
        val vb = scene.scene.viewBox
        val (s2, _) = run(s1, ExplorerEvent.Tap(Point(vb.left + 5f, vb.top + 5f)))
        assertNull(s2.selection)
    }

    @Test
    fun tappingAMuscleGivesItsRoleAndTheRoleFilterHidesIt() {
        val s0 = ExplorerState(t = 2.6f, layers = setOf(Layer.MUSCLES))
        val scene = explorer.scene(s0)
        val zone = scene.touch.first { (it.target as? TouchTarget.Muscle)?.structure?.contains("triceps") == true }
        // Le centre de la bande, au milieu du bras (loin du coude, dont la zone est prioritaire).
        val c = zone.polygon.let { p -> Point(p.map { it.x }.average().toFloat(), p.map { it.y }.average().toFloat()) }
        assertTrue(zone.contains(c))
        val (s1, _) = run(s0, ExplorerEvent.Tap(c))
        val sel = s1.selection as Selection.Muscle
        val card = explorer.info(sel)
        assertEquals("Muscle principal", card.subtitleFr)
        assertTrue(card.lines.first().second.startsWith("Tend les coudes"))
        val (s2, _) = run(s0.copy(roles = MuscleRole.entries.toSet() - MuscleRole.PRIMARY), ExplorerEvent.Tap(c))
        // Le triceps filtré ne se sélectionne plus ; un muscle encore visible sous le doigt peut l'être.
        val after = s2.selection
        assertTrue("un muscle filtré ne se sélectionne pas", after !is Selection.Muscle || !after.structure.contains("triceps"))
        assertTrue(after !is Selection.Muscle || explorer.info(after).subtitleFr != "Muscle principal")
    }

    @Test
    fun explicitSelectionMatchesTouchAndRefusesHiddenTargets() {
        // Chaque cible de la scène, sélectionnée sans coordonnées, donne la même sélection et les mêmes retours qu'au toucher.
        val s0 = ExplorerState(t = 2.6f, layers = Layer.DEFAULT + Layer.JOINTS)
        val scene = explorer.scene(s0)
        val targets = explorer.accessibleTargets(scene)
        assertTrue(targets.any { it.first is TouchTarget.Marker } && targets.any { it.first is TouchTarget.Joint } && targets.any { it.first is TouchTarget.Muscle })
        assertEquals(targets.size, targets.map { it.first }.toSet().size)
        var compared = 0
        targets.forEach { (target, label) ->
            val zone = scene.touch.first { it.target == target }
            val (byTouch, fxTouch) = explorer.reduce(s0, ExplorerEvent.Tap(zone.center))
            val (byAction, fxAction) = explorer.reduce(s0, ExplorerEvent.SelectTarget(target))
            assertTrue(label.isNotBlank())
            if (scene.touch.firstOrNull { it.contains(zone.center) }?.target == target) {
                assertEquals(byTouch.selection, byAction.selection); assertEquals(fxTouch, fxAction); compared++
            }
        }
        assertTrue("pastilles et articulations au moins", compared >= targets.count { it.first !is TouchTarget.Muscle })
        // Couche masquée, rôle filtré, articulation inconnue : ignorés, sans retour.
        val joint = targets.first { it.first is TouchTarget.Joint }.first
        assertEquals(ExplorerState() to emptyList<ExplorerEffect>(), explorer.reduce(ExplorerState(), ExplorerEvent.SelectTarget(joint)))
        val primary = ExplorerState(t = 2.6f, layers = setOf(Layer.MUSCLES), roles = MuscleRole.entries.toSet() - MuscleRole.PRIMARY)
        val triceps = explorer.scene(primary.copy(roles = MuscleRole.entries.toSet())).touch
            .first { (it.target as? TouchTarget.Muscle)?.structure?.contains("triceps") == true }.target
        assertTrue(explorer.reduce(primary.copy(roles = MuscleRole.entries.toSet()), ExplorerEvent.SelectTarget(triceps)).first.selection is Selection.Muscle)
        assertNull(explorer.reduce(primary, ExplorerEvent.SelectTarget(triceps)).first.selection)
        // Un muscle filtré n'est ni peint ni dans la carte de toucher : l'image et le toucher disent la même chose.
        assertTrue(explorer.scene(primary).touch.none { it.target == triceps })
        assertTrue(explorer.accessibleTargets(explorer.scene(primary)).none { it.first == triceps })
        assertNull(explorer.reduce(s0, ExplorerEvent.SelectTarget(TouchTarget.Joint("inconnue"))).first.selection)
        // null efface, avec annonce.
        val selected = explorer.reduce(s0, ExplorerEvent.SelectTarget(targets.first().first)).first
        val (cleared, fx) = explorer.reduce(selected, ExplorerEvent.SelectTarget(null))
        assertNull(cleared.selection); assertTrue(fx.contains(ExplorerEffect.Announce("Sélection effacée")))
    }

    @Test
    fun jointsAreTouchableOnlyWhenTheirLayerIsVisible() {
        val s0 = ExplorerState(t = 2.6f)
        assertTrue(explorer.scene(s0).touch.none { it.target is TouchTarget.Joint })
        val s1 = s0.copy(layers = s0.layers + Layer.JOINTS)
        val elbow = explorer.scene(s1).touch.first { it.target == TouchTarget.Joint("elbow") }
        val (s2, _) = run(s1, ExplorerEvent.Tap(elbow.center))
        assertEquals(Selection.Joint("elbow"), s2.selection)
        assertTrue(explorer.info(s2.selection!!).lines.first().second.contains("poignet"))
    }

    @Test
    fun theRoleFilterChangesWhatIsPaintedNotOnlyWhatIsTouchable() {
        val all = explorer.scene(ExplorerState(t = 2.6f)).scene.ops
        val noPrimary = explorer.scene(ExplorerState(t = 2.6f, roles = MuscleRole.entries.toSet() - MuscleRole.PRIMARY)).scene.ops
        assertTrue("le filtre retire les couleurs des muscles principaux", all != noPrimary)
        assertTrue("moins de halos colorés sans les principaux", noPrimary.count { it is com.programmesport.anatomy.DrawOp.Glow } < all.count { it is com.programmesport.anatomy.DrawOp.Glow })
    }

    @Test
    fun corruptNativeEventsAreIgnored() {
        val s0 = ExplorerState(t = 1f, zoom = 2f)
        listOf(ExplorerEvent.Pinch(Float.NaN, Point(0f, 0f)), ExplorerEvent.Pinch(0f, Point(0f, 0f)), ExplorerEvent.Tap(Point(Float.POSITIVE_INFINITY, 0f)),
            ExplorerEvent.Pan(Float.NaN, 0f), ExplorerEvent.Scrub(Float.NaN), ExplorerEvent.Tick(-1f)).forEach { e ->
            val (s1, fx) = explorer.reduce(s0, e)
            assertEquals(s0, s1); assertTrue(fx.isEmpty())
        }
    }

    @Test
    fun playbackUsesTheLightRenderingAndAPausedFrameTheFullOne() {
        val playing = explorer.scene(ExplorerState(t = 1f, playing = true)).scene.ops.size
        val paused = explorer.scene(ExplorerState(t = 1f, playing = false, layers = Layer.DEFAULT - Layer.CUES - Layer.ALIGNMENT - Layer.GHOST - Layer.TRAJECTORY)).scene.ops.size
        println("opérations par image : lecture $playing, arrêt $paused")
        assertTrue(playing < paused * 0.8f)
    }

    @Test
    fun selectingAnErrorShowsItsFaultAtTheRightStep() {
        val (s, _) = run(ExplorerState(), ExplorerEvent.SelectError("err-hips"))
        assertEquals(Stage.CONCENTRIC, explorer.timeline.at(s.t).segment.phase.stage)
        val scene = explorer.scene(s)
        assertTrue("posture fautive dessinée", scene.scene.labels.any { it.text.startsWith("✗") })
        assertEquals("Alléger la charge", explorer.info(s.selection!!).subtitleFr)
    }

    @Test
    fun zoomIsBoundedKeepsTheFocusAndSignalsTheLimitOnce() {
        val focus = Point(500f, 600f)
        val (s, fx) = run(ExplorerState(), ExplorerEvent.Pinch(3f, focus), ExplorerEvent.Pinch(3f, focus), ExplorerEvent.Pinch(1.2f, focus))
        assertEquals(ExerciseExplorer.MAX_ZOOM, s.zoom)
        assertEquals(1, fx.count { it == ExplorerEffect.Haptic(HapticKind.LIMIT) })
        val (s2, _) = run(s, ExplorerEvent.Pan(100000f, 100000f))
        assertTrue("le cadre ne quitte pas la figure", kotlin.math.abs(s2.panX) < 1000f && kotlin.math.abs(s2.panY) < 1000f)
        val (s3, _) = run(s2, ExplorerEvent.DoubleTap(focus))
        assertEquals(1f, s3.zoom); assertEquals(0f, s3.panX)
    }

    @Test
    fun setupViewShowsTheBarInTheHooksWithSetupMarkers() {
        val (s, _) = run(ExplorerState(), ExplorerEvent.ShowSetup(true))
        val scene = explorer.scene(s)
        assertTrue(scene.markers.any { it.anchor == Anchor.EYES } && scene.markers.any { it.anchor == Anchor.SAFETY })
        assertTrue(explorer.describe(s).contains("Installation"))
    }

    @Test
    fun viewportFollowsZoomAndPanAndStaysOnTheFigure() {
        val base = explorer.viewport(ExplorerState())
        val zoomed = run(ExplorerState(), ExplorerEvent.Pinch(2f, Point((base.left + base.right) / 2, (base.top + base.bottom) / 2))).first
        val vp = explorer.viewport(zoomed)
        assertEquals(base.width / 2, vp.width, 1e-3f)
        assertEquals(base.height / 2, vp.height, 1e-3f)
        val far = run(zoomed, ExplorerEvent.Pan(-1e6f, -1e6f)).first
        val clamped = explorer.viewport(far)
        assertTrue("le cadre zoomé reste dans la figure", clamped.left >= base.left - 1e-3f && clamped.right <= base.right + 1e-3f &&
            clamped.top >= base.top - 1e-3f && clamped.bottom <= base.bottom + 1e-3f)
    }

    @Test
    fun theFrameIsStableThroughTheRepAndHoldsEveryMarker() {
        // Les cinq guides : même cadre à chaque instant, pastilles toujours dans le cadre (rien ne saute ni ne sort).
        Guides.IDS.forEach { id ->
            val ex = ExerciseExplorer(Guides.of(id)!!, com.programmesport.visual.ExerciseMotions.of(id)!!, a.taxonomy, a.exercises)
            val frame = ex.prepareFrame()
            (0..8).map { it * ex.timeline.durationS / 8.5f }.forEach { t ->
                val vp = ex.viewport(ExplorerState(t = t))
                listOf(frame.left to vp.left, frame.top to vp.top, frame.right to vp.right, frame.bottom to vp.bottom).forEach { (e, v) -> assertEquals(e, v, 1e-2f) }
                ex.scene(ExplorerState(t = t)).markers.forEach { m ->
                    assertTrue("$id : pastille ${m.number} à t=$t hors cadre", m.badge.x in frame.left..frame.right && m.badge.y in frame.top..frame.bottom)
                }
            }
        }
    }
}
