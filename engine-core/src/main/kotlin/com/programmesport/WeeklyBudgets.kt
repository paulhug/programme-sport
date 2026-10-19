package com.programmesport

/**
 * Budgets hebdomadaires déclarés, côté hôte.
 *
 * Le moteur ([StructuredAvailability], [SportPlanner]) reste inchangé. Ici : validation
 * avant écriture, reçu de changement, et lecture des faits déjà calculés. Une carte null
 * ou vide n'est pas un budget. Un jour absent n'est jamais écrit à 0.
 */
object WeeklyBudgets {
    const val MIN_MINUTES = 10
    const val MAX_MINUTES = 180

    /**
     * Reçu d'un appel. [before] et [after] ne contiennent que les jours déclarés.
     * null = aucun budget. Refusé : [after] égale [before], et l'appelant ne doit rien écrire.
     */
    data class Receipt(
        val before: Map<Int, Int>?,
        val after: Map<Int, Int>?,
        val accepted: Boolean,
        val reason: String?,
    )

    /** Instantané non persisté : la révision du journal protège aussi contre un retour A→B→A. */
    data class State(val revision: String?, val minutes: Map<Int, Int>?)
    data class Write(val before: State, val after: State, val accepted: Boolean, val reason: String?) {
        val changed: Boolean get() = accepted && before.revision != after.revision
    }
    const val STALE = "Les réglages ont changé. Relisez les temps disponibles avant de confirmer."

    /** Carte entière confirmée : tous les jours sont validés avant qu'une écriture soit possible. */
    fun replace(settings: Settings, minutes: Map<Int, Int>?): Change {
        val problems = issues(minutes)
        if (problems.isNotEmpty()) return refuse(settings, problems.joinToString(" "))
        if (issues(settings.weeklyMinutes).isNotEmpty() && !minutes.isNullOrEmpty()) return refuse(settings, INVALID_STORED)
        return accept(settings, minutes.orEmpty())
    }

    /** Réglages résultants et reçu. Refusé : [settings] est l'instance d'entrée, sans copie modifiée. */
    data class Change(val settings: Settings, val receipt: Receipt)

    data class ProposalFacts(
        val startAt: Long,
        val dayPreference: SportPlanner.DayPreference?,
        val declaredDayBudgetMinutes: Int?,
    )

    /** Projection lisible. Les null du moteur sont conservés : aucune disponibilité inventée. */
    data class PlanningFacts(
        val proposals: List<ProposalFacts>,
        val contradictions: List<SportPlanner.ContradictoryOccurrence>,
    )

    fun invalidDay(day: Int) = "Jour invalide : $day. Les jours sont 1 (lundi) à 7 (dimanche)."

    fun invalidMinutes(day: Int, minutes: Int) =
        "Budget invalide : $minutes min pour le jour $day. Une déclaration va de 10 à 180 minutes."

    const val INVALID_STORED = "Les budgets enregistrés ne sont pas valides : aucune modification."

    /** Jours réellement présents. null et carte vide donnent null. L'ordre est le jour ISO croissant. */
    fun declared(minutes: Map<Int, Int>?): Map<Int, Int>? =
        minutes?.takeIf { it.isNotEmpty() }?.entries?.sortedBy { it.key }?.associate { it.key to it.value }

    fun issues(minutes: Map<Int, Int>?): List<String> {
        val map = minutes ?: return emptyList()
        return map.flatMap { (day, value) ->
            listOfNotNull(
                invalidDay(day).takeIf { day !in 1..7 },
                invalidMinutes(day, value).takeIf { value !in MIN_MINUTES..MAX_MINUTES },
            )
        }
    }

    /**
     * Budget à transmettre à [SportPlanner] / [SportDirector]. null si rien n'est déclaré
     * ou si la carte stockée est invalide : l'inconnu n'est pas appliqué comme un zéro.
     */
    fun availability(settings: Settings): StructuredAvailability.WeeklyAvailability? {
        val map = declared(settings.weeklyMinutes) ?: return null
        if (issues(map).isNotEmpty()) return null
        return StructuredAvailability.WeeklyAvailability(map)
    }

    fun consult(settings: Settings): Receipt {
        val current = declared(settings.weeklyMinutes)
        return Receipt(current, current, true, null)
    }

    fun record(settings: Settings, day: Int, minutes: Int): Change {
        if (issues(settings.weeklyMinutes).isNotEmpty()) return refuse(settings, INVALID_STORED)
        val problems = listOfNotNull(
            invalidDay(day).takeIf { day !in 1..7 },
            invalidMinutes(day, minutes).takeIf { minutes !in MIN_MINUTES..MAX_MINUTES },
        )
        if (problems.isNotEmpty()) return refuse(settings, problems.joinToString(" "))
        val next = declared(settings.weeklyMinutes).orEmpty() + (day to minutes)
        return accept(settings, next)
    }

    fun clearDay(settings: Settings, day: Int): Change {
        if (day !in 1..7) return refuse(settings, invalidDay(day))
        if (issues(settings.weeklyMinutes).isNotEmpty()) return refuse(settings, INVALID_STORED)
        val next = declared(settings.weeklyMinutes).orEmpty() - day
        return accept(settings, next)
    }

    /** Aucun budget. Accepté même si la carte courante est invalide : le résultat est null, pas une valeur corrigée. */
    fun clearAll(settings: Settings): Change {
        val before = declared(settings.weeklyMinutes)
        return Change(settings.copy(weeklyMinutes = null), Receipt(before, null, true, null))
    }

    fun facts(plan: SportPlanner.Plan) = PlanningFacts(
        proposals = plan.proposals.map { ProposalFacts(it.slot.startAt, it.dayPreference, it.declaredDayBudgetMinutes) },
        contradictions = plan.contradictions.toList(),
    )

    private fun refuse(settings: Settings, reason: String): Change {
        val current = declared(settings.weeklyMinutes)
        return Change(settings, Receipt(current, current, false, reason))
    }

    private fun accept(settings: Settings, next: Map<Int, Int>): Change {
        val before = declared(settings.weeklyMinutes)
        val after = declared(next)
        return Change(settings.copy(weeklyMinutes = after), Receipt(before, after, true, null))
    }
}
