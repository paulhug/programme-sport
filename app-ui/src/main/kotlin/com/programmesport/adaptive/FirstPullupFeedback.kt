package com.programmesport.adaptive

import com.programmesport.*

/** Lecture du journal existant, sans résultat synthétique ni porte de sécurité parallèle. */
internal object FirstPullupFeedback {
    data class Reading(val repetitions: Int, val retained: Boolean, val until: Long?, val reasons: List<String>)

    fun read(pack: Pack, input: Input, session: Session, now: Long): Reading {
        val actual = session.actual.filter { it.exercise == "pullup" && it.block == Block.MAIN }
        val protocol = pack.tests.first { it.id == "pullup_max" }
        val reference = BenchmarkPlanning(pack, now).reference(protocol, input)
        val retained = session.finished != null && reference?.activity == session.id
        val exposure = ExerciseProgress.exposures(input.activities.filter { it.id == session.id }, "pullup", now)
            .firstOrNull { it.key == ExerciseLoad(Load(LoadKind.BODYWEIGHT), false) }
        val reasons = if (retained) emptyList() else buildList {
            if (session.finished == null) add("Prise de repères en cours : aucun bilan définitif.")
            else if (exposure == null) add("Aucune série de tractions au poids du corps exploitable dans le journal.")
            else {
                addAll(WorkReference.issues(exposure, effortReference = 6.0))
                if (now - exposure.at !in 0 until 7L * 86_400_000) add("Ce repère n'est plus dans la fenêtre de moins de 7 jours.")
                if (exposure.activityContext !in setOf("normal", "calibration") || exposure.sets.any { it.context !in setOf("normal", "calibration") })
                    add("Ce contexte ne permet pas de préparer un test maximal.")
                if (reference?.activity != session.id && isEmpty()) add("Ce repère n'est pas la référence actuelle retenue pour le test.")
            }
        }
        return Reading(actual.sumOf { it.reps ?: 0 }, retained, reference?.at?.plus(7L * 86_400_000)?.takeIf { retained }, reasons)
    }
}
