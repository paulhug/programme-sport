package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Plan
import com.programmesport.Step
import com.programmesport.experience.training.TrainingDemo.Driver
import com.programmesport.experience.training.TrainingDemo.exercises
import com.programmesport.experience.training.TrainingDemo.pack
import com.programmesport.experience.training.TrainingDemo.upper
import com.programmesport.experience.training.TrainingDemo.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CV-SEANCE-8 : une même séance se lit pareil dans l'aperçu, la carte de proposition, la séance vivante et le bilan —
 * même titre, mêmes noms d'étape, même ligne de prescription, une seule durée (`PlanDurations`), une charge inconnue
 * typée (« Charge à choisir sur place (Paire d’haltères) ») et aucun mot interne.
 */
class SessionReadsAlikeTest {

    private fun step(id: String, exercise: String, block: Block, sets: Int, reps: Int? = null, seconds: Int? = null,
        load: Load = Load(LoadKind.BODYWEIGHT), rest: Int, tempo: String? = null, rir: Int? = null) =
        Step(id, exercise, block, sets, reps, seconds, load = load, rest = rest, tempo = tempo, rir = rir,
            instruction = exercises.getValue(exercise).technique.execution.ifBlank { "Exécution contrôlée." }, purpose = "")

    /** DÉMONSTRATION — « Changer ma séance » → Musculation · haut du corps, deux charges que rien ne détermine. */
    private val onDemand: Plan = Plan("demo-on-demand", "on-demand-strength", "strength", listOf(
        step("m1", "db_bench", Block.MAIN, 3, reps = 8, load = Load(LoadKind.PAIR, null, "dumbbells"), rest = 90, tempo = "3111", rir = 2),
        step("m2", "lat_pulldown", Block.MAIN, 3, reps = 10, load = Load(LoadKind.MACHINE, null, "lat_machine"), rest = 90, rir = 2),
        step("cd", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0),
    ))
    private val request = OnDemandRequest2027(OnDemandKind2027.STRENGTH, minutes = 45, focus = OnDemandFocus2027.UPPER_BODY)
    private val words = SessionWords(request, equipment = pack.equipment)
    private val know = OnDemandWords.lines(OnDemandReport2027(request, PlanDurations.minutes(onDemand), 45,
        sessionEquipmentFr = listOf("Paire d’haltères", "Tirage vertical · machine dédiée")), zone, TrainingDemo.START)

    private fun live(d: Driver, w: SessionWords = words) = LiveSessions.scene(LiveInputs(d.session, exercises, d.probe, emptyMap(), w))

    /** Les mots internes que l'Experience ne montre jamais (CV-SEANCE-8, TRAINING-2027 §4). */
    private val internal = listOf("RIR cible", "Tempo :", "Objectif non indiqué", "inconnu", "3111", "on-demand",
        "dumbbells", "lat_machine", "db_bench", "lat_pulldown", "équipement ")

    private fun assertNoInternalWords(where: String, texts: List<String>) = texts.forEach { t ->
        internal.forEach { w -> assertFalse("$where : « $w » dans « $t »", w in t) }
    }

    @Test fun thePreviewTheLiveSessionAndTheReportSayTheSameSession() {
        val preview = PlanPreviews.of(onDemand, exercises, zone, words, know)
        val d = Driver(onDemand)
        val scene = live(d)
        val report = TrainingReports.of(d.session, exercises, DurationView.Elapsed(0), zone, words = words)

        // Même titre, fixé par la demande : jamais l'identifiant du plan.
        assertEquals("Musculation · haut du corps", OnDemandWords.sessionTitleFr(request))
        assertEquals(OnDemandWords.sessionTitleFr(request), preview.titleFr)
        assertEquals(preview.titleFr, scene.titleFr)
        assertEquals(preview.titleFr, report.titleFr)
        assertEquals("Séance proposée", preview.overlineFr)

        // Mêmes noms d'étape et même ligne de prescription, étape par étape.
        val previewSteps = preview.blocks.flatMap { it.steps }
        assertEquals(onDemand.steps.map { it.id }, previewSteps.map { it.id })
        for (p in previewSteps) {
            val rail = scene.rail.single { it.id == p.id }
            val line = report.lines.single { it.stepId == p.id }
            assertEquals(p.nameFr, rail.nameFr)
            assertEquals(p.nameFr, line.nameFr)
            assertEquals(p.prescription.lineFr, rail.prescription.lineFr)
            assertEquals("« Prévu » du bilan = ligne de l'aperçu", p.prescription.lineFr, line.plannedFr)
        }
        assertEquals("Développé couché avec haltères", previewSteps[0].nameFr)

        // Une charge inconnue typée, avec le nom du matériel du catalogue.
        assertEquals("3 séries × 8 répétitions · Charge à choisir sur place (Paire d’haltères) · tempo 3-1-1-1 · " +
            "Garder 2 répétitions en réserve (RIR 2) · repos 90 s entre les séries", previewSteps[0].prescription.lineFr)
        assertEquals("Charge à choisir sur place (Tirage vertical)", previewSteps[1].prescription.loadFr)
        assertTrue(PrescriptionIssue.LOAD_MISSING in previewSteps[0].prescription.issues)

        // Rien d'interne, nulle part.
        assertNoInternalWords("aperçu", listOf(preview.titleFr, preview.estimatedFr) + previewSteps.flatMap { listOf(it.nameFr, it.prescription.lineFr) })
        assertNoInternalWords("séance", listOf(scene.titleFr, scene.plannedFr) + scene.rail.flatMap { listOf(it.nameFr, it.prescription.lineFr) })
        assertNoInternalWords("bilan", listOf(report.titleFr, report.plannedFr) + report.lines.flatMap { listOf(it.nameFr, it.plannedFr) })
    }

