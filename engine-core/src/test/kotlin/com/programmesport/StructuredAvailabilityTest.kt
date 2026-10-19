package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * StructuredAvailability — P2 famille 1 : budgets par jour déclarés, inconnu ≠ absence,
 * filtrage honnête du jour courant, aucune dette créée.
 */
class StructuredAvailabilityTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun runGoal() = Goal(
        "g", "Course · 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun input() = Input(emptyList(), listOf(runGoal()), emptyList(), equipment, Settings(easyPace = 390))

    @Test
    fun `jour inconnu - aucune seance ecartee, l'inconnu n'est pas une absence`() {
        val t = Coach.build(pack, input(), emptyList(), now)
        val report = StructuredAvailability.filterByToday(t, StructuredAvailability.WeeklyAvailability(), now)
        assertNull(report.todayMinutes)
        assertTrue("aucune séance écartée sans budget déclaré", report.filtered.isEmpty())
        assertTrue(report.unknowns.any { it.contains("non déclaré") })
    }

    @Test
    fun `budget du jour depasse - seances ecartees et dites, aucun rattrapage`() {
        val t = Coach.build(pack, input(), emptyList(), now)
        val today = StructuredAvailability.dayOfWeek(now)
        val minSession = t.sessions.minOfOrNull { it.estimatedMinutes } ?: 20
        val availability = StructuredAvailability.WeeklyAvailability(minutesByDay = mapOf(today to (minSession - 1).coerceAtLeast(1)))
        val report = StructuredAvailability.filterByToday(t, availability, now)
        assertEquals((minSession - 1).coerceAtLeast(1), report.todayMinutes)
        // Les séances trop longues sont dites, sans jamais être « reportées ».
        report.filtered.forEach { f ->
            assertTrue(f.contains("écartée"))
            assertTrue(f.contains("rattrapé"))
        }
    }

    @Test
    fun `budget suffisant - rien n'est ecarte`() {
        val t = Coach.build(pack, input(), emptyList(), now)
        val today = StructuredAvailability.dayOfWeek(now)
        val maxSession = t.sessions.maxOfOrNull { it.estimatedMinutes } ?: 60
        val availability = StructuredAvailability.WeeklyAvailability(minutesByDay = mapOf(today to maxSession + 10))
        val report = StructuredAvailability.filterByToday(t, availability, now)
        assertTrue(report.filtered.isEmpty())
    }

    @Test
    fun `jours non declares listes en inconnus, jamais comme indisponibles`() {
        val today = StructuredAvailability.dayOfWeek(now)
        val availability = StructuredAvailability.WeeklyAvailability(minutesByDay = mapOf(today to 60))
        val t = Coach.build(pack, input(), emptyList(), now)
        val report = StructuredAvailability.filterByToday(t, availability, now)
        assertTrue(report.unknowns.any { it.contains("sans budget déclaré") })
        // Les inconnus ne sont JAMAIS formulés comme une indisponibilité.
        assertTrue(report.unknowns.none { it.lowercase().contains("indisponible") })
    }
@Test
    fun `entrees invalides - refusees proprement`() {
        val failed = try {
            StructuredAvailability.WeeklyAvailability(minutesByDay = mapOf(8 to 60))
            false
        } catch (e: IllegalArgumentException) { true }
        assertTrue("jour invalide refusé", failed)
        val failedZero = try {
            StructuredAvailability.WeeklyAvailability(minutesByDay = mapOf(1 to 0))
            false
        } catch (e: IllegalArgumentException) { true }
        assertTrue("budget nul refusé (absence inventée)", failedZero)
    }
}
