package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.HumanDuration
import kotlin.math.roundToInt

/**
 * La partition d'une séance prévue (Entraînement 2027, « effort et contrôle ») : chaque série est un
 * battement de travail, chaque repos prescrit un silence, chaque installation un temps court, dans
 * l'ordre réel des étapes. On y lit le rythme de la séance — séries serrées ou espacées, longueur du
 * travail principal — et, en la parcourant, ce qu'on ferait à tel moment.
 *
 * **Tout est prévu, rien n'est mesuré** : la durée d'une série est estimée (tempo prescrit, sinon
 * ≈ 3,5 s par répétition ; durée ou distance prescrites telles quelles), les repos sont ceux prescrits,
 * l'installation est une estimation ; le chrono réel sera le vôtre.
 */
enum class BeatKind { SETUP, WORK, REST,
    /** Entre deux phases d'une séance enchaînée (D1) : ni travail ni repos. Durée 0 = inconnue, dessinée hors échelle. */
    TRANSITION }

data class ScoreBeat(
    val kind: BeatKind,
    val startS: Int,
    val seconds: Int,
    /** Index de l'étape (dans [SessionScore.steps]). */
    val step: Int,
    /** Numéro de la série (1…), pour le travail et le repos qui la suit. */
    val set: Int?,
    /** La transition dessinée par ce battement ([BeatKind.TRANSITION]) ; [step] est alors la première étape qui suit. */
    val transition: ChainedTransition? = null,
) {
    val endS get() = startS + seconds
}

data class ScoreStep(
    val index: Int,
    val nameFr: String,
    val block: Block,
    val blockFr: String,
    val startS: Int,
    val endS: Int,
    val sets: Int,
    val perSetFr: String,
    /** La charge, ou null quand elle n'apprend rien (course, marche… au poids du corps : CL-11). */
    val loadFr: String?,
    val restFr: String?,
    val workIsEstimated: Boolean,
)

data class ScoreMoment(
    val beat: ScoreBeat,
    val step: ScoreStep,
    /** « vers 12 min » */
    val clockFr: String,
    /** « Développé couché · série 2 sur 4 : 8 répétitions, 60 kg au total, barre comprise » */
    val textFr: String,
    /** Séance enchaînée : « Phase 2 sur 4 · Vélo 40 km » ; sinon `null`. */
    val phaseFr: String? = null,
)

/** Une phase d'une séance enchaînée, telle que la partition la dessine (bande continue, tons alternés). */
data class ScorePhase(
    val id: String,
    val order: Int,
    val titleFr: String,
    val sportKey: String,
    val startS: Int,
    val endS: Int,
    /** Étapes de la phase (index dans [SessionScore.steps]), bornes comprises. */
    val firstStep: Int,
    val lastStep: Int,
    val metricFr: String?,
    val chainedNoteFr: String?,
)

data class SessionScore(
    val totalS: Int,
    val steps: List<ScoreStep>,
    val beats: List<ScoreBeat>,
    /** « ≈ 14 min d'effort, ≈ 22 min de repos, ≈ 7 min d'installation » */
    val shareFr: String,
    val noteFr: String,
    val descriptionFr: String,
    /** Séance enchaînée (D1) : phases dans l'ordre ; vide sinon. */
    val phases: List<ScorePhase> = emptyList(),
    val chain: ChainedPlan? = null,
) {
    /** Transitions de durée inconnue : dessinées en encoche fixe, jamais comptées dans le temps. */
    val unknownTransitions: Int get() = beats.count { it.kind == BeatKind.TRANSITION && it.seconds == 0 }

    fun phaseAt(beat: ScoreBeat): ScorePhase? =
        if (beat.kind == BeatKind.TRANSITION) null else phases.firstOrNull { beat.step in it.firstStep..it.lastStep }

    /** Ce qui se passe à l'instant [s] (en secondes depuis le début, borné à la séance). */
    fun at(s: Int): ScoreMoment {
        val t = s.coerceIn(0, (totalS - 1).coerceAtLeast(0))
        val beat = beats.lastOrNull { it.startS <= t } ?: beats.first()
        return moment(beat)
    }

    fun moment(beat: ScoreBeat): ScoreMoment {
        val step = steps[beat.step]
        val clock = if (beat.startS < 30) "au début" else "vers ${HumanDuration.minutes((beat.startS / 60.0).roundToInt().toLong().coerceAtLeast(1))}"
        val text = when (beat.kind) {
            BeatKind.SETUP -> "${step.nameFr} : installation" + if (step.sets > 1) " avant ${step.sets} séries" else ""
            BeatKind.WORK -> "${step.nameFr} · " + (if (step.sets > 1) "série ${beat.set} sur ${step.sets} : " else "") +
                step.perSetFr + (step.loadFr?.let { ", " + it.replaceFirstChar { c -> c.lowercase() } } ?: "")
            BeatKind.REST -> "Repos " + (step.restFr?.substringBefore(" entre") ?: "") +
                (beat.set?.let { if (it < step.sets) " avant la série ${it + 1}" else "" } ?: "")
            BeatKind.TRANSITION -> chain?.let { c -> beat.transition?.let { ChainedPlans.transitionFr(c, it) } } ?: "Transition"
        }
        val phase = phaseAt(beat)
        return ScoreMoment(beat, step, clock, text, phase?.let { p -> chain?.let { "Phase ${p.order} sur ${it.phases.size} · ${p.titleFr}" } })
    }

    /** Battements de travail : ce que les boutons « série suivante / précédente » parcourent. */
    val work: List<ScoreBeat> get() = beats.filter { it.kind == BeatKind.WORK }
}

