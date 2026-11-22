package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlin.math.abs

internal val routeShapes=linkedMapOf(
    "GENERATED_LOOP" to "Boucle",
    "POINT_TO_POINT" to "A → B",
    "ORDERED" to "Trek multiétapes",
    "CIRCUIT" to "Circuit avec étapes",
    "OUT_AND_BACK" to "Aller-retour sur le même chemin",
)

/** Layout positions belong only to the current editor, including after repeated removals. */
@Composable
internal fun rememberWaypointCenters(stops:List<RouteWaypoint>):MutableMap<String,Float> {
    val centers=remember {mutableStateMapOf<String,Float>()}
    SideEffect { centers.keys.retainAll(stops.map { it.id }.toSet()) }
    return centers
}

@Composable
internal fun RouteWaypointsEditor(shape:String,stops:List<RouteWaypoint>,startLabel:String,
    onShape:(String)->Unit,onStops:(List<RouteWaypoint>)->Unit,onAdd:(Int,Boolean)->Unit,
    onReverse:(()->Unit)?=null,onEdit:((String)->Unit)?=null,onUndo:(()->Unit)?=null) {
    var advanced by remember { mutableStateOf(shape in setOf("CIRCUIT","OUT_AND_BACK")) }
    val centers=rememberWaypointCenters(stops)
    fun move(id:String,delta:Int) {
        val from=stops.indexOfFirst { it.id==id };if(from<0)return
        val to=(from+delta).coerceIn(0,stops.lastIndex);if(to==from)return
        onStops(RouteWaypointEdits.move(stops,id,to).after)
    }
    val feedback=LocalHapticFeedback.current
    val haptics=LocalSportHaptics.current
    fun select(value:String) { if(haptics)feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove);onShape(value) }
    SignatureSurface(SignatureTone.CALM) {
        Text("Départ, arrivée et étapes",style=MaterialTheme.typography.titleLarge)
        Text("Quel trajet prépares-tu ?",style=MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("GENERATED_LOOP","POINT_TO_POINT","ORDERED").forEach { id->
                val active=shape==id
                Surface(Modifier.weight(1f).heightIn(min=120.dp).testTag("route-shape-$id").semantics { selected=active;role=Role.RadioButton }.clickable {select(id)},
                    shape=RoundedCornerShape(24.dp), color=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha=.8f),
                    contentColor=if(active)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) {
                    Column(Modifier.padding(horizontal=8.dp,vertical=16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        RouteIntentGlyph(id,LocalContentColor.current)
                        Text(routeShapes.getValue(id),style=MaterialTheme.typography.labelLarge,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            routeShapes.filterKeys { advanced && it in setOf("CIRCUIT","OUT_AND_BACK") }.forEach { (id,label)->
                FilterChip(
                    selected=shape==id,
                    onClick={select(id)},
                    label={Text(label)},
                    modifier=Modifier.testTag("route-shape-$id"),
                )
            }
        }
        TextButton({ advanced=!advanced }) { Text(if(advanced) "Masquer les variantes" else "Circuit et aller-retour") }
        Text(
            "Départ · ${startLabel.ifBlank { "à choisir" }}",
            modifier = Modifier.testTag("route-departure-line"),
        )
        if(shape!="GENERATED_LOOP") {
            if(shape!="POINT_TO_POINT") Secondary("Ajouter une étape avant les autres") { onAdd(0,false) }
            stops.forEachIndexed { index,stop->key(stop.id) {
                var drag by remember { mutableFloatStateOf(0f) }
                var dragStart by remember { mutableFloatStateOf(0f) }
                var dragCenters by remember { mutableStateOf<Map<String,Float>>(emptyMap()) }
                Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=if(drag!=0f)6.dp else 0.dp,modifier=Modifier.fillMaxWidth().graphicsLayer {translationY=drag}.zIndex(if(drag!=0f)1f else 0f).testTag("waypoint-${stop.id}").onGloballyPositioned {centers[stop.id]=it.positionInRoot().y+it.size.height/2f}) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text("↕",Modifier.padding(12.dp).semantics {
                                    contentDescription="Maintenir puis glisser l’étape ${index+1}"
                                    customActions=listOfNotNull(
                                        if(index>0) CustomAccessibilityAction("Déplacer avant") {move(stop.id,-1);true} else null,
                                        if(index<stops.lastIndex) CustomAccessibilityAction("Déplacer après") {move(stop.id,1);true} else null,
                                    )
                                }
                                .pointerInput(stop.id,stops) {
                                    detectDragGesturesAfterLongPress(onDragStart={drag=0f;dragCenters=centers.toMap();dragStart=dragCenters[stop.id] ?: 0f;if(haptics)feedback.performHapticFeedback(HapticFeedbackType.LongPress)},onDragCancel={drag=0f},
                                        onDragEnd={
                                            // The dragged card moves visually; use the original layout
                                            // positions so its own translated center cannot win every drop.
                                            val target=stops.indices.minByOrNull {abs((dragCenters[stops[it].id] ?: Float.MAX_VALUE)-(dragStart+drag))} ?: index
                                            move(stop.id,target-index);drag=0f
                                        }) { change,amount->change.consume();drag+=amount.y }
                                })
                            Text("${index+1}. ${stop.label}",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        }
                        FlowRow {
                            if(onEdit!=null) TextButton({onEdit(stop.id)},modifier=Modifier.semantics { contentDescription="Modifier l’étape ${index+1}" }) { Text("Modifier") }
                            TextButton({onStops(RouteWaypointEdits.remove(stops,stop.id).after)},modifier=Modifier.semantics { contentDescription="Supprimer l’étape ${index+1}" }) { Text("Retirer") }
                        }
                        if(shape!="POINT_TO_POINT") TextButton({onAdd(index+1,false)}) { Text("Insérer après l’étape ${index+1}") }
                    }
                }
            } }
            if(shape!="POINT_TO_POINT" || stops.isEmpty()) {
                Secondary(if(stops.isEmpty()) "Ajouter l’arrivée" else "Ajouter une destination ou étape") { onAdd(stops.size,false) }
                Secondary(if(shape=="POINT_TO_POINT") "Choisir l’arrivée sur la carte" else "Ajouter une étape sur la carte") { onAdd(stops.size,true) }
            }
            if(onUndo!=null) TextButton(onUndo,Modifier.testTag("route-undo-waypoints")) { Text("Annuler la dernière modification") }
            if(onReverse!=null && stops.isNotEmpty()) TextButton(onReverse,Modifier.testTag("route-reverse")) { Text("Inverser départ et arrivée") }
            if(shape=="POINT_TO_POINT" && stops.size>1) Text("Plusieurs étapes sont conservées. Choisis le mode multiétapes ou retire les étapes intermédiaires pour A → B.")
            if(shape=="CIRCUIT")Text("Retour au départ après la dernière étape. Pour un autre retour, ajoute ses étapes dans l’ordre voulu.")
            if(shape=="OUT_AND_BACK")Text("Retour par les mêmes étapes dans l’ordre inverse. Un demi-tour à la destination est volontaire.")
            if(shape=="ORDERED")Text("La dernière étape est l’arrivée. Chaque tronçon est contrôlé séparément.")
            if(stops.size>1) Text("Maintiens ↕ pour déplacer une étape.",style=MaterialTheme.typography.bodySmall)
        }
    }
}

