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
    "GENERATED_LOOP" to "Boucle automatique",
    "ORDERED" to "Trek / point à point",
    "CIRCUIT" to "Circuit avec étapes",
    "OUT_AND_BACK" to "Aller-retour sur le même chemin",
)

@Composable
internal fun RouteWaypointsEditor(shape:String,stops:List<RouteWaypoint>,startLabel:String,
    onShape:(String)->Unit,onStops:(List<RouteWaypoint>)->Unit,onAdd:(Int,Boolean)->Unit) {
    val centers=remember {mutableStateMapOf<String,Float>()}
    fun move(id:String,delta:Int) {
        val from=stops.indexOfFirst { it.id==id };if(from<0)return
        val to=(from+delta).coerceIn(0,stops.lastIndex);if(to==from)return
        onStops(stops.toMutableList().also { it.add(to,it.removeAt(from)) })
    }
    Panel("Départ, arrivée et étapes") {
        Text("Choisissez d'abord la forme du trajet. Pour un trek, utilisez « Trek / point à point » : la dernière étape est l'arrivée.")
        Text("Forme du parcours",style=MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            routeShapes.forEach { (id,label)->
                FilterChip(
                    selected=shape==id,
                    onClick={onShape(id)},
                    label={Text(label)},
                    modifier=Modifier.testTag("route-shape-$id"),
                )
            }
        }
        if(shape!="GENERATED_LOOP") {
            Text("Départ · ${startLabel.ifBlank { "à choisir" }}")
            Secondary("Ajouter une étape avant les autres") { onAdd(0,false) }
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
                        TextButton({onAdd(index+1,false)}) { Text("Insérer après l’étape ${index+1}") }
                    }
                }
            } }
            Secondary(if(shape=="ORDERED" && stops.isEmpty()) "Ajouter l’arrivée" else "Ajouter une destination ou étape") { onAdd(stops.size,false) }
            Secondary("Ajouter une étape sur la carte") { onAdd(stops.size,true) }
            if(shape=="CIRCUIT")Text("Retour au départ après la dernière étape. Pour un autre retour, ajoutez ses étapes dans l’ordre voulu.")
            if(shape=="OUT_AND_BACK")Text("Retour par les mêmes étapes dans l’ordre inverse. Un demi-tour à la destination est volontaire.")
            if(shape=="ORDERED")Text("La dernière étape est l’arrivée. Le départ peut être différent : c’est le mode à utiliser pour un trek de point en point.")
            Empty("Ordre obligatoire. Maintenez la poignée puis glissez, ou utilisez Monter/Descendre. Le réseau peut recaler un point jusqu’à proximité d’un accès.")
        }
    }
}
