package com.programmesport

import java.time.Instant

/** Resolve ids against the current journal, never accept measurements from a UI label. */
object AssistantSelectedContext {
    data class Evidence(val label:String,val facts:List<String>,val actions:List<AssistantAction>)
    fun resolve(selection:AssistantContextSelection, world:AssistantWorld):Evidence {
        fun date(at:Long)=Instant.ofEpochMilli(at).atZone(world.zone).toLocalDate().toString()
        return when(selection.kind) {
            "health_metric" -> {
                val metric=selection.healthMetric!!
                val healthZone=java.time.ZoneId.systemDefault()
                fun healthDate(at:Long)=Instant.ofEpochMilli(at).atZone(healthZone).toLocalDate()
                Evidence("${metric.label} · ${healthDate(metric.from)} → ${healthDate(metric.until-1)}",listOf(
                    "Contexte explicitement choisi : ${metric.label}, ${metric.sourceLabel}, unité ${metric.unit}.",
                    "Fenêtre source choisie : ${Instant.ofEpochMilli(metric.from)} → ${Instant.ofEpochMilli(metric.until)} (borne de fin exclue).",
                    "Les mesures sont relues au moment du message selon l’autorisation d’accès aux archives."),emptyList())
            }
            "goal" -> {
                val goal=world.goals.firstOrNull { it.id==selection.id }
                if(goal==null) Evidence("Objectif indisponible",listOf("L’objectif choisi ne figure plus dans le journal courant."),emptyList())
                else if(AssistantModelPrivacy.goalContainsHealth(goal) && !world.settings.assistantHealthAccess)
                    Evidence("Objectif corporel",listOf("${AssistantModelPrivacy.BODY_GOAL_MARKER} l’accès Santé est désactivé ; les faits de cet objectif restent sur le téléphone."),
                        listOf(AssistantAction(AssistantActions.OPEN_GOAL,"Voir l’objectif choisi",goal.id)))
                else Evidence(goal.name,buildList {
                    add((if(AssistantModelPrivacy.goalContainsHealth(goal))"${AssistantModelPrivacy.BODY_GOAL_MARKER} " else "")+"Contexte explicitement choisi : objectif « ${goal.name} ».")
                    goal.target?.let { add("Cible déclarée : ${ContextLabels.amount(it,goal.unit)}.") }
                    goal.deadline?.let { add("Échéance déclarée : ${date(it)}.") }
                    add("Cet objectif n’est pas une performance déjà réalisée.")
                },listOf(AssistantActions.openGoal(goal)))
            }
            "activity" -> {
                val activity=world.activities.firstOrNull { it.id==selection.id }
                if(activity==null) Evidence("Activité indisponible",listOf("L’activité choisie ne figure plus dans le journal courant."),emptyList())
                else if(world.activityProvenance?.modelActivities(listOf(activity),true)?.isEmpty()==true)
                    Evidence("Activité indisponible",listOf("La source de cette activité a changé ; relis son contexte canonique courant."),emptyList())
                else if(!world.settings.assistantHealthAccess && !AssistantModelPrivacy.activityShareable(activity,world.activityProvenance))
                    Evidence("Activité Santé",listOf("Santé — l’accès est désactivé ; les faits de cette activité restent sur le téléphone."),
                        listOf(AssistantAction(AssistantActions.OPEN_ACTIVITY,"Voir l’activité choisie",activity.id)))
                else Evidence("${ContextLabels.sport(activity.sport)} · ${date(activity.at)}",buildList {
                    add("Contexte explicitement choisi : ${ContextLabels.sport(activity.sport)}, date source ${date(activity.at)}, état ${activity.state}.")
                    activity.duration?.let { add("Durée renseignée : ${ContextLabels.amount(it.toDouble(),"s")}.") }
                    activity.distanceM?.let { add("Distance renseignée : ${number(it)} m.") }
                    add("${activity.sets.size} séries enregistrées ; les valeurs absentes ne sont pas des zéros.")
                    val trusted = world.objectReader?.read(selection, AssistantModelPrivacy.readerWorld(world))
                    if(trusted!=null) {
                        addAll(trusted.facts)
                        addAll(trusted.sources.map { "Source : $it" })
                        addAll(trusted.limits)
                    }
                },listOf(AssistantAction(AssistantActions.OPEN_ACTIVITY,"Voir l’activité choisie",activity.id)))
            }
            "exercise", "muscle", "set", "session", "test", "route" -> {
                val reading = world.objectReader?.read(selection, AssistantModelPrivacy.readerWorld(world))
                if (reading == null) Evidence("Objet indisponible", listOf("L’objet choisi est absent du journal ou du catalogue courant."), emptyList())
                else Evidence(reading.title, listOf(reading.text), emptyList())
            }
            "period" -> {
                // Weekly bounds are issued in SundayChapter's declared civil zone.
                val periodZone=declaredZone(world.input.settings).id
                fun periodDate(at:Long)=civilDate(at,periodZone)
                val records=world.activities.filter { it.at in selection.from!!..selection.until!! }
                val done=records.filter { ActivityFacts.isObserved(it) }
                val durations=done.mapNotNull { it.duration }
                Evidence("${periodDate(selection.from!!)} → ${periodDate(selection.until!!)}",buildList {
                    add("Contexte explicitement choisi : journal sportif du ${periodDate(selection.from!!)} au ${periodDate(selection.until!!)} inclus.")
                    add("${done.size} activités réalisées ; ${records.size-done.size} activités dans un autre état, non comptées comme réalisées.")
                    if(durations.isNotEmpty())add("Durées renseignées : ${ContextLabels.amount(durations.sum().toDouble(),"s")} sur ${durations.size} activités. Les autres durées sont inconnues.")
                    done.groupingBy { it.sport }.eachCount().toSortedMap().forEach { (sport,count)->add("${ContextLabels.sport(sport)} : $count activités réalisées.") }
                    add("Les archives Santé distinctes ne sont pas incluses dans ce bilan du journal sportif.")
                },emptyList())
            }
            else -> Evidence("Contexte indisponible", listOf("Contexte non pris en charge."), emptyList())
        }
    }
    fun attach(plan:AssistantTurnPlan, selection:AssistantContextSelection?,world:AssistantWorld):AssistantTurnPlan {
        if(selection==null)return plan
        val evidence=resolve(selection,world)
        return plan.copy(facts=evidence.facts+plan.facts,actions=(evidence.actions+plan.actions).distinct(),
            fallback=if(selection.kind!="health_metric" && plan.capability?.value !is CapabilityValue.WeekReview && plan.topic in setOf(AssistantTopic.OTHER,AssistantTopic.SMALL_TALK,AssistantTopic.HISTORY,AssistantTopic.ANALYSIS)) evidence.facts.joinToString("\n") else plan.fallback)
    }
}
