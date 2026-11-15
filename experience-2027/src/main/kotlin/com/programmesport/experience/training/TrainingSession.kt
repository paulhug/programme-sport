package com.programmesport.experience.training

import com.programmesport.Action
import com.programmesport.ActionKind
import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.LiveSessionEditing
import com.programmesport.PlanEdit
import com.programmesport.PlanEditKind
import com.programmesport.Session
import com.programmesport.SessionReducer
import com.programmesport.SetResult
import com.programmesport.Stage
import com.programmesport.Step
import com.programmesport.Timer
import com.programmesport.number

/**
 * La séance active comme objet vivant : un rail de toutes les étapes, une étape au premier plan
 * dont la forme suit le moment (travail, repos, transition, pause), et les seules actions que le
 * réducteur accepte réellement à cet instant.
 *
 * Vérité : la scène ne déduit jamais une action possible d'une règle recopiée ; elle **essaie**
 * l'action sur une copie avec le vrai [SessionReducer] (aucune écriture). Un bouton visible est un
 * bouton qui marche. Un minuteur ne valide jamais une série ; une fin de repos ne fait pas avancer.
 */
data class LiveInputs(
    val session: Session,
    val exercises: Map<String, Exercise>,
    /** Horloge réelle du moment, pour les essais du réducteur (l'heure seule ne suffit pas). */
    val probe: ProbeClock,
    /** Étape → raison pour laquelle une restriction active empêche de la valider. */
    val restrictions: Map<String, String> = emptyMap(),
)

data class ProbeClock(val wall: Long, val mono: Long, val boot: String)

enum class StepStatus { DONE, CURRENT, UPCOMING, WAITING, PENDING, SKIPPED, RETIRED }

data class RailStep(
    val id: String,
    val exerciseId: String,
    val nameFr: String,
    val block: Block,
    val blockFr: String,
    val status: StepStatus,
    val setsDone: Int,
    val sets: Int,
    val prescription: Prescription,
    val instructionFr: String,
    val purposeFr: String,
    /** Échauffement spécifique : nom de l'exercice qu'il prépare. */
    val preparesFr: String?,
    /** Ajoutée pendant la séance (absente du plan de départ). */
    val addedLive: Boolean,
    val perSide: Boolean,
    val timed: Boolean,
    val run: Boolean,
    /** Résultats déjà enregistrés pour cette étape, dans l'ordre. */
    val results: List<SetLine>,
    val statusFr: String,
) {
    /** Marque courte pour le rail, seulement quand l'étape n'est pas simplement « à venir » ou « en cours ». */
    val railMarkFr: String? get() = when (status) {
        StepStatus.PENDING -> "plus tard"; StepStatus.SKIPPED -> if (setsDone == 0) "non faite" else "arrêtée"
        StepStatus.RETIRED -> "remplacée"; StepStatus.WAITING -> "après prérequis"; else -> null
    }
}

data class SetLine(val resultId: String, val ordinal: Int, val textFr: String, val corrected: Boolean)

data class Progress(val setsDone: Int, val setsPlanned: Int, val stepsDone: Int, val stepsTotal: Int) {
    val fraction: Float get() = if (setsPlanned == 0) 0f else (setsDone.toFloat() / setsPlanned).coerceIn(0f, 1f)
    val textFr: String get() = "$setsDone série${if (setsDone > 1) "s" else ""} sur $setsPlanned · $stepsDone étape${if (stepsDone > 1) "s" else ""} terminée${if (stepsDone > 1) "s" else ""} sur $stepsTotal"
    /** Forme courte visible (la forme longue est lue par TalkBack). */
    val shortFr: String get() = "Séries $setsDone/$setsPlanned · étapes $stepsDone/$stepsTotal"
}

sealed interface Focus {
    /** Une série à faire : cible, minuteur éventuel, saisie préparée. */
    data class Work(
        val step: RailStep,
        val ordinal: Int,
        val draft: SetDraft,
        val workTimer: Timer?,
        val restrictionFr: String?,
        val stageFr: String,
    ) : Focus
    /** Repos après une série : il ne fait jamais avancer la séance de lui-même. */
    data class Rest(val timer: Timer?, val after: RailStep, val afterOrdinal: Int, val next: NextUp?) : Focus
    /** Entre deux étapes : on s'installe, rien n'est validé. */
    data class Transition(val next: NextUp?) : Focus
    /** Same unvalidated set while paused from work; null after rest/transition. Derived, never persisted. */
    data class Paused(val wasFr: String, val workBeforePause: Work? = null) : Focus
    /** Plus rien à faire : seules les étapes remises à plus tard peuvent être reprises. */
    data class AllDone(val pending: List<RailStep>) : Focus
    data class Closed(val complete: Boolean) : Focus
}

