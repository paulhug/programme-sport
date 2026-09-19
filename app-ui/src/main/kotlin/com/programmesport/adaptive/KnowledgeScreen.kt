package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalUriHandler
import com.programmesport.*

@Composable
fun KnowledgeScreen(dismiss:()->Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var domain by rememberSaveable { mutableStateOf("all") }
    val pack = remember { KnowledgePacks.embedded() }
    val uri = LocalUriHandler.current
    Page("Connaissances et sources", "Pack ${pack.version} · revue ${pack.reviewed} · disponible hors ligne") {
        Secondary("Retour",dismiss)
        Empty("${pack.documents.size} fiches documentaires et repères sourcés. Leur lecture ne change pas les règles ni une séance en cours.")
        Field("Rechercher dans les connaissances",query,{query=it.take(1000)})
        Choose("Domaine",domain,mapOf("all" to "Tous")+pack.documents.map {it.domain}.distinct().associateWith {it}) {domain=it}
        val hits=remember(pack,query,domain) {KnowledgePacks.search(pack,query,100).filter {domain=="all" || it.document.domain==domain}}
        if(hits.isEmpty()) Empty("Aucune fiche correspondante dans ce pack.")
        hits.forEach { hit -> key(hit.document.id) {
            var expanded by rememberSaveable {mutableStateOf(false)}
            Panel(hit.document.title) {
                if(!expanded) Empty(hit.document.text.take(140)+if(hit.document.text.length>140) "…" else "")
                Secondary(if(expanded) "Replier la fiche" else "Lire la fiche et ses sources") {expanded=!expanded}
                if(expanded) {
                Text(hit.document.text)
                hit.references.forEach { source ->
                    Text(source.source,style=MaterialTheme.typography.labelLarge)
                    Empty("${source.evidence} · revue ${source.reviewed}")
                    Empty(source.limits)
                    source.url?.let { url -> Secondary("Consulter la référence") {uri.openUri(url)} }
                    Empty("Publication : ${source.published} · ${source.licence}")
                }
                }
            }
        } }
        Panel("Mises à jour contrôlées") {
            Empty("Les mises à jour documentaires nécessitent une signature d’éditeur approuvé et conservent une version de retour. Aucun canal distant n’est configuré pour le moment.")
            Empty("Les changements de règles d’entraînement passent par une version d’application validée, pas par ces fiches.")
        }
    }
}
