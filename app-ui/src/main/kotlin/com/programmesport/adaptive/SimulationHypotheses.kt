package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.journal.SportNames
import com.programmesport.experience.planning.PlanningForm
import java.time.Instant
import java.time.ZoneId

enum class SimulationChoice(val label:String) {
    UNCHANGED("Sans modification"), SESSION("Budget d’une séance proposée"), WEEKLY("Temps hebdomadaire déclaré"),
    SUSPEND("Suspendre un engagement"), DEADLINE("Décaler une échéance"), TRAVEL("Période d'indisponibilité"),
    PAUSE_SPORT("Déclarer une discipline en pause"), WITHOUT_EQUIPMENT("Sans matériel"), FEWER("Moins de propositions sans date")
}
internal data class HypothesisBuild(val value:TrajectoryHypothesis?,val reason:String?)
/** Typed parameters only. No inference of a budget, medical restriction, performance or UTC recurrence. */
internal fun simulationHypothesis(choice:SimulationChoice,snapshot:SportJournalSnapshot,at:Long,
    amount:String="",target:String="",date:String=""):HypothesisBuild {
    fun no(text:String)=HypothesisBuild(null,text)
    val n=amount.toIntOrNull()
    val h:TrajectoryHypothesis=when(choice) {
        SimulationChoice.UNCHANGED->UnchangedHypothesis("unchanged","Sans modification")
        SimulationChoice.SESSION->{if(n==null || n !in 5..360)return no("Indiquez un plafond de séance de 5 à 360 minutes.")
            SessionBudgetHypothesis("session-$n","Propositions plafonnées à $n min",n)}
        SimulationChoice.SUSPEND->{val e=snapshot.engagements.singleOrNull {it.id==target && it.status==SportEngagement.Status.ACTIVE}
            ?:return no("Choisissez un engagement actif réellement déclaré.")
            SuspendEngagementHypothesis("suspend-${e.id}","Sans ${e.label}",e.id)}
        SimulationChoice.DEADLINE->{val g=snapshot.input.goals.singleOrNull {it.id==target && it.deadline!=null && it.status==GoalStatus.ACTIVE}
            ?:return no("Choisissez un objectif actif dont l'échéance est déclarée.")
            if(n==null || n !in -3650..3650)return no("Indiquez le décalage en jours civils, de −3 650 à 3 650.")
            ShiftDeadlineHypothesis("deadline-${g.id}-$n","${g.name} : échéance ${if(n>=0)"+" else ""}$n jours",g.id,n.toLong())}
        SimulationChoice.TRAVEL->{if(n==null || n !in 1..31)return no("Indiquez de 1 à 31 jours d'indisponibilité.")
            val zone=ZoneId.of(snapshot.input.settings.timeZoneId ?: ZoneId.systemDefault().id)
            val today=Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
            val from=PlanningForm.parseDate(date,today) ?:return no("Indiquez la date de début (JJ/MM/AAAA).")
            if(from<today)return no("Cette simulation d'indisponibilité commence aujourd'hui ou plus tard.")
            TravelWeekHypothesis("travel-$from-$n","Indisponible $n jours dès le $date",CivilInstant.startOfDay(from,zone),n)}
        SimulationChoice.PAUSE_SPORT->{val known=snapshot.input.activities.map {it.sport}+snapshot.engagements.map {it.sport}
            if(target !in known)return no("Choisissez une discipline de votre journal ou de vos engagements.")
            PauseDisciplineHypothesis("pause-$target","Discipline déclarée en pause : ${SportNames.fr(target)}",target)}
        SimulationChoice.WITHOUT_EQUIPMENT->WithoutEquipmentHypothesis("without-equipment","Sans matériel")
        SimulationChoice.FEWER->{if(n==null || n !in 1..5)return no("Indiquez de 1 à 5 propositions conditionnelles à retirer.")
            FewerConditionalProposalsHypothesis("fewer-$n",if(n==1)"Une proposition conditionnelle de moins" else "$n propositions conditionnelles de moins",n)}
        SimulationChoice.WEEKLY->return no("Choisissez explicitement les jours et leurs minutes dans l'éditeur de temps disponible.")
    }
    return HypothesisBuild(h,null)
}
