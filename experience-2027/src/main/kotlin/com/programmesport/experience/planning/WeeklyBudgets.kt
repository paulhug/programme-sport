package com.programmesport.experience.planning

import java.time.LocalDate
import java.time.ZoneId

/*
 * « Temps disponible pour mes séances » (L-CL-27) : un budget de minutes par jour de semaine, que le Coach respecte pour
 * la seule séance complémentaire qu'il propose. Une section du planning existant, pas un second agenda.
 *
 * Le moteur (PR #116, `StructuredAvailability.WeeklyAvailability`, `SportPlanner.plan(…, weeklyAvailability)`) décide ;
 * la persistance du choix (`Settings.weeklyMinutes`) et son passage à `SportPlanningBinding` appartiennent à Planning1 ;
 * l'écriture après confirmation, à Codex. Cette scène lit les valeurs conservées, garde un brouillon, valide la saisie,
 * et émet une seule intention ([WeeklyBudgetIntent.Save]) à la confirmation. Annuler n'écrit rien.
 *
 * Règles de vérité (celles du moteur) : un jour non renseigné est inconnu, jamais libre ni indisponible ; un budget est une
 * borne déclarée, pas une mesure ; il ne touche aucun cours enregistré.
 *
 * ## Adaptateur Codex
 *
 * - Lecture : `WeeklyBudget2027(settings.weeklyMinutes)` — clés ISO 1 (lundi) à 7 (dimanche), minutes ; un jour absent
 *   est non renseigné. `PlanningInput2027.weeklyBudget` ; null tant que le réglage n'est pas raccordé (la section ne
 *   s'affiche pas).
 * - Écriture : sur [WeeklyBudgetIntent.Save], valider par le modèle de Planning1, enregistrer `Settings.weeklyMinutes`,
 *   recalculer `SportPlanner.plan(…, StructuredAvailability.WeeklyAvailability(budget.minutesByDay))`, puis afficher
 *   [WeeklyBudgets.receipt] avec les propositions d'avant et d'après. Un refus du modèle s'affiche par [WeeklyBudgets.refusedFr].
 * - Propositions : `ProposedSession2027.declaredDayBudgetMinutes = proposedSession.declaredDayBudgetMinutes`.
 */

/** Miroir de `StructuredAvailability.WeeklyAvailability` : jour ISO (1 = lundi … 7 = dimanche) → minutes déclarées. */
data class WeeklyBudget2027(val minutesByDay: Map<Int, Int> = emptyMap()) {
    init {
        minutesByDay.forEach { (day, minutes) ->
            require(day in 1..7) { "jour de semaine invalide : $day" }
            require(minutes > 0) { "un budget déclaré est strictement positif" }
        }
    }
}

/** Le seul geste qui écrit : enregistrer le temps disponible de la semaine, tel que confirmé. */
sealed interface WeeklyBudgetIntent {
    data class Save(val budget: WeeklyBudget2027) : WeeklyBudgetIntent
}

/** Une ligne de jour, telle qu'elle se lit et s'entend. */
data class BudgetDayRow(
    val dayIso: Int,
    val dayFr: String,
    /** « 45 min » ou « Non renseigné ». */
    val valueFr: String,
    val declared: Boolean,
    /** Modifiée dans le brouillon, pas encore enregistrée. */
    val changed: Boolean,
    /** TalkBack : « Mardi, 45 minutes, modifié, non enregistré ». */
    val accessibilityFr: String,
)

/** La section du planning, en lecture. */
data class BudgetSection(
    val titleFr: String,
    val explainFr: String,
    val scopeFr: String,
    val rows: List<BudgetDayRow>,
    /** « Aucun temps renseigné » quand les sept jours sont non renseignés. */
    val summaryFr: String,
    val editFr: String,
)

/** Le choix d'un jour, dans sa feuille : des durées toutes faites, « Autre durée » et « Non renseigné ». */
data class BudgetDayChoice(val dayIso: Int, val titleFr: String, val presets: List<Int>, val current: Int?, val clearFr: String, val otherFr: String)

/** Ce que la saisie libre d'une durée donne. */
sealed interface BudgetEntry {
    data class Valid(val minutes: Int) : BudgetEntry
    data class Invalid(val messageFr: String) : BudgetEntry
}

