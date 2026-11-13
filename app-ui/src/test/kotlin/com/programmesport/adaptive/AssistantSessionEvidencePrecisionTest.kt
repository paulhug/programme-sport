package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.copilot.CopilotReadings
import com.programmesport.experience.copilot.SelfNode
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SDK written only: production assistantWorld and its real CopilotReadings delegate, without a reader stub. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AssistantSessionEvidencePrecisionTest {
    private val pack = ContentPack.load()
    private val clock = BenchmarkClock(1800000000000, 10000, "SYNTHETIC-evidence")
    private fun start(load: Load, id: String = "source", exercise: String = "bench", perSide: Boolean = false, origin: BenchmarkClock = clock): Session {
        val step = Step("step-$id", exercise, Block.MAIN, 2, reps = 5.takeIf { exercise != "run" }, distanceM = 333.125.takeIf { exercise == "run" }, rest = 90, load = load, perSide = perSide, instruction = "", purpose = "")
        return SessionReducer.start(id, Plan("plan-$id", "SYNTHETIC précision", "strength", listOf(step)), origin.wall, origin)
    }
    private fun record(load: Load, id: String = "source", exercise: String = "bench", perSide: Boolean = false,
        distanceM: Double? = null, rpe: Double? = 7.125, origin: BenchmarkClock = clock): Session {
        val initial = start(load, id, exercise, perSide, origin)
        val step = initial.plan.steps.single()
        val actual = SetResult("result-$id", step.id, exercise, Block.MAIN, 1, origin.wall + 1000, load,
            reps = step.reps, distanceM = distanceM, rpe = rpe, perSide = perSide)
        val saved = SessionReducer.apply(initial, Action("validate-$id", id, ActionKind.VALIDATE, origin.wall + 1000, origin.mono + 1000, origin.boot, actual))
        return SessionReducer.apply(saved, Action("finish-$id", id, ActionKind.ABORT, origin.wall + 2000, origin.mono + 2000, origin.boot))
    }
    private fun world(vararg sources: Session): AssistantWorld {
        val entries = sources.flatMap { source -> buildList {
            add(Entry("head-${source.id}", source.id, "session", source.started, source.finished ?: source.started, "UTC", Codec.json.encodeToString(Session.serializer(), source)))
            if (source.finished != null) add(Entry("activity-${source.id}", source.id, "activity", source.started, source.finished ?: source.started, "UTC",
                Codec.json.encodeToString(Activity.serializer(), SessionReducer.activity(source, "UTC"))))
        } }
        return assistantWorld(Snapshot(entries, true), pack, clock.wall + 10000, ZoneOffset.UTC)
    }
    private fun selected(source: Session) = requireNotNull(CopilotReadings.selection(SelfNode.SetRecord(source.id, source.actual.single().id), "set-load"))
    private fun read(world: AssistantWorld, selection: AssistantContextSelection) = requireNotNull(requireNotNull(world.objectReader).read(selection, world))
    private fun actual(reading: ObjectReading) = reading.facts.single { it.startsWith("Réalisé —") }

    @Test fun correctedBarTotalAndRecordedFractionalTareReachTheRealReaderAndFigureWithoutTheOldRoundedSummary() {
        val original = record(Load(LoadKind.BAR_TOTAL, 55.125, "bar20", 20.125), rpe = 7.5)
        val prior = original.actual.single()
        val result = prior.copy(load = prior.load.copy(kg = 50.0625), rpe = 8.125)
        val corrected = SessionReducer.apply(original, Action("correct", original.id, ActionKind.EDIT_RESULT,
            clock.wall + 3000, clock.mono + 3000, clock.boot, result, prior.id))
        val reading = read(world(corrected), selected(corrected))
        val fact = actual(reading)
        assertTrue(fact, fact.contains("50,0625 kg au total, barre comprise"))
        assertTrue(fact, fact.contains("tare enregistrée : 20,125 kg"))
        assertTrue(fact, fact.contains("RPE 8,125/10 déclaré"))
        assertTrue(fact, fact.contains("repos réel inconnu"))
        assertFalse(fact.contains("55,125")); assertFalse(fact.contains("29,9375"))
        assertEquals("50,0625", reading.figures.single { it.label == "kg déclarés" }.value)
        assertFalse(reading.facts.any { it.endsWith("(Journal)") }) // The delegated one-decimal known summary is not sent as a second actual fact.
        assertTrue(reading.entities.contains(SelfNode.SetRecord(corrected.id, result.id).key))
        assertEquals(result.id, corrected.actual.single().id); assertEquals(prior.at, corrected.actual.single().at)
        assertEquals(result, corrected.actual.single())
        val removed = world()
        assertNull(requireNotNull(removed.objectReader).read(selected(corrected), removed))
    }

    @Test fun fractionalPairsKeepKgPerHandAndPerSideWithoutDoubleCountingOrUsingTheirRoundedFigure() {
        val source = record(Load(LoadKind.PAIR, 12.0625, "dumbbells"), perSide = true)
        val reading = read(world(source), selected(source))
        val fact = actual(reading)
        assertTrue(fact, fact.contains("2 × 12,0625 kg (12,0625 kg/main)"))
        assertTrue(fact, fact.contains("par côté"))
        assertFalse(fact.contains("24,125")); assertFalse(fact.contains("tare enregistrée"))
        assertEquals("12,0625", reading.figures.single { it.label == "kg déclarés" }.value)
        assertTrue(reading.limits.any { it.contains("ne sont pas additionnés") })
        assertNull(source.actual.single().load.tare)
    }

    @Test fun explicitBandAndBodyweightOrAddedUnknownTareStayDistinctAndDoNotAcquireAnEquivalentMass() {
        val cases = listOf(Load(LoadKind.BAND, equipment = "band", band = "rouge 12,0625 / marque") to "élastique rouge 12,0625 / marque",
            Load(LoadKind.BODYWEIGHT) to "poids du corps", Load(LoadKind.ADDED_UNKNOWN_TARE, 7.03125, "support") to "7,03125 kg ajoutés · tare inconnue")
        cases.forEachIndexed { index, (load, expected) ->
            val source = record(load, id = "typed-$index")
            val reading = read(world(source), selected(source))
            val fact = actual(reading)
            assertTrue(fact, fact.contains(expected))
            assertFalse(fact.contains("tare enregistrée")); assertFalse(fact.contains("0 kg"))
            if (load.kg == null) assertTrue(reading.figures.none { it.label == "kg déclarés" })
            assertEquals(load, source.actual.single().load)
        }
        val unknown = start(Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar20"))
        val reading = read(world(unknown), AssistantContextSelection("session", unknown.id, reading = "step:${unknown.current}"))
        assertTrue(reading.facts.none { it.startsWith("Réalisé —") })
        assertFalse(reading.text.contains("0 kg"))
        assertTrue(reading.text.contains("Charge inconnue"))
        assertTrue(unknown.actual.isEmpty())
    }

    @Test fun measuredDistanceAndEffortKeepTheirPrecisionWhileMissingTimeRestAndRirStayUnknown() {
        val source = record(Load(LoadKind.BODYWEIGHT), exercise = "run", distanceM = 333.0625, rpe = 7.125)
        val reading = read(world(source), selected(source))
        val fact = actual(reading)
        assertTrue(fact, fact.contains("333,0625 m"))
        assertTrue(fact, fact.contains("RPE 7,125/10 déclaré"))
        assertTrue(fact, fact.contains("repos réel inconnu"))
        assertFalse(fact.contains("333,06 m")); assertFalse(fact.contains("0 s"))
        assertNull(source.actual.single().seconds); assertNull(source.actual.single().rir); assertNull(source.actual.single().realRest)
    }

    @Test fun delegatedCalculatedComparisonsAndPrescriptionsAreNotReformattedAsExactMeasuredValues() {
        val a = record(Load(LoadKind.BAR_TOTAL, 50.0625, "bar20", 20.125))
        val b = record(Load(LoadKind.BAR_TOTAL, 45.03125, "bar20", 20.125), id = "previous",
            origin = clock.copy(wall = clock.wall - 10000, mono = 0))
        val w = world(b, a)
        val selection = AssistantContextSelection("session", a.id)
        val delegate = requireNotNull(CopilotReadings(TodayAnatomy.shared.catalog).read(selection, w))
        val reading = read(w, selection)
        assertEquals(delegate.figures, reading.figures)
        assertTrue(reading.limits.containsAll(delegate.limits))
        val step = a.plan.steps.single()
        val focused = read(w, AssistantContextSelection("session", a.id, reading = "step:${step.id}"))
        assertTrue(focused.facts.contains("Charge prescrite pour cette étape : ${step.load.label()}."))
        assertTrue(actual(focused).contains("50,0625"))
        assertEquals(50.0625, a.actual.single().load.kg!!, 0.0)
    }
}
