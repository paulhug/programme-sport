package com.programmesport.chemin.c4.composition

import com.programmesport.*
import com.programmesport.chemin.c4.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Independent replay of the authorized solvers. A legitimate descriptor never authorizes a
 * caller-written prescription. This critic reports violations; it cannot repair or adopt a plan.
 */
object PathPrescriptionCritic {
    fun violations(project: PathProject, facts: PathFacts): List<String> {
        val violations = mutableListOf<String>()
        if (project.canonicalRevision != facts.canonicalRevision || project.at != facts.at ||
            project.capacities.canonicalRevision != facts.canonicalRevision || project.capacities.at != facts.at) {
            return listOf("Révision ou instant incohérent : recomposer depuis le même instantané canonique.")
        }
        if (project.sessions.isEmpty()) return emptyList()
        if (!facts.understandingConfirmed || project.ambitions.any { !it.qualification.proceeds })
            violations += "La garde ou la compréhension n'autorise aucune prescription."
        val authorized = PathMethods.evaluate(project.requirements, facts).filter { offer ->
            offer.method?.let(PathMethods::admits) == true && offer.blockersFr.isEmpty() && offer.sources.isNotEmpty()
        }
        val practiceRequested = project.requirements.any {
            com.programmesport.chemin.c5.D37PracticeDeclaration.handles(it.selection) ||
                com.programmesport.chemin.c5.D38LoadedMethods.handles(it.selection)
        }
        val practiceReplay = if (practiceRequested) {
            val base = PathComposer.compose(project.ambitions, project.requirements, facts, project.capacities,
                PathMethods.evaluate(project.requirements, facts), applyDeclaredPractices = false)
            com.programmesport.chemin.c5.D37PracticeProjection.project(
                com.programmesport.chemin.c5.D38LoadedProjection.project(base, facts), facts)
        } else null
        if (practiceReplay != null && project.sessions != practiceReplay.sessions)
            violations += "La pratique déclarée ne remplace pas exactement une seule candidate du projet recalculé."
        val zone = runCatching { ZoneId.of(facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }.getOrNull()
            ?: return violations + "Fuseau canonique invalide : aucune enveloppe vérifiable."
        val today = Instant.ofEpochMilli(facts.at).atZone(zone).toLocalDate()
        val commitments = SportPlanner.plan(facts.pack, facts.journal.input, facts.journal.engagements,
            facts.at, 14, WeeklyBudgets.availability(facts.journal.input.settings), commitmentsOnly = true)
            .occurrences.filterNot { it.cancelled }.map { it.movedTo ?: it }
        val budgetIssues = WeeklyBudgets.issues(facts.journal.input.settings.weeklyMinutes)
        if (budgetIssues.isNotEmpty()) violations += budgetIssues
        val spent = mutableMapOf<LocalDate, Int>()
        project.sessions.forEach { session ->
            val matching = authorized.any { offer ->
                offer.method!!.id == session.methodId && offer.method.version == session.methodVersion &&
                    offer.requirementIds == session.requirementIds && offer.sources == session.sources &&
                    offer.carriedKg == session.carriedKg &&
                    session.plan in offer.plans
            }
            val exactPracticeReplay = practiceReplay?.sessions?.singleOrNull { it.id == session.id } == session
            if (!matching && !exactPracticeReplay) violations += "${session.id} : prescription, méthode, exigences ou sources différentes des offres recalculées des solveurs autorisés."
            if (session.startAt != null) violations += "${session.id} : aucune heure de placement externe n'est validée par ce raccord."
            val envelope = session.envelope
            val date = envelope?.let { runCatching { LocalDate.parse(it.civilDay) }.getOrNull() }
            if (envelope == null || date == null || envelope.zoneId != zone.id || date < today || date >= today.plusDays(14)) {
                violations += "${session.id} : enveloppe civile absente ou incohérente."
            } else {
                val offer = authorized.firstOrNull { it.method?.id == session.methodId && it.method.version == session.methodVersion &&
                    it.requirementIds == session.requirementIds && session.plan in it.plans }
                if (offer != null && D49MarathonAdmission.applies(offer, facts)) {
                    val priorCandidates = project.sessions.takeWhile { it !== session }.mapNotNull { previous ->
                        previous.envelope?.let { e -> runCatching { LocalDate.parse(e.civilDay) to previous.plan }.getOrNull() }
                    }
                    violations += D49MarathonAdmission.blockers(session.plan, facts, date, priorCandidates)
                }
                val minutes = Coach.estimateMinutes(session.plan)
                val declared = facts.journal.input.settings.weeklyMinutes?.get(date.dayOfWeek.value)
                val start = CivilInstant.startOfDay(date, zone)
                val end = CivilInstant.startOfDay(date.plusDays(1), zone)
                val committed = commitments.sumOf { occurrence ->
                    val overlap = (minOf(end, occurrence.startAt + occurrence.minutes * 60_000L) - maxOf(start, occurrence.startAt)).coerceAtLeast(0)
                    ((overlap + 59_999) / 60_000).toInt()
                }
                if (envelope.estimatedMinutes != minutes || envelope.declaredBudgetMinutes != declared || envelope.committedMinutes != committed)
                    violations += "${session.id} : estimation ou budget d'enveloppe différent des faits canoniques et de Coach."
                if (date in spent) violations += "${session.id} : plusieurs prescriptions concurrentes dans la même journée du ledger."
                spent[date] = (spent[date] ?: 0) + minutes
                if (declared != null && spent.getValue(date).toLong() + committed > declared)
                    violations += "${session.id} : budget quotidien commun dépassé."
                if (facts.journal.input.settings.coachMaxMinutes?.let { minutes > it } == true)
                    violations += "${session.id} : plafond de durée canonique dépassé."
            }
        }
        return violations.distinct()
    }
}