/** Ce qui suit : même étape (série suivante) ou nouvelle étape, avec sa prescription complète. */
data class NextUp(val step: RailStep, val ordinal: Int, val sameStep: Boolean) {
    val textFr: String get() = if (sameStep) "Ensuite : série $ordinal sur ${step.sets} · ${step.prescription.perSetFr} · ${step.prescription.loadFr}"
        else "Ensuite : ${step.nameFr} · ${step.prescription.doseFr} · ${step.prescription.loadFr}"
}

data class LiveActions(
    val ready: Boolean, val extend: Boolean, val pause: Boolean, val resume: Boolean,
    val occupied: Boolean, val skip: Boolean, val startTimer: Boolean, val pauseTimer: Boolean,
    val resetTimer: Boolean, val undoLast: Boolean, val undoEdit: Boolean,
    /** Étapes remises à plus tard qu'on peut reprendre maintenant. */
    val returnTo: List<String>,
    val finish: FinishChoice,
    /** « Ne pas faire cet exercice » ou, si des séries sont déjà faites, « Arrêter cet exercice ici ». */
    val skipFr: String = "Ne pas faire cet exercice",
    /** Étapes qu'on peut remettre à zéro (leurs résultats retirés, la correction gardée au journal). */
    val resetSteps: Set<String> = emptySet(),
    /** Recommencer toute la séance (résultats retirés des calculs, corrections gardées). */
    val resetSession: Boolean = false,
    /** Adaptation en direct, essayée sur le vrai moteur d'édition : étapes remplaçables, retirables, ajout, nouvel ordre. */
    val replaceable: Set<String> = emptySet(),
    val removable: Set<String> = emptySet(),
    val canAdd: Boolean = false,
    val canReorder: Boolean = false,
)

/** Terminer dit exactement ce qui sera compté. */
data class FinishChoice(val kind: ActionKind, val titleFr: String, val bodyFr: String, val actionFr: String) {
    /** CV-SEANCE-6 : un abandon reste au journal, ce n'est jamais une annulation sans enregistrement. */
    fun entryFr(): String = if (kind == ActionKind.FINISH) "Terminer la séance" else "Arrêter la séance"
}

data class LastSet(val result: SetResult, val stepNameFr: String, val textFr: String)

data class LiveScene(
    val sessionId: String,
    val titleFr: String,
    val rail: List<RailStep>,
    val currentIndex: Int,
    val progress: Progress,
    val focus: Focus,
    val actions: LiveActions,
    val lastSet: LastSet?,
    val corrections: Int,
    val interruptions: Int,
)

object LiveSessions {
    /** Libellé court, pour le rail : tient dans une puce étroite. */
    fun blockShortFr(b: Block) = when (b) {
        Block.WARMUP -> "Échauff."; Block.MAIN -> "Travail"; Block.CORE -> "Gainage"
        Block.MOBILITY -> "Mobilité"; Block.COOLDOWN -> "Calme"
    }

    fun blockFr(b: Block) = when (b) {
        Block.WARMUP -> "Échauffement"; Block.MAIN -> "Travail principal"; Block.CORE -> "Gainage"
        Block.MOBILITY -> "Mobilité"; Block.COOLDOWN -> "Retour au calme"
    }