    @Test fun oneDurationFromTheProposalToTheReport() {
        val minutes = PlanDurations.minutes(onDemand)
        val approx = PlanDurations.approxFr(minutes)
        val preview = PlanPreviews.of(onDemand, exercises, zone, words, know)
        val card = SessionSwitch.ready(preview, requestedMinutes = 45)
        val d = Driver(onDemand)
        val report = TrainingReports.of(d.session, exercises, DurationView.Elapsed(0), zone, words = words)

        assertEquals(minutes, preview.minutes)
        assertEquals(minutes, card.minutes)
        assertEquals("$approx · estimation", preview.estimatedFr)
        assertEquals("$approx prévues", live(d).plannedFr)
        assertEquals("Prévu : $approx", report.plannedFr)
        assertEquals(preview.titleFr, card.titleFr)
        // Les exercices marquants de la carte sont les lignes de l'aperçu, mot pour mot.
        assertEquals(preview.blocks.flatMap { it.steps }.take(3).map { "${it.nameFr} · ${it.prescription.lineFr}" }, card.highlightsFr)
        // Une séance du programme suit la même formule.
        assertEquals("${PlanDurations.approxFr(upper)} · estimation", PlanPreviews.of(upper, exercises).estimatedFr)
    }

    @Test fun thePreviewOfAChangedSessionCarriesWhatToKnow() {
        val preview = PlanPreviews.of(onDemand, exercises, zone, words, know)
        assertEquals(know, preview.know)
        assertTrue(preview.know!!.linesFr.isNotEmpty())
        assertEquals(preview.know, SessionSwitch.ready(preview, 45).know)
        // L'écart déjà dit dans « À savoir » n'est pas répété par la carte.
        val card = SessionSwitch.ready(preview, 45)
        card.gapFr?.let { assertFalse(it in preview.know!!.linesFr) }
        // Une séance du programme n'a pas de bloc « À savoir ».
        assertNull(PlanPreviews.of(upper, exercises).know)
        assertNull("un bloc vide ne s'affiche pas", PlanPreviews.of(onDemand, exercises, zone, words,
            OnDemandLines2027(OnDemandWords.KNOW_TITLE_FR, emptyList(), emptyList(), emptyList())).know)
    }

    @Test fun aLoadToChooseIsNeverInventedAndStillRequiredBeforeValidating() {
        val d = Driver(onDemand)
        val work = live(d).focus as Focus.Work
        assertEquals("m1", work.step.id)
        assertNull("aucun kilo proposé", work.draft.load.kg)
        assertEquals("À choisir" to "sur place · notez la charge utilisée", Prescriptions.loadParts(work.draft.load))
        assertEquals("Indiquez la charge réellement utilisée.", work.draft.blockerFr)
        assertNull("« Valider » refusé sans charge", work.draft.build("r1", d.wall))
        val ok = work.draft.withLoad(14.0)
        assertNull(ok.blockerFr)
        assertNotNull(ok.build("r1", d.wall))
        d.act(ActionKind.VALIDATE, ok.build("r1", d.wall))
        // Le bilan dit la charge réellement notée, la prescription reste « à choisir sur place ».
        val report = TrainingReports.of(d.session, exercises, DurationView.Elapsed(60_000), zone, words = words)
        val bench = report.lines.single { it.stepId == "m1" }
        assertTrue(bench.plannedFr.contains("Charge à choisir sur place (Paire d’haltères)"))
        assertTrue(bench.sets.single().actualFr, "14 kg" in bench.sets.single().actualFr)
    }

    @Test fun aProgrammeSessionKeepsItsCatalogueNamesInAllThreeViews() {
        val preview = PlanPreviews.of(upper, exercises, zone, SessionWords(equipment = pack.equipment))
        val d = Driver(upper)
        val scene = live(d, SessionWords(equipment = pack.equipment))
        val report = TrainingReports.of(d.session, exercises, DurationView.Elapsed(0), zone, words = SessionWords(equipment = pack.equipment))
        assertEquals(upper.name, preview.titleFr)
        assertEquals(upper.name, scene.titleFr)
        assertEquals(upper.name, report.titleFr)
        assertEquals("Séance prévue", preview.overlineFr)
        val names = preview.blocks.flatMap { it.steps }.map { it.nameFr }
        assertEquals(names, scene.rail.map { it.nameFr })
        assertEquals(names, report.lines.map { it.nameFr })
        assertEquals(upper.steps.map { exercises.getValue(it.exercise).fr }, names)
    }
}
