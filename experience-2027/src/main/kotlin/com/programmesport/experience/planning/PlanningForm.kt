package com.programmesport.experience.planning

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * La feuille « Ajouter un cours ou une activité » (§A.4) et ses sœurs « Modifier » et « Déplacer ce jour-là » : un
 * brouillon tenu par l'écran, une validation qui dit ce qui manque, puis l'intention. Nom obligatoire ; « Chaque
 * semaine » (plusieurs jours = un engagement par jour) ou « Une seule fois » (date) ; heure de début ; durée ; « Jusqu'au »
 * facultatif. Le fuseau est celui de l'appareil.
 */

enum class DraftField { NAME, DAYS, DATE, TIME, MINUTES, UNTIL }

data class EngagementDraft(
    val name: String = "",
    /** Id d'une puce de [PlanningForm.sports] ; null = non choisi (« Autre »). */
    val sport: String? = null,
    val weekly: Boolean = true,
    /** Jours ISO 1..7 cochés. */
    val days: Set<Int> = emptySet(),
    /** « Une seule fois » : « 22/10 » ou « 22/10/2026 ». */
    val dateText: String = "",
    /** « 18:30 », « 18h30 », « 18 ». */
    val timeText: String = "",
    /** Durée choisie par puce ; null avec [customMinutes] = « Autre ». */
    val minutes: Int? = 60,
    val customMinutes: Boolean = false,
    val customMinutesText: String = "",
    val untilText: String = "",
)

data class DraftCheck(val errors: Map<DraftField, String>) {
    val ok: Boolean get() = errors.isEmpty()
    operator fun get(f: DraftField): String? = errors[f]
}

/** « Déplacer ce jour-là » : nouvelle date et nouvelle heure, préremplies avec le moment prévu. */
data class MoveDraft(val dateText: String, val timeText: String)

data class SportChip(val id: String, val labelFr: String)
data class DayChip(val iso: Int, val letterFr: String, val nameFr: String)

object PlanningForm {
    const val TITLE_ADD = "Ajouter un cours ou une activité"
    const val TITLE_EDIT = "Modifier le cours"
    const val TITLE_MOVE = "Déplacer ce jour-là"

    val sports = listOf(
        SportChip("martial_arts", "Arts martiaux"), SportChip("swim", "Natation"), SportChip("run", "Course"),
        SportChip("bike", "Vélo"), SportChip("strength", "Musculation"), SportChip("climb", "Escalade"),
        SportChip("team", "Sport collectif"), SportChip("dance", "Danse"), SportChip("other", "Autre"),
    )
    val durations = listOf(30, 45, 60, 90, 120)
    val weekdays = listOf(
        DayChip(1, "L", "lundi"), DayChip(2, "M", "mardi"), DayChip(3, "M", "mercredi"), DayChip(4, "J", "jeudi"),
        DayChip(5, "V", "vendredi"), DayChip(6, "S", "samedi"), DayChip(7, "D", "dimanche"),
    )
    const val MIN_MINUTES = 10
    const val MAX_MINUTES = 600

    /** « 18:30 », « 18h30 », « 18 h 30 », « 18h », « 1830 », « 18 » → minutes depuis minuit ; null si illisible. */
    fun parseTime(text: String): Int? {
        val t = text.trim().lowercase().replace(" ", "")
        if (t.isEmpty()) return null
        val m = Regex("^(\\d{1,2})(?:[:h.](\\d{2})?)?$").find(t) ?: Regex("^(\\d{2})(\\d{2})$").find(t) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues.getOrNull(2)?.takeIf { it.isNotEmpty() }?.toInt() ?: 0
        return if (h in 0..23 && min in 0..59) h * 60 + min else null
    }

    /** « 22/10 » (prochaine occurrence à partir d'aujourd'hui), « 22/10/2026 », « 22.10.26 » ; null si illisible. */
    fun parseDate(text: String, today: LocalDate): LocalDate? {
        val m = Regex("^(\\d{1,2})[/.\\-](\\d{1,2})(?:[/.\\-](\\d{2,4}))?$").find(text.trim()) ?: return null
        val d = m.groupValues[1].toInt()
        val mo = m.groupValues[2].toInt()
        val y = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
        return runCatching {
            if (y != null) LocalDate.of(y, mo, d)
            else LocalDate.of(today.year, mo, d).let { if (it.isBefore(today)) it.plusYears(1) else it }
        }.getOrNull()
    }

