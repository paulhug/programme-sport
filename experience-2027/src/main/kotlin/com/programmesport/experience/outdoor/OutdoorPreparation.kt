package com.programmesport.experience.outdoor

import com.programmesport.RouteMath
import com.programmesport.RouteSegmentStatus
import com.programmesport.RouteShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * « Avant de partir » (recette Galaxy 0.46, OUTDOOR-2027 §9) : ce que l'application sait vérifier,
 * vérifié ; ce qu'elle ne sait pas, dit. Chaque ligne vient d'un fait réel — paquet hors ligne,
 * passages, relief, durée estimée, coucher du soleil calculé au départ — ou d'un silence assumé
 * (météo, neige, crue, fermetures : jamais consultés, jamais présumés favorables).
 */
enum class PrepState { READY, TODO, ATTENTION, UNKNOWN }

/**
 * Ce que l'hôte fait d'un bouton. [ESTIMATE_AS_WALK] : « Estimer en marche », le parcours passe en Marche et l'hôte le
 * recalcule (CV-OUTDOOR-5, montée trop forte pour une allure de plat).
 */
enum class PrepAction { NONE, DOWNLOAD_OFFLINE, RECALCULATE, SET_PACE, SHOW_AT, EXPORT_GPX, ESTIMATE_AS_WALK }

data class PrepItem(
    val key: String,
    val state: PrepState,
    val titleFr: String,
    val detailFr: String,
    val action: PrepAction = PrepAction.NONE,
    val actionFr: String? = null,
    /** Distance sur l'axe du profil à montrer (carte et profil), pour [PrepAction.SHOW_AT]. */
    val atM: Double? = null,
)

data class PreparationScene(val headlineFr: String, val items: List<PrepItem>, val toLook: Int)

data class PrepInputs(
    val outdoor: OutdoorInputs,
    val profile: RouteProfileScene?,
    val relief: ReliefScene?,
    val confidence: ConfidenceScene?,
    val now: Instant,
    /** La lecture G49 du parcours ([PlanReading2027]) : Work la passe ici ou dans [OutdoorInputs.planReading]. */
    val planReading: PlanReading2027? = RouteFigures.fromEngine(outdoor.planReading, outdoor.geographicReading),
)

object OutdoorPreparation {
    private val HOUR = DateTimeFormatter.ofPattern("HH:mm")

