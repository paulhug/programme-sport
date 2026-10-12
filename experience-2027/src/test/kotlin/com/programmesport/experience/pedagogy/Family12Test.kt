package com.programmesport.experience.pedagogy

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.ContentPack
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Plan
import com.programmesport.SetResult
import com.programmesport.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Famille 12 — pédagogie : fiche enrichie, lexique sur place, explication de séance, parcours (PEDAGOGY-2027 §8 à §10). */
class Family12Test {
    private val pack = ContentPack.load()
    private val ex = pack.exercises.associateBy { it.id }
    private val qualities = pack.qualities.associate { it.id to it.name }

    private fun step(exercise: String, block: Block = Block.MAIN, sets: Int = 3, reps: Int? = 8, seconds: Int? = null, load: Load = Load(LoadKind.BODYWEIGHT),
                     rest: Int = 90, tempo: String? = null, rir: Int? = null, paceLow: Int? = null, paceHigh: Int? = null, id: String = "s-$exercise-$block") =
        Step(id, exercise, block, sets, reps, seconds, null, load, rest, tempo, rir, false, paceLow, paceHigh, "Consigne.", "But.")

    // --- A. Fiche : résistance, matériel, autres noms, muscles, dose ---

    @Test fun resistanceSeparatesBodyweightLoadMachineAndEndurance() {
        fun r(id: String) = ExerciseFactsBuilder.resistance(ex.getValue(id), pack)
        assertEquals(Resistance.LOADED, r("bench"))
        assertEquals(Resistance.LOADED, r("farmer"))
        assertEquals(Resistance.MACHINE, r("low_row"))
        assertEquals(Resistance.BODYWEIGHT, r("pushup"))
        assertEquals(Resistance.BODYWEIGHT, r("pullup"))
        assertEquals(Resistance.ENDURANCE, r("run"))
        assertEquals("cordes ondulatoires : cadence, pas poids du corps", Resistance.ENDURANCE, r("battle_rope"))
        // Un support (barre de traction, barres parallèles, anneaux, banc, box, mur) ne fait pas une charge.
        listOf("chinup", "dips", "ring_row", "step_up", "dead_hang", "handstand").forEach { assertEquals(it, Resistance.BODYWEIGHT, r(it)) }
        // Tout le catalogue reçoit une résistance cohérente avec son matériel.
        pack.exercises.forEach { e ->
            val kinds = e.equipment.mapNotNull { id -> pack.equipment.firstOrNull { it.id == id }?.kind }
            val res = r(e.id)
            if (res == Resistance.BODYWEIGHT) assertTrue("${e.id} : aucune masse dans son matériel", kinds.none { it in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE, LoadKind.ADDED_UNKNOWN_TARE) })
        }
    }

    @Test fun everyExerciseHasNamedEquipmentMusclesByRoleAndOwnNamesOnly() {
        val shared = pack.exercises.flatMap { x -> x.aliases.map { it.lowercase() }.distinct() }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        pack.exercises.forEach { e ->
            val f = ExerciseFactsBuilder.of(e, pack)
            assertEquals("${e.id} : tout le matériel est nommé", e.equipment.size, f.equipmentFr.size)
            f.equipmentFr.forEach { assertTrue("${e.id} : « $it »", it.isNotBlank() && " · " !in it) }
            assertNotNull("${e.id} : muscles", f.muscles)
            val m = f.muscles!!
            assertTrue("${e.id} : au moins un muscle principal", m.primary.isNotEmpty())
            (m.primary + m.secondary + m.stabilizers).forEach { assertTrue(it.nameFr.isNotBlank()) }
            assertTrue("${e.id} : un nom partagé (famille) n'est pas un autre nom", f.alsoCalledFr.none { it.lowercase() in shared })
            assertNull("${e.id} : sans séance, aucune dose", f.dose)
        }
    }

    @Test fun doseComesFromTheSessionAndAMissingLoadIsSaidNeverInvented() {
        val bench = ex.getValue("bench")
        val dose = ExerciseFactsBuilder.of(bench, pack, step("bench", load = Load(LoadKind.BAR_TOTAL, 57.5), rir = 2, tempo = "3 / 1 / 1")).dose!!
        assertTrue(dose.loadFr, "57,5 kg" in dose.loadFr!! && "barre comprise" in dose.loadFr!!)
        assertTrue(dose.rirFr!!.contains("RIR 2"))
        assertTrue(dose.missingFr.isEmpty())
        val missing = ExerciseFactsBuilder.of(bench, pack, step("bench", load = Load(LoadKind.BAR_TOTAL, null))).dose!!
        assertTrue(missing.missingFr.any { "Charge non prescrite" in it })
        assertFalse("aucune valeur inventée", Regex("\\d+(,\\d+)? kg").containsMatchIn(missing.loadFr!!))
        assertNull("l'étape d'un autre exercice ne s'applique pas", ExerciseFactsBuilder.of(bench, pack, step("pushup")).dose)
        val run = ExerciseFactsBuilder.of(ex.getValue("run"), pack, step("run", sets = 1, reps = null, seconds = 1200, rest = 0, paceLow = 330, paceHigh = 350)).dose!!
        assertEquals("5:30 à 5:50 /km", run.paceFr)
    }

    // --- C. Lexique ---

    @Test fun glossaryCoversTheMissionTermsAndStaysAppendOnly() {
        val terms = pack.glossary.map { GlossaryLinks.normalize(it.term) }.toSet()
        listOf("VMA", "VO2max", "RIR", "RPE", "Tempo", "Zone cardiaque", "Seuil", "Endurance fondamentale", "Fractionné",
            "Surcharge progressive", "Mobilité", "Gainage", "Volume", "Intensité", "FC max", "FC de repos", "Charge d’entraînement",
            "Repos entre les séries", "Progression et régression", "Échauffement", "Retour au calme", "Allure")
            .forEach { assertTrue("terme « $it »", GlossaryLinks.normalize(it) in terms) }
        assertTrue(pack.glossary.size >= 118)
    }

    @Test fun termsAreFoundInPlaceByWordPluralAndPartNeverInsideAnotherWord() {
        val found = GlossaryLinks.find(listOf("4 séries · Garder 2 répétitions en réserve (RIR 2) · tempo 3 / 1 / 1 · Allure 5:30 /km · D+ 300 m"), pack.glossary).map { it.id }
        listOf("serie", "rir", "tempo", "allure", "d-d").forEach { assertTrue("$it dans $found", it in found) }
        val none = GlossaryLinks.find(listOf("La boxe et le partenaire demandent de la tenue."), pack.glossary).map { it.id }
        assertFalse("« Box » n'est pas dans « boxe »", "box" in none)
        val prose = GlossaryLinks.find(listOf("Du général au spécifique, du corps entier au geste du jour."), pack.glossary).map { it.id }
        assertFalse("« du » n'est pas le sigle DU (double under) : $prose", prose.any { it.startsWith("du-") })
        val linked = GlossaryLinks.find(emptyList(), pack.glossary, GlossaryLinks.linkedTo("squat", pack.glossary))
        assertTrue("les termes rattachés à l'exercice passent devant", linked.isNotEmpty() && linked.all { "squat" in it.exercises })
    }

    // --- B. Explication des séances ---

    @Test fun everyTemplateIsExplainedFromItsOwnPrescription() {
        pack.templates.forEach { plan ->
            val g = SessionGuides.of(plan, ex, qualities, pack.glossary)
            val keys = g.sections.map { it.key }
            listOf("warmup", "sequence", "effort", "cooldown").forEach { assertTrue("${plan.id} : $it", it in keys) }
            val all = g.sections.flatMap { it.lines }.joinToString(" ")
            if (plan.steps.none { it.load.kg != null }) assertFalse("${plan.id} : aucune charge inventée", Regex("\\d+(,\\d+)? kg").containsMatchIn(all))
            plan.steps.mapNotNull { it.rir }.distinct().forEach { assertTrue("${plan.id} : RIR $it expliqué", "RIR $it" in all) }
            assertTrue("${plan.id} : des mots du lexique à ouvrir sur place", g.terms.isNotEmpty())
        }
    }

    @Test fun runPacesAreSaidInMinPerKmAndAMissingPaceIsSaid() {
        val plan = Plan("p", "Course", "run", listOf(
            step("walk", Block.WARMUP, sets = 1, reps = null, seconds = 300, rest = 0),
            step("run", Block.MAIN, sets = 1, reps = null, seconds = 1500, rest = 0, paceLow = 360, paceHigh = 390),
            step("walk", Block.COOLDOWN, sets = 1, reps = null, seconds = 300, rest = 0)))
        val effort = SessionGuides.of(plan, ex, qualities, pack.glossary).sections.first { it.key == "effort" }.lines.joinToString(" ")
        assertTrue(effort, "6:00 à 6:30 /km" in effort)
        val noPace = plan.copy(steps = plan.steps.map { if (it.block == Block.MAIN) it.copy(paceLow = null, paceHigh = null) else it })
        val said = SessionGuides.of(noPace, ex, qualities, pack.glossary).sections.first { it.key == "effort" }.lines.joinToString(" ")
        assertTrue(said, "Allure non prescrite" in said)
    }

    @Test fun recoveryAndWarmupSpeakOnlyOfWhatIsPrescribed() {
        val plan = Plan("p", "Force", "strength", listOf(
            step("walk", Block.WARMUP, sets = 1, reps = null, seconds = 240, rest = 0),
            step("bench", Block.MAIN, sets = 4, reps = 5, load = Load(LoadKind.BAR_TOTAL, 60.0), rest = 180, rir = 2),
            step("low_row", Block.MAIN, sets = 3, reps = 10, load = Load(LoadKind.MACHINE, 40.0), rest = 90, rir = 2)))
        val g = SessionGuides.of(plan, ex, qualities, pack.glossary).sections.associateBy { it.key }
        assertTrue(g.getValue("recovery").lines.first().contains("de 90 s à 3 min"))
        assertTrue(g.getValue("recovery").lines[1].startsWith("Des repos longs"))
        assertTrue(g.getValue("warmup").lines.first().contains("Marche facile"))
        assertEquals(listOf("Cette séance ne prévoit pas de retour au calme."), g.getValue("cooldown").lines)
        assertTrue(g.getValue("develops").lines.first().startsWith("Surtout : "))
    }

    // --- E. Parcours d'apprentissage ---

    private fun activity(at: Long, exercise: String, ok: Boolean? = true, state: ActivityState = ActivityState.COMPLETED) =
        Activity("a$at", "strength", at, "Europe/Paris", sources = emptyList(), state = state,
            sets = listOf(SetResult("r$at", "s", exercise, Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), reps = 8, techniqueOk = ok)))

    @Test fun stageFollowsTheJournalAndNeverTheEngine() {
        val day = 86_400_000L; val now = 400 * day
        fun st(n: Int, advanced: Boolean = false, last: Long? = now - day, issue: Boolean = false) = LearningPaths.stage(Practice(n, last, issue), advanced, now)
        assertEquals(LearningStage.DISCOVERY, st(0, last = null))
        assertEquals(LearningStage.TECHNIQUE, st(1))
        assertEquals(LearningStage.CONSOLIDATION, st(4))
        assertEquals(LearningStage.MASTERY, st(12))
        assertEquals("geste avancé : deux fois plus de pratique", LearningStage.TECHNIQUE, st(4, advanced = true))
        assertEquals("pause de plus de 90 jours : on revoit l'étape d'avant", LearningStage.CONSOLIDATION, st(12, last = now - 120 * day))
        assertEquals("technique notée non correcte : retour à la technique", LearningStage.TECHNIQUE, st(20, issue = true))
        val p = LearningPaths.practice("squat", listOf(activity(1, "squat"), activity(2, "squat", ok = false), activity(3, "pushup"),
            activity(4, "squat", state = ActivityState.CANCELLED)))
        assertEquals(2, p.sessions); assertTrue(p.recentTechniqueIssue); assertEquals(2L, p.lastAt)
    }

    @Test fun eachStageFocusesOnTheSheetsOwnWords() {
        pack.exercises.forEach { e ->
            val sheet = ExerciseSheets.of(e, EssentialGuides.of(e.id), false)
            val words = (listOfNotNull(sheet.coachedFr, sheet.tempoFr, sheet.countingFr, sheet.feelFr, sheet.harderFr) + sheet.setup + sheet.execution +
                sheet.keyPoints + sheet.breathingFr + sheet.stopFr + sheet.easierFr + sheet.errors.map { it.errorFr + (it.fixFr?.let { f -> " → $f" } ?: "") }).toSet()
            LearningStage.entries.forEach { stage ->
                val scene = LearningPaths.scene(sheet, Practice(0, null, false), e.level == "Technique avancée", 0L, chosen = stage)
                assertTrue("${e.id} ${stage.name} : au moins une priorité", scene.focus.isNotEmpty())
                scene.focus.forEach { assertTrue("${e.id} ${stage.name} : « ${it.textFr} » vient de la fiche", it.textFr in words) }
                if (stage != LearningStage.DISCOVERY) assertTrue(scene.whyFr, "celle qui correspond à votre journal est « Découverte »" in scene.whyFr)
            }
        }
    }
}