    /** « 90 », « 1h30 », « 1 h 30 », « 2h » → minutes ; null si illisible. */
    fun parseMinutes(text: String): Int? {
        val t = text.trim().lowercase().replace(" ", "").removeSuffix("min")
        if (t.isEmpty()) return null
        t.toIntOrNull()?.let { return it }
        val m = Regex("^(\\d{1,2})h(\\d{1,2})?$").find(t) ?: return null
        return m.groupValues[1].toInt() * 60 + (m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0)
    }

    fun minutesOf(d: EngagementDraft): Int? = if (d.customMinutes) parseMinutes(d.customMinutesText) else d.minutes

    /** Ce qui manque, champ par champ, en phrases courtes. [editing] : un cours modifié garde un seul jour. */
    fun check(d: EngagementDraft, today: LocalDate, editing: Boolean = false): DraftCheck {
        val e = linkedMapOf<DraftField, String>()
        if (d.name.isBlank()) e[DraftField.NAME] = "Donnez un nom au cours."
        if (d.weekly) {
            if (d.days.isEmpty()) e[DraftField.DAYS] = "Choisissez au moins un jour."
            else if (editing && d.days.size > 1) e[DraftField.DAYS] = "Un cours garde un seul jour. Ajoutez-en un autre pour un second jour."
        } else {
            val date = parseDate(d.dateText, today)
            if (d.dateText.isBlank()) e[DraftField.DATE] = "Choisissez la date."
            else if (date == null) e[DraftField.DATE] = "Date au format 22/10."
            else if (date.isBefore(today)) e[DraftField.DATE] = "Cette date est passée."
        }
        if (d.timeText.isBlank()) e[DraftField.TIME] = "Indiquez l'heure de début."
        else if (parseTime(d.timeText) == null) e[DraftField.TIME] = "Heure au format 18:30."
        val minutes = minutesOf(d)
        if (minutes == null) e[DraftField.MINUTES] = "Indiquez la durée."
        else if (minutes !in MIN_MINUTES..MAX_MINUTES) e[DraftField.MINUTES] = "Durée entre 10 min et 10 h."
        if (d.untilText.isNotBlank()) {
            val until = parseDate(d.untilText, today)
            val start = if (d.weekly) today else parseDate(d.dateText, today) ?: today
            if (until == null) e[DraftField.UNTIL] = "Date au format 22/10."
            else if (until.isBefore(start)) e[DraftField.UNTIL] = "La fin doit venir après le début."
        }
        return DraftCheck(e)
    }

    /** Un engagement par jour coché, ou un seul ponctuel ; null tant que le brouillon n'est pas valide. */
    fun toAdd(d: EngagementDraft, zoneId: String, today: LocalDate, newId: () -> String): PlanningIntent.AddEngagement? {
        if (!check(d, today).ok) return null
        val zone = ZoneId.of(zoneId)
        val label = d.name.trim()
        val sport = d.sport ?: "other"
        val start = parseTime(d.timeText)!!
        val minutes = minutesOf(d)!!
        val until = d.untilText.takeIf { it.isNotBlank() }?.let { parseDate(it, today)!!.atStartOfDay(zone).toInstant().toEpochMilli() }
        val list = if (d.weekly) d.days.sorted().map { iso ->
            Engagement2027(newId(), label, sport, Engagement2027.Recurrence.RECURRENT, dayIso = iso, startMinute = start, minutes = minutes,
                zoneId = zoneId, untilAt = until)
        } else listOf(
            Engagement2027(newId(), label, sport, Engagement2027.Recurrence.ONE_OFF,
                dayAt = parseDate(d.dateText, today)!!.atStartOfDay(zone).toInstant().toEpochMilli(), startMinute = start, minutes = minutes,
                zoneId = zoneId, untilAt = until)
        )
        return PlanningIntent.AddEngagement(list)
    }