/** Three route intentions are pictograms, never purported geographical routes. */
@Composable private fun RouteIntentGlyph(shape:String,ink:Color) {
    Canvas(Modifier.size(42.dp)) {
        val a=Offset(size.width*.12f,size.height*.72f)
        val b=Offset(size.width*.88f,size.height*.28f)
        val stroke=Stroke(width=3.dp.toPx(),cap=StrokeCap.Round)
        val path=Path().apply {
            when(shape) {
                "GENERATED_LOOP"->{moveTo(a.x,a.y);cubicTo(-size.width*.03f,-size.height*.02f,size.width*1.14f,-size.height*.05f,b.x,b.y);cubicTo(size.width*.65f,size.height*1.17f,size.width*.15f,size.height*.96f,a.x,a.y)}
                "POINT_TO_POINT"->{moveTo(a.x,a.y);cubicTo(size.width*.56f,size.height*.95f,size.width*.34f,size.height*.05f,b.x,b.y)}
                else->{moveTo(a.x,a.y);lineTo(size.width*.35f,size.height*.28f);lineTo(size.width*.65f,size.height*.75f);lineTo(b.x,b.y)}
            }
        }
        drawPath(path,ink,style=stroke)
        drawCircle(ink,4.dp.toPx(),a)
        if(shape!="GENERATED_LOOP")drawCircle(ink,4.dp.toPx(),b)
        if(shape=="ORDERED") {drawCircle(ink,3.dp.toPx(),Offset(size.width*.35f,size.height*.28f));drawCircle(ink,3.dp.toPx(),Offset(size.width*.65f,size.height*.75f))}
    }
}
