package com.programmesport

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan

/**
 * Web Mercator partagé par le secours Canvas. Ce n'est ni une conversion de datum,
 * ni une correction de position GPS, ni un déplacement du marqueur.
 * [longitude, latitude] est l'ordre GeoJSON. L'échelle Double est celle déjà utilisée par les gestes.
 */
object MapMercator {
    fun worldX(lon: Double) = (lon + 180.0) / 360.0

    fun worldY(lat: Double): Double {
        val radians = Math.toRadians(lat.coerceIn(-85.0, 85.0))
        return (1.0 - ln(tan(radians) + 1.0 / cos(radians)) / PI) / 2.0
    }

    fun geographic(x: Double, y: Double): GeoPoint =
        GeoPoint(
            Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y.coerceIn(0.001, 0.999))))).coerceIn(-85.0, 85.0),
            ((x * 360.0 - 180.0 + 540.0) % 360.0) - 180.0,
        )

    /** Pixels monde pour des tuiles de 256 px, comme le pincement du canevas. */
    fun scale(zoom: Double, density: Float): Double =
        256.0 * density.toDouble() * 2.0.pow(zoom)

    data class Frame(val scale: Double, val originX: Double, val originY: Double)

    fun frame(center: GeoPoint, zoom: Double, density: Float, focalX: Double, focalY: Double): Frame {
        val scale = scale(zoom, density)
        return Frame(scale, worldX(center.lon) * scale - focalX, worldY(center.lat) * scale - focalY)
    }

    fun screen(point: GeoPoint, frame: Frame): Pair<Double, Double> =
        worldX(point.lon) * frame.scale - frame.originX to worldY(point.lat) * frame.scale - frame.originY

    /** Inverse de [screen] dans le cadre dessiné. Pas une correction de coordonnée. */
    fun unscreen(x: Double, y: Double, frame: Frame): GeoPoint {
        if (!frame.scale.isFinite() || frame.scale <= 0.0) return GeoPoint(Double.NaN, Double.NaN)
        return geographic((x + frame.originX) / frame.scale, (y + frame.originY) / frame.scale)
    }

    /** Coin nord-ouest de la tuile XYZ, dans les mêmes pixels que [screen]. */
    fun tileOrigin(tileX: Int, tileY: Int, tileZ: Int, frame: Frame): Pair<Double, Double> {
        val rendered = frame.scale / (1 shl tileZ).toDouble()
        return tileX * rendered - frame.originX to tileY * rendered - frame.originY
    }

    /**
     * Niveau de matrice XYZ pour ne pas agrandir une tuile source de 256 px avec la densité.
     * Même formule que le secours Canvas. Choisir un niveau plus fin change la taille, pas l'origine.
     */
    fun sourceZoom(cameraZoom: Double, density: Float, minZoom: Int = 0, maxZoom: Int = 30): Int? {
        if (!cameraZoom.isFinite() || minZoom > maxZoom) return null
        val ratio = density.toDouble().takeIf { it.isFinite() && it >= 1.0 } ?: 1.0
        val requested = ceil(cameraZoom + ln(ratio) / ln(2.0) - 1e-6).toInt()
        if (requested < minZoom) return null
        return requested.coerceAtMost(maxZoom)
    }

    fun geoJsonLonLat(point: GeoPoint): Pair<Double, Double> = point.lon to point.lat

    /** Disque géodésique de 65 sommets. Inconnu ou non positif : vide. Pas un tracé. */
    fun accuracyRing(point: GeoPoint, radiusM: Double): List<GeoPoint> {
        if (!point.valid() || !radiusM.isFinite() || radiusM <= 0.0) return emptyList()
        val latitude = Math.toRadians(point.lat)
        val longitude = Math.toRadians(point.lon)
        val angular = radiusM / 6371000.0
        return (0..64).map { i ->
            val bearing = 2 * PI * i / 64
            val lat = asin((sin(latitude) * cos(angular) + cos(latitude) * sin(angular) * cos(bearing)).coerceIn(-1.0, 1.0))
            val lon = longitude + atan2(sin(bearing) * sin(angular) * cos(latitude), cos(angular) - sin(latitude) * sin(lat))
            GeoPoint(Math.toDegrees(lat), Math.toDegrees(lon))
        }
    }
}