object SessionScores {
    const val NOTE_FR = "Durées prévues : séries estimées (tempo prescrit, sinon ≈ 3,5 s par répétition), repos prescrits, installation estimée. Le chrono réel sera le vôtre."

    /**
     * `null` : séance vide ou sans rythme connu (on garde la frise des blocs). [chain] (séance enchaînée, D1) ajoute les
     * phases et, entre deux phases successives, une transition : comptée si sa durée est fondée, sinon de durée nulle
     * (dessinée hors échelle, dite « durée inconnue »).
     */
    fun of(blocks: List<PreviewBlock>, chain: ChainedPlan? = null): SessionScore? {
        val previewSteps = blocks.flatMap { b -> b.steps.map { b to it } }
        if (previewSteps.isEmpty() || previewSteps.any { it.second.prescription.rhythm == null }) return null
        val steps = ArrayList<ScoreStep>(previewSteps.size)
        val beats = ArrayList<ScoreBeat>()
        var t = 0
        var work = 0.0; var rest = 0; var setup = 0; var transition = 0
        val phases = ArrayList<ScorePhase>()
        var current: ChainedPhase? = null
        fun closePhase() { if (current != null) phases[phases.lastIndex] = phases.last().copy(endS = t, lastStep = steps.size - 1) }
        previewSteps.forEachIndexed { i, (block, s) ->
            val r = s.prescription.rhythm!!
            val phase = chain?.phaseOf(s.id)
            if (phase != null && phase.id != current?.id) {
                val previous = current
                closePhase()
                if (previous != null && phase.order == previous.order + 1) {
                    val tr = chain!!.after(previous.id)!!
                    val seconds = tr.plannedSeconds ?: 0
                    beats += ScoreBeat(BeatKind.TRANSITION, t, seconds, i, null, tr); t += seconds; transition += seconds
                }
                phases += ScorePhase(phase.id, phase.order, phase.titleFr, phase.sportKey, t, t, i, i, phase.metricFr, phase.chainedNoteFr)
                current = phase
            } else if (phase == null && current != null) { closePhase(); current = null }
            val start = t
            beats += ScoreBeat(BeatKind.SETUP, t, r.setupSeconds, i, null); t += r.setupSeconds; setup += r.setupSeconds
            val perSet = r.workSeconds.roundToInt().coerceAtLeast(1)
            for (k in 1..r.sets) {
                beats += ScoreBeat(BeatKind.WORK, t, perSet, i, k); t += perSet; work += perSet
                if (k < r.sets && r.restSeconds > 0) { beats += ScoreBeat(BeatKind.REST, t, r.restSeconds, i, k); t += r.restSeconds; rest += r.restSeconds }
            }
            steps += ScoreStep(i, s.nameFr, block.block, block.blockFr, start, t, r.sets, s.prescription.perSetFr, s.prescription.loadLineFr,
                s.prescription.restFr, r.workIsEstimated)
        }
        closePhase()
        fun min(sec: Number) = "≈ " + HumanDuration.minutes(((sec.toDouble() + 30) / 60).toLong().coerceAtLeast(1))
        val unknown = beats.count { it.kind == BeatKind.TRANSITION && it.seconds == 0 }
        val share = listOf("${min(work)} d'effort", rest.takeIf { it > 0 }?.let { "${min(it)} de repos" }, "${min(setup)} d'installation",
            transition.takeIf { it > 0 }?.let { "${min(it)} de transition" },
            unknown.takeIf { it > 0 }?.let { "$it transition${if (it > 1) "s" else ""} de durée inconnue, non comptée${if (it > 1) "s" else ""}" })
            .filterNotNull().joinToString(", ")
        val sets = beats.count { it.kind == BeatKind.WORK }
        val inPhases = if (phases.isNotEmpty()) " et ${phases.size} phases" else ""
        val description = "Partition prévue de la séance, ${min(t)} : $sets série${if (sets > 1) "s" else ""} en ${steps.size} étape${if (steps.size > 1) "s" else ""}$inPhases ; $share."
        return SessionScore(t, steps, beats, share, NOTE_FR, description, phases, chain)
    }
}