    /** Le brouillon « Modifier » d'un engagement existant. */
    fun draftOf(e: Engagement2027, today: LocalDate): EngagementDraft {
        val zone = ZoneId.of(e.zoneId)
        fun text(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let { "%02d/%02d/%d".format(it.dayOfMonth, it.monthValue, it.year) }
        val chip = durations.contains(e.minutes)
        return EngagementDraft(
            name = e.label,
            sport = sports.firstOrNull { it.id == e.sport }?.id ?: "other",
            weekly = e.recurrence == Engagement2027.Recurrence.RECURRENT,
            days = setOfNotNull(e.dayIso),
            dateText = e.dayAt?.let(::text) ?: "",
            timeText = PlanningWords.hm(e.startMinute),
            minutes = if (chip) e.minutes else null,
            customMinutes = !chip,
            customMinutesText = if (chip) "" else e.minutes.toString(),
            untilText = e.untilAt?.let(::text) ?: "",
        )
    }

    /** « Modifier » : même id, mêmes exceptions, nouveaux horaires et validité. */
    fun toEdit(d: EngagementDraft, original: Engagement2027, today: LocalDate): PlanningIntent.EditEngagement? {
        if (!check(d, today, editing = true).ok) return null
        val zone = ZoneId.of(original.zoneId)
        val until = d.untilText.takeIf { it.isNotBlank() }?.let { parseDate(it, today)!!.atStartOfDay(zone).toInstant().toEpochMilli() }
        // Un sport libre de club (« judo ») reste le sien tant que la puce « Autre » n'est pas changée.
        val free = original.sport !in sports.map(SportChip::id)
        val sport = if (d.sport == null || (d.sport == "other" && free)) original.sport else d.sport
        return PlanningIntent.EditEngagement(original.copy(
            label = d.name.trim(),
            sport = sport,
            recurrence = if (d.weekly) Engagement2027.Recurrence.RECURRENT else Engagement2027.Recurrence.ONE_OFF,
            dayIso = if (d.weekly) d.days.single() else null,
            dayAt = if (d.weekly) null else parseDate(d.dateText, today)!!.atStartOfDay(zone).toInstant().toEpochMilli(),
            startMinute = parseTime(d.timeText)!!,
            minutes = minutesOf(d)!!,
            untilAt = until,
        ))
    }

    fun moveDraftOf(row: PlannedRow, zoneId: String): MoveDraft {
        val zone = ZoneId.of(zoneId)
        val date = PlanningWords.localDate(row.startAt, zone)
        return MoveDraft("%02d/%02d/%d".format(date.dayOfMonth, date.monthValue, date.year), PlanningWords.hm(PlanningWords.minuteOfDay(row.startAt, zone)))
    }

    fun checkMove(m: MoveDraft, today: LocalDate): DraftCheck {
        val e = linkedMapOf<DraftField, String>()
        val date = parseDate(m.dateText, today)
        if (m.dateText.isBlank()) e[DraftField.DATE] = "Choisissez la date."
        else if (date == null) e[DraftField.DATE] = "Date au format 22/10."
        else if (date.isBefore(today)) e[DraftField.DATE] = "Cette date est passée."
        if (m.timeText.isBlank()) e[DraftField.TIME] = "Indiquez l'heure de début."
        else if (parseTime(m.timeText) == null) e[DraftField.TIME] = "Heure au format 18:30."
        return DraftCheck(e)
    }

    /** « Déplacer ce jour-là » : exception MOVED, jours au minuit local du fuseau de l'engagement. */
    fun toMove(m: MoveDraft, row: PlannedRow, engagement: Engagement2027?, today: LocalDate, newId: () -> String): PlanningIntent.MoveOn? {
        if (!checkMove(m, today).ok) return null
        val zone = ZoneId.of(engagement?.zoneId ?: return null)
        val day = parseDate(m.dateText, today)!!.atStartOfDay(zone).toInstant().toEpochMilli()
        return PlanningIntent.MoveOn(row.engagementId, row.occurrenceDay, day, parseTime(m.timeText)!!, newId())
    }
}
