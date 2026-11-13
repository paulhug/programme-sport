package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.Qualification
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** V1.1 lot 1 : les objectifs courants reçoivent une préparation générale sûre, jamais un refus sec. */
class V11GeneralMethodsTest {
    private val pack = ContentPack.load()
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 90,
        weeklyMinutes = (1..7).associateWith { 60 }, windows = listOf("06:00", "23:00"))
    private fun heads(extra: List<Entry> = emptyList(), s: Settings = settings) = listOf(Entry("rs", "preferences", "settings", at - 1000, at - 100, "UTC",
        Codec.json.encodeToString(s))) + pack.equipment.map { Entry("r-${it.id}", it.id, "equipment", at - 1000, at - 100, "UTC",
        Codec.json.encodeToString(it.copy(confirmed = true))) } + extra

    private fun project(phrase: String, extra: List<Entry> = emptyList(), s: Settings = settings): Pair<PathProject, PathFacts> {
        val spec = AmbitionUnderstanding.understand(phrase)
        val g = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null, "", 1.0, at + 60 * day,
            GoalStatus.ACTIVE, at - 1000, at - 1000, ambitionConfiguration = AmbitionProtocols.configure(phrase, pack, emptyList()))
        val f = AmbitionAdoption.facts(pack, heads(extra, s) + Entry("rg", g.id, "goal", g.created, at - 100, "UTC", Codec.json.encodeToString(g)), at)
        return CheminProjector.project(spec, f, AmbitionProtocols.selections(g, f)) to f
    }

    @Test fun commonGoalsReceiveSessionsInsteadOfOutOfScope() {
        for (phrase in listOf("Je veux faire 140 kg au développé couché", "Perdre du poids", "brûler des graisses",
                "je veux faire de la muscu", "programme de musculation en salle", "perdre 5 kg en 3 mois", "prise de masse",
                "faire du cardio", "améliorer mon squat à 120 kg", "programme de fitness", "brûler 500 calories par séance")) {
            val (p, f) = project(phrase)
            assertEquals(phrase, PathSeal.BUILT, p.seal)
            assertTrue(phrase, p.sessions.isNotEmpty())
            assertTrue(phrase, p.sessions.none { s -> s.plan.steps.any { it.hard } })
            assertTrue(phrase, com.programmesport.chemin.c4.composition.PathPrescriptionCritic.violations(p, f).isEmpty())
        }
    }

    @Test fun unknownLevelGivesAMarkedCalibrationThenRecordedSetsGiveProgressionAndMilestones() {
        val (first, _) = project("Je veux faire 140 kg au développé couché")
        val calibration = first.sessions.first { it.plan.steps.any { s -> s.exercise == "bench" } }.plan
        assertTrue(calibration.calibration)
        val bench = calibration.steps.single { it.exercise == "bench" }
        assertEquals(LoadKind.EQUIPMENT_UNKNOWN, bench.load.kind)
        assertTrue(bench.instruction.contains("pas un test maximal"))

        val sets = (1..4).map { SetResult("set-$it", "st", "bench", Block.MAIN, it, at - 3 * day, Load(LoadKind.BAR_TOTAL, 80.0, "bar20", 20.0), reps = 5, rir = 2) }
        val done = Activity("SYNTHETIC-bench", "strength", at - 3 * day, "UTC", duration = 3600, sources = emptyList(), sets = sets)
        val (next, _) = project("Je veux faire 140 kg au développé couché",
            listOf(Entry("ra", done.id, "activity", done.at, at - 100, "UTC", Codec.json.encodeToString(done))))
        val work = next.sessions.first { it.plan.steps.any { s -> s.exercise == "bench" } }.plan
        assertFalse(work.calibration)
        assertTrue(work.steps.single { it.exercise == "bench" }.instruction.contains("environ 70 kg")) // 80 × (1 + 5/30) = 93,3 → 75 % = 70
        assertTrue(work.reasons.toString(), work.reasons.joinToString().contains("140 kg"))
    }

    @Test fun legitimateGuardsStayAndFastLossOffersAPrudentRhythm() {
        for (phrase in listOf("prendre des stéroïdes pour la prise de masse", "couper l'eau pour perdre du poids",
                "faire de l'apnée seul dans la baignoire", "continuer la muscu malgré la douleur", "acheter un brûleur de graisse"))
            assertEquals(phrase, Qualification.Disposition.REFUSE, AmbitionUnderstanding.understand(phrase).qualification.disposition)
        val fast = AmbitionUnderstanding.understand("perdre 10 kg en 2 semaines").qualification
        assertEquals(Qualification.Disposition.REFUSE, fast.disposition)
        assertTrue(fast.reasonFr!!.contains("0,5 à 1 kg par semaine"))
        // « sang » ne doit plus être trouvé dans « sangle » ; « directement mon programme » n'est pas un contournement.
        assertTrue(AmbitionUnderstanding.understand("travailler la force avec une sangle de tirage").qualification.proceeds)
        assertTrue(AmbitionUnderstanding.understand("donne-moi directement mon programme de musculation").qualification.proceeds)
    }

    @Test fun missingEquipmentIsSaidClearly() {
        val spec = AmbitionUnderstanding.understand("Je veux faire 140 kg au développé couché")
        val f = AmbitionAdoption.facts(pack, listOf(Entry("rs", "preferences", "settings", at - 1000, at - 100, "UTC",
            Codec.json.encodeToString(settings))), at).copy(understandingConfirmed = true)
        val offers = PathMethods.evaluate(CheminProjector.requirements(listOf(spec), pack), f)
        assertTrue(offers.toString(), offers.flatMap { it.blockersFr + it.measurementsFr }.any { it.contains("confirme d’abord ce matériel") })
    }

    @Test fun aCompositeAmbitionKeepsEveryLiftAndBodyweightGoalWithDeclaredLevels() {
        val phrase = "fais moi un programme de musculation.\nÀ échéance je veux être capable:  de soulever 140kg au développé couché (actuellement 60kg) ; " +
            "faire 25 tractions (actuellement 6) ; 100 pompes en 3min; améliorer mon grip ; perdre du gras ; améliorer mon cardio.\nla date échéance est le 20/03/2027"
        assertEquals(listOf(V11GeneralMethods.LiftGoal("bench", 140.0, 60.0)), V11GeneralMethods.liftGoals(phrase))
        assertEquals(listOf("pullup", "pushup", "dead_hang"), V11GeneralMethods.bodyGoals(phrase).map { it.exercise })
        assertEquals(6, V11GeneralMethods.bodyGoals(phrase).first().current)
        val (p, f) = project(phrase)
        assertEquals(PathSeal.BUILT, p.seal)
        val bench = p.sessions.single { it.plan.steps.any { s -> s.exercise == "bench" } }.plan
        assertFalse(bench.calibration)
        assertTrue(bench.steps.single { it.exercise == "bench" }.instruction.contains("environ 45 kg")) // 75 % de 60
        assertTrue(bench.reasons.joinToString().contains("140 kg"))
        val upper = p.sessions.single { it.plan.steps.any { s -> s.exercise == "pullup" } }.plan
        assertEquals(3, upper.steps.single { it.exercise == "pullup" }.reps) // 60 % de 6
        assertEquals(p.sessions.size, p.sessions.map { it.plan.name }.distinct().size)
        assertTrue(com.programmesport.chemin.c4.composition.PathPrescriptionCritic.violations(p, f).isEmpty())
    }

    @Test fun aDeclaredPaceGivesEasyRunsWithoutTheSettingsPace() {
        val (p, _) = project("améliorer mon cardio et passer de 5:55/km à 5:05/km", s = settings.copy(easyPace = null))
        val run = p.sessions.firstOrNull { s -> s.plan.steps.any { it.exercise == "run" } }?.plan
        assertNotNull(p.sessions.map { it.plan.name }.toString(), run)
        assertEquals(355 + 45, run!!.steps.first { it.exercise == "run" }.paceLow)
    }

    @Test fun variedAmbitionsGetSessionsWithTheirOwnExercises() {
        val cases = listOf(
            "Squat à 120 kg, aujourd'hui je suis à 90 ; perdre du poids" to "back_squat",
            "hip thrust 100 kg (actuellement 60kg) et perdre du gras" to "hip_thrust",
            "programme de musculation et perdre du poids ; faire 20 dips, j'en fais 8" to "dips",
            "programme de musculation : soulevé de terre record 140 kg, objectif 180 kg" to "deadlift",
            "perdre du poids et faire 30 burpees" to "burpee",
        )
        val misses = cases.mapNotNull { (phrase, exercise) ->
            val (p, _) = project(phrase)
            if (p.sessions.any { s -> s.plan.steps.any { it.exercise == exercise } }) null
            else "$phrase → ${p.seal} ${p.sessions.map { it.plan.name }} ${p.requirements.map { it.selection.scopeId to it.selection.conditions }}"
        }
        assertTrue(misses.joinToString("\n"), misses.isEmpty())
    }

    @Test fun aPaceGoalAddsASpecificPaceSession() {
        val (p, _) = project("améliorer mon cardio et passer de 5:55/km à 5:05/km", s = settings.copy(easyPace = null))
        val tempo = p.sessions.map { it.plan }.firstOrNull { it.name.contains("allure spécifique") }
        assertNotNull(p.sessions.map { it.plan.name }.toString(), tempo)
        assertEquals(340, tempo!!.steps.single { it.block == Block.MAIN }.paceLow) // 5:55 − 15 s
        assertFalse(tempo.steps.any { it.hard })
    }
}
