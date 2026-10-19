package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.HumanDuration
import com.programmesport.Plan

/**
 * La séance prévue, avant le démarrage volontaire : toute la prescription, bloc par bloc, avec une
 * frise proportionnelle à la durée estimée de chaque bloc. L'estimation est dite comme telle.
 */
data class PreviewStep(
    val index: Int,
    val id: String,
    val exerciseId: String,
    val nameFr: String,
    val prescription: Prescription,
    val instructionFr: String,
    val purposeFr: String,
    /** Les mots du moteur pour l'ajustement (diagnostic) ; l'écran dit [whyFr] et [changeFr] quand la cause est connue. */
    val adjustmentFr: String?,
    val preparesFr: String?,
    /** Pourquoi cette dose (DecisionExplainer) : « Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant. » */
    val whyFr: String? = null,
    /** Ce qui a changé par rapport à la référence : « +2,5 kg depuis le 4 octobre. » */
    val changeFr: String? = null,
)

data class PreviewBlock(val block: Block, val blockFr: String, val minutesFr: String, val start: Float, val end: Float, val steps: List<PreviewStep>)

data class PlanPreviewScene(
    val planId: String,
    val titleFr: String,
    val overlineFr: String,
    val estimatedFr: String,
    val stepsFr: String,
    val blocks: List<PreviewBlock>,
    /** Manques de prescription, dédupliqués, dits avant le démarrage. */
    val issuesFr: List<String>,
    val reasonsFr: List<String>,
    val calibrationFr: String?,
    val run: Boolean,
    /** Durée estimée (`PlanDurations.minutes`) : la même que la carte de proposition, la séance vivante et le bilan. */
    val minutes: Int = 1,
    /** « À savoir » d'une séance de « Changer ma séance » (`OnDemandWords.lines`) ; null ou vide : pas de bloc. */
    val know: OnDemandLines2027? = null,
)

object PlanPreviews {
    /** Les blocs, dans l'ordre, pour la carte de proposition (« Échauffement », « Travail principal »…). */
    fun blocksFr(scene: PlanPreviewScene): List<String> = scene.blocks.map { it.blockFr }.distinct()

    /**
     * Les exercices marquants de la carte de proposition : le travail principal d'abord, puis le reste, [max] au plus,
     * chacun avec la ligne entière de l'aperçu (`Prescription.lineFr`) : « Développé couché avec haltères · 4 séries × 8
     * répétitions · Charge à choisir sur place (Paire d’haltères) · … ».
     */
    fun highlightsFr(scene: PlanPreviewScene, max: Int = 3): List<String> {
        val steps = scene.blocks.flatMap { it.steps.map { s -> it.block to s } }
        val main = steps.filter { it.first == Block.MAIN }.map { it.second }
        return (main + steps.map { it.second }.filter { it !in main }).take(max).map { "${it.nameFr} · ${it.prescription.lineFr}" }
    }

    /**
     * [baselineAt] : date de la référence d'un ajustement (identifiant d'activité du moteur), si l'hôte la connaît ;
     * sinon la phrase dit « la dernière référence » sans inventer de date.
     */
    /**
     * [words] : titre, noms d'étape et matériel (`SessionWords`), les mêmes que la séance vivante et le bilan.
     * [know] : « À savoir » d'une séance de « Changer ma séance » (`OnDemandWords.lines`), dit sous le résumé.
     */
    fun of(plan: Plan, exercises: Map<String, Exercise>, zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
           words: SessionWords = SessionWords(), know: OnDemandLines2027? = null,
           baselineAt: (String) -> Long? = { null }): PlanPreviewScene {
        // Le pourquoi de chaque dose, dans les mots de l'Experience (même explicateur que le contrat moteur) ; un
        // ajustement de cause inconnue garde les mots du moteur, une étape sans ajustement ne dit rien.
        val decided = com.programmesport.experience.engines.DecisionExplainer.of(
            com.programmesport.experience.engines.LegacyDecisions.of(plan, 0L, baselineAt), { exercises[it]?.fr ?: OnDemandWords.UNNAMED_STEP_FR }, zone)
            .lines.associateBy { it.stepId }
        val steps = plan.steps.mapIndexed { i, s ->
            val e = exercises[s.exercise]
            val line = decided[s.id]?.takeIf { s.adjustment != null && !it.unknownCause }
            PreviewStep(i + 1, s.id, s.exercise, words.stepFr(s, plan.steps, e), words.prescription(s, e), s.instruction, s.purpose,
                s.adjustment?.reason, s.prepares?.let { id -> plan.steps.find { it.id == id }?.let { words.stepFr(it, plan.steps, exercises[it.exercise]) } },
                line?.whyFr, line?.changeFr)
        }
        val total = steps.sumOf { it.prescription.estimatedSeconds }.coerceAtLeast(1)
        var cursor = 0
        val blocks = ArrayList<PreviewBlock>()
        // Blocs consécutifs : un échauffement spécifique glissé dans le travail reste à sa place.
        steps.zip(plan.steps).fold(ArrayList<Pair<Block, MutableList<PreviewStep>>>()) { acc, (view, step) ->
            if (acc.isEmpty() || acc.last().first != step.block) acc.add(step.block to mutableListOf(view)) else acc.last().second.add(view)
            acc
        }.forEach { (block, list) ->
            val seconds = list.sumOf { it.prescription.estimatedSeconds }
            val start = cursor.toFloat() / total
            cursor += seconds
            blocks += PreviewBlock(block, LiveSessions.blockFr(block),
                "≈ " + HumanDuration.minutes(((seconds + 30) / 60).coerceAtLeast(1).toLong()), start, cursor.toFloat() / total, list)
        }
        // Une seule durée (CW-TRAINING-006) : celle de PlanDurations, que lisent aussi la proposition, la séance et le bilan.
        val minutes = PlanDurations.minutes(plan)
        val run = steps.any { exercises[it.exerciseId]?.type == "run" }
        return PlanPreviewScene(
            plan.id, words.titleFr(plan),
            when { plan.calibration -> "Prise de repères"; words.request != null -> "Séance proposée"; else -> "Séance prévue" },
            "${PlanDurations.approxFr(minutes)} · estimation",
            "${steps.size} étape${if (steps.size > 1) "s" else ""} · ${plan.steps.sumOf { it.sets }} séries",
            blocks,
            steps.flatMap { it.prescription.issues }.distinct().map { it.messageFr },
            plan.reasons,
            if (plan.calibration) "Prise de repères sous-maximale : les quantités sont des cibles ajustables, pas une mesure de votre capacité." else null,
            run, minutes, know?.takeIf { it.linesFr.isNotEmpty() || it.engineFr.isNotEmpty() || it.diagnosticFr.isNotEmpty() },
        )
    }
}
