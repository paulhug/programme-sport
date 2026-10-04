package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.time.*

@Composable internal fun AssistantContextPicker(state:Snapshot,dismiss:()->Unit,select:(AssistantContextSelection)->Unit) {
    var kind by rememberSaveable { mutableStateOf("goal") }
    var query by rememberSaveable { mutableStateOf("") }
    var count by rememberSaveable { mutableIntStateOf(20) }
    var period by rememberSaveable { mutableStateOf(ProductPeriod.WEEK) }
    FormDialog("Choisir un contexte",dismiss) {
        Text("Facultatif. L’Assistant utilisera cet élément pour votre prochain message.",style=MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("goal" to "Objectif","activity" to "Activité","period" to "Période").forEach { (id,label)->
                FilterChip(kind==id,{kind=id;query="";count=20},label={Text(label)})
            }
        }
        if(kind!="period") Field("Rechercher dans mon journal",query,{query=it.take(120);count=20})
        if(kind=="goal") {
            val goals=state.goals.filter { searchText(it.name).contains(searchText(query)) }
            if(goals.isEmpty())Empty("Aucun objectif correspondant.")
            goals.take(count).forEach { goal->
                ListRow("",goal.name,if(Coach.active(goal))"Objectif actif" else "Objectif archivé") { select(AssistantContextSelection("goal",goal.id)) }
            }
            if(goals.size>count)TextButton({count+=20}) { Text("Afficher les suivants") }
        } else if(kind=="activity") {
            val activities=state.activities.filter { searchText("${sports[it.sport] ?: it.sport} ${date(it.at)} ${it.notes}").contains(searchText(query)) }.sortedByDescending { it.at }
            if(activities.isEmpty())Empty("Aucune activité correspondante.")
            activities.take(count).forEach { activity->
                ListRow("",sports[activity.sport] ?: activity.sport,date(activity.at)) { select(AssistantContextSelection("activity",activity.id)) }
            }
            if(activities.size>count)TextButton({count+=20}) { Text("Afficher les suivantes") }
        } else {
            ProductPeriods(period) { period=it }
            val zone=ZoneId.systemDefault();val today=LocalDate.now(zone)
            val first=state.activities.minOfOrNull { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
            val start=period.start(today,first)
            Text("Journal sportif · $start → $today")
            Button({select(AssistantContextSelection("period",from=start.atStartOfDay(zone).toInstant().toEpochMilli(),until=today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1))},Modifier.testTag("assistant-attach-period")) { Text("Joindre cette période") }
        }
    }
}
