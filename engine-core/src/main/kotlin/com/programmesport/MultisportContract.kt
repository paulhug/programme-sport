package com.programmesport

/**
 * Contrat multisport : une activité enchaînée (triathlon, duathlon, swimrun, bike-and-run,
 * enchaînement personnalisé) est UNE séance avec des PHASES ordonnées, chaque phase gardant
 * sa discipline, ses métriques et ses références. Candidat partagé avec Grok (géométrie),
 * Work (persistance), Claude (présentation) — voir
 * `docs/evidence/mistral-sport/CONTRAT-MULTISPORT-GROK-WORK.md`.
 *
 * Règles vérifiées par le code (pas seulement documentées) :
 * - aucune moyenne multisport : les métriques restent par discipline ;
 * - une transition ne porte une durée QUE si elle est fondée (référence, objectif explicite
 *   ou estimation déclarée) — sinon elle est inconnue (null) et dite ;
 * - les résultats d'une phase portent le phaseId : pas de double comptage possible ;
 * - aucune métrique d'une discipline n'est convertie en une autre (pas de km de course
 *   depuis une natation).
 *
 * Pur : aucun réseau, aucune horloge, aucun stockage.
 */
object MultisportContract {

    /** Sports disciplinaires reconnus pour les phases (les sports du pack demeurent la référence). */
    val DISCIPLINES = setOf("swim", "bike", "run", "strength", "walk", "hyrox", "ruck", "climb", "mobility", "combat")

    /** Une métrique de phase, propre à sa discipline, jamais convertie. */
    data class PhaseMetrics(
        val discipline: String,
        /** Course : secondes par km (Step.paceLow/High existant). Natation : null (min/100 m ci-dessous). */
        val paceSecondsPerKm: Int? = null,
        /** Natation : secondes par 100 m, uniquement si fondée. */
        val paceSecondsPer100m: Int? = null,
        /** Vélo : km/h, uniquement si fondé. */
        val speedKmh: Double? = null,
        /** Vélo : watts, uniquement si la référence existe. */
        val watts: Int? = null,
        /** Distance MESURÉE de la phase (m) — issue d'une géométrie ou d'un relevé, jamais d'une annonce. */
        val distanceM: Double? = null,
        /**
         * Distance ANNONCÉE (organisateur, fichier, personne) — jamais substituée à la mesure.
         * Aligné sur le contrat géographique Grok : une distance déclarée n'est pas une distance mesurée.
         */
        val declaredDistanceM: Double? = null,
        /** Durée prévue de la phase (s), si déclarée. */
        val seconds: Int? = null,
    ) {
        init {
            require(discipline in DISCIPLINES) { "Discipline inconnue : $discipline" }
            val filled = listOfNotNull(paceSecondsPerKm, paceSecondsPer100m, speedKmh, watts)
            require(filled.isEmpty() || discipline != "transition") { "Une transition ne porte pas d'intensité." }
            require(paceSecondsPer100m == null || discipline == "swim") { "min/100 m : natation uniquement." }
            require(watts == null || discipline == "bike") { "watts : vélo uniquement." }
            require(speedKmh == null || discipline == "bike") { "km/h : vélo uniquement." }
            require(paceSecondsPerKm == null || discipline == "run") { "min/km : course uniquement." }
            // Bornes de plausibilité : une valeur hors bornes est une donnée invalide, pas une métrique.
            require(paceSecondsPerKm == null || paceSecondsPerKm > 0) { "Allure de course invalide : doit être strictement positive." }
            require(paceSecondsPer100m == null || paceSecondsPer100m > 0) { "Allure de natation invalide : strictement positive." }
            require(watts == null || watts > 0) { "Puissance invalide : strictement positive." }
            require(speedKmh == null || (speedKmh.isFinite() && speedKmh > 0.0)) { "Vitesse invalide : finie et strictement positive." }
            require(seconds == null || seconds > 0) { "Durée de phase invalide : strictement positive." }
            require(distanceM == null || (distanceM.isFinite() && distanceM > 0.0)) { "Distance mesurée invalide : finie et strictement positive." }
            require(declaredDistanceM == null || (declaredDistanceM.isFinite() && declaredDistanceM > 0.0)) { "Distance annoncée invalide : finie et strictement positive." }
        }

        /** Rend compte honnêtement : chaque métrique portée appartient à sa discipline. */
        fun label(): String = buildString {
            append(discipline)
            paceSecondsPerKm?.let { append(" · ${it / 60}:${(it % 60).toString().padStart(2, '0')}/km") }
            paceSecondsPer100m?.let { append(" · ${it / 60}:${(it % 60).toString().padStart(2, '0')}/100 m") }
            speedKmh?.let { append(" · $it km/h") }
            watts?.let { append(" · $it W") }
            distanceM?.let { append(" · ${number(it)} m mesurés") }
            declaredDistanceM?.takeIf { it != distanceM }?.let { append(" · ${number(it)} m annoncés") }
            seconds?.let { append(" · ${HumanDuration.seconds(it.toLong())}") }
        }
    }

