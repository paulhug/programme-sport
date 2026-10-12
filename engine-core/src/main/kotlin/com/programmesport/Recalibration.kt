package com.programmesport

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Le recalibrage dialogué d'une charge après une interruption : « passé démontré ≠ capacité
 * actuelle », appliqué série par série.
 *
 * ## Pourquoi il existe
 *
 * Après cinq mois d'arrêt, 110 kg au développé couché est une capacité HISTORIQUE. Reprendre
 * l'ancienne progression (120 kg) serait dangereux ; repartir d'un programme de débutant ignorerait
 * l'expérience technique. La directive du 2 octobre 2026 demande une troisième voie : une série
 * de chauffe conservatrice, l'effort ressenti, une nouvelle charge, réévaluée en direct.
 *
 * ## Ce que ce fichier change à une règle antérieure
 *
 * [CalibrationPlanning] pose : « aucune charge de départ n'est déduite d'un ancien record ». Elle
 * reste vraie pour la prise de repères construite à l'écran. Ici, sur instruction explicite de
 * l'utilisateur, l'ancien record GUIDE la première charge — à 50 % seulement, sans jamais dépasser
 * 90 % de l'ancienne capacité pendant ce recalibrage — et c'est la mesure du jour qui décide de la
 * suite. Décision datée dans `DECISIONS.md` (2 octobre 2026).
 *
 * ## Les règles, toutes du moteur
 *
 *  · série 1 (chauffe) : 50 % du 1RM estimé d'avant l'arrêt × 8 ;
 *  · effort ≤ 5/10 : +15 % de l'ancien 1RM ; 6 : +10 % ; 7 : +5 % ; à partir de 7,5 : on
 *    s'arrête de monter, la capacité du jour est estimée sur cette série ;
 *  · effort ≥ 9 : arrêt et recul de 10 % ; douleur ou technique dégradée : arrêt sans hausse ;
 *  · jamais plus de 90 % de l'ancien 1RM, jamais plus de cinq séries de repérage ;
 *  · arrondi au palier de 2,5 kg inférieur.
 *
 * Il n'écrit rien au journal : il dit quelle charge essayer ensuite. La séance réalisée s'enregistre
 * comme les autres.
 */
object Recalibration {

    const val START_FRACTION = 0.5
    const val CEILING_FRACTION = 0.9
    const val STEP_KG = 2.5
    const val MAX_SETS = 5

    /** Un recalibrage commence seulement après une vraie interruption, sur un exercice chargé connu. */
    fun start(state: CapabilityState, pack: Pack): RecalibrationState? {
        val exercise = state.exercise ?: return null
        val reference = state.preGapE1rm ?: return null
        if (!state.interrupted) return null
        val name = pack.exercises.firstOrNull { it.id == exercise }?.fr ?: exercise
        return RecalibrationState(
            exercise = exercise, exerciseName = name, referenceE1rm = reference,
            referenceLabel = state.latest, gapDays = state.gapDays,
            load = down(reference * START_FRACTION), reps = 8, set = 1,
        )
    }

    /** La décision après la série décrite par [effort] (RPE 1–10) et un éventuel [problem]. */
    fun next(current: RecalibrationState, effort: Double, problem: Boolean): RecalibrationState {
        val ref = current.referenceE1rm
        val today = current.load * (1 + (current.reps + (10 - effort).coerceIn(0.0, 5.0)) / 30.0)
        if (problem) return current.copy(done = true, currentE1rm = null)
        if (effort >= 9) return current.copy(done = true, currentE1rm = today, load = down(current.load * 0.9))
        if (effort >= 7.5 || current.set >= MAX_SETS) return current.copy(done = true, currentE1rm = today)
        val increment = when {
            effort <= 5 -> 0.15
            effort <= 6 -> 0.10
            else -> 0.05
        }
        val ceiling = down(ref * CEILING_FRACTION)
        val load = minOf(down(current.load + increment * ref), ceiling)
        if (load <= current.load) return current.copy(done = true, currentE1rm = today)
        return current.copy(load = load, reps = if (current.set == 1) 5 else 3, set = current.set + 1)
    }

    /** Les faits que le modèle explique, dans l'ordre où la personne en a besoin. */
    fun facts(state: RecalibrationState, previous: RecalibrationState? = null, effort: Double? = null, problem: Boolean = false): List<String> {
        val facts = mutableListOf<String>()
        if (previous == null) {
            // L'état du domaine (meilleur, dernier, écart, estimation) est déjà dit par l'appelant.
            facts += "Interprétation — c'est une capacité historique, pas la capacité d'aujourd'hui : ni reprise de l'ancienne " +
                "progression, ni programme de débutant. Un recalibrage commence."
            facts += "Consigne — explique d'abord en une phrase pourquoi on ne reprend ni l'ancienne charge ni à zéro : " +
                "${state.gapDays} jours sans ${state.exerciseName.lowercase()}, donc on recalibre. Nomme l'exercice, puis donne la série de chauffe."
            facts += "Calcul — série 1 (chauffe) en ${state.exerciseName.lowercase()} : ${kg(state.load)} kg × ${state.reps}, soit la moitié de l'ancienne capacité. " +
                "Après la série, demande comment elle s'est passée (effort sur 10, ou répétitions qu'il restait en réserve) et si la technique et les articulations allaient bien."
            return facts
        }
        effort?.let { facts += "Déclaré — série ${previous.set} à ${kg(previous.load)} kg × ${previous.reps} : effort ${number(it)}/10${if (problem) ", avec une gêne ou une technique dégradée" else ""}." }
        if (!state.done) {
            facts += "Calcul — série ${state.set} : ${kg(state.load)} kg × ${state.reps}. Demande ensuite à nouveau l'effort ressenti."
            return facts
        }
        when {
            problem -> facts += "Calcul — recalibrage arrêté sans hausse : une gêne ou une technique dégradée passe avant la charge. " +
                "Reste en dessous de ${kg(previous.load)} kg aujourd'hui ; si la gêne persiste, arrête l'exercice."
            state.currentE1rm != null -> {
                val today: Double = state.currentE1rm!!
                val work = down(today * 0.75)
                facts += "Calcul — capacité estimée aujourd'hui : 1RM ≈ ${kg(today)} kg " +
                    "(${((today / state.referenceE1rm) * 100).roundToInt()} % de l'avant-arrêt), confiance moyenne : une seule séance."
                facts += "Calcul — séries de travail possibles aujourd'hui : ${kg(work)} kg × 6, en gardant 2 à 3 répétitions en réserve."
                if (effort != null && effort >= 9) facts += "Calcul — la dernière série était très dure : la suivante redescend à ${kg(state.load)} kg."
            }
        }
        facts += "Incertitude — les prochaines séances remplaceront cette estimation ; l'ancienne progression n'est pas reprise telle quelle."
        return facts
    }

    private fun down(value: Double): Double = floor(value / STEP_KG) * STEP_KG

    private fun kg(value: Double) = CapabilityStates.kg(value)
}
