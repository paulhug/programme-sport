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
enum class BeatKind { SETUP, WORK, REST }

data class ScoreBeat(
    val kind: BeatKind,
    val startS: Int,
    val seconds: Int,
    /** Index de l'étape (dans [SessionScore.steps]). */
    val step: Int,
    /** Numéro de la série (1…), pour le travail et le repos qui la suit. */
    val set: Int?,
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
    val loadFr: String,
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
)

data class SessionScore(
    val totalS: Int,
    val steps: List<ScoreStep>,
    val beats: List<ScoreBeat>,
    /** « ≈ 14 min d'effort, ≈ 22 min de repos, ≈ 7 min d'installation » */
    val shareFr: String,
    val noteFr: String,
    val descriptionFr: String,
) {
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
                "${step.perSetFr}, ${step.loadFr.replaceFirstChar { it.lowercase() }}"
            BeatKind.REST -> "Repos " + (step.restFr?.substringBefore(" entre") ?: "") +
                (beat.set?.let { if (it < step.sets) " avant la série ${it + 1}" else "" } ?: "")
        }
        return ScoreMoment(beat, step, clock, text)
    }

    /** Battements de travail : ce que les boutons « série suivante / précédente » parcourent. */
    val work: List<ScoreBeat> get() = beats.filter { it.kind == BeatKind.WORK }
}

object SessionScores {
    const val NOTE_FR = "Durées prévues : séries estimées (tempo prescrit, sinon ≈ 3,5 s par répétition), repos prescrits, installation estimée. Le chrono réel sera le vôtre."

    /** `null` : séance vide ou sans rythme connu (on garde la frise des blocs). */
    fun of(blocks: List<PreviewBlock>): SessionScore? {
        val previewSteps = blocks.flatMap { b -> b.steps.map { b to it } }
        if (previewSteps.isEmpty() || previewSteps.any { it.second.prescription.rhythm == null }) return null
        val steps = ArrayList<ScoreStep>(previewSteps.size)
        val beats = ArrayList<ScoreBeat>()
        var t = 0
        var work = 0.0; var rest = 0; var setup = 0
        previewSteps.forEachIndexed { i, (block, s) ->
            val r = s.prescription.rhythm!!
            val start = t
            beats += ScoreBeat(BeatKind.SETUP, t, r.setupSeconds, i, null); t += r.setupSeconds; setup += r.setupSeconds
            val perSet = r.workSeconds.roundToInt().coerceAtLeast(1)
            for (k in 1..r.sets) {
                beats += ScoreBeat(BeatKind.WORK, t, perSet, i, k); t += perSet; work += perSet
                if (k < r.sets && r.restSeconds > 0) { beats += ScoreBeat(BeatKind.REST, t, r.restSeconds, i, k); t += r.restSeconds; rest += r.restSeconds }
            }
            steps += ScoreStep(i, s.nameFr, block.block, block.blockFr, start, t, r.sets, s.prescription.perSetFr, s.prescription.loadFr,
                s.prescription.restFr, r.workIsEstimated)
        }
        fun min(sec: Number) = "≈ " + HumanDuration.minutes(((sec.toDouble() + 30) / 60).toLong().coerceAtLeast(1))
        val share = listOf("${min(work)} d'effort", rest.takeIf { it > 0 }?.let { "${min(it)} de repos" }, "${min(setup)} d'installation")
            .filterNotNull().joinToString(", ")
        val sets = beats.count { it.kind == BeatKind.WORK }
        val description = "Partition prévue de la séance, ${min(t)} : $sets série${if (sets > 1) "s" else ""} en ${steps.size} étape${if (steps.size > 1) "s" else ""} ; $share."
        return SessionScore(t, steps, beats, share, NOTE_FR, description)
    }
}
