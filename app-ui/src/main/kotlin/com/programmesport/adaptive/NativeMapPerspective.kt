@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.map.VectorBasemapSource
import com.programmesport.map.VectorBasemapStyle
import kotlinx.serialization.json.*

/** Presentation only; tilt is already part of the existing private camera snapshot. */
internal object NativeMapPerspective {
    const val INCLINED_TILT = 50.0
    fun admittedTilt(tilt: Double?) = tilt?.takeIf { it.isFinite() && it in 0.0..60.0 } ?: 0.0
    fun inclined(tilt: Double) = admittedTilt(tilt) >= 5.0
    fun targetTilt(threeD: Boolean) = if (threeD) INCLINED_TILT else 0.0
}

/** A requested angle survives cancellation by a newer GPS/search centering. A real gesture owns the next idle. */
internal class NativeMapPerspectiveCamera(initialTilt: Double?) {
    var tilt by mutableDoubleStateOf(NativeMapPerspective.admittedTilt(initialTilt))
        private set
    var actualTilt by mutableDoubleStateOf(tilt)
        private set
    var pending by mutableStateOf(false)
        private set
    var revision by mutableLongStateOf(0L)
        private set
    private var held = false
    private var style: Any? = null
    private var retries = 1
    fun satisfied(threeD: Boolean, actual: Double) = !pending &&
        (if (threeD) NativeMapPerspective.inclined(tilt) else kotlin.math.abs(tilt) < 1e-4) &&
        kotlin.math.abs(actual - tilt) < 1e-4
    fun request(threeD: Boolean) {
        tilt = NativeMapPerspective.targetTilt(threeD); pending = true; retries = 1; revision++
    }
    fun gesture(actual: Double? = null) {
        held = false; pending = false; retries = 0
        actual?.let { actualTilt = NativeMapPerspective.admittedTilt(it); tilt = actualTilt }
    }
    // A style/lifecycle boundary may emit an intermediate idle before the replacement is ready.
    fun hold() { held = true; pending = true; retries = 1 }
    /** A style is presentation work: it cannot re-arm the angle retired by an ongoing gesture.
     * The admitted style is reconciled after the manual idle publishes its actual centre/angle. */
    fun holdForStyle(gesturing: Boolean) {if(!gesturing)hold()}
    fun styleReady(owner: Any, gesturing: Boolean = false) {
        if(gesturing)return
        if (held || style !== owner) {
            style = owner; held = false; pending = true; retries = 1; revision++
        }
    }
    fun interrupted(actual: Double) { idle(actual) }
    /** Only an acknowledged target or a genuine gesture may replace the private camera snapshot. */
    fun idle(actual: Double): Boolean {
        actualTilt = NativeMapPerspective.admittedTilt(actual)
        if ((pending || held) && kotlin.math.abs(actualTilt - tilt) >= 1e-4) {
            pending = true
            // A rejecting SDK must not create an animation/recomposition loop.
            if (retries > 0) { retries--; revision++ }
            return false
        }
        tilt = actualTilt; pending = false
        return true
    }
}

internal class NativeMapPerspectiveControl {
    private var owner: Any? = null
    var ready by mutableStateOf(false)
    var threeD by mutableStateOf(false)
    var volumesConfigured by mutableStateOf(false)
    var pending by mutableStateOf(false)
    var styleReady by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
        private set
    var select: (Boolean) -> Unit = {}
    fun bind(owner: Any, ready: Boolean, threeD: Boolean, volumes: Boolean, select: (Boolean) -> Unit) =
        bind(owner, ready, threeD, volumes, false, true, select)
    fun bind(owner: Any, ready: Boolean, threeD: Boolean, volumes: Boolean, pending: Boolean,
        styleReady: Boolean, select: (Boolean) -> Unit) {
        if (this.owner !== owner) message = null
        this.owner = owner; this.ready = ready; this.threeD = threeD; volumesConfigured = volumes
        this.pending = pending; this.styleReady = styleReady
        this.select = { value -> if (this.owner === owner && this.ready) select(value) }
    }
    fun detach(owner: Any) { if (this.owner === owner) { this.owner = null; ready = false; select = {}; message = null } }
    fun report(owner: Any, message: String?) { if (this.owner === owner) this.message = message }
}

