package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P8-D. Horloge évolutive, conclusions nommées, raccord « Ce que je sais ».
 * Données synthétiques. Les temps sont imprimés, jamais imposés.
 */
class SelfModelDTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val now = at("2026-11-04", "09:00")
    private val day = 86_400_000L

    @After fun purge() = SelfMemory.clear()

    @Test fun horlogeEvolutiveEgalLeCalculSansCache() {
        val journal = journal(listOf(
            squat("s1", "2026-10-20", 60.0),
            squat("s2", "2026-11-02", 62.5),
        ))
        SelfMemory.clear()
        val anchor = SelfModel.read(pack, journal, now)
        assertEquals(anchor, SelfModel.readUncached(pack, journal, now))
        assertSame(anchor, SelfModel.read(pack, journal, now))
        listOf(30_000L, 5 * 60_000L, 2 * 3_600_000L).forEach { delta ->
            val at = now + delta
            assertEquals(SelfModel.readUncached(pack, journal, at), SelfModel.read(pack, journal, at))
        }
        val hitsBeforeMidnight = SelfMemory.hits
        assertTrue(hitsBeforeMidnight >= 3)
        val midnight = at("2026-11-05", "00:00")
        assertEquals(SelfModel.readUncached(pack, journal, midnight), SelfModel.read(pack, journal, midnight))
        assertNotSame(anchor, SelfModel.read(pack, journal, midnight))
        val reuse = SelfMemory.hits.toDouble() / (SelfMemory.hits + SelfMemory.misses).coerceAtLeast(1)
        println("P8d clock hits=${SelfMemory.hits} misses=${SelfMemory.misses} reuse=$reuse")
    }

    @Test fun invalidationEtReouverture() {
        val base = journal(listOf(squat("s", "2026-11-02", 60.0)))
        SelfMemory.clear()
        val first = SelfModel.read(pack, base, now)
        val added = journal(listOf(squat("s", "2026-11-02", 60.0), squat("t", "2026-11-03", 65.0)))
        val afterSession = SelfModel.read(pack, added, now)
        assertNotSame(first, afterSession)
        assertEquals(SelfModel.readUncached(pack, added, now), afterSession)

        val corrected = journal(listOf(squat("s", "2026-11-02", 70.0)))
        val afterSeries = SelfModel.read(pack, corrected, now)
        assertEquals(70.0, afterSeries.findings.single { it.method == "STRENGTH_SERIES" }.values.single { it.code == "last" }.amount)
        assertEquals(SelfModel.readUncached(pack, corrected, now), afterSeries)

        val goal = journal(listOf(squat("s", "2026-11-02", 60.0)), goals = listOf(goal("course", "run", now + 40 * day)))
        val moved = journal(listOf(squat("s", "2026-11-02", 60.0)), goals = listOf(goal("course", "run", now + 10 * day)))
        assertNotSame(SelfModel.read(pack, goal, now), SelfModel.read(pack, moved, now))

        val pain = Pain("douleur", "genou", "droit", 3, at("2026-11-01", "08:00"), "squat", setOf("no_deep_squat"))
        val sore = base.copy(input = base.input.copy(pain = listOf(pain)))
        val afterPain = SelfModel.read(pack, sore, now)
        assertTrue(afterPain.findings.any { it.method == "CONSTRAINT_DECLARED" })
        assertEquals(SelfModel.readUncached(pack, sore, now), afterPain)
        assertTrue(afterPain.contracts.fatigue.any { it.nature == EpistemicNature.DECLARATION && it.physiologicalMeasurement == null })

        val secretAt = now - day
        val weight = Observation("poids", "weight", 81.25, "kg", secretAt, "Europe/Paris", Source(Origin.MEASURED, "synth", null, secretAt, SourceDataDomain.HEALTH))
        val granted = base.copy(
            observations = listOf(weight),
            health = HealthReadGrant.window(now - 2 * day, now + day),
            input = base.input.copy(settings = base.input.settings.copy(assistantHealthAccess = true)),
        )
        val visible = SelfModel.read(pack, granted, now)
        val revoked = granted.copy(input = granted.input.copy(settings = granted.input.settings.copy(assistantHealthAccess = false)))
        val hidden = SelfModel.read(pack, revoked, now)
        assertNotSame(visible, hidden)
        assertFalse(hidden.toString().contains("81.25"))
        assertEquals(SelfModel.readUncached(pack, revoked, now), hidden)

        val otherZone = base.copy(input = base.input.copy(settings = base.input.settings.copy(timeZoneId = "Pacific/Auckland")))
        assertNotSame(SelfModel.read(pack, base, now), SelfModel.read(pack, otherZone, now))

        SelfMemory.clear()
        val reopened = SelfModel.read(pack, base, now)
        assertEquals(SelfModel.readUncached(pack, base, now), reopened)
        assertEquals(0, SelfMemory.hits)
    }

    @Test fun conclusionsNommentProgressionStagnationEtInsuffisance() {
        val rising = (0 until 4).map { index ->
            squat("up-$index", LocalDate.parse("2026-09-01").plusDays(index * 16L).toString(), 50.0 + index * 5)
        }
        val progressed = SelfModel.readUncached(pack, journal(rising), now)
        val up = progressed.contracts.conclusions.single { it.findingId == progressed.findings.single { it.method == "STRENGTH_SERIES" }.id }
        assertEquals(ConclusionKind.PROGRESSION_OBSERVED, up.kind)
        assertEquals(EpistemicNature.DEDUCTION, up.nature)
        assertTrue(up.comparable >= SelfCriteria.STAGNATION_MIN_COMPARABLE)
        assertTrue(up.spanDays >= SelfCriteria.STAGNATION_MIN_SPAN_DAYS)
        assertEquals(SelfCriteria.STAGNATION_RELATIVE_BAND, up.relativeBand, 0.0)
        assertFalse(up.whyFr.contains("tu n'as pas fait de sport"))

        val flat = (0 until 4).map { index ->
            squat("flat-$index", LocalDate.parse("2026-09-01").plusDays(index * 16L).toString(), 60.0)
        }
        val stalled = SelfModel.readUncached(pack, journal(flat), now)
        assertEquals(ConclusionKind.STAGNATION, stalled.contracts.conclusions.single().kind)
        assertTrue(stalled.contracts.conclusions.single().whyFr.contains("2.5") || stalled.contracts.conclusions.single().whyFr.contains("0.025"))

        val alone = SelfModel.readUncached(pack, journal(listOf(squat("seul", "2026-11-02", 60.0))), now)
        assertEquals(ConclusionKind.INSUFFICIENT, alone.contracts.conclusions.single().kind)
        val empty = SelfModel.readUncached(pack, journal(emptyList()), now)
        val frequency = empty.findings.single { it.method == "FREQUENCY" }
        assertTrue(frequency.whyFr.contains("Aucune activité enregistrée"))
        assertFalse(frequency.whyFr.contains("tu n'as pas fait de sport"))
        assertTrue(frequency.whyFr.contains("n'est pas une inactivité"))
        assertTrue(empty.contracts.conclusions.none { it.nature == EpistemicNature.ESTIMATION })
        assertTrue(empty.contracts.fatigue.all { it.physiologicalMeasurement == null })
        assertTrue(progressed.contracts.handoffs.all { !it.executes })
    }

    @Test fun surfaceCeQueJeSaisEstUnMiroirExploitable() {
        assertEquals(15, SelfKnowledgeCorrespondence.fields.size)
        assertEquals(8, SelfKnowledgeCorrespondence.nodeKeys.size)
        assertTrue(SelfKnowledgeCorrespondence.fields.map { it.first }.distinct().size == SelfKnowledgeCorrespondence.fields.size)
        SelfKnowledgeCorrespondence.fields.forEach { (source, mirror) ->
            assertTrue(source.isNotBlank())
            assertTrue(mirror.isNotBlank())
        }
        assertEquals("3de621ee5ac8171fd765c02c86a8ad5929c5c6b7", SelfKnowledgeCorrespondence.SOURCE_COMMIT)
        assertEquals("goal:jambes", SelfNodeMirror.goal("jambes").key)
        assertEquals("activity:s", SelfNodeMirror.activity("s").key)
        assertEquals("set:s/set-s", SelfNodeMirror.setRecord("s", "set-s").key)
        assertEquals("health:weight|weight", SelfNodeMirror.health("weight", "weight").key)
        assertEquals("period:2026-11-01/2026-11-02", SelfNodeMirror.period(LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-02")).key)

        val activities = listOf(squat("s", "2026-11-02", 60.0))
        val journal = journal(activities, goals = listOf(goal("jambes", "legs", now + 40 * day)))
        val before = journal.input.activities
        val report = SelfModel.readUncached(pack, journal, now)
        val view = SelfKnowledgeSurface.project(report, assistantHealthAccess = false, emptyReasonFr = "Rien n'est encore appris.")
        assertTrue(view.beliefs.isNotEmpty())
        assertNull(view.emptyReasonFr)
        view.beliefs.forEach { belief ->
            assertTrue(belief.statementFr.isNotBlank())
            assertTrue(belief.evidence.isNotEmpty())
            assertFalse(belief.confidence.labelFr.any(Char::isDigit))
            assertFalse(belief.nature.labelFr.any(Char::isDigit))
            assertTrue(belief.reviewedOn <= LocalDate.parse("2026-11-04"))
        }
        assertTrue(view.proposals.all { !it.executed && it.status == SelfProposalStatusMirror.PROPOSED })
        val belief = view.beliefs.first()
        val intent = SelfKnowledgeSurface.contest(belief)
        assertEquals("correct_self_belief", intent.capability)
        assertFalse(intent.executes)
        assertEquals("Codex-P4", intent.authority)
        assertSame(before, journal.input.activities)
        assertEquals(before, journal.input.activities)

        val secretAt = now - day
        val weight = Observation("poids", "weight", 81.25, "kg", secretAt, "Europe/Paris", Source(Origin.MEASURED, "synth", null, secretAt, SourceDataDomain.HEALTH))
        val granted = journal.copy(
            observations = listOf(weight),
            health = HealthReadGrant.window(now - 2 * day, now + day),
            input = journal.input.copy(settings = journal.input.settings.copy(assistantHealthAccess = true)),
        )
        val healthReport = SelfModel.readUncached(pack, granted, now)
        val closed = SelfKnowledgeSurface.project(healthReport, assistantHealthAccess = false, emptyReasonFr = "Accès santé absent.")
        assertTrue(closed.beliefs.none { belief -> belief.evidence.any { it.node.key.startsWith("health:") } })
        val opened = SelfKnowledgeSurface.project(healthReport, assistantHealthAccess = true, emptyReasonFr = "Accès santé absent.")
        assertTrue(opened.beliefs.any { belief -> belief.evidence.any { it.node.key.startsWith("health:") } })
        assertTrue(opened.beliefs.none { it.nature == SelfKnowledgeNatureMirror.ESTIMATED })
    }

    @Test fun profilReutilisation20000() {
        val journal = history(20_000)
        SelfMemory.clear()
        val coldStarted = System.nanoTime()
        val cold = SelfModel.read(pack, journal, now)
        val coldMs = (System.nanoTime() - coldStarted) / 1_000_000
        val warmSame = LongArray(3) {
            val started = System.nanoTime()
            assertSame(cold, SelfModel.read(pack, journal, now))
            (System.nanoTime() - started) / 1_000_000
        }
        val offsets = longArrayOf(30_000L, 5 * 60_000L, 2 * 3_600_000L)
        val warmMoved = LongArray(offsets.size) { index ->
            val at = now + offsets[index]
            val started = System.nanoTime()
            val read = SelfModel.read(pack, journal, at)
            val elapsed = (System.nanoTime() - started) / 1_000_000
            assertEquals(SelfModel.readUncached(pack, journal, at), read)
            elapsed
        }
        println("P8d 20000 coldMs=$coldMs warmSame=${warmSame.joinToString(",")} warmMoved=${warmMoved.joinToString(",")} hits=${SelfMemory.hits} misses=${SelfMemory.misses}")
        assertEquals(cold, SelfModel.readUncached(pack, journal, now))
    }

    private fun history(count: Int): SelfJournal {
        val activities = ArrayList<Activity>(count)
        for (index in 0 until count) {
            val date = LocalDate.parse("2012-01-01").plusDays(index.toLong() % 1_400)
            val id = "d20-$index"
            activities += Activity(
                id = id, sport = "strength", at = ZonedDateTime.of(date, LocalTime.of(18, 0), paris).toInstant().toEpochMilli(),
                zone = "Europe/Paris", duration = 1_800,
                sources = listOf(Source(Origin.MANUAL, "synthétique", "row-$id", 0, SourceDataDomain.USER_FILE)),
                sets = listOf(SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, 0, Load(LoadKind.BAR_TOTAL, 60.0, tare = 20.0), reps = 5, techniqueOk = true)),
            )
        }
        return journal(activities, goals = listOf(goal("jambes", "legs", now + 40 * day)))
    }

    private fun journal(
        activities: List<Activity>,
        goals: List<Goal> = emptyList(),
        zone: String? = "Europe/Paris",
    ) = SelfJournal(
        Input(activities, goals, emptyList(), emptyList(), Settings(timeZoneId = zone, easyPace = 390, coachMaxMinutes = 60)),
    )

    private fun goal(id: String, quality: String, deadline: Long?) =
        Goal(id, "Objectif $id", quality, quality, null, "qualité", 1.0, deadline, GoalStatus.ACTIVE, now, now)

    private fun manual(id: String) = listOf(Source(Origin.MANUAL, "synthétique", id, 0, SourceDataDomain.USER_FILE))

    private fun squat(id: String, date: String, kg: Double) = Activity(
        id = id, sport = "strength", at = at(date, "18:00"), zone = "Europe/Paris", duration = 3_600, sources = manual(id),
        sets = listOf(SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, at(date, "18:10"), Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 5, techniqueOk = true)),
    )

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()
}
