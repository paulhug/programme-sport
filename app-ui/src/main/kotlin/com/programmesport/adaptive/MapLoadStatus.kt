package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Loading feedback never grants network access; consent remains owned by the map view. */
@Composable internal fun MapLoadStatus(online: Boolean, loading: Boolean, failed: Boolean,
    snapshot: MapLoadSnapshot, provider: TileProvider = TileProvider.IGN, useIgn: (() -> Unit)? = null, retry: () -> Unit) {
    val alternativeProvider = provider == TileProvider.OSM || provider == TileProvider.OPEN_FREE_MAP
    val reason = when(snapshot.block) {
        MapTileBlock.RESEAU -> "Connexion au fond de carte impossible."
        MapTileBlock.TROP_DE_DEMANDES -> "Le serveur limite les demandes (429). Réessaye dans un instant."
        MapTileBlock.REFUS_CLIENT -> if(alternativeProvider && snapshot.reason == "403") "Le fond ${provider.label} est refusé. Tu peux essayer le plan IGN."
            else if(snapshot.reason == "tuile illisible") "Une tuile reçue est illisible."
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
            if (alternativeProvider && snapshot.block == MapTileBlock.REFUS_CLIENT && useIgn != null)
                TextButton(useIgn, Modifier.testTag("map-use-ign")) { Text("Afficher le plan IGN") }
        }
    }
}

/** Diagnostic visible only on request, retained in memory for this session. */
@Composable internal fun MapFundInformation(provider: String, online: Boolean, snapshot: MapLoadSnapshot, detailed: Boolean = true) {
    Column(Modifier.fillMaxWidth().testTag("map-fund-information"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("État du fond", style = MaterialTheme.typography.titleMedium)
        Text("Fournisseur : $provider")
        Text(if (!online) "Réseau désactivé pour cette vue." else if (snapshot.localFund) "Carte locale disponible."
            else if (snapshot.received > 0) "Des tuiles géographiques ont été reçues."
            else "Aucune tuile géographique reçue. Le fond neutre n’est pas une carte chargée.")
        if (detailed) {
            Text("${snapshot.expected} tuiles demandées · ${snapshot.received} reçues · ${snapshot.revalidated} revalidations · ${(snapshot.expected - snapshot.completed).coerceAtLeast(0)} en attente")
            if (snapshot.revalidated > 0) Text("Une réponse 304 confirme une revalidation ; elle ne contient pas d'image et ne prouve pas son affichage.")
            Text("Compteurs depuis le dernier essai, y compris les réceptions en mémoire ; pas un pourcentage de couverture.", style = MaterialTheme.typography.bodySmall)
            if (snapshot.observations.isEmpty()) Text("Aucune réponse observée pour cet essai.")
            snapshot.observations.asReversed().forEach { row ->
                val status = if (row.cancelled) "demande annulée" else if (row.memory) "mémoire" else row.httpStatus?.let { "HTTP $it" } ?: "pas de réponse HTTP"
                val rejection = if (row.httpStatus != row.effectiveStatus && row.effectiveStatus == 403) " · image de refus, non affichée (403)" else ""
                Text("${row.provider.label} · $status$rejection · ${row.bytes} octets · transport ${row.networkMs} ms · préparation ${row.queueMs} ms", style = MaterialTheme.typography.bodySmall)
            }
            Text("Les demandes sont ordonnancées par MapLibre. Transport peut inclure son attente et le réseau. Préparation est mesurée avant cet appel ; la file de MapLibre n’est pas isolée.", style = MaterialTheme.typography.bodySmall)
        } else Text("Le relevé détaillé des réponses nécessite le rendu MapLibre.")
        Text("Ce relevé reste en mémoire, sans adresse ni position enregistrée.", style = MaterialTheme.typography.bodySmall)
    }
}
