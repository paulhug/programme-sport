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
    val adjustmentFr: String?,
    val preparesFr: String?,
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
)

object PlanPreviews {
    fun of(plan: Plan, exercises: Map<String, Exercise>): PlanPreviewScene {
        val steps = plan.steps.mapIndexed { i, s ->
            val e = exercises[s.exercise]
            PreviewStep(i + 1, s.id, s.exercise, e?.fr ?: s.exercise, Prescriptions.of(s, e), s.instruction, s.purpose,
                s.adjustment?.reason, s.prepares?.let { id -> plan.steps.find { it.id == id }?.let { exercises[it.exercise]?.fr } })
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
        val minutes = ((total + 30) / 60).coerceAtLeast(1)
        val run = steps.any { exercises[it.exerciseId]?.type == "run" }
        return PlanPreviewScene(
            plan.id, plan.name,
            if (plan.calibration) "Prise de repères" else "Séance prévue",
            "≈ ${HumanDuration.minutes(minutes.toLong())} · estimation",
            "${steps.size} étape${if (steps.size > 1) "s" else ""} · ${plan.steps.sumOf { it.sets }} séries",
            blocks,
            steps.flatMap { it.prescription.issues }.distinct().map { it.messageFr },
            plan.reasons,
            if (plan.calibration) "Prise de repères sous-maximale : les quantités sont des cibles ajustables, pas une mesure de votre capacité." else null,
            run,
        )
    }
}
