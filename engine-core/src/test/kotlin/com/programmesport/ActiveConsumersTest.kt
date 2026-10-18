package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPORT 51 — PROPAGER LES GARANTIES DE SPORT 50 AUX CONSOMMATEURS RESTANTS.
 *
 * Contre-épreuves des raccords :
 * - MultisportProgress.byDiscipline (mono-discipline) : la durée ADMISSIBLE
 *   prime — 60 min écoulées dont 20 de pauses avec 40 min mesurées comptent
 *   40 min, jamais 60 ; une sortie DATA_GAPS reste consultable mais ne fabrique
 *   ni tendance ni progression ; les phases multisport restent DISTINCTES
 *   (une correction de phase ne modifie pas les autres) ;
 * - CoachRecovery.review : une sortie d'endurance REJETÉE n'est pas une
 *   exposition démontrée ; les activités prouvées par séries (musculation,
 *   phases multisport) gardent leur exposition — l'histoire n'est pas réécrite ;
 * - rétrocompatibilité : les activités historiques PAR_DEFAULT sans nouvelles
 *   informations gardent exactement leur comportement.
 */
class ActiveConsumersTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun multisportGoal(quality: String = "aerobic") =
        Goal("multi", "Objectif multisport", quality, "general_$quality", null, "s", 1.0,
            now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(activities: List<Activity>, goals: List<Goal> = listOf(multisportGoal())) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun enduranceActivity(
        sport: String,
        elapsedSeconds: Long?,
        activeSeconds: Long? = null,
        continuity: EffortContinuity = EffortContinuity.PAR_DEFAULT,
        at: Long = now - 2 * day,
        targets: List<Step> = emptyList(),
    ) = Activity(
        "a-$sport-$at-$elapsedSeconds-$activeSeconds-$continuity", sport, at, "UTC",
        duration = elapsedSeconds, distanceM = if (sport == "bike") 25000.0 else null, rpe = 4.0,
        sources = listOf(Source(Origin.MEASURED, "gps", "rec", at)),
        targets = targets, activeDuration = activeSeconds, effortContinuity = continuity,
    )

    private fun bikeRunBrick(at: Long): Activity {
        val steps = listOf(
            Step("brick-1-bike", "bike_easy", Block.MAIN, 1, seconds = 1500, rest = 0, instruction = "Vélo", purpose = "Phase vélo"),
            Step("brick-2-run", "run", Block.MAIN, 1, seconds = 1200, rest = 0, paceLow = 390, paceHigh = 410, instruction = "Course", purpose = "Phase course"),
        )
        // Réalisation honnête : chaque phase a sa série réalisée (MultisportJournal
        // exige des sets réalisés pour reconstituer les phases).
        val realized = listOf(
            SetResult("s-bike", "brick-1-bike", "bike_easy", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1500, rpe = 6.0, techniqueOk = true),
            SetResult("s-run", "brick-2-run", "run", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, rpe = 6.0, techniqueOk = true),
        )
        return enduranceActivity("bike", 2700, at = at, targets = steps).copy(sets = realized)
    }

    // — 1. Le cas déterministe de la mission : 60 min écoulées, 20 de pauses, 40 mesurées —
    @Test
    fun `bike outing with pauses attributes measured effort only never elapsed time`() {
        val rides = listOf(
            enduranceActivity("bike", 3600, 2400, EffortContinuity.PAUSES_DECLARED, at = now - 21 * day),
            enduranceActivity("bike", 3600, 2400, EffortContinuity.PAUSES_DECLARED, at = now - 7 * day),
        )
        val series = MultisportProgress.byDiscipline(pack, multisportGoal(), rides, now)
        val bike = series.first { it.discipline == "bike" }
        // 60 min écoulées ≠ 40 min mesurées : la progression n'attribue QUE 40 min.
        bike.facts.forEach { assertEquals(2400L, it.seconds) }
        assertTrue(bike.trend.contains("stable"))
    }

    // — 2. DATA_GAPS : consultable mais aucune tendance fabriquée —
    @Test
    fun `data gaps outing stays out of trends and progressions`() {
        val rides = listOf(
            enduranceActivity("bike", 3600, null, EffortContinuity.DATA_GAPS, at = now - 21 * day),
            enduranceActivity("bike", 2400, null, EffortContinuity.PAR_DEFAULT, at = now - 10 * day),
        )
        val series = MultisportProgress.byDiscipline(pack, multisportGoal(), rides, now)
        val bike = series.first { it.discipline == "bike" }
        // La sortie DATA_GAPS n'entre pas : un seul fait subsiste (la sortie saine).
        assertEquals(1, bike.facts.size)
        assertEquals(2400L, bike.facts.single().seconds)
        assertTrue(bike.trend.contains("au moins deux expositions"))
        // La sortie rejetée reste consultable dans le journal — elle n'est tout
        // simplement pas une preuve : le verdict le dit explicitement.
        val verdict = ActiveDuration.verdict(rides.first())
        assertEquals(ActiveDuration.Admissibility.REJECTED, verdict.admissibility)
        assertTrue(verdict.reason.contains("exclue des références"))
    }

    // — 3. Rétrocompatibilité : activités historiques inchangées —
    @Test
    fun `historical outings without new fields keep their exact previous accounting`() {
        // PAR_DEFAULT, durée écoulée : comptée comme avant (aucune réécriture).
        val rides = listOf(
            enduranceActivity("bike", 1800, at = now - 21 * day),
            enduranceActivity("bike", 2100, at = now - 10 * day),
        )
        val series = MultisportProgress.byDiscipline(pack, multisportGoal(), rides, now)
        val bike = series.first { it.discipline == "bike" }
        assertEquals(listOf(1800L, 2100L), bike.facts.map { it.seconds })
    }

    // — 4. Phases multisport distinctes : une correction de phase n'en touche aucune autre —
    @Test
    fun `correcting one phase leaves the other phases untouched`() {
        val brick = bikeRunBrick(now - 2 * day)
        val before = MultisportProgress.byDiscipline(pack, multisportGoal(), listOf(brick), now)
        val bikeSecondsBefore = before.first { it.discipline == "bike" }.facts.single().seconds
        // La phase course est corrigée : 22 min au lieu de 20.
        val corrected = MultisportJournal.correct(brick, "brick-2-run") { rows ->
            rows.map { it.copy(seconds = 1320) }
        }
        val after = MultisportProgress.byDiscipline(pack, multisportGoal(), listOf(corrected), now)
        val bikeSecondsAfter = after.first { it.discipline == "bike" }.facts.single().seconds
        val runSeconds = after.first { it.discipline == "run" }.facts.single().seconds
        // La phase vélo est INCHANGÉE par la correction de la phase course.
        assertEquals(bikeSecondsBefore, bikeSecondsAfter)
        assertEquals(1320L, runSeconds)
        // Et la phase course corrigée alimente la reprise course (Sport 48/49B intacts).
        val runGoal = Goal("run", "Course", "run", "run_5k_seconds", 1500.0, "s", 1.0,
            now + 60 * day, GoalStatus.ACTIVE, now, now)
        val recovery = CoachRecovery.review(pack, input(listOf(corrected), listOf(runGoal)), runGoal, now)
        assertNotNull("la phase course corrigée alimente la reprise", recovery.lastRelevantAt)
    }

    // — 5. CoachRecovery : sortie d'endurance rejetée ≠ exposition démontrée —
    @Test
    fun `rejected endurance outing does not credit recovery as exposure`() {
        val runGoal = Goal("run", "Course", "run", "run_5k_seconds", 1500.0, "s", 1.0,
            now + 60 * day, GoalStatus.ACTIVE, now, now)
        // Sortie course avec DATA_GAPS il y a 2 jours : elle ne compte PAS —
        // la reprise doit rester « à construire », sans inventer d'exposition.
        val gappy = enduranceActivity("run", 3600, null, EffortContinuity.DATA_GAPS, at = now - 2 * day)
        val recovery = CoachRecovery.review(pack, input(listOf(gappy), listOf(runGoal)), runGoal, now)
        assertEquals("R\u00e9f\u00e9rence \u00e0 construire", recovery.stage)
        assertNull(recovery.lastRelevantAt)
        // La même sortie admise (durée active mesurée, pauses déclarées) compte :
        val measured = enduranceActivity("run", 3600, 3300, EffortContinuity.PAUSES_DECLARED, at = now - 2 * day)
        val recoveryOk = CoachRecovery.review(pack, input(listOf(measured), listOf(runGoal)), runGoal, now)
        assertEquals("Continuit\u00e9 r\u00e9cente", recoveryOk.stage)
        assertNotNull(recoveryOk.lastRelevantAt)
    }

    @Test
    fun `strength exposure proven by sets keeps working without duration`() {
        // Exposition musculation par SÉRIES, aucune durée : l'exposition reste
        // légitime (prouvée par les séries, pas par une durée) — l'histoire
        // n'est pas réécrite par les règles d'endurance.
        val pullGoal = Goal("pull", "Traction", "pull", "exercise_pullup_reps", null, "s", 1.0,
            now + 60 * day, GoalStatus.ACTIVE, now, now,
            exerciseTarget = ExerciseGoalSpec("pullup", GoalMeasure.REPS))
        val row = SetResult("set", "step", "pullup", Block.MAIN, 1, now - 3 * day,
            Load(LoadKind.BODYWEIGHT), reps = 5, rir = 3, techniqueOk = true)
        val strength = Activity("strength", "strength", now - 3 * day, "UTC", sources = emptyList(), sets = listOf(row))
        val recovery = CoachRecovery.review(pack, input(listOf(strength), listOf(pullGoal)), pullGoal, now)
        assertEquals(3, recovery.gapDays)
    }

    // — 6. GoalProgress : les faits rejetés ne fabriquent pas de progression —
    @Test
    fun `goal progress reads only admissible multisport facts`() {
        // La progression par discipline consomme MultisportProgress : le raccord
        // amont garantit que la valeur suivie (durée réalisée) est la durée
        // ADMISSIBLE — la sortie vélo 60/40 compte 40, la DATA_GAPS n'entre pas.
        val rides = listOf(
            enduranceActivity("bike", 3600, 2400, EffortContinuity.PAUSES_DECLARED, at = now - 21 * day),
            enduranceActivity("bike", 3600, 2400, EffortContinuity.PAUSES_DECLARED, at = now - 7 * day),
            enduranceActivity("bike", 5400, null, EffortContinuity.DATA_GAPS, at = now - 2 * day),
        )
        val goal = multisportGoal()
        val seriesList = GoalProgress.series(pack, goal, input(rides, listOf(goal)), emptyList(), emptyList(), now)
        val bikeSeries = seriesList.first { it.id == "discipline:bike" }
        // Seules les deux sorties admissibles construisent la progression.
        assertEquals(2, bikeSeries.review.facts.size)
        bikeSeries.review.facts.forEach { assertEquals(2400.0, it.point.value, 0.0) }
    }
}