    fun scene(input: LiveInputs): LiveScene {
        val s = input.session
        val initialIds = (s.initialPlan ?: s.plan).steps.map { it.id }.toSet()
        val rail = s.plan.steps.map { rail(it, s, input.exercises, initialIds) }
        val byId = rail.associateBy { it.id }
        val current = s.plan.steps.find { it.id == s.current }
        val closed = s.finished != null || s.stage == Stage.COMPLETE || s.stage == Stage.ABORTED
        fun can(kind: ActionKind, target: String? = null) = !closed && probe(s, kind, input.probe, target) != null

        fun work() = current?.let {
            val view = byId.getValue(it.id)
            val ordinal = s.actual.count { result -> result.step == it.id } + 1
            val previous = s.actual.lastOrNull { result -> result.step == it.id }
            val stage = if (s.stage == Stage.PAUSED) s.previous else s.stage
            Focus.Work(view, ordinal, SetDraft.seed(it, ordinal, previous), s.workTimer,
                input.restrictions[it.id], when (stage) {
                    Stage.WARMUP -> "Échauffement"; Stage.COOLDOWN -> "Retour au calme"; else -> view.blockFr
                })
        }
        val focus: Focus = when {
            closed -> Focus.Closed(s.stage == Stage.COMPLETE)
            s.stage == Stage.PAUSED -> Focus.Paused(when (s.previous) {
                Stage.REST -> "pendant le repos"; Stage.TRANSITION -> "entre deux étapes"
                Stage.WARMUP -> "pendant l'échauffement"; Stage.COOLDOWN -> "pendant le retour au calme"
                else -> "pendant le travail"
            }, if (s.previous in setOf(Stage.WORK, Stage.WARMUP, Stage.COOLDOWN)) work() else null)
            s.stage == Stage.REST -> {
                val last = s.actual.lastOrNull()
                val after = last?.let { byId[it.step] } ?: current?.let { byId[it.id] }
                if (after == null) Focus.Transition(nextUp(s, input, byId))
                else Focus.Rest(s.timer, after, last?.ordinal ?: after.setsDone, nextUp(s, input, byId))
            }
            s.stage == Stage.TRANSITION -> {
                val next = nextUp(s, input, byId)
                if (next == null && current == null) Focus.AllDone(rail.filter { it.status == StepStatus.PENDING })
                else Focus.Transition(next)
            }
            current != null -> requireNotNull(work())
            else -> Focus.AllDone(rail.filter { it.status == StepStatus.PENDING })
        }

        // Une étape « remise à plus tard » n'a pas été faite, mais elle n'a pas été écartée par la
        // personne : elle a été reportée. Elle ne compte donc pas parmi les étapes qui restent à
        // faire. Sinon, une séance dont il ne reste qu'une étape reportée ne pourrait plus se clore
        // normalement : elle serait enregistrée comme interrompue au lieu d'être une séance close,
        // et son étape reportée deviendrait une étape « non faite ».
        val remaining = s.plan.steps.filter { it.id !in s.done + s.skipped + s.pending }
        val finish = when {
            // Sans série, l'abandon reste une ligne de l'historique (ActivityOutcome) : on le dit, sans rien compter.
            // Cette règle passe AVANT celle de la fin normale : une séance où aucune série n'a été
            // validée ne peut pas être enregistrée comme une séance réalisée, même si toutes ses
            // étapes ont été écartées ou remises à plus tard.
            s.actual.isEmpty() -> FinishChoice(ActionKind.ABORT, "Arrêter sans aucune série ?",
                "Rien ne sera compté comme réalisé : ni performance, ni fatigue. La séance restera dans l'historique comme « abandonnée » ; tu pourras l'y supprimer.",
                "Arrêter sans rien compter")
            remaining.isEmpty() -> FinishChoice(ActionKind.FINISH, "Terminer la séance ?",
                (if (s.pending.isEmpty())
                    "Toutes les étapes sont faites ou volontairement passées."
                else
                    "Les étapes remises à plus tard ne sont pas déclarées réalisées : elles restent à faire.")
                    + " ${s.actual.size} série${if (s.actual.size > 1) "s" else ""} enregistrée${if (s.actual.size > 1) "s" else ""}.",
                "Terminer")
            else -> FinishChoice(ActionKind.ABORT, "Arrêter la séance ici ?",
                "${if (s.actual.size == 1) "Seule la série validée sera comptée." else "Seules les ${s.actual.size} séries validées seront comptées."} ${remaining.size} étape${if (remaining.size > 1) "s" else ""} non faite${if (remaining.size > 1) "s" else ""} ne ${if (remaining.size > 1) "seront" else "sera"} pas déclarée${if (remaining.size > 1) "s" else ""} réalisée${if (remaining.size > 1) "s" else ""}.",
                if (s.actual.size == 1) "Arrêter et garder la série" else "Arrêter et garder les ${s.actual.size} séries")
        }

        val actions = LiveActions(
            // A rest whose remaining time is unknown is never prolonged: only the manual next action is offered.
            ready = can(ActionKind.READY), extend = can(ActionKind.EXTEND) && s.timer?.let { t ->
                com.programmesport.SessionTime.remaining(t, com.programmesport.BenchmarkClock(input.probe.wall, input.probe.mono, input.probe.boot)).millis != null
            } != false,
            pause = can(ActionKind.PAUSE), resume = can(ActionKind.RESUME),
            occupied = can(ActionKind.OCCUPIED), skip = can(ActionKind.SKIP),
            startTimer = can(ActionKind.START_TIMER),
            pauseTimer = s.workTimer != null && s.workTimer?.frozen == null && can(ActionKind.PAUSE_TIMER),
            resetTimer = can(ActionKind.RESET_TIMER),
            undoLast = can(ActionKind.UNDO_LAST),
            undoEdit = !closed && LiveSessionEditing.canUndo(s),
            returnTo = s.pending.filter { can(ActionKind.RETURN, it) },
            finish = finish,
            skipFr = if (current != null && s.actual.any { it.step == current.id }) "Arrêter cet exercice ici" else "Ne pas faire cet exercice",
            resetSteps = s.plan.steps.filter { st -> (s.actual.any { it.step == st.id } || st.id in s.done + s.skipped + s.pending) &&
                can(ActionKind.RESET_STEP, st.id) }.map { it.id }.toSet(),
            resetSession = s.actual.isNotEmpty() && can(ActionKind.RESET_SESSION),
            replaceable = if (closed) emptySet() else s.plan.steps.filter { edits(s, input.probe, replacement(s, it)) }.map { it.id }.toSet(),
            removable = if (closed) emptySet() else s.plan.steps.filter { edits(s, input.probe, PlanEdit(PlanEditKind.REMOVE, target = it.id)) }.map { it.id }.toSet(),
            canAdd = !closed && s.plan.steps.firstOrNull { it.block == Block.MAIN }?.let { m ->
                edits(s, input.probe, PlanEdit(PlanEditKind.ADD, step = m.copy(id = "probe-add", dependsOn = emptySet(), adjustment = null, suggestion = null, prepares = null)))
            } == true,
            canReorder = !closed && s.plan.steps.indices.toList().zipWithNext().any { (a, b) ->
                val order = s.plan.steps.map { it.id }.toMutableList().also { java.util.Collections.swap(it, a, b) }
                edits(s, input.probe, PlanEdit(PlanEditKind.REORDER, order = order))
            },
        )
        // The factual source remains readable even when undo would reactivate a retired prescription.
        val last = s.actual.lastOrNull()?.let { r ->
            val name = byId[r.step]?.nameFr ?: r.exercise
            LastSet(r, name, "Série ${r.ordinal} de $name : ${setText(r)}")
        }
        val setsPlanned = s.plan.steps.filter { it.id !in s.retired }.sumOf { it.sets } +
            s.actual.count { it.step in s.retired }
        return LiveScene(
            s.id, s.plan.name, rail, rail.indexOfFirst { it.status == StepStatus.CURRENT },
            Progress(s.actual.size, setsPlanned, s.done.size, s.plan.steps.count { it.id !in s.retired }),
            focus, actions, last,
            s.corrections.count { !it.kind.startsWith("EDIT_PLAN") && it.kind != "UNDO_PLAN_EDIT" },
            s.interruptions.size,
        )
    }

