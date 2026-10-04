package com.programmesport.adaptive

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

@Composable
internal fun RouteWaypointsEditor(shape:String,stops:List<RouteWaypoint>,startLabel:String,
    onShape:(String)->Unit,onStops:(List<RouteWaypoint>)->Unit,onAdd:(Int,Boolean)->Unit,
    onReverse:(()->Unit)?=null) {
    var advanced by remember { mutableStateOf(shape in setOf("CIRCUIT","OUT_AND_BACK")) }
    val centers=remember {mutableStateMapOf<String,Float>()}
    fun move(id:String,delta:Int) {
        val from=stops.indexOfFirst { it.id==id };if(from<0)return
        val to=(from+delta).coerceIn(0,stops.lastIndex);if(to==from)return
        onStops(stops.toMutableList().also { it.add(to,it.removeAt(from)) })
    }
    Panel("Départ, arrivée et étapes") {
        Text("Quel trajet préparez-vous ?",style=MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            routeShapes.filterKeys { advanced || it !in setOf("CIRCUIT","OUT_AND_BACK") }.forEach { (id,label)->
                FilterChip(
                    selected=shape==id,
                    onClick={onShape(id)},
                    label={Text(label)},
                    modifier=Modifier.testTag("route-shape-$id"),
                )
            }
        }
        TextButton({ advanced=!advanced }) { Text(if(advanced) "Masquer les variantes" else "Circuit et aller-retour") }
        if(shape!="GENERATED_LOOP") {
            Text("Départ · ${startLabel.ifBlank { "à choisir" }}")
            if(shape!="POINT_TO_POINT") Secondary("Ajouter une étape avant les autres") { onAdd(0,false) }
            stops.forEachIndexed { index,stop->key(stop.id) {
                var drag by remember { mutableFloatStateOf(0f) }
                var dragStart by remember { mutableFloatStateOf(0f) }
                Surface(tonalElevation=2.dp,modifier=Modifier.fillMaxWidth().testTag("waypoint-${stop.id}").onGloballyPositioned {centers[stop.id]=it.positionInRoot().y+it.size.height/2f}) {
                    Column(Modifier.padding(8.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text("↕",Modifier.padding(12.dp).semantics { contentDescription="Maintenir puis glisser l’étape ${index+1}" }
                                .pointerInput(stop.id,stops) {
                                    detectDragGesturesAfterLongPress(onDragStart={drag=0f;dragStart=centers[stop.id] ?: 0f},onDragCancel={drag=0f},
                                        onDragEnd={
                                            val target=stops.indices.minByOrNull {abs((centers[stops[it].id] ?: Float.MAX_VALUE)-(dragStart+drag))} ?: index
                                            move(stop.id,target-index);drag=0f
                                        }) { change,amount->change.consume();drag+=amount.y }
                                })
                            Text("${index+1}. ${stop.label}",Modifier.weight(1f))
                        }
                        Row {
                            TextButton({move(stop.id,-1)},enabled=index>0,modifier=Modifier.semantics { contentDescription="Monter l’étape ${index+1}" }) { Text("Monter") }
                            TextButton({move(stop.id,1)},enabled=index<stops.lastIndex,modifier=Modifier.semantics { contentDescription="Descendre l’étape ${index+1}" }) { Text("Descendre") }
                            TextButton({onStops(stops.filterNot { it.id==stop.id })},modifier=Modifier.semantics { contentDescription="Supprimer l’étape ${index+1}" }) { Text("Retirer") }
                        }
                        if(shape!="POINT_TO_POINT") TextButton({onAdd(index+1,false)}) { Text("Insérer après l’étape ${index+1}") }
                    }
                }
            } }
            if(shape!="POINT_TO_POINT" || stops.isEmpty()) {
                Secondary(if(stops.isEmpty()) "Ajouter l’arrivée" else "Ajouter une destination ou étape") { onAdd(stops.size,false) }
                Secondary(if(shape=="POINT_TO_POINT") "Choisir l’arrivée sur la carte" else "Ajouter une étape sur la carte") { onAdd(stops.size,true) }
            }
            if(onReverse!=null && stops.isNotEmpty()) TextButton(onReverse,Modifier.testTag("route-reverse")) { Text("Inverser départ et arrivée") }
            if(shape=="POINT_TO_POINT" && stops.size>1) Text("Plusieurs étapes sont conservées. Choisissez Trek, ou retirez les étapes intermédiaires pour A → B.")
            if(shape=="CIRCUIT")Text("Retour au départ après la dernière étape. Pour un autre retour, ajoutez ses étapes dans l’ordre voulu.")
            if(shape=="OUT_AND_BACK")Text("Retour par les mêmes étapes dans l’ordre inverse. Un demi-tour à la destination est volontaire.")
            if(shape=="ORDERED")Text("La dernière étape est l’arrivée. Chaque tronçon est contrôlé séparément.")
            if(stops.size>1) Text("Maintenez ↕ pour déplacer une étape, ou utilisez Monter / Descendre.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