    fun scene(i: PrepInputs): PreparationScene? {
        val r = i.outdoor.route ?: return null
        val zone = i.outdoor.zone
        val items = buildList {
            add(when (i.outdoor.offline) {
                OfflineCoverage.CURRENT -> PrepItem("offline", PrepState.READY, "Carte sans réseau", "La zone de ce tracé est téléchargée sur le téléphone.")
                OfflineCoverage.OUTDATED -> PrepItem("offline", PrepState.ATTENTION, "Carte sans réseau", "Le paquet couvre l’ancien tracé : téléchargez la zone du tracé actuel.",
                    PrepAction.DOWNLOAD_OFFLINE, "Préparer la carte")
                OfflineCoverage.DOWNLOADING -> PrepItem("offline", PrepState.UNKNOWN, "Carte sans réseau", "Téléchargement en cours.")
                OfflineCoverage.FAILED -> PrepItem("offline", PrepState.ATTENTION, "Carte sans réseau", "Le téléchargement a échoué ; l’ancien paquet, s’il existe, est conservé.",
                    PrepAction.DOWNLOAD_OFFLINE, "Réessayer")
                OfflineCoverage.NONE -> PrepItem("offline", PrepState.TODO, "Carte sans réseau", "Aucune zone téléchargée : hors couverture, le fond de carte peut manquer.",
                    PrepAction.DOWNLOAD_OFFLINE, "Préparer la carte")
            })
            val failed = i.outdoor.legs.count { it.status == RouteSegmentStatus.FAILED }
            if (i.outdoor.stale || failed > 0) add(PrepItem("route", PrepState.ATTENTION, "Itinéraire à jour",
                if (i.outdoor.stale) "Les étapes ont changé depuis ce calcul : l’itinéraire affiché est l’ancien."
                else "$failed tronçon${if (failed > 1) "s" else ""} non calculé${if (failed > 1) "s" else ""} : le tracé y est interrompu.",
                PrepAction.RECALCULATE, "Revoir et recalculer"))
            i.confidence?.let { c ->
                val first = c.passages.minByOrNull { it.fromM }
                add(when {
                    first != null -> PrepItem("passages", if (c.passages.any { it.tone == ConfidenceTone.BLOCKED }) PrepState.ATTENTION else PrepState.TODO,
                        "Passages à regarder", "${c.passages.size} passage${if (c.passages.size > 1) "s" else ""} · le premier ${first.whereFr.substringBefore(" ·")} : ${first.titleFr.lowercase()}.",
                        PrepAction.SHOW_AT, "Voir le premier", first.midM)
                    c.shares.any { it.tone == ConfidenceTone.UNKNOWN && it.fraction > 0.02 } -> {
                        val unknown = c.shares.filter { it.tone == ConfidenceTone.UNKNOWN }.sumOf { it.lengthM }
                        PrepItem("passages", PrepState.UNKNOWN, "Praticabilité", "Inconnue sur ${OutdoorScenes.km(unknown)} : rien ne signale d’obstacle, rien ne l’exclut non plus.")
                    }
                    else -> PrepItem("passages", PrepState.READY, "Praticabilité", "Aucun obstacle connu dans les données — à confirmer sur place.")
                })
            }
            add(when {
                i.relief != null -> {
                    val steep = i.relief.steepestUp
                    PrepItem("relief", PrepState.READY, "Relief", i.relief.summaryFr, if (steep != null) PrepAction.SHOW_AT else PrepAction.NONE,
                        if (steep != null) "Voir la plus raide" else null, steep?.atM)
                }
                else -> (i.planReading?.ascent?.value ?: r.ascentM)?.let { up ->
                    PrepItem("relief", PrepState.UNKNOWN, "Relief", "+${up.roundToInt()} m estimés par la source, sans profil détaillé : les pentes ne sont pas connues.")
                } ?: PrepItem("relief", PrepState.UNKNOWN, "Relief", "Relief non reçu : montées et pentes inconnues.")
            })
            add(daylight(RouteFigures.planDuration(r, i.planReading), r.origin.lat, r.origin.lon, i.now, zone))
            add(PrepItem("conditions", PrepState.UNKNOWN, "Conditions du jour",
                "Météo, neige, crue, travaux, fermetures : l’application ne les consulte pas. Vérifiez-les avant de partir."))
            val end = RouteMath.segments(r).lastOrNull()?.lastOrNull() ?: r.points.lastOrNull()
            if (!r.closed && end != null && r.shape != RouteShape.OUT_AND_BACK) {
                val away = RouteMath.distance(r.origin, end)
                if (away > 200) add(PrepItem("return", PrepState.TODO, "Retour", "L’arrivée est à ${OutdoorScenes.km(away)} du départ à vol d’oiseau : prévoyez comment revenir."))
            }
            add(PrepItem("share", PrepState.TODO, "Prévenir un proche", "Laissez-lui le tracé et votre heure de retour prévue.", PrepAction.EXPORT_GPX, "Exporter le GPX"))
        }
        val toLook = items.count { it.state == PrepState.ATTENTION || it.state == PrepState.TODO }
        val attention = items.count { it.state == PrepState.ATTENTION }
        val todo = items.count { it.state == PrepState.TODO }
        fun n(c: Int, one: String, many: String) = if (c > 1) "$c $many" else "$c $one"
        val headline = when {
            attention > 0 && todo > 0 -> "${n(attention, "point d’attention", "points d’attention")} et ${n(todo, "chose", "choses")} à faire avant de partir."
            attention > 0 -> "${n(attention, "point d’attention", "points d’attention")} avant de partir."
            todo > 0 -> "${n(todo, "chose", "choses")} à faire avant de partir ; le reste se vérifie sur place."
            else -> "Ce que l’application peut vérifier est prêt ; météo et accès se vérifient sur place."
        }
        return PreparationScene(headline, items, toLook)
    }

    /**
     * Durée et lumière (CV-OUTDOOR-5) : coucher du soleil astronomique au départ, aujourd'hui, et la durée avec sa
     * nature et sa cause ([RouteFigures.planDuration]). Une heure de départ limite n'est donnée que sur une durée
     * justifiée : jamais « partez avant » sur une durée approximative. Une durée non estimée dit pourquoi, avec l'action
     * qui la débloque quand il y en a une ; après le coucher, c'est une sortie de nuit.
     */
    internal fun daylight(durationS:Int?,lat:Double,lon:Double,now:Instant,zone:ZoneId):PrepItem =
        daylight(PlanDuration2027(durationS?.toDouble(),if(durationS==null) FigureKind2027.NOT_CALCULABLE else FigureKind2027.UNCERTAIN,
            if(durationS==null) FigureCause2027.PACE_MISSING else FigureCause2027.UNKNOWN),lat,lon,now,zone)