@Composable
internal fun NativeMapPerspectiveOptions(control: NativeMapPerspectiveControl) {
    Column(Modifier.fillMaxWidth().testTag("map-perspective-options"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Vue de la carte", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "2D", true to "3D").forEach { (threeD, label) ->
                FilterChip(selected = control.threeD == threeD, onClick = { control.select(threeD) }, enabled = control.ready,
                    label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp).testTag("map-perspective-$label").semantics {
                        contentDescription = if (threeD) "Vue 3D en perspective" else "Vue 2D à plat"
                    })
            }
        }
        if (control.pending) Text("Vue ${if (control.threeD) "3D" else "2D"} demandée · changement en cours.",
            style = MaterialTheme.typography.bodySmall)
        else if (control.threeD) Text(when {
            !control.styleReady -> "Vue inclinée. Fond de carte en cours de chargement."
            control.volumesConfigured -> "Vue inclinée. Les bâtiments dotés de hauteurs peuvent apparaître en volume en zoomant."
            else -> "Vue inclinée. Volumes de bâtiments indisponibles pour ce fond."
        }, style = MaterialTheme.typography.bodySmall)
        control.message?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    }
}

/** No new source and no default height: absent, non-numeric or inconsistent source heights remain 2D. */
internal object NativeMapBuildings {
    const val PREFIX = "native-building-volume-"
    val layerIds = listOf("${PREFIX}${VectorBasemapSource.SOURCE_ID}", "${PREFIX}regional")

    /** Zoom d'apparition des volumes (recette 19/11 : deux crans plus tôt qu'avant, 15 → 13). */
    const val MIN_ZOOM = 13

    fun layers(candidates: List<JsonObject>, dark: Boolean, photo: Boolean = false): List<JsonObject> = candidates
        .filter { it["source-layer"] == JsonPrimitive("building") && it["type"] == JsonPrimitive("fill") }
        .distinctBy { it["source"] }.mapNotNull { original ->
            val source = original["source"]?.jsonPrimitive?.content ?: return@mapNotNull null
            if ("$PREFIX$source" !in layerIds) return@mapNotNull null
            fun expression(vararg parts: JsonElement) = JsonArray(parts.toList())
            fun text(value: String) = JsonPrimitive(value)
            fun field(name: String) = expression(text("get"), text(name))
            val height = field("render_height")
            val base = field("render_min_height")
            val filter = expression(text("all"),
                expression(text("has"), text("render_height")), expression(text("has"), text("render_min_height")),
                expression(text("=="), expression(text("typeof"), height), text("number")),
                expression(text("=="), expression(text("typeof"), base), text("number")),
                expression(text(">"), height, JsonPrimitive(0)), expression(text(">="), base, JsonPrimitive(0)),
                // Discard malformed depths instead of clamping or substituting a building height.
                expression(text("<="), height, JsonPrimitive(10_000)),
                expression(text(">"), height, base))
            val palette = VectorBasemapStyle.palette(dark)
            buildJsonObject {
                put("id", "$PREFIX$source"); put("type", "fill-extrusion")
                put("source", source); put("source-layer", "building")
                put("minzoom", original["minzoom"]?.takeIf {
                    it.jsonPrimitive.doubleOrNull?.let { zoom -> zoom.isFinite() && zoom > 15.0 } == true // un fournisseur plus restrictif reste respecté
                } ?: JsonPrimitive(MIN_ZOOM))
                original["maxzoom"]?.let { put("maxzoom", it) }
                put("filter", original["filter"]?.let { expression(text("all"), it, filter) } ?: filter)
                put("layout", buildJsonObject { put("visibility", "none") })
                put("paint", buildJsonObject {
                    put("fill-extrusion-height", height); put("fill-extrusion-base", base)
                    // Sur la photo, des volumes clairs et translucides laissent voir les toits : moins de contraste « maquette ».
                    put("fill-extrusion-color", if (photo) "#E8E4DC" else if (dark) palette.casing else palette.building)
                    put("fill-extrusion-opacity", if (photo) .5 else if (dark) .68 else .76)
                    put("fill-extrusion-vertical-gradient", true)
                })
            }
        }
}