    /** Essaie une adaptation sur une copie avec le vrai moteur d'édition (aucune écriture). */
    private fun edits(s: Session, clock: ProbeClock, edit: PlanEdit?): Boolean = edit != null && runCatching {
        SessionReducer.apply(s, Action("probe:edit", s.id, ActionKind.EDIT_PLAN, clock.wall, clock.mono, clock.boot, edit = edit))
    }.isSuccess

    /** Remplacement d'essai : la même étape sous un autre identifiant, prérequis restants conservés. */
    private fun replacement(s: Session, target: Step): PlanEdit? =
        if (target.block !in setOf(Block.MAIN, Block.CORE, Block.MOBILITY)) null
        else PlanEdit(PlanEditKind.REPLACE, target = target.id, step = target.copy(id = "probe-replace",
            dependsOn = com.programmesport.SpecificWarmup.remainingPrerequisites(s, target), adjustment = null, suggestion = null, prepares = null))

    /** Essaie [kind] sur une copie : la séance résultante, ou `null` si le réducteur refuse. */
    fun probe(s: Session, kind: ActionKind, clock: ProbeClock, target: String? = null): Session? = runCatching {
        SessionReducer.apply(s, Action("probe:${kind.name}", s.id, kind, clock.wall, clock.mono, clock.boot, target = target))
    }.getOrNull()