    internal fun daylight(d: PlanDuration2027, lat: Double, lon: Double, now: Instant, zone: ZoneId): PrepItem {
        val today = now.atZone(zone).toLocalDate()
        val sunset = SolarDay.sunset(lat, lon, today, zone)
        val sunsetFr = sunset?.let { "coucher du soleil à ${HOUR.format(it)}" }
        val todayFr = sunsetFr?.let { " Aujourd’hui, $it." } ?: ""
        val caveat = "Heure astronomique au départ : en vallée ou en forêt, la lumière baisse plus tôt."
        fun item(state: PrepState, detail: String, action: PrepAction = PrepAction.NONE, actionFr: String? = null) =
            PrepItem("daylight", state, "Durée et lumière", detail, action, actionFr)
        val figure = RouteFigures.durationFr(d.kind, d.seconds, d.cause, d.basisFr)
        val seconds = d.seconds
        if (figure.kind == FigureKind2027.NOT_CALCULABLE || seconds == null) return when (d.cause) {
            FigureCause2027.PACE_MISSING -> item(PrepState.TODO, "Durée non estimée : renseignez votre allure.$todayFr", PrepAction.SET_PACE, "Renseigner l’allure")
            FigureCause2027.CLIMB_TOO_STEEP -> item(PrepState.TODO, "Durée non estimée : la montée compte trop pour une allure de plat.$todayFr",
                PrepAction.ESTIMATE_AS_WALK, "Estimer en marche")
            FigureCause2027.RELIEF_UNKNOWN, FigureCause2027.DISCONTINUOUS -> item(PrepState.UNKNOWN, "Durée non estimée : relief inconnu sur ce tracé.$todayFr")
            // Cause non reconnue : les mots du moteur, cités, jamais une cause devinée (ENGINES §2.5).
            else -> item(PrepState.UNKNOWN, "Durée non estimée." + (d.engineFr?.let(RouteFigures::engineSaysFr)?.let { " $it" } ?: "") + todayFr)
        }
        if (figure.kind == FigureKind2027.UNCERTAIN) {
            val why = RouteFigures.uncertainShortFr(d.cause)?.let { ", $it" } ?: ""
            val light = when {
                sunset == null -> "Pas de coucher du soleil aujourd’hui à cette latitude."
                now.isAfter(sunset.toInstant()) -> "Le soleil est couché (${HOUR.format(sunset)}) : sortie de nuit — lampe et vêtements visibles."
                else -> "Coucher du soleil à ${HOUR.format(sunset)}."
            }
            return item(PrepState.ATTENTION, "Durée approximative (${figure.valueFr}$why) : impossible de dire à quelle heure vous finirez. $light")
        }
        // Mesurée ou justifiée : l'heure limite se calcule sur la valeur exacte, la durée se dit arrondie (« ≈ 3 h 10 »).
        val duration = (if (figure.kind == FigureKind2027.MEASURED) "Durée " else "Durée estimée ") + figure.valueFr
        if (sunset == null) return item(PrepState.READY, "$duration. Pas de coucher du soleil aujourd’hui à cette latitude.")
        val end = now.plusSeconds(seconds.toLong())
        val latest = sunset.toInstant().minusSeconds(seconds.toLong())
        return when {
            now.isAfter(sunset.toInstant()) -> item(PrepState.ATTENTION,
                "$duration. Le soleil est couché (${HOUR.format(sunset)}) : sortie de nuit — lampe et vêtements visibles. $caveat")
            end.isAfter(sunset.toInstant()) -> item(PrepState.ATTENTION,
                "$duration : partie maintenant, la sortie finirait après le $sunsetFr. Lampe, ou parcours plus court. $caveat")
            else -> item(PrepState.READY, "$duration ; $sunsetFr — partez avant ${HOUR.format(latest.atZone(zone))} pour finir de jour. $caveat")
        }
    }
}

/**
 * Lever et coucher du soleil (algorithme de l'Almanac for Computers, zénith officiel 90,833°),
 * calculés sur le téléphone : aucune requête réseau, précision de l'ordre de deux minutes.
 * `null` en jour ou nuit polaire.
 */
object SolarDay {
    fun sunset(lat: Double, lon: Double, date: LocalDate, zone: ZoneId): ZonedDateTime? = event(lat, lon, date, zone, rising = false)
    fun sunrise(lat: Double, lon: Double, date: LocalDate, zone: ZoneId): ZonedDateTime? = event(lat, lon, date, zone, rising = true)

    private fun event(lat: Double, lon: Double, date: LocalDate, zone: ZoneId, rising: Boolean): ZonedDateTime? {
        fun rad(d: Double) = Math.toRadians(d)
        fun deg(r: Double) = Math.toDegrees(r)
        fun norm(x: Double, m: Double) = ((x % m) + m) % m
        val lngHour = lon / 15
        val t = date.dayOfYear + ((if (rising) 6.0 else 18.0) - lngHour) / 24
        val m = 0.9856 * t - 3.289
        val l = norm(m + 1.916 * sin(rad(m)) + 0.020 * sin(rad(2 * m)) + 282.634, 360.0)
        var ra = norm(deg(atan(0.91764 * tan(rad(l)))), 360.0)
        ra = (ra + (floor(l / 90) * 90 - floor(ra / 90) * 90)) / 15
        val sinDec = 0.39782 * sin(rad(l))
        val cosDec = cos(asin(sinDec))
        val cosH = (cos(rad(90.833)) - sinDec * sin(rad(lat))) / (cosDec * cos(rad(lat)))
        if (cosH > 1 || cosH < -1) return null
        val h = (if (rising) 360 - deg(acos(cosH)) else deg(acos(cosH))) / 15
        val local = h + ra - 0.06571 * t - 6.622
        val ut = norm(local - lngHour, 24.0)
        val seconds = (ut * 3600).roundToInt()
        // L'heure UT tombe le même jour civil pour l'Europe ; ailleurs, on garde la date demandée.
        return ZonedDateTime.of(date.atStartOfDay(), ZoneOffset.UTC).plusSeconds(seconds.toLong()).withZoneSameInstant(zone)
    }
}
