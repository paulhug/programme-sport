package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.Activity
import java.time.*
import kotlin.math.*

@Composable internal fun ProductActivityRing(activeDays:Int,totalDays:Int) {
    val color=MaterialTheme.colorScheme.primary;val track=MaterialTheme.colorScheme.outlineVariant
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        Box(contentAlignment=Alignment.Center,modifier=Modifier.size(88.dp).semantics { contentDescription="$activeDays jours avec activité enregistrée sur $totalDays" }) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke=8.dp.toPx();val inset=stroke/2;val diameter=Size(size.width-stroke,size.height-stroke)
                drawArc(track,-90f,360f,false,Offset(inset,inset),diameter,style=Stroke(stroke))
                drawArc(color,-90f,360f*activeDays.coerceIn(0,totalDays)/totalDays,false,Offset(inset,inset),diameter,style=Stroke(stroke))
            }
            Text("$activeDays/$totalDays",style=MaterialTheme.typography.titleLarge)
        }
        Text("Jours avec une activité\nenregistrée",style=MaterialTheme.typography.bodyMedium)
    }
}

/** Calendar density is a view of journal entries, never an assertion about unrecorded exercise. */
@Composable internal fun ProductActivityCalendar(activities:List<Activity>,from:LocalDate,through:LocalDate) {
    val zone=ZoneId.systemDefault();val first=maxOf(from,through.minusDays(89))
    val counts=remember(activities,zone) { activities.groupingBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.eachCount() }
    val days=(0..java.time.temporal.ChronoUnit.DAYS.between(first,through)).map(first::plusDays)
    val leading=first.dayOfWeek.value-1;val rows=(leading+days.size+6)/7
    var selected by rememberSaveable(first.toString(),through.toString()) { mutableStateOf(through.toString()) }
    val color=MaterialTheme.colorScheme.primary;val empty=MaterialTheme.colorScheme.surfaceContainerHighest
    Text("$first → $through · activités enregistrées",style=MaterialTheme.typography.labelMedium)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceAround) { listOf("L","M","M","J","V","S","D").forEach { Text(it,style=MaterialTheme.typography.labelSmall) } }
    Canvas(Modifier.fillMaxWidth().height((rows*26).dp).testTag("progress-calendar")
        .semantics { contentDescription="Calendrier du $first au $through. Parcourir les jours avec les boutons sous le graphique." }
        .pointerInput(first,through) { detectTapGestures { point->
            val column=(point.x/(size.width/7f)).toInt().coerceIn(0,6)
            val row=(point.y/(size.height/rows.toFloat())).toInt().coerceIn(0,rows-1)
            days.getOrNull(row*7+column-leading)?.let { selected=it.toString() }
        } }) {
        val width=size.width/7;val height=size.height/rows
        days.forEachIndexed { i,day->
            val slot=leading+i;val count=counts[day] ?: 0
            val top=Offset(slot%7*width+3,slot/7*height+3);val cell=Size(width-6,height-6)
            drawRoundRect(if(count==0)empty else color.copy(alpha=(.35f+count*.16f).coerceAtMost(1f)),top,cell,androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
            if(day.toString()==selected)drawRoundRect(color,top,cell,androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),style=Stroke(2.dp.toPx()))
        }
    }
    val day=LocalDate.parse(selected)
    Text("$day · ${counts[day] ?: 0} activités enregistrées",style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("calendar-exact-day"))
    Row {
        TextButton({selected=day.minusDays(1).toString()},enabled=day>first) { Text("Jour précédent") }
        TextButton({selected=day.plusDays(1).toString()},enabled=day<through) { Text("Jour suivant") }
    }
    if(first>from)Text("Le calendrier montre les 90 derniers jours de cette période. Les totaux ci-dessus portent sur toute la période.",style=MaterialTheme.typography.bodySmall)
}

@Composable internal fun ProductSportDistribution(activities:List<Activity>) {
    val counts=activities.groupingBy { it.sport }.eachCount().entries.sortedByDescending { it.value }
    val maximum=counts.maxOfOrNull { it.value } ?: return
    counts.forEach { (sport,count)->
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("${sports[sport] ?: sport} · $count activités",style=MaterialTheme.typography.labelLarge)
            LinearProgressIndicator(progress={count.toFloat()/maximum},modifier=Modifier.fillMaxWidth(),drawStopIndicator={})
        }
    }
    Text("Nombre d’activités enregistrées, sans assimiler leur durée ni leur intensité.",style=MaterialTheme.typography.bodySmall)
}