    private fun nextUp(s: Session, input: LiveInputs, byId: Map<String, RailStep>): NextUp? {
        val after = probe(s, ActionKind.READY, input.probe) ?: return null
        val id = after.current ?: return null
        val step = byId[id] ?: return null
        val ordinal = after.actual.count { it.step == id } + 1
        val last = s.actual.lastOrNull()
        return NextUp(step, ordinal, sameStep = last?.step == id)
    }

    private fun rail(step: Step, s: Session, exercises: Map<String, Exercise>, initial: Set<String>): RailStep {
        val e = exercises[step.exercise]
        val results = s.actual.filter { it.step == step.id }
        val corrected = s.corrections.mapNotNull { c -> c.target.takeIf { c.kind == ActionKind.EDIT_RESULT.name } }.toSet()
        val status = when {
            step.id in s.retired -> StepStatus.RETIRED
            step.id in s.done -> StepStatus.DONE
            step.id in s.skipped -> StepStatus.SKIPPED
            step.id in s.pending -> StepStatus.PENDING
            step.id == s.current && s.finished == null -> StepStatus.CURRENT
            !s.done.containsAll(step.dependsOn) -> StepStatus.WAITING
            else -> StepStatus.UPCOMING
        }
        val prepares = step.prepares?.let { id -> s.plan.steps.find { it.id == id }?.let { exercises[it.exercise]?.fr } }
        val statusFr = when (status) {
            StepStatus.DONE -> "Terminée"
            StepStatus.CURRENT -> if (results.isEmpty()) "En cours" else "En cours · ${results.size} sur ${step.sets}"
            StepStatus.UPCOMING -> "À venir"
            StepStatus.WAITING -> "Après ses prérequis"
            StepStatus.PENDING -> "Remise à plus tard"
            StepStatus.SKIPPED -> if (results.isEmpty()) "Non effectuée" else "Arrêtée · ${results.size} sur ${step.sets}"
            StepStatus.RETIRED -> if (results.isEmpty()) "Retirée pendant la séance" else "Remplacée · ${results.size} série${if (results.size > 1) "s" else ""} conservée${if (results.size > 1) "s" else ""}"
        }
        return RailStep(
            step.id, step.exercise, OnDemandWords.savedStepTitleFr(step, e?.fr), step.block, blockFr(step.block), status,
            results.size, step.sets, Prescriptions.of(step, e), step.instruction, step.purpose, prepares,
            step.id !in initial, step.perSide, step.seconds != null, e?.type == "run",
            results.map { SetLine(it.id, it.ordinal, setText(it), it.id in corrected) }, statusFr,
        )
    }

    /** « 8 × 60 kg au total, barre comprise · RIR 2 » : exactement ce qui a été déclaré. */
    fun setText(r: SetResult): String {
        val side = if (r.perSide) " par côté" else ""
        val dose = listOfNotNull(
            r.reps?.let { "$it rép." },
            r.seconds?.let { com.programmesport.HumanDuration.seconds(it.toLong(), com.programmesport.HumanDuration.Precision.SECONDS) },
            r.distanceM?.let { "${recordedNumberFr(it)} m" },
        ).joinToString(" · ") + side
        val effort = listOfNotNull(r.rir?.let { " · RIR $it" }, r.rpe?.let { " · RPE ${recordedNumberFr(it)}" }).joinToString("")
        val rest = r.realRest?.let { " · repos réel avant série : ${com.programmesport.HumanDuration.seconds(it.toLong(), com.programmesport.HumanDuration.Precision.SECONDS)}" }.orEmpty()
        val technique = when (r.techniqueOk) { true -> " · technique maîtrisée déclarée"; false -> " · technique dégradée déclarée"; null -> "" }
        val context = when (r.context) {
            "normal" -> ""; "light" -> " · allégé volontairement"; "pain" -> " · douleur déclarée"
            "calibration" -> " · prise de repères"; "return" -> " · reprise"; "illness" -> " · maladie / récupération"
            else -> " · contexte déclaré : ${r.context}"
        }
        return "$dose · ${recordedLoadFr(r.load).replaceFirstChar { it.lowercase() }}$effort$rest$technique$context"
    }
}
