package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class TeachingTimerTest {
    private val plan = ContentPack.load().templates.first { it.id == "foundation" }
    private var sequence = 0

    private fun action(
        s: Session,
        kind: ActionKind,
        at: Long = 1000,
        mono: Long = at,
        boot: String = "boot",
    ) = SessionReducer.apply(s, Action("timer-${++sequence}", s.id, kind, at, mono, boot))

    @Test
    fun durationTimerDoesNotStartOrValidateByOpeningTheSession() {
        val session = SessionReducer.start("test", plan, 0)
        assertNull(session.workTimer)
        val running = action(session, ActionKind.START_TIMER)
        assertEquals(240, running.workTimer!!.seconds)
        assertEquals(0, SessionReducer.remaining(running.workTimer!!, 300000, 300000, "boot"))
        assertTrue(running.actual.isEmpty())
        assertEquals(session.current, running.current)
        assertEquals(Stage.WARMUP, running.stage)
    }

    @Test
    fun secondsRemainReadableForEveryPrescribedRestAndLongDurations() {
        val all =
            ContentPack.load().templates.flatMap { it.steps }.map { it.rest } +
                listOf(90, 240, 3600, 86400)
        all.forEach { n ->
            val units=mapOf("j" to 86400,"h" to 3600,"min" to 60,"s" to 1)
            val parsed=Regex("([0-9]+) (j|h|min|s)").findAll(SessionReducer.minutesLabel(n))
                .sumOf { it.groupValues[1].toLong()*units.getValue(it.groupValues[2]) }
            assertEquals(n.toLong(),parsed)
        }
        assertEquals("1 min 30 s", SessionReducer.minutesLabel(90))
        assertEquals("4 min", SessionReducer.minutesLabel(240))
        val timer = Timer(0, 0, "old", 240)
        assertNull(SessionTime.remaining(timer, BenchmarkClock(4000000000000, 0, "new")).seconds)
    }

    @Test
    fun aPausedWorkClockSurvivesSerializationAndRestart() {
        var s = action(SessionReducer.start("test", plan, 0), ActionKind.START_TIMER)
        s = action(s, ActionKind.PAUSE_TIMER, 41000)
        assertEquals(200, s.workTimer!!.frozen)
        s = Codec.json.decodeFromString<Session>(Codec.json.encodeToString(Session.serializer(), s))
        assertEquals(200, SessionReducer.remaining(s.workTimer!!, 999000, 0, "new"))
        s = action(s, ActionKind.START_TIMER, 1000000, 500, "new")
        assertEquals(180, SessionReducer.remaining(s.workTimer!!, 1020000, 20500, "new"))
        assertTrue(s.actual.isEmpty())
    }

    @Test
    fun globalPauseDoesNotRestartAnAlreadyPausedWorkTimer() {
        var s = action(SessionReducer.start("test", plan, 0), ActionKind.START_TIMER)
        s = action(s, ActionKind.PAUSE_TIMER, 11000)
        s = action(s, ActionKind.PAUSE, 21000)
        s = action(s, ActionKind.RESUME, 81000)
        assertEquals(230, s.workTimer!!.frozen)
        assertEquals(230, SessionReducer.remaining(s.workTimer!!, 190000, 190000, "boot"))
    }

    @Test
    fun leavingAnExerciseClearsItsWorkClockWithoutCreatingAResult() {
        var s = action(SessionReducer.start("test", plan, 0), ActionKind.START_TIMER)
        s = action(s, ActionKind.OCCUPIED, 10000)
        assertNull(s.workTimer)
        assertTrue(s.actual.isEmpty())
        assertTrue(s.pending.contains(plan.steps.first().id))
    }

    @Test
    fun oldSessionPayloadAndCompleteTeachingPackRemainReadable() {
        val old =
            """{"id":"old","plan":${Codec.json.encodeToString(Plan.serializer(),plan)},"started":0,"current":"${plan.steps.first().id}"}"""
        assertNull(Codec.json.decodeFromString<Session>(old).workTimer)
        ContentPack.load().exercises.forEach { e ->
            assertTrue("Missing steps for ${e.id}", e.technique.steps.size >= 4)
            assertTrue(e.technique.checks.size >= 2)
            assertTrue(e.technique.counting.isNotBlank())
        }
    }
}
