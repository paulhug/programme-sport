package com.programmesport


/** Ephemeral result issued by the existing planner. It is never decoded from model output. */
class WeekAdoption private constructor(
    val activities: List<Activity>,
    val journalRevisions: List<String>,
    val from: Long,
    val until: Long,
    val reasons: List<String>,
) {
    companion object {
        internal fun issued(activities: List<Activity>, revisions: List<String>, from: Long, until: Long, reasons: List<String>) =
            WeekAdoption(activities.toList(), revisions.sorted(), from, until, reasons.toList())
    }
}

/** Only a handoff to SportPlanner and canonical planned Activity, not a second scheduler. */
object WeekActions {
    fun review(world: AssistantWorld): SundayChapterReport = SelfModel.sundayChapter(world.pack,
        SelfJournal(world.input, tests = world.tests, engagements = world.engagements, admittedGuides = world.admittedGuideIds), world.now)

    fun prepare(world: AssistantWorld): WeekAdoption {
        require(world.journalRevisions.isNotEmpty()) { "Un instantané courant du journal est nécessaire." }
        require(!world.input.live && world.input.sessions.none { it.finished == null }) { "Termine la séance active avant de modifier la semaine." }
        val chapter = review(world)
        val zone = java.time.ZoneId.of(chapter.zoneId)
        var start = maxOf(world.now, chapter.proposal.periodFrom)
        var end = chapter.proposal.periodUntil
        // The proposed week is the current one (Monday to Saturday) but it has no plannable day
        // left: prepare the next civil week, Monday to Sunday in the declared zone. The rest of
        // the current week is never filled retroactively (start never precedes now).
        if (chapter.proposal.periodFrom <= world.now && !hasPlannableDay(world.input.settings, zone, start, end)) {
            val nextEnd = CivilInstant.startOfDay(java.time.Instant.ofEpochMilli(end).atZone(zone).toLocalDate().plusDays(7), zone)
            if (hasPlannableDay(world.input.settings, zone, end, nextEnd)) { start = end; end = nextEnd }
        }
        // The reviewed week is a future interval, not a future observation clock. Keep
        // today's rest and the admission of realized facts anchored to the actual snapshot.
        val today = java.time.Instant.ofEpochMilli(world.now).atZone(zone).toLocalDate()
        val endDay = java.time.Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        val horizonDays = java.time.temporal.ChronoUnit.DAYS.between(today, endDay).toInt()
        val planner = SportPlanner.plan(world.pack, world.input, world.engagements, world.now, horizonDays,
            weeklyAvailability=WeeklyBudgets.availability(world.input.settings),plannedActivities=world.activities,
            proposalFromAt=start)
        val reasons = mutableListOf<String>()
        val activities = planner.proposals.mapNotNull { dated ->
            if (dated.slot.startAt !in start until end) return@mapNotNull null
            val chosen = dated.proposal.plan ?: return@mapNotNull null
            val plan = chosen.plan
            if (RestrictionGate.redFlag(world.input.pain, world.now) || plan.steps.any { step ->
                    RestrictionGate.matching(step, world.pack.exercises.find { it.id == step.exercise }, world.input.pain, world.now).isNotEmpty()
                }) return@mapNotNull null
            if (plan.steps.any { !it.load.valid() }) return@mapNotNull null
            val unreferencedRun = plan.steps.any { step ->
                val running = world.pack.exercises.find { it.id == step.exercise }?.type == "run"
                val reference = step.presentation?.pace
                running && (step.paceLow == null || (reference == null && world.input.settings.easyPace == null) || reference?.origin == StepPaceOrigin.DEFAULT_PRUDENT_PACE)
            }
            if (unreferencedRun) { reasons += "Une course sans référence d’allure n’est pas adoptée."; return@mapNotNull null }
            val owner = world.input.goals.singleOrNull { it.id == dated.placedForGoalId }
                ?: run { reasons += "L’objectif canonique de cette proposition est absent ou ambigu ; relire la semaine."; return@mapNotNull null }
            val origin = PlannedSessionProvenance.source(plan, owner, world.now, dated.slot.startAt)
            val id = PlannedSessionProvenance.activityId(checkNotNull(origin.recordId))
            if (world.activities.any { it.id == id }) return@mapNotNull null
            reasons += dated.reason
            Activity(id, plan.sport, dated.slot.startAt, zone.id,
                duration = chosen.estimatedMinutes * 60L,
                sources = listOf(origin),
                targets = plan.steps, state = ActivityState.PLANNED, context = if(plan.calibration) "calibration" else "normal",
                planned = plan.steps.groupBy { it.exercise }.mapValues { (_, steps) -> steps.sumOf { it.sets } }).also {
                    InputLimits.json(Codec.json.encodeToString(Activity.serializer(), it), InputLimits.BACKUP_BYTES)
                }
        }.distinctBy { it.id }
        require(activities.isNotEmpty()) { "Aucune proposition datée et compatible n’est disponible pour cette semaine." }
        return WeekAdoption.issued(activities, world.journalRevisions, start, end, reasons.distinct())
    }

