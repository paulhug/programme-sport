package com.programmesport.anatomy

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Atlas anatomique 2027 (contrat docs/contracts/ANATOMY-VISUAL-2027.md) : la même taxonomie et
 * les mêmes sites (`BodySite`) que figure-v2, avec une géométrie d'illustration — muscles au
 * galbe réel, sillons, fibres, tendons, repères osseux, structures profondes, articulations.
 *
 * Source : `tools/v2/anatomy/atlas2027.py` (création originale), ressource `atlas-2027.json`.
 */
enum class ArtNature {
    /** Peau ou zone sans muscle dessiné (tête, mains, pieds). */
    SKIN,
    MUSCLE,
    /** Tendon, aponévrose, bandelette. */
    TENDON,
    /** Repère osseux (rotule, épicondyles, bord du tibia). */
    BONE,
    /** Zone de sélection invisible au repos (avant du genou, coude, poignet, cheville). */
    ZONE,
    /** Structure profonde : dessinée en transparence, et seulement quand elle est concernée. */
    DEEP,
    /** Marqueur d'articulation (mode Articulations). */
    JOINT,
}

data class AtlasShape(
    /** Même identifiant que figure-v2 : « vue:structure@côté[#n] ». */
    val id: String,
    val view: BodyView,
    val site: BodySite,
    val layer: Int,
    /** Ordre de dessin : segment du corps puis couche. */
    val z: Int,
    val nature: ArtNature,
    /** Contour complet, pour le toucher. */
    val hit: VectorPath,
    /** Contour dessiné (resserré pour laisser voir le sillon entre deux muscles). */
    val art: VectorPath,
    /** Fibres (traits ouverts), ou `null`. */
    val fibers: VectorPath?,
    val box: Bounds,
)

/** Élément décoratif non sélectionnable (clavicule, olécrane, bandelette vue de dos). */
data class AtlasDecor(val z: Int, val nature: ArtNature, val art: VectorPath)

data class AtlasView(
    val view: BodyView,
    val viewBox: Bounds,
    val silhouette: VectorPath,
    /** Dans l'ordre de dessin. */
    val shapes: List<AtlasShape>,
    val decor: List<AtlasDecor>,
    val details: List<VectorPath>,
) {
    fun shapesOf(structure: StructureId) = shapes.filter { it.site.structure == structure }
}

/** Ce que l'on peut toucher selon le mode d'affichage. */
enum class AnatomyLayerMode(val labelFr: String) {
    BODY("Corps"),
    MUSCLES("Muscles"),
    JOINTS("Articulations"),
}

class AnatomyAtlas2027(val version: String, val provenance: String, val views: Map<BodyView, AtlasView>) {
    operator fun get(view: BodyView): AtlasView = views.getValue(view)

    /**
     * Géométrie au format du moteur V2 (toutes les formes) : `AnatomyHighlighter` et
     * `AnatomyHitTester` fonctionnent dessus sans changement.
     */
    fun geometry(): AnatomyGeometry = AnatomyGeometry(version, provenance, views.mapValues { (_, v) -> figure(v, v.shapes) })

    /**
     * Géométrie de TOUCHER pour un mode : les structures profondes ne captent jamais un toucher (on
     * ne choisit pas un muscle invisible) ; les marqueurs d'articulation seulement en mode Articulations,
     * où ils sont seuls cibles.
     */
    fun hitGeometry(mode: AnatomyLayerMode): AnatomyGeometry = AnatomyGeometry(version, provenance, views.mapValues { (_, v) ->
        figure(v, v.shapes.filter { s ->
            when (mode) {
                AnatomyLayerMode.JOINTS -> s.nature == ArtNature.JOINT
                else -> s.nature != ArtNature.DEEP && s.nature != ArtNature.JOINT
            }
        })
    })

    private fun figure(v: AtlasView, shapes: List<AtlasShape>) = BodyFigure(
        v.view, v.viewBox, v.silhouette, "nonzero",
        shapes.map { AnatomyShape(it.id, it.view, it.site, it.layer, it.hit) },
        v.details,
    )

    @Serializable
    private data class Wire(val schema: Int, val version: String, val provenance: String, val viewBox: List<Float>, val views: Map<String, WireView>)

    @Serializable
    private data class WireView(val silhouette: String, val shapes: List<WireShape>, val decor: List<WireDecor> = emptyList(), val details: List<String> = emptyList())

    @Serializable
    private data class WireShape(
        val structure: String, val side: String, val layer: Int, val z: Int, val nature: String,
        val d: String, val art: String, val fibers: String = "", val box: List<Float>,
    )

    @Serializable
    private data class WireDecor(val z: Int, val nature: String, val art: String)

    companion object {
        const val RESOURCE = "/anatomy/atlas-2027.json"
        private val json = Json { ignoreUnknownKeys = false }

        fun load(taxonomy: AnatomyTaxonomy): AnatomyAtlas2027 {
            val text = checkNotNull(AnatomyAtlas2027::class.java.getResourceAsStream(RESOURCE)) { "Ressource $RESOURCE absente" }
                .bufferedReader().use { it.readText() }
            return parse(text, taxonomy)
        }

        fun parse(text: String, taxonomy: AnatomyTaxonomy): AnatomyAtlas2027 {
            val wire = json.decodeFromString(Wire.serializer(), text)
            require(wire.schema == 2) { "Schéma d'atlas inconnu : ${wire.schema}" }
            require(wire.viewBox.size == 4)
            val box = Bounds(wire.viewBox[0], wire.viewBox[1], wire.viewBox[0] + wire.viewBox[2], wire.viewBox[1] + wire.viewBox[3])
            val views = wire.views.map { (code, v) ->
                val view = requireNotNull(BodyView.fromCode(code)) { "Vue inconnue : $code" }
                val counters = mutableMapOf<String, Int>()
                val shapes = v.shapes.map { s ->
                    val id = requireNotNull(taxonomy.resolveStored(s.structure)) { "Structure inconnue dans l'atlas : ${s.structure}" }
                    val side = requireNotNull(BodySide.fromCode(s.side)) { "Côté inconnu : ${s.side}" }
                    val site = BodySite(id, side)
                    AnatomySites.requireCompatible(taxonomy, site)
                    val base = "${view.code}:${site.encode()}"
                    val n = counters.merge(base, 1, Int::plus)!!
                    require(s.box.size == 4)
                    AtlasShape(
                        if (n == 1) base else "$base#$n", view, site, s.layer, s.z, nature(s.nature),
                        VectorPath.parse(s.d), VectorPath.parse(s.art), s.fibers.takeIf { it.isNotEmpty() }?.let(VectorPath::parse),
                        Bounds(s.box[0], s.box[1], s.box[2], s.box[3]),
                    )
                }
                require(shapes.zipWithNext().all { (a, b) -> a.z <= b.z }) { "Formes hors de l'ordre de dessin ($code)" }
                view to AtlasView(view, box, VectorPath.parse(v.silhouette), shapes,
                    v.decor.map { AtlasDecor(it.z, nature(it.nature), VectorPath.parse(it.art)) }, v.details.map(VectorPath::parse))
            }.toMap()
            require(views.keys == BodyView.entries.toSet()) { "Les vues face et dos sont obligatoires" }
            return AnatomyAtlas2027(wire.version, wire.provenance, views)
        }

        private fun nature(code: String) = requireNotNull(ArtNature.entries.firstOrNull { it.name.equals(code, ignoreCase = true) }) { "Nature inconnue : $code" }
    }
}
