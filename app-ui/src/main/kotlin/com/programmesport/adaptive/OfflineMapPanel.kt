package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

internal fun mapSize(bytes:Long)="%.1f Mo".format(java.util.Locale.FRANCE,bytes/1000000.0)

@Composable internal fun OfflineMapPanel(state:OfflineRouteState,controller:OfflineRouteController,onOpen:(RunningRoute)->Unit) {
    var margin by rememberSaveable { mutableIntStateOf(500) }
    var layers by rememberSaveable { mutableStateOf(false) }
    var remove by remember { mutableStateOf<String?>(null) }
    SignatureSurface(SignatureTone.CALM) {
        Text("Zones hors ligne",style=MaterialTheme.typography.titleLarge)
        Text(if(state.manifest!=null)"Emportez le terrain avec vous." else "Votre carte, même sans réseau.",style=MaterialTheme.typography.headlineSmall)
        Text("Préparez une zone depuis le parcours sélectionné, puis retrouvez-la ici après fermeture.")
        state.route?.let { route->
            Text(route.name,style=MaterialTheme.typography.titleMedium)
            Text("Parcours prévu : le tracé ne constitue pas une sortie réalisée. La carte sera préparée autour de ses portions réelles ; les coupures du parcours restent séparées.")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf(250,500,1000,2000,5000).forEach { m->
                    FilterChip(margin==m,{margin=m;controller.clearEstimate()},enabled=!state.busy,label={Text(if(m<1000)"$m m" else "${m/1000} km")})
                }
            }
            Text("L’estimation puis le téléchargement de la carte envoient uniquement cette zone géographique au service IGN. Aucun téléchargement de tuiles OSM n’est effectué. La grille d'altitude préparée avec le parcours envoie les emplacements du corridor à l'IGN en France, et à Copernicus sur AWS ou aux tuiles terrain AWS hors de France ou en repli d'un trou. Aucune trace enregistrée n'est envoyée.")
            OutlinedButton({controller.estimate(margin)},enabled=!state.busy,modifier=Modifier.testTag("offline-estimate")) { Text("Estimer la zone à télécharger") }
        }
        state.estimate?.let { e->
            Text("À télécharger : environ ${mapSize(e.estimatedBytes)} · ${e.sections.size.coerceAtLeast(1)} zone(s) le long du parcours",Modifier.testTag("offline-estimate-size"))
            Text("Place estimée sur le téléphone : ${mapSize(e.estimatedStoredBytes)}. La taille réelle peut varier. Si la zone est trop volumineuse, la carte précédente est conservée : réduisez la marge ou préparez une portion du parcours.")
            Text("Marge choisie : ${e.marginM} m autour du tracé. Au-delà des limites affichées et entre les zones séparées, la carte peut manquer sans réseau.")
            TextButton({layers=!layers}) { Text(if(layers)"Masquer les couches" else "Voir les couches et leur couverture") }
            if(layers) {
                e.layers.forEach { Text("${it.layer.label} : ${it.count} objets annoncés par la source") }
                Text("Estimation sur 20 objets par couche et zone. Limites : ${mapSize(OfflineMapLimits.TRANSFER_BYTES)} téléchargés, ${mapSize(OfflineMapLimits.PACKAGE_BYTES)} conservés par carte et ${mapSize(OfflineMapLimits.TOTAL_BYTES)} au total.")
            }
            Button(controller::download,enabled=!state.busy,modifier=Modifier.testTag("offline-download")) { Text("Télécharger cette zone") }
        }
        if(state.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(state.progress ?: "Lecture du stockage local…")
            TextButton(controller::cancel) { Text("Annuler la préparation") }
        }
        state.error?.let { error->
            Text(error,color=MaterialTheme.colorScheme.error,modifier=Modifier.testTag("offline-error"))
            if(error.contains("trop d’objets",ignoreCase=true) || error.contains("trop d’extraits",ignoreCase=true)) {
                Text("La marge choisie est trop large pour une seule carte. Le parcours reste intact ; essayez une couverture plus proche du tracé.")
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(margin>2000)TextButton({margin=2000;controller.estimate(2000)},enabled=!state.busy) { Text("Réessayer à 2 km") }
                    if(margin>1000)TextButton({margin=1000;controller.estimate(1000)},enabled=!state.busy) { Text("Réessayer à 1 km") }
                    if(margin>500)TextButton({margin=500;controller.estimate(500)},enabled=!state.busy) { Text("Réessayer à 500 m") }
                }
            }
        }
        state.manifest?.let { m->
            val verified = !state.integrityFailure && m.pages.isNotEmpty() && state.verifiedPages == m.pages.size
            if (verified) Text("Carte locale vérifiée · ${mapSize(m.storedBytes)} · ${date(m.downloadedAt)}",Modifier.testTag("offline-ready"))
            else Text("Carte non disponible : sa lecture complète n’est pas vérifiée. Préparez de nouveau la zone avec une connexion.", Modifier.testTag("offline-unverified"))
            if (verified) Text("${OfflineMapGeometry.coverage(m).size} zone(s) conservée(s), marge ${m.marginM} m. Seules les limites dessinées correspondent à la couverture téléchargée.", Modifier.testTag("offline-coverage"))
            state.viewport?.takeIf { !it.insideCoverage }?.let {
                Text("Couverture partielle dans la vue affichée : hors des zones conservées, des détails de carte manquent sans réseau.", Modifier.testTag("offline-partial"))
            }
            state.viewport?.message?.let { Text(it) }
            Text("Carte : routes, chemins, bâtiments, eau et végétation disponibles selon les objets de la source. Bordure sur la carte = couverture téléchargée.")
            Text("Courbes de niveau : ${m.layerCounts[OfflineMapLayer.CONTOURS] ?: 0} objets fournis. Relief ombré : non inclus. ${state.reliefNote ?: "Grille d'altitude du corridor : non préparée avec ce paquet."}")
            val poi=m.layerCounts.filterKeys { it in offlinePoiLayers }.values.sum()
            Text("Lieux : $poi objets fournis (des zones peuvent se recouper) (eau, refuges, sites, sommets, cols, transport et lieux). Une couche vide signifie qu’aucun objet n’a été fourni dans la zone, pas que le lieu n’existe pas.")
            Text("Tracé du parcours prévu : inclus, avec ses coupures. Ce n’est pas la trace d’une sortie enregistrée. Altitudes : profil conservé et courbes de niveau. Calculer ou recalculer un parcours demande une connexion ; consulter la carte conservée n’en demande pas.")
            Text("${m.licence}. Données cartographiques datées ; accès, eau potable, ouverture et sécurité ne sont pas garantis.")
            if(state.outdated) {
                Text("Le parcours a changé : cette carte correspond à l’ancien tracé. Sa couverture n’est pas validée pour le parcours sélectionné. Estimez puis téléchargez sa nouvelle zone, ou consultez le tracé conservé.")
                TextButton({controller.openSaved(m.route.id,onOpen)}, enabled=!state.busy, modifier=Modifier.testTag("offline-open-original")) { Text("Ouvrir le tracé de cette zone") }
                OutlinedButton({controller.estimate(margin)}, enabled=!state.busy, modifier=Modifier.testTag("offline-update")) { Text("Préparer la carte du parcours modifié") }
            }
            Text("Avant le départ : fermez l’app, activez le mode avion, rouvrez cette zone et vérifiez les détails au zoom.")
        }
        if(state.summaries.isNotEmpty()) {
            Text("Mes zones enregistrées",style=MaterialTheme.typography.titleMedium)
            state.summaries.forEach { s->
                OutlinedButton({controller.openSaved(s.routeId,onOpen)},enabled=!state.busy,modifier=Modifier.testTag("offline-open-${s.routeId}")) { Text("${s.name} · ${mapSize(s.bytes)}") }
                TextButton({remove=s.routeId},enabled=!state.busy) { Text("Supprimer la zone ${s.name}") }
            }
        } else if(!state.busy && state.error==null)Text("Aucune zone téléchargée pour le moment.")
        if(state.error!=null || state.summaries.isNotEmpty())TextButton({remove="*"},enabled=!state.busy) { Text("Effacer les cartes téléchargées") }
    }
    if(remove!=null)AlertDialog(onDismissRequest={remove=null},title={Text("Supprimer ${if(remove=="*")"les cartes téléchargées" else "cette zone"} ?")},
        text={Text("Le parcours prévu conservé dans Mes parcours reste disponible. La carte devra être téléchargée à nouveau.")},
        confirmButton={TextButton({val id=remove!!;remove=null;if(id=="*")controller.deleteAll() else controller.delete(id)}) {Text("Supprimer")}},
        dismissButton={TextButton({remove=null}) {Text("Conserver")}})
}