    /**
     * A civil day of [from, until) still offers a 30-minute start inside the declared window,
     * on a day the declared weekly budget keeps (no budget = every day), at or after [from].
     */
    internal fun hasPlannableDay(settings: Settings, zone: java.time.ZoneId, from: Long, until: Long): Boolean {
        if (from >= until || settings.windows.size < 2) return false
        fun minutes(value: String) = runCatching { java.time.LocalTime.parse(value).let { it.hour * 60 + it.minute } }.getOrNull()
        val open = minutes(settings.windows.first()) ?: return false
        val close = minutes(settings.windows.last()) ?: return false
        val budget = WeeklyBudgets.availability(settings)
        var day = java.time.Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        val last = java.time.Instant.ofEpochMilli(until - 1).atZone(zone).toLocalDate()
        while (!day.isAfter(last)) {
            if (budget == null || budget.minutesByDay.containsKey(day.dayOfWeek.value)) {
                var minute = open
                while (minute + 30 <= close) {
                    val at = CivilInstant.exactOrNull(day, minute, zone)
                    if (at != null && at >= from && at < until) return true
                    minute += 30
                }
            }
            day = day.plusDays(1)
        }
        return false
    }

    fun adoptedPlan(activity: Activity): Plan {
        require(activity.state==ActivityState.PLANNED && activity.targets.isNotEmpty()) { "Cette activité ne porte pas une séance prévue." }
        val date=java.time.Instant.ofEpochMilli(activity.at).atZone(java.time.ZoneId.of(activity.zone))
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm",java.util.Locale.FRENCH))
        val title=activity.sources.firstOrNull { it.recordId?.startsWith("planner:")==true }?.name ?: "Séance prévue"
        return Plan(activity.id,title,activity.sport,activity.targets,calibration=activity.context=="calibration",reasons=listOf("Prévue le $date (${activity.zone}). Prescription adoptée ; aucune charge n’est changée en silence."))
    }

    fun describe(report: SundayChapterReport): String = buildString {
        append("Revue sportive. Les mesures Santé ne sont pas incluses dans cette lecture.\nRevue du ").append(report.facts.civilFrom).append(" au ").append(report.facts.civilUntilExclusive).append(" (fin exclue).\n")
        append(report.facts.recordedActivities).append(" activité(s) enregistrée(s). ")
        append(report.facts.knownDurationSeconds?.let { "Durée renseignée : ${HumanDuration.seconds(it.toLong())}." } ?: "Durée non renseignée.")
        append(" Une période non renseignée n’est pas une inactivité.\n")
        report.learned.take(6).forEach { append(it.proseFr).append(" — ").append(it.certaintyFr).append('\n') }
        report.facts.restrictions.forEach { append("Contrainte déclarée : ").append(it.zone).append(" · ").append(it.rules.joinToString()).append('\n') }
        report.proposal.sessions.forEach { append("Proposition : ").append(it.name).append(". ").append(it.whyFr).append('\n') }
        report.proposal.excluded.forEach { append("Écartée : ").append(it.planId).append(". ").append(it.whyFr).append('\n') }
        append(report.proposal.emptyReasonFr.orEmpty()).append('\n')
        append("Les propositions ne sont pas des séances réalisées. Rien n’est écrit sans aperçu et validation à l’écran. ")
        append("Fermer l’aperçu refuse son adoption sans enregistrer de refus durable. Après adoption, le reçu permet Annuler pendant son délai ; aucune ancienne semaine n’est restaurée automatiquement.")
    }

    fun budgetMatches(text: String, minutes: Map<Int,Int>?): Boolean = if(minutes.isNullOrEmpty()) text=="Retire mes disponibilités déclarées" else text.startsWith("Prépare mes disponibilités : ") &&
        runCatching { parseBudget(text.substringAfter(" : ")) == minutes }.getOrDefault(false)

    fun budgetText(minutes: Map<Int, Int>?) = minutes.orEmpty().toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }
    fun parseBudget(text: String): Map<Int, Int> {
        val pairs = text.split(',').map { part ->
            val row = part.split('='); require(row.size == 2)
            row[0].trim().toInt() to row[1].trim().toInt()
        }
        require(pairs.map { it.first }.distinct().size == pairs.size)
        return pairs.toMap().also { require(WeeklyBudgets.issues(it).isEmpty()) }
    }
}
