package com.programmesport

/**
 * Les deux façons de dire la même chose — l'effort ressenti — et la relation entre elles.
 *
 * ## Pourquoi ce fichier
 *
 * L'application expliquait le RIR, longuement, et n'expliquait pas le RPE : trois lettres
 * nues dans une dizaine d'écrans. Et après une série de musculation, elle demandait les deux,
 * l'un après l'autre, alors qu'ils mesurent la même fin de série.
 *
 * La relation existait déjà dans le code — `it.rpe ?: it.rir?.let { (10 - it).toDouble() }`
 * dans `AnatomicalLoad` — mais écrite une seule fois, sans nom, donc invisible partout
 * ailleurs : `WorkReference` et `PrescriptionPlanning` lisent `rpe` seul, et une série
 * renseignée en RIR seul n'y comptait pour rien. La nommer ici la rend réutilisable et fait
 * apparaître les endroits qui l'ignoraient.
 *
 * ## Ce que la déduction n'est pas
 *
 * Une valeur déduite n'est **jamais écrite au journal** à la place d'une valeur déclarée.
 * [derived] existe pour que le moteur et l'affichage puissent raisonner sur une série
 * renseignée en RIR ; le champ `rpe` du résultat reste `null`, et l'interface dit « déduit du
 * RIR » plutôt que de faire croire à une seconde mesure. C'est la règle de provenance du
 * projet : une donnée inconnue ne devient pas une mesure connue.
 *
 * ## Ce que l'équivalence vaut, et où
 *
 * Le RIR compte des répétitions restantes : il n'a de sens que sur une série qui en compte.
 * Sur une course, un circuit ou un travail en durée, il n'y a pas de « répétitions en
 * réserve », et seul le RPE se renseigne. [rirApplies] porte cette limite.
 */
object EffortScale {

    /** Bornes de l'échelle RPE utilisée dans toute l'application. */
    const val MIN = 0.0
    const val MAX = 10.0

    /**
     * RPE équivalent à [rir] répétitions en réserve : `10 - RIR`.
     *
     * Approximation admise sur une série menée près de l'échec, pas une loi. Au-delà de
     * quatre répétitions en réserve la correspondance perd son sens — un RPE de 5 ou moins ne
     * décrit plus une fin de série mais un travail léger — et [derived] cesse alors d'en
     * proposer une plutôt que d'en inventer une.
     */
    fun rpeFromRir(rir: Int): Double = (10 - rir).coerceIn(MIN.toInt(), MAX.toInt()).toDouble()

    /** Répétitions en réserve correspondant à [rpe], arrondies. */
    fun rirFromRpe(rpe: Double): Int? =
        if (!rpe.isFinite() || rpe !in MIN..MAX) null else (10.0 - rpe).toInt().coerceIn(0, 10)

    /** Au-delà, l'équivalence ne décrit plus une fin de série : elle n'est pas proposée. */
    const val MAXIMUM_MEANINGFUL_RIR = 4

    /**
     * L'effort d'une série, déclaré si l'utilisateur l'a donné, déduit du RIR sinon, `null`
     * quand ni l'un ni l'autre n'est exploitable.
     *
     * L'ordre compte : une valeur déclarée l'emporte toujours sur une valeur déduite.
     */
    fun effort(rpe: Double?, rir: Int?): Double? = when {
        rpe != null && rpe.isFinite() && rpe in MIN..MAX -> rpe
        rir != null && rir in 0..MAXIMUM_MEANINGFUL_RIR -> rpeFromRir(rir)
        else -> null
    }

    /** `true` si la valeur rendue par [effort] vient du RIR et non d'une déclaration. */
    fun isDerived(rpe: Double?, rir: Int?): Boolean =
        !(rpe != null && rpe.isFinite() && rpe in MIN..MAX) &&
            rir != null && rir in 0..MAXIMUM_MEANINGFUL_RIR

    /**
     * Le RIR a-t-il un sens pour ce travail ?
     *
     * Il compte des répétitions restantes ; sans répétitions, il n'y a rien à compter. Une
     * course, un gainage ou un travail en durée se renseignent en RPE seul.
     */
    fun rirApplies(reps: Int?): Boolean = reps != null && reps > 0

    /** Libellé d'interface : les trois lettres ne se suffisent pas à elles-mêmes. */
    const val RPE_LABEL = "Effort ressenti (RPE)"
    const val RIR_LABEL = "Répétitions en réserve (RIR)"

    /**
     * L'explication du RPE, au même niveau de détail que celle du RIR — c'est exactement ce
     * que demande le point 7 de la recette.
     */
    val rpeExplanation: List<String> = listOf(
        "L'effort ressenti (RPE) note de 1 à 10 la difficulté de ce que vous venez de faire, " +
            "telle que vous l'avez vécue. 10 est un effort maximal : impossible d'en faire plus.",
        "Sur une série de musculation, il se lit à partir des répétitions restantes : " +
            "RPE 10 = aucune répétition en réserve, RPE 9 ≈ 1 en réserve, RPE 8 ≈ 2, RPE 7 ≈ 3. " +
            "En dessous, la série n'était pas menée près de l'échec.",
        "En course, en cardio ou en circuit, le RIR n'a pas de sens — il n'y a pas de " +
            "répétitions à laisser en réserve — et seul l'effort ressenti se renseigne.",
        "C'est une estimation personnelle, pas une mesure. Elle sert à comparer vos séances " +
            "entre elles, jamais à vous comparer à quelqu'un d'autre.",
    )

    /** Correspondance montrée dans l'aide contextuelle, RPE décroissant. */
    val correspondence: List<Pair<Double, String>> = listOf(
        10.0 to "Maximal · aucune répétition en réserve",
        9.0 to "Environ 1 répétition en réserve",
        8.0 to "Environ 2 répétitions en réserve",
        7.0 to "Environ 3 répétitions en réserve",
        6.0 to "Environ 4 répétitions en réserve",
        5.0 to "Confortable · la série n'approche pas de l'échec",
    )

    /** Ce que l'interface affiche quand elle a déduit l'effort au lieu de le recevoir. */
    fun derivedLabel(rir: Int): String =
        "Effort ressenti déduit : ${rpeFromRir(rir).toInt()}/10 (RIR $rir). Non déclaré, non enregistré comme tel."
}
