package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Loading feedback never grants network access; consent remains owned by the map view. */
@Composable internal fun MapLoadStatus(online: Boolean, loading: Boolean, failed: Boolean,
    snapshot: MapLoadSnapshot, retry: () -> Unit) {
    val reason = when(snapshot.block) {
        MapTileBlock.RESEAU -> "Connexion au fond de carte impossible."
        MapTileBlock.TROP_DE_DEMANDES -> "Le serveur limite les demandes (429). Réessayez dans un instant."
        MapTileBlock.REFUS_CLIENT -> if(snapshot.reason == "tuile illisible") "Une tuile reçue est illisible."
            else "Le serveur refuse les tuiles (${snapshot.reason ?: "4xx"})."
        MapTileBlock.SERVICE -> "Le service cartographique est indisponible (${snapshot.reason ?: "serveur"})."
        else -> null
    }
    val unavailable=failed || reason!=null
    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(if(!online) "Fond de repli · réseau désactivé" else reason ?: if(unavailable) "Fond de carte indisponible"
            else "Chargement des détails de la carte…",Modifier.testTag("map-loading-state"),style=MaterialTheme.typography.bodyMedium)
        if(online && !unavailable && loading)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(online && snapshot.received>0)Text("${snapshot.received} tuiles reçues · ${snapshot.refused} refus",
            style=MaterialTheme.typography.bodySmall)
        if(online && unavailable) {
            Text("Le tracé et les éléments locaux restent disponibles.",style=MaterialTheme.typography.bodySmall)
            TextButton(retry,Modifier.testTag("map-retry")) {Text("Réessayer")}
        }
    }
}