/** Le brouillon de la feuille d'édition : les valeurs conservées et celles changées depuis l'ouverture. */
data class BudgetDraft(val saved: WeeklyBudget2027, val values: Map<Int, Int?> = saved.minutesByDay) {
    fun valueOf(day: Int): Int? = values[day]
    val changedDays: List<Int> get() = (1..7).filter { values[it] != saved.minutesByDay[it] }
    val dirty: Boolean get() = changedDays.isNotEmpty()
    fun set(day: Int, minutes: Int): BudgetDraft = copy(values = values + (day to minutes))
    fun clear(day: Int): BudgetDraft = copy(values = values - day)
    fun toBudget(): WeeklyBudget2027 = WeeklyBudget2027(values.filterValues { it != null }.mapValues { it.value!! })
}

/** La confirmation : ce qui change, jour par jour, avant d'enregistrer. */
data class BudgetConfirm(val titleFr: String, val changesFr: List<String>, val confirmFr: String, val cancelFr: String)

object WeeklyBudgets {
    const val MIN_MINUTES = 10
    const val MAX_MINUTES = 180
    val PRESETS = listOf(20, 30, 45, 60, 90, 120)

    const val TITLE_FR = "Temps disponible pour mes séances"
    const val EXPLAIN_FR = "Pour chaque jour, le temps que vous pouvez donner à une séance proposée par le Coach. " +
        "« Non renseigné » ne veut dire ni libre ni indisponible : le Coach ne suppose rien ce jour-là."
    const val SCOPE_FR = "Ce temps borne seulement la séance complémentaire proposée. Il ne change aucun cours déjà enregistré."
    const val UNSET_FR = "Non renseigné"
    const val NONE_FR = "Aucun temps renseigné"
    const val EDIT_FR = "Modifier"
    const val CLEAR_FR = "Non renseigné"
    const val OTHER_FR = "Autre durée"
    const val SAVE_FR = "Enregistrer"
    const val CANCEL_FR = "Annuler"
    const val NOTHING_CHANGED_FR = "Rien n'a changé."

    fun dayFr(iso: Int): String = PlanningWords.weekday(iso).replaceFirstChar { it.uppercaseChar() }

    fun minutesFr(m: Int): String = PlanningWords.duration(m)

    private fun spokenMinutesFr(m: Int): String = when {
        m < 60 -> "$m minutes"
        m % 60 == 0 -> if (m == 60) "1 heure" else "${m / 60} heures"
        else -> "${m / 60} heure${if (m >= 120) "s" else ""} ${m % 60}"
    }

    private fun row(day: Int, minutes: Int?, changed: Boolean) = BudgetDayRow(
        dayIso = day, dayFr = dayFr(day), valueFr = minutes?.let(::minutesFr) ?: UNSET_FR, declared = minutes != null, changed = changed,
        accessibilityFr = listOfNotNull(dayFr(day), minutes?.let(::spokenMinutesFr) ?: "non renseigné", "modifié, non enregistré".takeIf { changed }).joinToString(", "),
    )

    /** La section en lecture, lundi à dimanche, avec les valeurs conservées. */
    fun section(saved: WeeklyBudget2027): BudgetSection {
        val declared = saved.minutesByDay.size
        return BudgetSection(
            titleFr = TITLE_FR, explainFr = EXPLAIN_FR, scopeFr = SCOPE_FR,
            rows = (1..7).map { row(it, saved.minutesByDay[it], false) },
            summaryFr = when (declared) {
                0 -> NONE_FR
                7 -> "Renseigné pour les sept jours"
                1 -> "Renseigné pour 1 jour sur 7"
                else -> "Renseigné pour $declared jours sur 7"
            },
            editFr = EDIT_FR,
        )
    }

    /** Les lignes du brouillon, les jours changés marqués. */
    fun rows(draft: BudgetDraft): List<BudgetDayRow> = (1..7).map { row(it, draft.valueOf(it), it in draft.changedDays) }

    fun dayChoice(draft: BudgetDraft, day: Int) = BudgetDayChoice(day, dayFr(day), PRESETS, draft.valueOf(day), CLEAR_FR, OTHER_FR)