/**
 * Lectures chiffrées déjà mesurées. Aucune coordonnée n'entre ici.
 * Une lecture décrit quel écart est grand. Elle ne dit pas si le capteur, le fond ou le repère a tort.
 */
object PositionFidelity {
    enum class Kind {
        MARKER_DIFFERS,
        PROJECTION_NOT_CLOSED,
        REFERENCE_BEYOND_RADIUS,
        REFERENCE_INSIDE_RADIUS,
        REFERENCE_WITHOUT_RADIUS,
        CAMERA_AWAY_WHILE_FOLLOWING,
        START_NEAR_REFERENCE,
        ZOOM_LIKE_PIXELS,
        ZOOM_LIKE_GROUND,
        ZOOM_NOT_SEPARATED,
    }

    data class Reading(val kind: Kind, val lineFr: String)

    fun read(
        markerM: Double?,
        roundTripM: Double?,
        referenceM: Double?,
        cameraM: Double?,
        startM: Double?,
        accuracyM: Double?,
        following: Boolean,
    ): List<Reading> {
        val lines = mutableListOf<Reading>()
        if (markerM != null && markerM.isFinite() && markerM > 1.0)
            lines += Reading(Kind.MARKER_DIFFERS, "Le marqueur transmis est à ${m(markerM)} du fix Android accepté. Ce n'est pas encore une cause matérielle.")
        if (roundTripM != null && roundTripM.isFinite() && roundTripM > 1.0)
            lines += Reading(Kind.PROJECTION_NOT_CLOSED, "L'aller-retour de projection revient à ${m(roundTripM)} du fix. Ce n'est pas encore un décalage du fond.")
        val markerClose = markerM == null || markerM <= 1.0
        val projectionClose = roundTripM == null || roundTripM <= 1.0
        if (referenceM != null && referenceM.isFinite() && markerClose && projectionClose) {
            lines += when {
                accuracyM == null || !accuracyM.isFinite() ->
                    Reading(Kind.REFERENCE_WITHOUT_RADIUS, "La référence saisie est à ${m(referenceM)} du fix. Aucun rayon n'est annoncé : cette absence n'est pas un écart de zéro, et elle ne désigne pas le fond.")
                referenceM > accuracyM ->
                    Reading(Kind.REFERENCE_BEYOND_RADIUS, "La référence saisie est à ${m(referenceM)} du fix. Le rayon annoncé (${m(accuracyM)}) ne couvre pas cet écart. Le marqueur numérique reste sur le fix : cela ne dit pas si le fix, le fond ou le repère est ailleurs.")
                else ->
                    Reading(Kind.REFERENCE_INSIDE_RADIUS, "La référence saisie (${m(referenceM)}) tient dans le rayon annoncé (${m(accuracyM)}). Ce rayon ne prouve pas que le terrain est là.")
            }
        }
        if (following && cameraM != null && cameraM.isFinite() && cameraM > 25.0)
            lines += Reading(Kind.CAMERA_AWAY_WHILE_FOLLOWING, "La caméra est à ${m(cameraM)} du fix alors que le suivi est demandé. Ce n'est pas une mesure du fond.")
        if (startM != null && referenceM != null && startM.isFinite() && referenceM.isFinite() &&
            startM > 100.0 && abs(startM - referenceM) <= maxOf(30.0, referenceM * 0.15) && markerClose
        )
            lines += Reading(Kind.START_NEAR_REFERENCE, "Le départ ou le point recherché (${m(startM)}) est à une distance proche de la référence (${m(referenceM)}). Ces deux distances ne prouvent pas que le marqueur a été déplacé.")
        return lines
    }

