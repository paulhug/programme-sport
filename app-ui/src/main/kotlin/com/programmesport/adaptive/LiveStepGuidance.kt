package com.programmesport.adaptive

import androidx.compose.runtime.compositionLocalOf
import com.programmesport.*
import com.programmesport.experience.copilot.CopilotReadings
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.pedagogy.*
import com.programmesport.experience.training.Prescription
import com.programmesport.experience.training.Prescriptions

internal enum class TrainingExplanationTopic { MOVEMENT, PLANNED_LOAD, RECOVERY, RECORDED_SET }

/** Autorité éphémère du geste affiché ; aucune dose ni technique n'est copiée dans un état sauvegardé. */
internal data class TrainingExplanationRequest(val sessionId: String, val revision: String, val stepId: String,
    val topic: TrainingExplanationTopic, val resultId: String? = null, val source: Session)

internal data class LiveStepGuide(
    val sessionId: String,
    val revision: String,
    val stepId: String,
    val exerciseId: String,
    val exerciseType: String,
    val nameFr: String,
    val purposeFr: String,
    val prescription: Prescription,
    val sheet: ExerciseSheetScene,
    val equipmentFr: String?,
    val prerequisitesFr: List<String>,
    val recoveryFr: List<String>,
    val source: Session,
) {
    fun question(topic: TrainingExplanationTopic, resultId: String? = null) =
        TrainingExplanationRequest(sessionId, revision, stepId, topic, resultId, source)
}

internal val LocalLiveStepGuidance = compositionLocalOf<(String) -> LiveStepGuide?> { { null } }
internal val LocalTrainingExplanation = compositionLocalOf<((TrainingExplanationRequest) -> Unit)?> { null }

internal object LiveStepGuidance {
    fun of(pack: Pack, session: Session): Map<String, LiveStepGuide> {
        val exercises = pack.exercises.associateBy { it.id }
        val qualities = pack.qualities.associate { it.id to it.name }
        val revision = SessionRevision.of(session)
        return session.plan.steps.mapNotNull { step ->
            val exercise = exercises[step.exercise] ?: return@mapNotNull null
            val essential = runCatching { EssentialGuides.of(exercise.id) }.getOrNull()
            val sheet = ExerciseSheets.of(exercise, essential, hasFullGuide = false)
            val prepared = step.prepares?.let { id -> session.plan.steps.firstOrNull { it.id == id }?.exercise?.let(exercises::get)?.fr }
            val purpose = when {
                prepared != null -> "Échauffement spécifique avant $prepared."
                step.block == Block.WARMUP -> "Préparer le corps et le geste avant le travail."
                step.block == Block.COOLDOWN -> "Revenir au calme après le travail."
                else -> step.purpose.takeIf { it.isNotBlank() } ?: sheet.purposeFr ?: "Travail prévu dans cette séance."
            }
            val equipment = step.load.equipment?.let { id -> pack.equipment.firstOrNull { it.id == id }?.name }
            val recovery = SessionGuides.of(session.plan.copy(steps = listOf(step)), exercises, qualities, pack.glossary)
                .sections.firstOrNull { it.key == "recovery" }?.lines.orEmpty()
            val prerequisites = step.dependsOn.sorted().map { id ->
                val prerequisite = session.plan.steps.firstOrNull { it.id == id }
                val name = prerequisite?.exercise?.let(exercises::get)?.fr ?: "Préparation liée"
                "$name : ${if (id in session.done) "réalisée" else "à terminer avant cette étape"}."
            }
            step.id to LiveStepGuide(session.id, revision, step.id, exercise.id, exercise.type, exercise.fr, purpose,
                Prescriptions.of(step, exercise), sheet, equipment, prerequisites, recovery, session)
        }.toMap()
    }

    /** Relire l'identité et la révision rendue ; un ancien bouton ne choisit jamais la nouvelle étape à sa place. */
    fun resolve(pack: Pack, session: Session, request: TrainingExplanationRequest): AssistantScreenQuestion? {
        if (session.id != request.sessionId || session.id.isBlank() || session.id.length > 200 ||
            SessionRevision.of(session) != request.revision || session != request.source) return null
        val step = session.plan.steps.singleOrNull { it.id == request.stepId } ?: return null
        if (step.id.isBlank()) return null
        val exercise = pack.exercises.singleOrNull { it.id == step.exercise } ?: return null
        val sessionReading = "step:${step.id}".takeIf { it.length <= 80 }
        return when (request.topic) {
            TrainingExplanationTopic.MOVEMENT -> runCatching {
                AssistantScreenQuestion("Explique comment réaliser ${exercise.fr}, comment compter le réalisé et quels points vérifier, à partir de sa fiche.",
                    AssistantContextSelection("exercise", exercise.id, reading = "technique"))
            }.getOrNull()
            TrainingExplanationTopic.PLANNED_LOAD -> sessionReading?.let {
                AssistantScreenQuestion("Explique la charge prévue et sa convention pour cette étape. Distingue le prévu des valeurs que je n’ai pas encore validées.",
                    AssistantContextSelection("session", session.id, reading = it))
            }
            TrainingExplanationTopic.RECOVERY -> sessionReading?.let {
                AssistantScreenQuestion("Explique la récupération prescrite pour cette étape et ce que je dois vérifier avant de reprendre. Ne déduis pas ma récupération réelle du chronomètre.",
                    AssistantContextSelection("session", session.id, reading = it))
            }
            TrainingExplanationTopic.RECORDED_SET -> {
                val record = session.actual.singleOrNull { it.id == request.resultId && it.step == step.id && it.exercise == step.exercise }
                    ?: return null
                if (record.id.isBlank() || '/' in session.id || '/' in record.id || session.id.length + record.id.length + 1 > 200) return null
                val selection = CopilotReadings.selection(SelfNode.SetRecord(session.id, record.id), reading = "set-load") ?: return null
                AssistantScreenQuestion("Explique cette série réellement enregistrée, sa charge, sa convention et son effort déclaré. Distingue les valeurs inconnues de celles enregistrées.", selection)
            }
        }
    }
}
