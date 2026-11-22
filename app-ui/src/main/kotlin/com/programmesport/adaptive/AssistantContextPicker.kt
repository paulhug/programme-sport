package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable internal fun AssistantContextPicker(state:Snapshot,dismiss:()->Unit,select:(AssistantContextSelection)->Unit) {
    var kind by rememberSaveable { mutableStateOf("goal") }
    // Texte tapé dans l'Assistant : jamais dans l'état sauvegardé (AssistantDraftPolicy).
    var query by remember { mutableStateOf("") }
    var count by rememberSaveable { mutableIntStateOf(20) }
    var period by rememberSaveable { mutableStateOf(ProductPeriod.WEEK) }
    val haptic=LocalHapticFeedback.current
    val haptics=LocalSportHaptics.current
    fun choose(selection:AssistantContextSelection) {
        if(haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        select(selection)
    }
    FormDialog("Choisir un contexte",dismiss) {
        SignatureSurface(SignatureTone.CALM, Modifier.testTag("assistant-context-summary-v2")) {
            Icon(SportIcons.Assistant, null, Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
            Text("Ta question, ton contexte",style=MaterialTheme.typography.headlineSmall)
            Text("L’Assistant utilisera cet élément pour ton prochain message.",style=MaterialTheme.typography.bodyMedium)
            Text("Ce choix vaut pour un seul message.",style=MaterialTheme.typography.labelLarge)
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            listOf("goal" to "Objectif","activity" to "Activité","period" to "Période").forEach { (id,label)->
                FilterChip(kind==id,{
                    if(kind!=id && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    kind=id;query="";count=20
                },label={Text(label)})
            }
        }
        if(kind!="period") Field("Rechercher dans mon journal",query,{query=it.take(120);count=20})
        if(kind=="goal") {
            val goals=remember(state.goals,query) {state.goals.filter {searchText(it.name).contains(searchText(query))}}
            Text("${goals.size} objectif${if(goals.size>1) "s" else ""} disponible${if(goals.size>1) "s" else ""}",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(goals.isEmpty())EmptyState(SportIcons.Goals,"Aucun objectif correspondant.","Essaie un autre mot, une activité ou une période.")
            goals.take(count).forEach { goal->
                AssistantContextItem(goal.name,if(Coach.active(goal))"Objectif actif" else "Objectif archivé",SportIcons.Goals) {
                    choose(AssistantContextSelection("goal",goal.id))
                }
            }
            if(goals.size>count)TextButton({count+=20}) {Text("Afficher les suivants")}
        } else if(kind=="activity") {
            val activities=remember(state.activities,query) {
                state.activities.filter {searchText("${sportName(it.sport)} ${activityDateLabel(it)} ${it.notes}").contains(searchText(query))}.sortedByDescending {it.at}
            }
            Text("${activities.size} élément${if(activities.size>1) "s" else ""} du journal",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(activities.isEmpty())EmptyState(SportIcons.Today,"Aucune activité correspondante.","Cherche un sport, une date ou une période.")
            activities.take(count).forEach { activity->
                AssistantContextItem(sportName(activity.sport),activityDateLabel(activity),SportIcons.Today) {
                    choose(AssistantContextSelection("activity",activity.id))
                }
            }
            if(activities.size>count)TextButton({count+=20}) {Text("Afficher les suivantes")}
        } else {
            ProductPeriods(period) {period=it}
            val zone=ZoneId.systemDefault();val today=LocalDate.now(zone)
            val first=state.activities.minOfOrNull {Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate()}
            val start=period.start(today,first)
            val from=start.atStartOfDay(zone).toInstant().toEpochMilli()
            val until=today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1
            val elements=state.activities.count {it.at in from..until}
            val format=DateTimeFormatter.ofPattern("dd/MM/yyyy")
            SignatureSurface(SignatureTone.AURORA) {
                Overline("Journal sportif")
                Text("${start.format(format)} → ${today.format(format)}",style=MaterialTheme.typography.titleLarge)
                Text("$elements élément${if(elements>1) "s" else ""} du journal dans cette période",style=MaterialTheme.typography.bodyMedium)
                Text("L’Assistant répondra sur cette période.",style=MaterialTheme.typography.bodySmall)
                Button({choose(AssistantContextSelection("period",from=from,until=until))},Modifier.fillMaxWidth().testTag("assistant-attach-period")) {Text("Joindre cette période")}
            }
        }
        Disclosure("Comment c’est calculé", "assistant-context-calculation") {
            Text("Tes données sont relues à l’envoi de ton message.")
        }
    }
}

@Composable private fun AssistantContextItem(title:String,detail:String,icon:ImageVector,select:()->Unit) {
    Surface(onClick=select,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Icon(icon,null,Modifier.size(24.dp),MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(title,style=MaterialTheme.typography.titleMedium)
                Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Joindre au prochain message",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            }
        }
    }
}
