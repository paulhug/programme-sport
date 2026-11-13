package com.programmesport.map

import kotlinx.serialization.json.*

/** CW081: invisible SDK collision reservations, using the real route/trace/position sources.
 * Pixel alpha is zero in the registered image. Keep paint opacity at one so placement stays active.
 * These layers go after labels: MapLibre 13.6.1 places the last symbol layer first.
 */
object MapLabelClearance {
    const val ICON_ID = "experience-label-clearance"
    const val ICON_SIDE_PIXELS = 16
    fun layers(routeSource: String, measuredSource: String, positionSource: String): JsonArray = buildJsonArray {
        fun reserve(id: String, source: String, line: Boolean) = buildJsonObject {
            put("id", id); put("type", "symbol"); put("source", source)
            put("layout", buildJsonObject {
                put("icon-image", ICON_ID)
                put("icon-size", if (line) 1.0 else 1.75) // Position halo radius 11px + 3px clearance.
                put("icon-allow-overlap", true); put("icon-ignore-placement", false)
                put("icon-padding", 0)
                if (line) { put("symbol-placement", "line"); put("symbol-spacing", 12) }
            })
        }
        add(reserve("route-label-clearance", routeSource, true))
        add(reserve("measured-label-clearance", measuredSource, true))
        add(reserve("position-label-clearance", positionSource, false))
    }
}
