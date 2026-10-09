package com.programmesport.safety

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.TravelMode

/**
 * Confiance par segment (contrat docs/contracts/ROUTE-SAFETY-V2.md).
 *
 * Une géométrie valide ne dit RIEN de la praticabilité. Chaque segment reçoit un verdict fondé
 * uniquement sur les données réellement présentes (type de voie, accès, revêtement, échelles de
 * difficulté, pente, gué, barrière, signalement de la personne) et chaque verdict porte ses raisons
 * et leur source. Aucun verdict n'est une garantie de sécurité ; « données insuffisantes » est
 * préféré à une fausse certitude.
 */
enum class SegmentVerdict(val labelFr: String, val severity: Int) {
    LIKELY_SUITABLE("Probablement adapté au mode choisi", 0),
    INSUFFICIENT_DATA("Incertain : données insuffisantes", 1),
    ATYPICAL_OR_DIFFICULT("Atypique ou techniquement difficile", 2),
    INCOMPATIBLE("Incompatible avec le mode choisi", 3),
    RESTRICTED("Interdit ou restreint selon la source", 4),
}

/** Axe indépendant : la géométrie seule (continuité, raccords), jamais confondue avec la praticabilité. */
enum class GeometryStatus(val labelFr: String) {
    VALID("Géométriquement valide"),
    UNPROVEN_JUNCTION("Raccord non prouvé entre deux tronçons"),
    INVALID("Géométrie invalide"),
}

enum class EvidenceSource(val labelFr: String) {
    IGN("IGN · BD TOPO (itinéraire)"),
    OSM("OpenStreetMap (via BRouter)"),
    WORK_TERRAIN("Résumé de terrain de l'itinéraire"),
    OFFLINE_MAP("Carte hors ligne IGN (tronçon voisin)"),
    ELEVATION("Relief"),
    USER("Votre signalement"),
    GEOMETRY("Géométrie"),
}

/** Mode évalué : déplacement + intention (course sur route ou trail ; vélo route ou randonnée). */
data class SafetyMode(val travel: TravelMode, val run: RunMode = RunMode.EASY) {
    /** « pour la marche », « pour le vélo de route »… */
    val forFr: String get() = when (travel) {
        TravelMode.BIKE -> "pour le $labelFr"
        else -> "pour la $labelFr"
    }

    val labelFr: String get() = when (travel) {
        TravelMode.WALK -> "marche"
        TravelMode.RUN -> if (run == RunMode.TRAIL) "course (trail)" else if (run == RunMode.ROAD) "course sur route" else "course"
        TravelMode.BIKE -> if (run == RunMode.ROAD) "vélo de route" else "vélo"
    }
}

/**
 * Une raison explicable. `impact` = le verdict qu'elle soutient (`null` : simple note).
 * `positive` = elle établit un type de voie compatible (sans elle, un segment reste « données insuffisantes »).
 */
data class Reason(
    val code: String,
    val textFr: String,
    val source: EvidenceSource,
    val impact: SegmentVerdict?,
    val positive: Boolean = false,
)

/** Données d'une source sur un intervalle de l'itinéraire (mètres depuis le départ). */
data class SegmentEvidence(
    val fromM: Double,
    val toM: Double,
    val source: EvidenceSource,
    /** Attributs bruts, clés normalisées (OSM : `highway`, `surface`… ; IGN : `nature`, `acces_pieton`…). */
    val tags: Map<String, String>,
)

data class SlopeStats(val maxGradePct: Double, val meanAbsGradePct: Double, val sampleSpacingM: Double)

data class SegmentAssessment(
    val fromM: Double,
    val toM: Double,
    val verdict: SegmentVerdict,
    val reasons: List<Reason>,
    val slope: SlopeStats?,
    val sources: Set<EvidenceSource>,
) {
    val lengthM: Double get() = toM - fromM
}

data class RouteAssessment(
    val mode: SafetyMode,
    val geometry: GeometryStatus,
    val junctionGapsM: List<Double>,
    val segments: List<SegmentAssessment>,
    /** Part de la longueur couverte par au moins une source d'attributs de voie. */
    val coverage: Double,
    /** Vrai si les données ont pu être PLACÉES le long du tracé ; sinon seul un résumé global est sûr. */
    val positional: Boolean,
    val lengthByVerdict: Map<SegmentVerdict, Double>,
    val summaryFr: List<String>,
) {
    val worst: SegmentVerdict get() = segments.maxByOrNull { it.verdict.severity }?.verdict ?: SegmentVerdict.INSUFFICIENT_DATA

    companion object {
        const val DISCLAIMER_FR = "Indication fondée sur les données disponibles, pas une garantie de sécurité : " +
            "l'état réel (météo, neige, travaux, fermeture, crue) peut différer."
    }
}

/** Ce qu'une personne peut signaler sur un passage (mécanisme futur ; stockage local seulement). */
enum class FeedbackKind(val labelFr: String, val impact: SegmentVerdict?) {
    CLOSED("Fermé ou barré", SegmentVerdict.RESTRICTED),
    PRIVATE("Privé ou accès interdit", SegmentVerdict.RESTRICTED),
    NOT_PASSABLE("Impraticable", SegmentVerdict.INCOMPATIBLE),
    DANGEROUS("Dangereux", SegmentVerdict.ATYPICAL_OR_DIFFICULT),
    HARDER_THAN_SHOWN("Plus difficile qu'indiqué", SegmentVerdict.ATYPICAL_OR_DIFFICULT),
    EASIER_THAN_SHOWN("Plus facile qu'indiqué", null),
    PASSED_OK("Parcouru sans difficulté", null),
}

/**
 * Signalement d'un passage : sa géométrie (quelques points), le mode, la date de l'observation
 * fournie par l'appelant (aucune horloge lue ici). Données de localisation personnelles : jamais
 * envoyées sur le réseau, jamais dans un journal.
 */
data class SegmentFeedback(
    val id: String,
    val geometry: List<GeoPoint>,
    val kind: FeedbackKind,
    val travel: TravelMode?,
    val observedAtMillis: Long,
    val noteFr: String? = null,
) {
    init {
        require(geometry.size >= 2 && geometry.all { it.valid() }) { "Un signalement couvre au moins deux points valides" }
        require(noteFr == null || noteFr.length <= 280)
    }

    override fun toString() = "SegmentFeedback($id, $kind, position masquée)"
}

/** Stockage des signalements : à la charge de Work (chiffré comme le reste). Interface seulement. */
interface FeedbackStore {
    fun all(): List<SegmentFeedback>
    fun add(feedback: SegmentFeedback)
    fun remove(id: String)
}

class InMemoryFeedbackStore : FeedbackStore {
    private val items = linkedMapOf<String, SegmentFeedback>()
    override fun all() = items.values.toList()
    override fun add(feedback: SegmentFeedback) { items[feedback.id] = feedback }
    override fun remove(id: String) { items.remove(id) }
}
