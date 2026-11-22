package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.ambition.*
import com.programmesport.programme.ProgramReferences
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.CanonicalProgramContext
import java.time.ZoneId

internal data class FirstReferenceProtocolRead(
    val requirementId: String,
    val option: AmbitionProtocolOptionScene,
    val selected: Boolean,
    val conditionsFr: List<String>,
    val blockersFr: List<String>,
    val canOpen: Boolean,
)
internal data class FirstReferenceNeed(
    val id: String, val labelFr: String, val reference: ProgramSheet.Goal? = null,
    val protocols: List<FirstReferenceProtocolRead> = emptyList(),
    val explanationFr: String? = null, val calibrationSessionIds: List<String> = emptyList(),
)
/** Presentation of real missing references and exact C4 candidates. No plan, dose, date or level is created here. */
internal data class FirstProgramReferenceRead(
    val unknownLabels: List<String>, val measurementSessions: List<SessionScene>,
    val needs: List<FirstReferenceNeed> = emptyList(), val sourceCurrent: Boolean = true,
    val noticeFr: String? = null,
    val sourceGoal: Goal? = null, val sourceHeads: Map<String, String>? = null,
    val programContext: CanonicalProgramContext.View? = null, val actionable: Boolean = true,
) {
    fun matches(snapshot: Snapshot): Boolean = sourceCurrent &&
        (sourceGoal == null || snapshot.goals.singleOrNull { it.id == sourceGoal.id } == sourceGoal) &&
        (sourceHeads == null || sourceHeads == FirstProgramReferenceBinding.heads(snapshot.entries))
}

internal object FirstProgramReferenceBinding {
    private fun matches(goal: ProgramSheet.Goal, exercise: String): Boolean = goal.exercise == exercise ||
        // A general pace calibration is an EASY running reference, never a timed race result.
        goal.kind == ProgramSheet.Kind.PACE && goal.exercise == "run" && exercise == "easy_run"

    fun read(references: List<ProgramReferences.Reference>, sessions: List<SessionScene>): FirstProgramReferenceRead {
        val unknown = references.filter { it.toMeasure }
        val candidates = sessions.filter { session ->
            session.candidate.plan.calibration && session.candidate.plan.steps.any { step ->
                step.block != Block.WARMUP && unknown.any { matches(it.goal, step.exercise) }
            }
        }.distinctBy { it.candidate.id }
        return FirstProgramReferenceRead(unknown.map { it.goal.labelFr }.distinct(), candidates,
            unknown.map { reference -> FirstReferenceNeed("${reference.goal.kind}:${reference.goal.exercise.orEmpty()}", reference.goal.labelFr, reference.goal,
                calibrationSessionIds = candidates.filter { scene -> scene.candidate.plan.steps.any { step ->
                    step.block != Block.WARMUP && matches(reference.goal, step.exercise)
                } }.map { it.candidate.id }) })
    }

    /** Repository supplies the same protected facts as the canonical ambition page. Called off Main. */
    suspend fun readForGoal(repo: Repository, pack: Pack, goal: Goal,
        references: List<ProgramReferences.Reference>, sessions: List<SessionScene>): FirstProgramReferenceRead {
        val base = read(references, sessions)
        return try {
            val current = repo.readAmbitionPath(goal.id, pack)
            if (current.goal != goal) base.copy(sourceCurrent = false,
                noticeFr = "Cette ambition a changé. Relis le programme avant de choisir un repère.")
            else enrich(base, goal, current.facts, sessions)
        } catch (_: IllegalArgumentException) {
            base.copy(sourceCurrent = false, noticeFr = "Les choix de mesure doivent être relus dans les conditions de l’ambition.")
        }
    }

    /** Existing catalogue/scenes establish every protocol, field, condition and missing reference. */
    internal fun heads(entries: List<Entry>): Map<String, String> = entries
        // Same exclusions as the dashboard Snapshot (LocalStore.observeDashboard), plus private drafts:
        // a head that the Snapshot never carries (raw_activity, route…) must not make every reading stale.
        .filterNot { it.deleted || it.kind in setOf("assistant_turn", "conversation_meta", "editorial_shown", "workout_draft",
            "route", "raw_activity", "outdoor_activity_link", "editorial_favorite") }
        .associate { "${it.kind}:${it.entity}" to it.id }

