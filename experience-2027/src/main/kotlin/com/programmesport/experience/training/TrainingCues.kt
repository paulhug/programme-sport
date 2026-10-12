package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.HumanDuration
import com.programmesport.Session
import com.programmesport.Stage
import com.programmesport.Timer

/**
 * Politique Experience des signaux de séance (relais CW-TRAINING-003) : quoi vibre, quoi
 * s'annonce, et quand **rien** ne se passe. L'adaptateur Android (runtime Work, `SessionCue` +
 * `claim`) l'applique ; il ne décide d'aucun signal lui-même.
 *
 * - Une vibration seulement si le réglage haptique est actif ; une annonce TalkBack toujours
 *   (polie, jamais interruptive), car elle remplace l'information visuelle.
 * - Aucun son décidé ici : l'application ne promet aucun réveil sonore à la fin d'un minuteur
 *   (pas d'alarme exacte ni de wake lock côté Work).
 * - Aucun rejeu : un signal manqué pendant l'absence n'est jamais rejoué au retour ; un minuteur
 *   déjà écoulé au retour s'affiche « terminé » sans vibrer.
 * - Le mouvement réduit ne coupe pas les vibrations (ce n'est pas du mouvement visuel).
 */
enum class Haptic { CONFIRM, TICK, ATTENTION }

data class Cue(val haptic: Haptic?, val announceFr: String?)

object TrainingCues {
    /** Signal d'une action engagée, calculé entre l'état avant et l'état après. */
    fun forAction(kind: ActionKind, before: Session, after: Session, names: (String) -> String): Cue? = when (kind) {
        ActionKind.VALIDATE -> {
            val r = after.actual.lastOrNull()
            val rest = after.timer?.seconds?.takeIf { after.stage == Stage.REST }
            Cue(Haptic.CONFIRM, buildString {
                append("Série ${r?.ordinal ?: ""} enregistrée.")
                rest?.let { append(" Repos ${HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SPORT_REST)}.") }
                if (r != null && r.step in after.done && r.step !in before.done) append(" Étape terminée.")
            })
        }
        ActionKind.READY -> after.current?.let { id ->
            val step = after.plan.steps.find { it.id == id }
            val ordinal = after.actual.count { it.step == id } + 1
            Cue(Haptic.TICK, step?.let { "${names(it.exercise)}, série $ordinal sur ${it.sets}." })
        }
        ActionKind.EXTEND -> Cue(Haptic.TICK, "Repos prolongé de 30 secondes.")
        ActionKind.PAUSE -> Cue(Haptic.TICK, "Séance en pause.")
        ActionKind.RESUME -> Cue(Haptic.TICK, "Reprise de la séance.")
        ActionKind.OCCUPIED -> Cue(Haptic.TICK, "Étape remise à plus tard.")
        ActionKind.SKIP -> Cue(Haptic.TICK, "Étape passée.")
        ActionKind.RETURN -> Cue(Haptic.TICK, "Retour à l'étape remise.")
        ActionKind.UNDO_LAST -> Cue(Haptic.ATTENTION, "Dernière série annulée.")
        ActionKind.FINISH, ActionKind.ABORT -> Cue(Haptic.CONFIRM, "Séance enregistrée.")
        ActionKind.EDIT_PLAN -> Cue(Haptic.TICK, "Séance adaptée.")
        ActionKind.UNDO_PLAN_EDIT -> Cue(Haptic.ATTENTION, "Adaptation annulée.")
        ActionKind.EDIT_RESULT -> Cue(Haptic.TICK, "Série corrigée.")
        ActionKind.START_TIMER, ActionKind.PAUSE_TIMER, ActionKind.RESET_TIMER -> null
        ActionKind.RESET_STEP, ActionKind.RESET_SESSION -> Cue(Haptic.ATTENTION, null)
    }

    /**
     * Fin d'un minuteur observée **pendant** que l'écran est visible : un seul signal par minuteur
     * (identité = origine du minuteur). [wasVisibleBeforeEnd] est faux si l'écran est revenu après
     * l'échéance : alors aucun signal, l'état « terminé » suffit.
     */
    fun timerEnded(rest: Boolean, wasVisibleBeforeEnd: Boolean): Cue? =
        if (!wasVisibleBeforeEnd) null
        else Cue(Haptic.ATTENTION, if (rest) "Repos prévu terminé. Reprenez quand vous êtes prêt." else "Temps prévu écoulé.")

    /** Identité stable d'un minuteur, pour ne jamais signaler deux fois la même échéance. */
    fun timerKey(t: Timer): String = "${t.boot}:${t.mono}:${t.wall}:${t.seconds}"
}