    /** La saisie libre : un nombre entier de minutes, entre 10 et 180. Jamais 0 (ce serait une absence inventée). */
    fun parse(text: String): BudgetEntry {
        val t = text.trim().removeSuffix("min").trim()
        if (t.isEmpty()) return BudgetEntry.Invalid("Indiquez une durée en minutes, ou choisissez « Non renseigné ».")
        val n = t.toIntOrNull() ?: return BudgetEntry.Invalid("Indiquez un nombre entier de minutes.")
        return when {
            n < MIN_MINUTES -> BudgetEntry.Invalid("Au moins $MIN_MINUTES minutes. Pour ne rien dire de ce jour, choisissez « Non renseigné ».")
            n > MAX_MINUTES -> BudgetEntry.Invalid("Au plus $MAX_MINUTES minutes (3 h).")
            else -> BudgetEntry.Valid(n)
        }
    }

    /** La confirmation, ou null si rien n'a changé (« Enregistrer » est alors désactivé). */
    fun confirm(draft: BudgetDraft): BudgetConfirm? {
        if (!draft.dirty) return null
        val changes = draft.changedDays.map { d ->
            val was = draft.saved.minutesByDay[d]?.let(::minutesFr) ?: UNSET_FR
            val now = draft.valueOf(d)?.let(::minutesFr) ?: UNSET_FR
            "${dayFr(d)} : $was → $now"
        }
        return BudgetConfirm("Enregistrer le temps disponible ?", changes, SAVE_FR, CANCEL_FR)
    }

    /** L'intention à la confirmation ; null si rien n'a changé (rien n'est écrit). */
    fun save(draft: BudgetDraft): WeeklyBudgetIntent.Save? = if (draft.dirty) WeeklyBudgetIntent.Save(draft.toBudget()) else null

    /**
     * Le reçu (D6), avec « Annuler » qui réenregistre l'état d'avant. [before] et [after] : les propositions avant et après
     * le recalcul du moteur, pour dire ce qui a bougé.
     */
    fun receipt(previous: WeeklyBudget2027, saved: WeeklyBudget2027, zoneId: String, before: List<ProposedSession2027>? = null, after: List<ProposedSession2027>? = null): Pair<String, WeeklyBudgetIntent.Save> {
        val base = if (saved.minutesByDay.isEmpty()) "Temps disponible effacé : les sept jours sont non renseignés" else "Temps disponible enregistré"
        val moved = PlanningReceipts.replaced(before, after, ZoneId.of(zoneId))
        return listOfNotNull(base, moved).joinToString(" · ") to WeeklyBudgetIntent.Save(previous)
    }

    /** Le refus du modèle de Planning1 à l'enregistrement : ses mots, rien n'est écrit. */
    fun refusedFr(reason: String): String = "Temps disponible non enregistré : ${reason.trim().removeSuffix(".")}. Rien n'a été modifié."

    /** Sur une séance proposée : « Tient dans vos 45 min du mardi ». */
    fun fitsFr(declared: Int?, slotStartAt: Long, zone: ZoneId): String? =
        declared?.let { "Tient dans vos ${minutesFr(it)} du ${PlanningWords.weekday(PlanningWords.localDate(slotStartAt, zone))}" }
}

/** Miroir de `SportPlanner.ContradictoryOccurrence` (PR #116) : une même date porte des changements contradictoires. */
data class ContradictoryOccurrence2027(
    val engagementId: String,
    val label: String,
    val zoneId: String,
    /** Jour civil d'origine, dans le fuseau de l'engagement. */
    val localDate: LocalDate,
    val localStartMinute: Int,
    val minutes: Int,
    val candidates: List<Candidate>,
    /** La raison du moteur, aussi présente dans `discarded` : elle n'est pas répétée dans « non placées ». */
    val reason: String,
    /** Instant exact du moteur ; null : ne pas en inventer pour dessiner une occurrence. */
    val originStartAt: Long? = null,
) {
    /** Miroir de `ContradictoryOccurrence.Candidate` : une annulation, ou un déplacement et sa cible. */
    data class Candidate(val kind: EngagementException2027.Kind, val targetDate: LocalDate? = null, val targetStartMinute: Int? = null)
}