    fun enrich(base: FirstProgramReferenceRead, goal: Goal, facts: PathFacts, sessions: List<SessionScene> = base.measurementSessions): FirstProgramReferenceRead {
        val zone = ZoneId.of(facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
        val context = CanonicalProgramContext.read(goal.id, facts, zone)
        require(context.view.sourceGoal == goal)
        val canonicalReferences = ProgramReferences.read(context.view.sheet, facts.journal.input,
            facts.journal.tests, facts.at, facts.journal.observations)
        val canonicalBase = read(canonicalReferences, sessions)
        if (!context.view.trainingEnabled) return canonicalBase.copy(actionable = false,
            noticeFr = "Cette ambition ou son programme est en pause. Aucun test n’est proposé dans ce contexte.",
            sourceGoal = goal, sourceHeads = heads(facts.journal.entries), programContext = context.view)
        val unknownWeight = context.view.sheet.goals.filter { item -> item.kind == ProgramSheet.Kind.BODY_WEIGHT &&
            canonicalReferences.none { it.goal == item } }.map { item ->
            FirstReferenceNeed("${item.kind}:${item.exercise.orEmpty()}", item.labelFr, item,
                explanationFr = "Le poids vient d’une mesure réellement saisie. Une séance ou une cible ne le mesure pas.")
        }
        val project = CanonicalProgramContext.project(context, facts)
        val generalCardio = context.view.sheet.goals.filter { it.kind == ProgramSheet.Kind.CARDIO }.map { item ->
            FirstReferenceNeed("${item.kind}:", item.labelFr, item,
                explanationFr = "Cet objectif général n’a pas encore de repère chiffré défini. Une séance facile peut préparer la suite sans lui attribuer un score ni une performance.")
        }
        val cardioRequirements = project.requirements.filter { it.selection.capacityId == "energy.aerobic_base" }.map { it.id }.toSet()
        val cardioPreparations = if (generalCardio.isEmpty()) emptyList() else sessions.filter { scene ->
            scene.candidate.plan.calibration && scene.candidate.requirementIds.any { it in cardioRequirements } &&
                scene.candidate.plan.steps.any { it.block != Block.WARMUP && it.exercise in setOf("easy_run", "run") }
        }
        val spec = project.ambitions.single { it.phrase == goal.name }
        val questions = AmbitionProtocols.catalogue(facts, goal.name, goal.ambitionConfiguration, setOf(goal.id))
        val atelier = AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, understandingConfirmed = true,
            protocolNames = facts.pack.tests.associate { it.id to it.name })
        val scenes = AmbitionProtocolScenes.read(facts.pack, atelier, questions, requestedEdit = true).editableQuestions
        val runs = facts.journal.entries.filter { it.kind == "benchmark" && !it.deleted }
            .map { Codec.json.decodeFromString<BenchmarkRun>(it.payload) }
        val planning = BenchmarkPlanning(facts.pack, facts.at)
        val missing = questions.filter { question ->
            question.needsClarification && question.options.isNotEmpty() &&
                (question.options.any { it.protocol.id in project.measurementProtocolIds } ||
                    project.capacities.states.any { it.selection == question.requirement.selection && it.value == null } ||
                    question.selected != null)
        }
        val protocolRows = missing.associate { question ->
            val scene = scenes.singleOrNull { it.requirementId == question.requirement.id }
            question.requirement.id to scene?.options.orEmpty().map { option ->
                val choice = question.selected?.takeIf { it.protocolId == option.protocol.id && it.protocolVersion == option.protocol.version }
                val selected = choice != null && option.fields.all { field ->
                    val value = choice.conditions[field.key]
                    !value.isNullOrBlank() && (field.options.isEmpty() || field.options.any { it.value == value })
                }
                val conditions = option.fields.map { field ->
                    val raw = choice?.conditions?.get(field.key)
                    "${field.labelFr} : " + (field.options.singleOrNull { it.value == raw }?.labelFr ?: raw?.takeIf(String::isNotBlank) ?: "à choisir")
                }
                val supported = option.protocol.guided != null || com.programmesport.chemin.c5.ManualBenchmarkProtocols.supports(option.protocol)
                FirstReferenceProtocolRead(question.requirement.id, option, selected, conditions,
                    if (option.protocol.guided != null) planning.errors(option.protocol, facts.journal.input, runs)
                    else if (!supported) listOf("La saisie de ce protocole n’est pas raccordée.") else emptyList(), supported && selected)
            }
        }
        val used = mutableSetOf<String>()
        val rows = (canonicalBase.needs + unknownWeight + generalCardio.map { it.copy(calibrationSessionIds = cardioPreparations.map { scene -> scene.candidate.id }) }).map { need ->
            val matching = missing.filter { q -> q.options.any { option ->
                need.reference?.let { matches(it, option.protocol.guided?.exercise.orEmpty()) } == true
            } }
            used += matching.map { it.requirement.id }
            need.copy(protocols = matching.flatMap { protocolRows[it.requirement.id].orEmpty() }.distinctBy { it.requirementId to it.option.protocol.id })
        }.toMutableList()
        missing.filter { it.requirement.id !in used }.forEach { question ->
            val scene = scenes.singleOrNull { it.requirementId == question.requirement.id }
            rows += FirstReferenceNeed(question.requirement.id, scene?.titleFr ?: "Repère à préciser",
                protocols = protocolRows[question.requirement.id].orEmpty(),
                explanationFr = "Le test standardisé et une série d’entraînement restent des repères distincts.")
        }
        return canonicalBase.copy(unknownLabels = rows.map { it.labelFr }.distinct(), needs = rows,
            measurementSessions = (canonicalBase.measurementSessions + cardioPreparations).distinctBy { it.candidate.id },
            sourceGoal = goal, sourceHeads = heads(facts.journal.entries), programContext = context.view)
    }
}
