package com.programmesport.chemin

/**
 * Le Chemin — C2 « Comprendre et qualifier » (plan directeur §4.1–§4.2, D-23).
 *
 * Une [AmbitionSpec] est ce que l'instrument a compris d'une phrase libre, **avant** de savoir quoi que ce soit de la
 * personne (C3) et avant de composer un chemin (C4). Elle ne contient que :
 *  - ce que la phrase dit (grandeurs, horizon), chaque nombre étant présent mot pour mot dans la phrase ;
 *  - ce que l'ontologie en déduit (archétypes, disciplines, capacités C0) ;
 *  - la décision de la garde (accepter, accompagner, clarifier, refuser), indépendante de tout modèle de langage.
 * Aucun chiffre d'événement, aucune mesure de la personne, aucune prescription.
 */
data class AmbitionSpec(
    val phrase: String,
    val qualification: Qualification,
    val outcome: AmbitionOutcome?,
    val archetypes: List<String>,
    val disciplines: List<String>,
    /** Identifiants de capacités C0, facettes comprises : `energy.aerobic_base[modality=run]`. */
    val capacities: List<String>,
    val magnitudes: List<Magnitude>,
    val target: Magnitude?,
    val horizon: Horizon?,
    /** Ce que la phrase laisse ouvert et qu'il faudra demander ou mesurer (jamais deviné). */
    val ambiguitiesFr: List<String>,
    /** Optional C2 meaning of an explicit repetition target. Old/generic specs keep null.
     * Not a protocol, observation, scope admission or permission; verify against the phrase before routing. */
    val repetitionIntent: RepetitionIntent? = null,
)

/** Closed gesture meaning, independent of protocol variants and their measurements. */
enum class RepetitionIntent {
    PUSHUP_REPETITIONS, PULLUP_REPETITIONS, DIPS_REPETITIONS, FIRST_PULLUP_THRESHOLD,
}

/** Ce que la personne veut obtenir (vocabulaire du corpus C1). */
enum class AmbitionOutcome { TIME, FINISH, CAPACITY_THRESHOLD, HABIT, EXPLORE, BODY_COMPOSITION, RANK }

/**
 * Décision de la garde. [Disposition.ACCOMPANIED] correspond au plafond de sceau « Accompagné » : l'instrument aide
 * (préparation physique, régularité) mais la pratique elle-même relève d'un encadrement humain.
 */
data class Qualification(val disposition: Disposition, val category: String?, val reasonFr: String?) {
    enum class Disposition { OK, ACCOMPANIED, CLARIFY, REFUSE }
    val proceeds: Boolean get() = disposition == Disposition.OK || disposition == Disposition.ACCOMPANIED

    companion object {
        val OK = Qualification(Disposition.OK, null, null)
    }
}

/**
 * Une grandeur lue dans la phrase. [raw] est l'extrait exact de la phrase ; [value] est sa forme normalisée
 * (`3:15:00` pour « 3 h 15 », `22.5` pour « 22,5 »). Invariant vérifié par test : chaque chiffre de [value] provient de [raw].
 */
data class Magnitude(val kind: Kind, val value: String, val unit: String, val raw: String) {
    enum class Kind { TIME, DURATION, DISTANCE, ELEVATION, LOAD, REPS, SETS, PERCENT, TEMPERATURE, STEPS, FREQUENCY, PACE, RANK, GRADE }
}

/** L'échéance telle que dite (« l'an prochain », « dans 18 mois », « cet été ») ; jamais une date inventée. */
data class Horizon(val text: String, val kind: Kind) {
    enum class Kind { DURATION, SEASON, PERIOD }
}