internal val offlinePoiLayers=setOf(OfflineMapLayer.WATER,OfflineMapLayer.HYDRO_POI,OfflineMapLayer.SUMMIT_POI,OfflineMapLayer.PLACES,
    OfflineMapLayer.TRANSPORT,OfflineMapLayer.SETTLEMENTS,OfflineMapLayer.LOCALITIES)

@Composable internal fun OfflinePoiDetails(view:OfflineMapViewport?,onSelect:(OfflineMapFeature)->Unit = {}) {
    var open by rememberSaveable { mutableStateOf(false) }
    var diagnostic by rememberSaveable { mutableStateOf(false) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val points=remember(view) { view?.features.orEmpty().filter { it.layer in offlinePoiLayers }.distinctBy { it.id }.sortedBy { it.name ?: it.nature ?: it.layer.label } }
    LaunchedEffect(view) { offset=0 }
    TextButton({open=!open}) { Text("${if(open)"Masquer" else "Voir"} les lieux de la zone affichée (${points.size})") }
    if(open) {
        if(points.isEmpty())Text("Aucun lieu fourni dans la vue affichée. Déplacez ou zoomez la carte pour explorer une autre zone.",style=MaterialTheme.typography.bodySmall)
        points.drop(offset).take(10).forEach { p->
            Surface(onClick={onSelect(p)},shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surfaceContainerLow,
                modifier=Modifier.fillMaxWidth().testTag("offline-poi-${p.id}")) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(p.name ?: p.nature ?: p.layer.label,style=MaterialTheme.typography.titleSmall)
                    val attributes=listOfNotNull(p.nature,p.altitudeM?.let { "${number(it)} m" },p.access).distinct()
                    Text(if(attributes.isEmpty())"Détails non renseignés par la source." else attributes.joinToString(" · "),style=MaterialTheme.typography.bodySmall)
                    Text("Voir sur la carte ↗",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                    if(diagnostic)Text("IGN · ${p.layer.label} · ${p.id}",style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        if(offset>0)TextButton({offset=(offset-10).coerceAtLeast(0)}) {Text("Lieux précédents")}
        if(offset+10<points.size)TextButton({offset+=10}) {Text("Lieux suivants")}
        Text("Eau : potabilité non renseignée. Refuges, passages et transports : disponibilité à vérifier. Zoomez ou déplacez la carte pour voir d’autres lieux.")
        TextButton({diagnostic=!diagnostic}) {Text(if(diagnostic)"Masquer les sources des lieux" else "Sources et diagnostic des lieux")}
    }
}
