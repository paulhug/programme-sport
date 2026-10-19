package com.programmesport.experience.outdoor

import com.programmesport.RouteMath
import kotlin.math.roundToInt

/**
 * La sortie en cours (contrat OUTDOOR-2027 §6) : ce que la personne regarde dehors, téléphone en
 * main. Ce qui reste, où elle en est et ce qui l'attend — **seulement si la position le permet** ;
 * sinon la raison, en titre. Le relief à venir n'est lu que sur le relief reçu : une lacune dans la
 * fenêtre est dite, jamais comblée. La carte native reste celle de la plateforme (slot).
 */
data class OutingMetric(val labelFr: String, val valueFr: String)

data class OutingScene(
    val titleFr: String,
    /** « Reste 4,3 km » quand la progression est fiable ; sinon la raison. */
    val headlineFr: String,
    val detailFr: String?,
    val reliable: Boolean,
    val metrics: List<OutingMetric>,
    /** Position relative sur le tracé (0..1), pas une fraction de déplacement enregistré. */
    val doneFraction: Double?,
    val profile: RouteProfileScene?,
    /** Position sur l'axe du profil, seulement si fiable ; aucune altitude n'est déduite du GPS. */
    val hereM: Double?,
    /** Relief du prochain kilomètre (ou jusqu'à l'arrivée), ou pourquoi il n'est pas connu. */
    val aheadFr: String?,
    val warnings: List<OutdoorStatus>,
    val cautionFr: String,
)

object OutdoorOuting {
    const val WINDOW_M = 1000.0

    fun scene(i: OutdoorInputs, profile: RouteProfileScene? = i.route?.let(OutdoorScenes::profile), recording: Boolean = false): OutingScene {
        val r = i.route
        val live = OutdoorScenes.live(i.copy(tracking = true)) ?: LiveLine("En attente d’une position…", null, false)
        val p = i.progress?.takeIf { it.reliable && live.reliable }
        val fraction = p?.progressFraction ?: p?.let { q ->
            val done = q.progressM; val left = q.remainingM
            if (done != null && left != null && done + left > 0) done / (done + left) else null
        }
        val hereM = if (profile != null && fraction != null) fraction.coerceIn(0.0, 1.0) * profile.totalM else null
        val metrics = if (p == null) emptyList() else buildList {
            p.progressM?.let { add(OutingMetric("Sur le tracé", OutdoorScenes.km(it))) }
            fraction?.let { add(OutingMetric("Position relative", "${(it * 100).roundToInt()} %")) }
            p.nextWaypoint?.let { w -> add(OutingMetric("Prochaine étape", w.label + (p.distanceToNextWaypointM?.let { " · ${OutdoorScenes.km(it)}" } ?: ""))) }
        }
        val headline = when {
            r == null -> "Aucun tracé à suivre."
            p?.remainingM != null -> "Reste ${OutdoorScenes.km(p.remainingM!!)}"
            else -> live.textFr
        }
        val detail = when {
            r == null -> "Choisissez ou importez un parcours avant de démarrer le suivi."
            p != null -> if(recording) null else "Position projetée sur le tracé ; distance parcourue non mesurée."
            else -> live.detailFr
        }
        val ahead = when {
            profile == null -> if (r != null) "Relief à venir inconnu : ce parcours n’a pas de profil." else null
            hereM == null -> null
            else -> ahead(profile, hereM)
        }
        return OutingScene(r?.name ?: "Sortie", headline, detail, p != null, metrics, fraction?.coerceIn(0.0, 1.0), profile, hereM, ahead,
            warnings(i), OutdoorScenes.CAUTION)
    }

    /** Ce qui, dehors, change la confiance dans ce que l'écran montre. */
    private fun warnings(i: OutdoorInputs) = buildList {
        if (i.route == null) return@buildList
        if (i.stale) add(OutdoorStatus("stale", "Les étapes ont changé depuis ce calcul : vous suivez l’itinéraire précédent.", StatusTone.WARNING))
        val failed = i.legs.count { it.status == com.programmesport.RouteSegmentStatus.FAILED }
        if (failed > 0) add(OutdoorStatus("partial", "$failed tronçon${if (failed > 1) "s" else ""} non calculé${if (failed > 1) "s" else ""} : le tracé y est interrompu.", StatusTone.WARNING))
        when (i.offline) {
            OfflineCoverage.CURRENT -> {}
            OfflineCoverage.OUTDATED -> add(OutdoorStatus("offline", "Paquet hors ligne périmé : sans réseau, la carte peut manquer sur ce tracé.", StatusTone.WARNING))
            OfflineCoverage.DOWNLOADING -> add(OutdoorStatus("offline", "Téléchargement hors ligne en cours : la carte n’est pas encore disponible sans réseau.", StatusTone.INFO))
            OfflineCoverage.FAILED, OfflineCoverage.NONE -> add(OutdoorStatus("offline", "Pas de carte hors ligne pour ce tracé : sans réseau, le fond de carte peut manquer.", StatusTone.WARNING))
        }
    }

    /**
     * Relief de la fenêtre [fromM, fromM + [windowM]] lu sur les suites reçues : jamais de relief
     * relié d'une suite à l'autre ni interpolé dans une lacune. Près de l'arrivée, la fenêtre
     * s'arrête à l'arrivée et le dit.
     */
    fun ahead(p: RouteProfileScene, fromM: Double, windowM: Double = WINDOW_M): String {
        val to = (fromM + windowM).coerceAtMost(p.totalM)
        val span = to - fromM
        if (span < 50) return "Arrivée toute proche."
        val label = if (to >= p.totalM - 1 && span < windowM) "D’ici l’arrivée (${OutdoorScenes.km(span)})" else "Prochain kilomètre"
        val inWindow = p.runs.map { run -> run.samples.filter { it.distanceM in fromM..to } }.filter { it.size > 1 }
        val gapInWindow = p.gaps.any { it.toM > fromM && it.fromM < to }
        if (inWindow.isEmpty()) return "$label : relief inconnu sur cette partie du tracé."
        // Une suite est continue entre son premier et son dernier échantillon : la couverture est son recouvrement avec la fenêtre.
        val covered = p.runs.sumOf { run -> (minOf(to, run.samples.last().distanceM) - maxOf(fromM, run.samples.first().distanceM)).coerceAtLeast(0.0) }
        val up = inWindow.sumOf { s -> RouteMath.ascent(s.map { it.point }) ?: 0.0 }.roundToInt()
        val down = inWindow.sumOf { s -> RouteMath.ascent(s.map { it.point }.asReversed()) ?: 0.0 }.roundToInt()
        val partial = gapInWindow || covered < span * .9
        val values = listOfNotNull("+$up m".takeIf { up > 0 }, "−$down m".takeIf { down > 0 }).joinToString(" · ")
        val known = "relief connu sur ${(covered / span * 100).roundToInt()} % de cette partie"
        return when {
            !partial -> "$label : ${values.ifEmpty { "sans dénivelé notable" }}."
            values.isEmpty() -> "$label : $known, sans dénivelé notable sur ce qui est connu."
            else -> "$label : au moins $values, $known."
        }
    }
}