    /** Une transition entre deux phases adjacentes : durée fondée ou inconnue, jamais inventée. */
    data class TransitionSpec(
        val fromPhaseId: String,
        val toPhaseId: String,
        /** null = inconnue. Une durée n'existe que si fondée : référence, objectif explicite ou estimation déclarée. */
        val plannedSeconds: Int? = null,
        val basis: String? = null,
    ) {
        init {
            require(plannedSeconds == null || basis != null) {
                "Une durée de transition exige sa base (référence, objectif explicite ou estimation déclarée)."
            }
        }

        fun label(): String = if (plannedSeconds == null)
            "Transition $fromPhaseId → $toPhaseId · durée inconnue, aucune valeur inventée"
        else
            "Transition $fromPhaseId → $toPhaseId · ${plannedSeconds}s ($basis)"
    }

    /** Une phase sportive de la séance enchaènée. La prescription reste un Step standard du moteur. */
    data class Phase(
        val phaseId: String,
        val discipline: String,
        val order: Int,
        /** Prescription de la phase : un Step du moteur existant (dose, charge+convention, consigne). */
        val step: Step,
        val metrics: PhaseMetrics,
        /** Résultats réalisés de cette phase uniquement ; l'absence = non réalisé, jamais zéro. */
        val realized: List<SetResult> = emptyList(),
    ) {
        init {
            require(order >= 1) { "Ordre de phase å 1." }
            require(discipline in DISCIPLINES) { "Discipline inconnue : $discipline" }
            require(metrics.discipline == discipline) { "Métriques d'une autre discipline sur cette phase." }
            require(step.block == Block.MAIN) { "Une phase est un travail principal ; l'échauffement et le retour au calme appartiennent à la séance globale." }
        }

        /** Le phaseId est porté par chaque résultat : un même résultat ne peut pas être compté deux fois. */
        fun realizedOf(phaseId: String) = realized.filter { it.step == phaseId }
    }

    /**
     * La séance enchaènée complète : une identité globale, des phases ordonnées (plusieurs
     * répétitions permises — swimrun : S,R,S,R…), des transitions fondées ou inconnues.
     */
    data class MultisportSession(
        val sessionId: String,
        val name: String,
        val phases: List<Phase>,
        val transitions: List<TransitionSpec>,
        /** Échauffement et retour au calme de la SÉANCE globale (pas par phase). */
        val warmup: List<Step>,
        val cooldown: List<Step>,
    ) {
        init {
            require(phases.size >= 2) { "Une séance multisport exige au moins deux phases." }
            require(phases.map { it.phaseId }.distinct().size == phases.size) { "phaseId dupliqué." }
            require(phases.sortedBy { it.order }.map { it.order } == (1..phases.size).toList()) {
                "Ordres de phases : 1..N sans trou ni doublon."
            }
            require(phases.map { it.discipline }.distinct().size >= 2) {
                "Une séance multisport exige au moins deux disciplines distinctes."
            }
            // Transitions : uniquement entre phases réellement ADJACENTES (ordre N → N+1,
            // ni inversion, ni doublon, ni saut de phase). Une liaison arbitraire est refusée.
            val byId = phases.associateBy { it.phaseId }
            transitions.forEach { t ->
                val from = byId[t.fromPhaseId] ?: throw IllegalArgumentException("Transition depuis une phase inexistante : ${t.fromPhaseId}")
                val to = byId[t.toPhaseId] ?: throw IllegalArgumentException("Transition vers une phase inexistante : ${t.toPhaseId}")
                require(to.order == from.order + 1) {
                    "Transition non adjacente : ${t.fromPhaseId} (ordre ${from.order}) → ${t.toPhaseId} (ordre ${to.order}) ; seules les phases successives sont reliées."
                }
            }
            transitions.map { it.fromPhaseId to it.toPhaseId }.distinct().let {
                require(it.size == transitions.size) { "Transition en doublon." }
            }
        }

        val orderedPhases: List<Phase> get() = phases.sortedBy { it.order }

        /** Durée cumulée des phases (temps de travail uniquement, transitions exclues, inconnues exclues). */
        val cumulativeWorkSeconds: Int
            get() = phases.sumOf { (it.step.seconds ?: 0) * it.step.sets }

        /**
         * Pré-fatigue prudente et DÉCLARÉE : une phase qui suit une durée cumulée > 60 min
         * déjà parcourue est marquée comme enchaînée. Le générateur borne alors la
         * prescription à l'endurance (pas de hard) et le dit — aucune prédiction physiologique.
         */
        fun isChained(phase: Phase): Boolean =
            orderedPhases.takeWhile { it.phaseId != phase.phaseId }.sumOf { (it.step.seconds ?: 0) * it.step.sets } > 3600

        /** Toute métrique reste par discipline ; ce résumé n'invente aucune moyenne. */
        fun summaryFr(): String =
            orderedPhases.joinToString(" → ") { p ->
                "${p.discipline} (${p.metrics.label()})"
            } + " · transitions : " + (transitions.joinToString(" ; ") { it.label() }.ifBlank { "inconnues" })
    }

    /**
     * Contribution au journal : chaque phase alimente les qualités par les transferts de SA
     * discipline via le mécanisme existant (Engine.replay lit le sport de l'activité) ;
     * aucune phase n'est comptée deux fois (les résultats portent le phaseId).
     * Retourne la liste des disciplines effectivement présentes — sans jamais convertir.
     */
    fun disciplinesContributing(session: MultisportSession): List<String> =
        session.orderedPhases.map { it.discipline }.distinct()
}