    /**
     * Deux écarts de référence déjà mesurés, sans coordonnées.
     * Un écart qui suit 2^(z1−z2) se comporte comme des pixels constants.
     * Un écart stable se comporte comme une distance au sol. Ni l'un ni l'autre n'est une cause.
     */
    fun zoomRead(gapA: Double, zoomA: Double, gapB: Double, zoomB: Double): Reading? {
        if (!gapA.isFinite() || !gapB.isFinite() || !zoomA.isFinite() || !zoomB.isFinite()) return null
        if (gapA < 5.0 || gapB < 1.0) return null
        val (gapLow, zoomLow, gapHigh, zoomHigh) = if (zoomA <= zoomB)
            Quad(gapA, zoomA, gapB, zoomB) else Quad(gapB, zoomB, gapA, zoomA)
        if (zoomHigh <= zoomLow + 0.5) return null
        val ratio = gapHigh / gapLow
        val pixel = 2.0.pow(zoomLow - zoomHigh)
        return when {
            ratio in pixel / 1.35..pixel * 1.35 ->
                Reading(Kind.ZOOM_LIKE_PIXELS, "Entre les zooms ${z(zoomLow)} et ${z(zoomHigh)}, l'écart au sol passe de ${m(gapLow)} à ${m(gapHigh)} : il diminue comme un décalage d'écran constant. Ce n'est pas identifié comme une distance géographique fixe.")
            ratio in 0.75..1.25 ->
                Reading(Kind.ZOOM_LIKE_GROUND, "Entre les zooms ${z(zoomLow)} et ${z(zoomHigh)}, l'écart au sol reste du même ordre (${m(gapLow)}, puis ${m(gapHigh)}). Ce n'est pas identifié comme un simple décalage de pixels.")
            else ->
                Reading(Kind.ZOOM_NOT_SEPARATED, "Entre les zooms ${z(zoomLow)} et ${z(zoomHigh)}, l'écart passe de ${m(gapLow)} à ${m(gapHigh)}. Les deux mesures ne départagent pas un décalage de pixels et une distance au sol.")
        }
    }

    private data class Quad(val gapLow: Double, val zoomLow: Double, val gapHigh: Double, val zoomHigh: Double)

    private fun m(v: Double) = "${"%.1f".format(java.util.Locale.ROOT, v)} m"
    private fun z(v: Double) = "${"%.1f".format(java.util.Locale.ROOT, v)}"

    /**
     * Écart au sol, à [offsetPx] du foyer, entre l'ancienne échelle Float du dessin
     * et l'échelle Double des gestes. Les deux échelles sont appliquées au point et au foyer :
     * à offset 0 l'écart s'annule. Ce n'est pas un déplacement du marqueur centré.
     */
    fun legacyFloatGroundErrorM(point: GeoPoint, zoom: Double, density: Float, offsetPx: Double = 0.0): Double {
        val tileZoom = floor(zoom).toInt()
        if (tileZoom !in 0..30 || !offsetPx.isFinite() || !point.lat.isFinite()) return Double.NaN
        val tileSize = (256.0 * density.toDouble() * 2.0.pow(zoom - tileZoom)).toFloat()
        val floatScale = (tileSize * (1 shl tileZoom)).toDouble()
        val doubleScale = scaleOf(zoom, density)
        if (!floatScale.isFinite() || !doubleScale.isFinite() || doubleScale == 0.0) return Double.NaN
        val metresPerPixel = 40075016.68557849 * cos(Math.toRadians(point.lat)) / doubleScale
        return abs(offsetPx * (floatScale - doubleScale) / doubleScale) * metresPerPixel
    }

    private fun scaleOf(zoom: Double, density: Float) = MapMercator.scale(zoom, density)
}
