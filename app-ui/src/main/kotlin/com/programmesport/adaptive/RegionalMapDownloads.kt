package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.GeoPoint
import com.programmesport.MapBounds

/** Exact existing regional packages. The private source requires the owner's browser session, never an embedded credential. */
internal object RegionalMapDownloads {
    private const val SOURCE = "eaacc6d47007cebdb1d2e5da24c3df41ecdc9b88"
    data class Region(val slug: String, val name: String, val bytes: Long, val bounds: MapBounds, val sha256: String) {
        val url get() = "https://github.com/paulhug/programme-sport/raw/$SOURCE/regional-archives/$slug.pmtiles"
    }
    val regions = listOf(
        Region("fr-queyras", "Queyras : Guillestre, Ceillac et le haut massif", 6456437L, MapBounds(6.6, 44.52, 7.1, 44.92), "5d661f83e7e15bea46cbc70f56bba3c8e97e7972803d30f9b86971022d295807"),
        Region("it-courmayeur-vallees", "Courmayeur, Val Vény et Val Ferret", 1610586L, MapBounds(6.78, 45.73, 7.08, 45.9), "41ec73296894246e12e82d088d400976cb2db800ac2ac224676d6f5e3001a3e8"),
        Region("nz-aoraki-hooker", "Aoraki / Mount Cook : village, Hooker et Tasman", 631380L, MapBounds(170.02, -43.78, 170.25, -43.55), "5bcca087e5471c3e0e2898ab56d850bd8fd62fdb4a72274d8bdaacf2f4afde7d")
    )
    fun covering(point: GeoPoint?) = point?.let { p -> regions.firstOrNull { it.bounds.contains(p) } }
}

@Composable internal fun RegionalMapPreparation(point: GeoPoint?, covered: Boolean, network: Boolean, onImport: () -> Unit) {
    if (covered) return
    val uri = LocalUriHandler.current
    val region = RegionalMapDownloads.covering(point)
    Column(Modifier.fillMaxWidth().testTag("regional-map-preparation"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Télécharger la carte de cette zone pour l'utiliser sans réseau")
        if (region == null) Text("Aucun paquet régional n’est publié pour cette zone. Tu peux importer une archive régionale compatible.")
        else {
            Text("${region.name} · ${region.bytes} octets", Modifier.testTag("regional-map-download-size"))
            Text("Archive du dépôt privé : le téléchargement s’ouvre dans ton navigateur connecté à GitHub. Importe ensuite le fichier ; sa couverture et sa taille seront vérifiées avant publication.")
            TextButton({ uri.openUri(region.url) }, enabled = network, modifier = Modifier.heightIn(min = 48.dp).testTag("regional-map-download-source")) { Text("Télécharger l’archive régionale") }
        }
        TextButton(onImport, Modifier.heightIn(min = 48.dp).testTag("regional-map-import-preparation")) { Text("Importer l’archive régionale") }
    }
}
