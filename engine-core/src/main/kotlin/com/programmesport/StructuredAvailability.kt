package com.programmesport

/**
 * Disponibilités structurées (P2, famille 1) : jours de la semaine disponibles et budget
 * par séance, AU-DELÀ du simple `coachMaxMinutes` global. Le moteur ne réserve aucun jour —
 * il n'impose ni calendrier ni semaine civile (règle du Coach) — mais il peut maintenant
 * DIRE honnêtement ce qu'une disponibilité réduite implique et filtrer les propositions
 * par budget déclaré, jour par jour, sans jamais inventer une absence.
 *
 * Règles de vérité :
 * - une journée sans déclaration = inconnue (jamais « indisponible », jamais « libre ») ;
 * - les budgets sont des bornes déclarées par la personne, pas des mesures ;
 * - filtrer ne supprime rien du journal et ne crée aucune dette : les séances trop longues
 *   pour un jour donné sont écartées de la proposition POUR CE JOUR et la raison est dite ;
 * - aucune semaine civile n'est construite : les jours sont des jours de semaine déclarés,
 *   l'ordre réel vient du journal.
 */
object StructuredAvailability {
    private const val DAY = 86_400_000L

    /** Budget par jour de semaine (1 = lundi… 7 = dimanche) ; null = inconnu. */
    data class WeeklyAvailability(
        val minutesByDay: Map<Int, Int> = emptyMap(),
    ) {
        init {
            minutesByDay.forEach { (day, minutes) ->
                require(day in 1..7) { "Jour de semaine invalide : $day." }
                require(minutes > 0) { "Budget invalide pour le jour $day : un budget déclaré est strictement positif (0 serait une absence inventée)." }
            }
        }
    }

    data class AvailabilityReport(
        /** Minutes dispo du jour de la semaine de `now` ; null = inconnu. */
        val todayMinutes: Int?,
        /** Propositions écartées pour budget, avec la raison. */
        val filtered: List<String>,
        /** Ce que le moteur ne peut pas conclure (inconnus dits). */
        val unknowns: List<String>,
    )

    /**
     * Jour de semaine ISO de [now] en **UTC** — comportement historique conservé tel
     * quel pour [filterByToday] et ses appelants (aujourd'hui : son seul test JVM ;
     * aucun appel de production dans le moteur). Pour un utilisateur hors UTC il
     * diffère du jour civil près de minuit (ex. lundi 23 h 30 UTC = mardi 00 h 30 à
     * Paris) : NE PAS l'utiliser pour un placement. Le planning ([SportPlanner.plan])
     * utilise le jour civil du fuseau des réglages — voir l'overload zoné ci-dessous.
     */
    fun dayOfWeek(now: Long): Int = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC).dayOfWeek.value

    /** Jour de semaine ISO CIVIL de [now] dans [zone] (fuseau des réglages de l'utilisateur). */
    fun dayOfWeek(now: Long, zone: java.time.ZoneId): Int = java.time.Instant.ofEpochMilli(now).atZone(zone).dayOfWeek.value

    /**
     * Filtre la trajectoire par le budget du jour : les séances dont le temps estimé dépasse
     * le budget déclaré du jour courant sont écartées ET dites. Les jours non déclarés restent
     * inconnus — aucune séance n'y est écartée pour cause de budget.
     */
    /**
     * Jour UTC, comportement historique. Les tests et appelants existants restent sur cette signature.
     * Point de réception Codex : préférer [filterByToday] avec le fuseau déclaré pour un calendrier civil.
     */
    fun filterByToday(trajectory: CoachTrajectory, availability: WeeklyAvailability, now: Long): AvailabilityReport =
        filterByWeekday(trajectory, availability, dayOfWeek(now))

    /** Même filtre, sur le jour civil de [zone]. N'écrit rien. */
    fun filterByToday(trajectory: CoachTrajectory, availability: WeeklyAvailability, now: Long, zone: java.time.ZoneId): AvailabilityReport =
        filterByWeekday(trajectory, availability, dayOfWeek(now, zone))

    private fun filterByWeekday(trajectory: CoachTrajectory, availability: WeeklyAvailability, today: Int): AvailabilityReport {
        val budget = availability.minutesByDay[today]
        val unknowns = mutableListOf<String>()
        if (budget == null) {
            unknowns += "Budget du jour non déclaré : aucune séance n'est écartée pour ce jour ; l'inconnu n'est pas une absence."
        }
        val undeclared = (1..7).filter { it !in availability.minutesByDay }
        if (undeclared.isNotEmpty()) {
            unknowns += "Jours sans budget déclaré : ${undeclared.joinToString()} — inconnus : ni refusés ni confirmés libres."
        }
        val filtered = mutableListOf<String>()
        if (budget != null) {
            trajectory.sessions.forEach { s ->
                if (s.estimatedMinutes > budget) {
                    filtered += "\u00ab${s.plan.name}\u00bb (${s.estimatedMinutes} min estimées) dépasse le budget déclaré du jour ($budget min) : écartée de la proposition d'aujourd'hui ; aucune s\u00e9ance n'est report\u00e9e ni rattrap\u00e9e."
                }
            }
        }
        return AvailabilityReport(budget, filtered, unknowns)
    }
}
