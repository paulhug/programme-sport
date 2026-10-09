package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

/** Position de caméra sérialisable (l'écran peut la sauvegarder ; le moteur n'en garde aucune). */
data class CameraState(val center: GeoPoint, val zoom: Double, val bearing: Double = 0.0, val pitch: Double = 0.0)

/** Marges intérieures en pixels (bottom sheet, puces flottantes). */
data class Insets(val left: Int = 0, val top: Int = 0, val right: Int = 0, val bottom: Int = 0)

data class Viewport(val widthPx: Int, val heightPx: Int, val density: Float = 1f)

/**
 * Animation de caméra : 200–350 ms pour une interaction courante (directive V2 §23), **0 ms** si
 * Android a retiré les animations — le déplacement reste, sans mouvement.
 */
data class CameraAnimation(val durationMs: Long) {
    companion object {
        fun forMotion(reducedMotion: Boolean, distanceRatio: Double = 1.0): CameraAnimation =
            if (reducedMotion) CameraAnimation(0) else CameraAnimation((240 + 110 * min(distanceRatio, 1.0)).toLong().coerceIn(200, 350))
    }
}

sealed interface CameraCommand {
    data class Fit(val bounds: MapBounds, val insets: Insets = Insets(), val maxZoom: Double = 16.5) : CameraCommand
    data class FlyTo(val state: CameraState) : CameraCommand
    /** Cadre un tronçon d'un trek (« étape d'itinéraire »). */
    data class FocusLeg(val leg: Int, val insets: Insets = Insets()) : CameraCommand
}

/**
 * Cadrage Web Mercator. `tileSize` = 512 pour MapLibre (taille de tuile logique de son échelle de
 * zoom), 256 pour l'ancien rendu Canvas de Work : un même cadrage rend donc des zooms décalés de 1.
 */
object CameraPlanner {
    private const val MAX_LAT = 85.05112878

    /**
     * Boîte du tracé. Les longitudes sont déroulées dans l'ordre du tracé ([GeoWrap.unwrapped]) : un
     * parcours qui traverse l'antiméridien donne une boîte continue dont `east` peut dépasser 180
     * (ou `west` passer sous -180), et [fit] ramène le centre dans [-180 ; 180[.
     */
    fun bounds(points: Iterable<GeoPoint>): MapBounds? {
        val list = points.toList()
        if (list.isEmpty()) return null
        val lons = GeoWrap.unwrapped(list)
        var w = Double.MAX_VALUE; var s = Double.MAX_VALUE; var e = -Double.MAX_VALUE; var n = -Double.MAX_VALUE
        list.forEachIndexed { i, p -> w = min(w, lons[i]); e = max(e, lons[i]); s = min(s, p.lat); n = max(n, p.lat) }
        // Un point seul ou un trait vertical : on évite une boîte de largeur nulle.
        val pad = 1e-4
        return MapBounds(w - if (e - w < pad) pad else 0.0, s - if (n - s < pad) pad else 0.0, e + if (e - w < pad) pad else 0.0, n + if (n - s < pad) pad else 0.0)
    }

    fun fit(bounds: MapBounds, viewport: Viewport, insets: Insets = Insets(), maxZoom: Double = 16.5, tileSize: Double = 512.0): CameraState {
        val usableW = (viewport.widthPx - insets.left - insets.right).coerceAtLeast(1) / viewport.density
        val usableH = (viewport.heightPx - insets.top - insets.bottom).coerceAtLeast(1) / viewport.density
        val x0 = mercX(bounds.west); val x1 = mercX(bounds.east)
        val y0 = mercY(bounds.north); val y1 = mercY(bounds.south)
        val zx = log2(usableW / (tileSize * (x1 - x0)).coerceAtLeast(1e-12))
        val zy = log2(usableH / (tileSize * (y1 - y0)).coerceAtLeast(1e-12))
        val zoom = min(min(zx, zy), maxZoom).coerceIn(0.0, 22.0)
        // Le centre tient compte des marges asymétriques : la route reste visible au-dessus d'une feuille.
        val scale = tileSize * Math.pow(2.0, zoom)
        val cx = (x0 + x1) / 2 + ((insets.right - insets.left) / 2.0 / viewport.density) / scale
        val cy = (y0 + y1) / 2 + ((insets.bottom - insets.top) / 2.0 / viewport.density) / scale
        return CameraState(GeoPoint(latOf(cy), GeoWrap.normalizeLon(lonOf(cx))), zoom)
    }

    fun mercX(lon: Double) = (lon + 180.0) / 360.0
    fun mercY(lat: Double): Double {
        val l = lat.coerceIn(-MAX_LAT, MAX_LAT) * PI / 180
        return (1 - ln(tan(PI / 4 + l / 2)) / PI) / 2
    }
    fun lonOf(x: Double) = x * 360.0 - 180.0
    fun latOf(y: Double) = 180.0 / PI * (2 * atan(exp(PI * (1 - 2 * y))) - PI / 2)

    /** Mètres par pixel logique au zoom donné (pour les tolérances de simplification et de toucher). */
    fun metersPerPixel(zoom: Double, lat: Double, tileSize: Double = 512.0): Double =
        Math.cos(lat * PI / 180) * 2 * PI * RouteIndex.EARTH_M / (tileSize * Math.pow(2.0, zoom))
}
