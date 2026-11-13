package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.training.LiveSessions

/** One entry point shared by Jour, Planning and the Copilot. No saved report or write permit. */
internal val LocalWeekReview = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable internal fun WeekReviewEntry() {
    val open = LocalWeekReview.current ?: return
    OutlinedButton(open, Modifier.fillMaxWidth().testTag("open-week-review")) { Text("Ma semaine") }
}

@Composable internal fun WeekReview2027(vm: AppModel, state: Snapshot, dismiss: () -> Unit,
    source: (SelfNode) -> Unit, planning: () -> Unit, ask: (String, AssistantContextSelection) -> Unit,
    section: Int, onSection: (Int) -> Unit) {
    // A new journal revision immediately removes the old result, including during computation.
    val clock = rememberCivilClock(state.settings)
    val minute = clock.now / 60_000
    val reading = computed(state.entries, state.loaded, minute, clock.refresh, clock.zone.id) {
        if (!state.loaded) null else CapabilityUi.invoke(CapabilityRequest.WeekReview, state, vm.pack).let {
            require(it.succeeded) { it.message }
            (it.value as CapabilityValue.WeekReview).report
        }
    }
    FormDialog("Ma semaine", dismiss) {
        val report = reading.value
        when {
            reading.error != null -> Text(requireNotNull(reading.error))
            report == null -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Relecture du journal actuel…") }
            else -> {
                SignatureSurface(SignatureTone.CALM, Modifier.testTag("week-review-current")) {
                    Overline("Dernière semaine civile revue · ${report.zoneId}")
                    Text("Du ${report.facts.civilFrom} au ${report.facts.civilUntilExclusive} (fin exclue)", style = MaterialTheme.typography.titleLarge)
                    Text("Les faits sont enregistrés. Les propositions restent à confirmer. Une période non renseignée ne signifie pas une inactivité.")
                }
                val followUp = computed(state.entries, minute, report.zoneId, clock.refresh) {
                    val current = SportJournalSnapshot.fromCurrent(vm.pack, state.entries)
                    PlannedSessionFollowUp.read(vm.pack, current, System.currentTimeMillis())
                }
                followUp.value?.takeIf { it.intentions.isNotEmpty() }?.let { pending ->
                    Panel("Séances prévues à relire") {
                        pending.reasonsFr.forEach { Text(it) }
                        pending.intentions.forEach { intention ->
                            Text("Prévue le ${intention.civilDate} (${intention.sourceZoneId}) · réalisation non renseignée")
                            TextButton({ source(SelfNode.Activity(intention.source.id)) }) { Text("Ouvrir cette intention et sa source") }
                        }
                        pending.alreadyPlanned.forEach { existing ->
                            TextButton({ source(SelfNode.Activity(existing.id)) }) { Text("Relire la séance déjà prévue") }
                        }
                        pending.next?.let { next ->
                            val proposed = requireNotNull(next.proposal.plan)
                            Text("Prochaine proposition : ${proposed.plan.name} · ${proposed.estimatedMinutes} min")
                            Text("Le contenu et le créneau seront relus dans l’aperçu actuel avant toute confirmation.")
                            Button({ dismiss(); vm.prepareCapabilityAction(CapabilityRequest.AdoptWeek) },
                                Modifier.fillMaxWidth().testTag("week-review-unconfirmed-next")) {
                                Text("Aperçu des propositions actuelles")
                            }
                        }
                        OutlinedButton(planning, Modifier.fillMaxWidth()) { Text("Examiner le planning et les contraintes") }
                    }
                }
                // V1.1 : la semaine se lit aussi à l'aune des programmes en cours et de leurs repères.
                val programReading = computed(state.goals, state.goalPrograms, state.activities, state.tests, state.observations, state.settings, minute, report.zoneId, clock.refresh) {
                    val now = System.currentTimeMillis()
                    val zone = java.time.ZoneId.of(report.zoneId)
                    val input = state.input(vm.pack)
                    val readings = input.goals.filter { com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it) && Coach.active(it) }.take(2).flatMap { g ->
                        val sheet = com.programmesport.programme.ProgramSheet.read(g, java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), vm.pack.exercises, zone)
                        com.programmesport.programme.ProgramProgress.read(sheet, input, state.tests, now, state.observations, zone)
                    }
                    com.programmesport.programme.ProgramReferences.fromReadings(readings).distinct() to
                        readings.filter { it.points.isNotEmpty() }.take(4)
                }
                val programReferences = programReading.value?.first.orEmpty()
                val programLines = programReferences.map { "Repère du programme : " + com.programmesport.programme.ProgramReferences.lineFr(it) }.distinct()
                if (programLines.isNotEmpty()) Panel("Tes repères actuels") {
                    programLines.forEach { Text("• " + it.removePrefix("Repère du programme : "), modifier = Modifier.testTag("week-review-reference")) }
                }
                val progress = programReading.value?.second.orEmpty()
                if (progress.isNotEmpty()) Panel("La tendance de tes ambitions") {
                    progress.forEach { current ->
                        Text(current.goal.labelFr, style = MaterialTheme.typography.titleMedium)
                        Text(current.trendFr, Modifier.testTag("week-review-program-trend"))
                        Text(current.forecastFr, Modifier.testTag("week-review-program-forecast"))
                        if (current.reviewRecommended) current.reviewReasonFr?.let {
                            Text(it, Modifier.testTag("week-review-program-review-reason"))
                        }
                    }
                    Text("Ces tendances utilisent tes repères comparables au fil des semaines. Une estimation reste conditionnelle et ne change pas ton programme sans validation.", style = MaterialTheme.typography.bodySmall)
                    if (progress.any { it.reviewRecommended }) Button({
                        dismiss()
                        vm.prepareCapabilityAction(CapabilityRequest.AdoptWeek)
                    }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("week-review-program-adjust")) {
                        Text("Vérifier la semaine proposée")
                    }
                }
                // V1.1 : la semaine suivante proposée, calculée par le moteur (récupération, repères, budget) ; l'IA la reprend.
                val nextWeek = computed(state.entries, state.settings, minute, clock.refresh) {
                    runCatching { Coach.build(vm.pack, state.input(vm.pack), state.tests, System.currentTimeMillis()).sessions.take(5)
                        .map { "${it.plan.name} · environ ${it.estimatedMinutes} min · ${it.intensity.lowercase()}" } }.getOrDefault(emptyList())
                }.value.orEmpty()
                if (nextWeek.isNotEmpty()) Panel("Ta semaine prochaine") {
                    nextWeek.forEachIndexed { i, line -> Text("${i + 1}. $line", modifier = Modifier.testTag("week-review-next-$i")) }
                    Text("Proposée par l'application à partir de ta récupération, de tes repères et de ton temps disponible ; elle se recalcule après chaque séance.",
                        style = MaterialTheme.typography.bodySmall)
                }
                // A generic sports narration must not acquire measured weight through programme facts.
                val sportsProgress = progress.filter { it.goal.kind != com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT }
                val sportsReferences = programReferences.filter { it.goal.kind != com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT }
                WeekStory(report, sportsProgress.flatMap { listOf("${it.goal.labelFr} : ${it.trendFr}", it.forecastFr) } +
                    sportsReferences.map { "Repère du programme : " + com.programmesport.programme.ProgramReferences.lineFr(it) } +
                    nextWeek.map { "Semaine prochaine : $it" })
                val sections = listOf("Faits", "Ce que l’application a appris", "Proposition")
                // Vertical controls retain full labels at 200 %, with ordinary TalkBack click actions.
                sections.forEachIndexed { index, label ->
                    OutlinedButton({ onSection(index) }, Modifier.fillMaxWidth().testTag("week-review-section-$index")) {
                        Text(if (section == index) "$label · ouvert" else label)
                    }
                }
                when (section) {
                    0 -> WeekFacts(report, state, vm.pack, source)
                    1 -> {
                        WeekHeading("Ce que l’application a appris")
                        if (report.learned.isEmpty()) Text("Pas assez de faits comparables pour conclure.")
                        report.learned.forEach { learned ->
                            Panel(learned.certaintyFr) {
                                Text(learned.proseFr)
                                Text("${learned.civilDate} · ${weekNature(learned.nature)}", style = MaterialTheme.typography.bodySmall)
                                WeekEvidence(learned.figures, state, source)
                                learned.provenance.forEach { id -> WeekSource(id, state, source) }
                            }
                        }
                        report.week.readings.forEach { reading ->
                            Panel("Lecture de la semaine") { Text(reading.proseFr); WeekEvidence(reading.figures, state, source) }
                        }
                        report.withheldByRestriction.forEach { Text("Conclusion retenue par les restrictions : ${it.proseFr}") }
                    }
                    else -> {
                        WeekHeading("Proposé · rien n’est encore planifié")
                        Text("Du ${report.proposal.civilFrom} au ${report.proposal.civilUntilExclusive} (fin exclue) · ${report.zoneId}")
                        Text(report.loadCoherenceFr)
                        report.proposal.emptyReasonFr?.let { Text(it) }
                        report.proposal.paceNoticeFr?.let { Text(it) }
                        report.proposal.club.forEach { club -> Text("Engagement déclaré : ${club.label} · ${club.civil} · ${club.minutes} min · prévu, pas réalisé") }
                        report.proposal.recovery.forEach { Text(it.explanationFr) }
                        report.proposal.sessions.forEach { session ->
                            Panel(session.name) {
                                Text("Proposé · ${session.estimatedMinutes} min estimées")
                                Text(session.whyFr)
                                session.loads.forEach { load ->
                                    Text(vm.pack.exercises.firstOrNull { it.id == load.exerciseId }?.fr ?: load.exerciseId,
                                        style = MaterialTheme.typography.titleSmall)
                                    Text(buildString {
                                        append("${load.sets} série(s)")
                                        load.reps?.let { append(" · $it répétitions") }
                                        append(" · ${weekLoad(load)}")
                                        load.paceLowSecondsPerKm?.let { low ->
                                            append(" · ${RunningGoals.paceLabel(low.toDouble())}")
                                            load.paceHighSecondsPerKm?.takeIf { it != low }?.let { append(" à ${RunningGoals.paceLabel(it.toDouble())}") }
                                            append(" · référence : ${weekPaceSource(load.paceSource)}")
                                        }
                                        append(" · repos ${HumanDuration.seconds(load.restSeconds.toLong())}")
                                        load.tempo?.let { append(" · tempo $it") }
                                    })
                                    Text(load.instruction)
                                    Text(load.loadOriginFr, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        report.proposal.excluded.forEach { Text("Écartée : ${it.whyFr}") }
                        report.proposal.withheldConclusions.forEach { Text("Conclusion non retenue · référence $it") }
                        WeekEvidence(report.proposal.figures, state, source)
                        Text("Les créneaux sont calculés depuis ton journal actuel. Ta confirmation enregistre des activités prévues, jamais des performances.")
                        Button({ dismiss(); vm.prepareCapabilityAction(CapabilityRequest.AdoptWeek) },
                            Modifier.fillMaxWidth().testTag("week-review-prepare"), enabled = report.proposal.sessions.isNotEmpty()) {
                            Text("Aperçu des modifications")
                        }
                        OutlinedButton(planning, Modifier.fillMaxWidth()) { Text("Examiner le planning et les disponibilités") }
                        Text("Fermer refuse sans écriture. Après confirmation : relecture et reçu ; Annuler reste soumis au délai et aux révisions du journal.")
                    }
                }
                OutlinedButton({ ask("Fais la revue de ma semaine",
                    AssistantContextSelection("period", from=report.facts.periodFrom, until=report.facts.periodUntil-1)) }, Modifier.fillMaxWidth()) {
                    Text("Interroger le Copilote sur cette semaine")
                }
            }
        }
    }
}

@Composable private fun WeekHeading(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable private fun WeekFacts(report: SundayChapterReport, state: Snapshot, pack: Pack, source: (SelfNode) -> Unit) {
    WeekHeading("Faits et sources")
    Text(report.facts.proseFr)
    Text("Durée renseignée : " + (report.facts.knownDurationSeconds?.let { HumanDuration.seconds(it.toLong()) } ?: "inconnue"))
    report.facts.durationMissing?.let { Text("Durée absente pour $it activité(s).") }
    val sessions = state.sessions.filter { it.finished != null && it.started in report.facts.periodFrom until report.facts.periodUntil }
    sessions.forEach { session ->
        Panel(com.programmesport.SessionTitlePresentation.title(session.plan.name)) {
            Text("${state.activities.firstOrNull { it.id == session.id }?.let { weekActivityState(it.state) } ?: "Séance clôturée"} · ${date(requireNotNull(session.finished))}")
            if (session.actual.isEmpty()) Text("Aucune série réalisée enregistrée.")
            session.actual.forEach { actual ->
                Text("${pack.exercises.firstOrNull { it.id == actual.exercise }?.fr ?: actual.exercise} · ${LiveSessions.setText(actual)}")
            }
            TextButton({ source(SelfNode.Session(session.id)) }) { Text("Ouvrir la séance et ses performances") }
        }
    }
    state.activities.filter { it.at in report.facts.periodFrom until report.facts.periodUntil && sessions.none { session -> session.id == it.id } }.forEach { activity ->
        Panel(assistantSportLabel(activity.sport)) {
            Text("${weekActivityState(activity.state)} · ${date(activity.at)}")
            activity.duration?.let { Text(HumanDuration.seconds(it)) }
            activity.distanceM?.let { Text("${number(it)} m") }
            TextButton({ source(SelfNode.Activity(activity.id)) }) { Text("Ouvrir l’activité et sa source") }
        }
    }
    report.facts.restrictions.forEach { Text("Contrainte déclarée : ${it.zone} · ${it.rules.joinToString()}") }
    report.facts.missed.forEach { Text("${it.civil} · ${it.stateFr} · ${assistantSportLabel(it.sport)}") }
    report.facts.missing.forEach { Text("Inconnu : $it") }
    WeekEvidence(report.facts.figures, state, source)
}

@Composable private fun WeekEvidence(figures: List<UsedValue>, state: Snapshot, source: (SelfNode) -> Unit) {
    if (figures.isEmpty()) return
    var expanded by rememberSaveable(figures) { mutableStateOf(false) }
    OutlinedButton({ expanded = !expanded }, Modifier.fillMaxWidth()) {
        Text(if(expanded) "Replier les preuves chiffrées" else "Voir les preuves chiffrées (${figures.distinct().size})")
    }
    if (!expanded) return
    figures.distinct().forEach { value ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val context = when(value.code) {
                "availability" -> value.eventId?.toIntOrNull()?.takeIf { it in 1..7 }?.let { java.time.DayOfWeek.of(it).getDisplayName(java.time.format.TextStyle.FULL,java.util.Locale.FRENCH) }
                "goal" -> state.goals.firstOrNull { it.id == value.eventId }?.name
                "family" -> value.eventId?.let(::assistantSportLabel)
                else -> null
            }
            val quantity = if(value.unit == "bodyweight") "poids du corps" else "${value.amount?.let(::number) ?: "inconnu"} ${weekUnit(value.unit)}"
            Text("${weekValueLabel(value.code)}${context?.let { " · $it" }.orEmpty()} : $quantity · ${weekNature(value.nature)}", style = MaterialTheme.typography.bodySmall)
            value.eventId?.let { WeekSource(it, state, source) }
        }
    }
}

private fun weekNature(nature: EpistemicNature): String = when(nature) {
    EpistemicNature.DECLARATION -> "déclaré"
    EpistemicNature.MEASUREMENT -> "mesuré"
    EpistemicNature.ESTIMATION -> "estimé"
    EpistemicNature.DEDUCTION -> "calculé"
}
private fun weekActivityState(state: ActivityState): String = when(state) {
    ActivityState.PLANNED -> "Prévu"
    ActivityState.PROPOSED -> "Proposé"
    ActivityState.STARTED -> "En cours"
    ActivityState.COMPLETED -> "Réalisé"
    ActivityState.PARTIAL -> "Partiellement réalisé"
    ActivityState.ABANDONED -> "Abandonné"
    ActivityState.CANCELLED -> "Annulé"
}

@Composable private fun WeekSource(id: String, state: Snapshot, source: (SelfNode) -> Unit) {
    val node = when {
        state.sessions.any { it.id == id } -> SelfNode.Session(id)
        state.activities.any { it.id == id } -> SelfNode.Activity(id)
        state.tests.any { it.id == id } -> SelfNode.Test(id)
        state.goals.any { it.id == id } -> SelfNode.Goal(id)
        else -> null
    }
    if (node != null) TextButton({ source(node) }) { Text("Ouvrir la preuve · ${id.take(12)}") }
    else Text("Référence de calcul : $id", style = MaterialTheme.typography.bodySmall)
}
private fun weekUnit(unit: String): String = when(unit) {
    "count" -> "élément(s)"
    "bodyweight" -> "poids du corps"
    "repetitions" -> "répétitions"
    "days" -> "jours"
    "goal", "status", "id" -> ""
    else -> unit
}
private fun weekValueLabel(code: String): String = when(code) {
    "recorded_activities" -> "Activités enregistrées"
    "known_duration_s", "duration_s" -> "Durée renseignée"
    "duration_missing" -> "Durées inconnues"
    "estimated_minutes" -> "Durée estimée"
    "load_kg" -> "Charge prescrite"
    "reps" -> "Répétitions"
    "pace_low_s_per_km" -> "Allure basse"
    "pace_high_s_per_km" -> "Allure haute"
    "availability" -> "Temps disponible déclaré"
    "goal" -> "Objectif"
    "family" -> "Famille sportive"
    "exercise" -> "Exercice"
    "first" -> "Première valeur comparable"
    "last" -> "Dernière valeur comparable"
    else -> "Valeur utilisée ($code)"
}

/** Same visible-head subset as EventDao.observeDashboard; no conversation append invalidates a review. */
internal fun actionVisibleHeads(entries: List<Entry>): List<String> = entries.filterNot {
    it.deleted || it.kind in setOf("route", "raw_activity", "outdoor_activity_link", "assistant_turn", "editorial_shown", "editorial_favorite")
}.map { it.id }.sorted()

private fun weekPaceSource(source: PrescribedPace): String = when(source) {
    PrescribedPace.STEP -> "prescription de l’étape"
    PrescribedPace.DECLARED_EASY_PACE -> "allure facile déclarée"
    PrescribedPace.INSUFFICIENT -> "référence insuffisante"
    PrescribedPace.NOT_A_RUN -> "hors course"
}
private fun weekLoad(load: PrescribedLoad): String {
    val kg=load.kilograms?.let(::number) ?: "inconnus"
    return when(load.loadKind) {
        "BODYWEIGHT" -> "poids du corps"
        "BAR_TOTAL" -> "$kg kg au total, barre comprise"
        "PAIR" -> "2 × $kg kg ($kg kg/main)"
        "MACHINE" -> "$kg kg affichés sur la machine"
        "ADDED_UNKNOWN_TARE" -> "$kg kg ajoutés · tare inconnue"
        "BODYWEIGHT_PLUS" -> "poids du corps + $kg kg"
        "BAND" -> "élastique · ${load.instruction}"
        "EQUIPMENT_UNKNOWN" -> "charge et équipement à préciser"
        else -> if(load.kilograms!=null) "$kg kg" else "charge non renseignée"
    }
}

/** IA-6 — le récit de la semaine, rédigé par l'IA à partir des lectures du moteur ; rien sans elle. */
@Composable private fun WeekStory(report: SundayChapterReport, programLines: List<String> = emptyList()) {
    val facts = remember(report, programLines) {
        (report.week.readings.map { it.proseFr } + report.learned.map { it.proseFr }).filter { it.isNotBlank() }.take(10) + programLines.take(4)
    }
    if (facts.isEmpty()) return
    val lead = "Semaine du ${report.facts.civilFrom} au ${report.facts.civilUntilExclusive}"
    val story = rememberScopedNarration(com.programmesport.FactNarrator.Scene.WEEK, facts, lead)
    story?.let { text ->
        Panel("Récit de la semaine") {
            Text(text, modifier = Modifier.testTag("week-review-story"))
            Text("Rédigé par l'IA à partir des lectures ci-dessous ; les faits et les chiffres viennent de l'application.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
