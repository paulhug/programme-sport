package com.programmesport.anatomy

/**
 * Types du moteur anatomique V2 (contrat docs/contracts/ANATOMY-V2.md).
 *
 * Le moteur décrit le corps — où sont les structures, de quel côté, dans quelle vue — jamais ce
 * qui leur arrive. Aucune fonction de ce paquet ne nomme une cause ni ne pose un diagnostic.
 */

/** Version de la taxonomie publiée. Un identifiant publié n'est jamais renommé ni réutilisé. */
const val ANATOMY_TAXONOMY_VERSION = "2.0.0"

enum class StructureKind(val prefix: String, val labelFr: String) {
    REGION("region", "Zone"),
    MUSCLE("muscle", "Muscle"),
    JOINT("joint", "Articulation"),
    TISSUE("tissue", "Tendon, fascia, os ou nerf"),
}

/**
 * Identifiant stable « genre:clé » (`muscle:gluteus_medius`). La clé est en minuscules ASCII,
 * chiffres et soulignés ; le genre est lisible dans l'identifiant pour qu'une valeur stockée
 * reste interprétable sans la taxonomie.
 */
@JvmInline
value class StructureId(val value: String) {
    init {
        require(PATTERN.matches(value)) { "Identifiant anatomique invalide : $value" }
    }

    val kind: StructureKind get() = StructureKind.entries.first { value.startsWith(it.prefix + ":") }
    val key: String get() = value.substringAfter(':')

    override fun toString() = value

    companion object {
        val PATTERN = Regex("^(region|muscle|joint|tissue):[a-z][a-z0-9_]{1,47}$")
        fun region(key: String) = StructureId("region:$key")
        fun muscle(key: String) = StructureId("muscle:$key")
        fun joint(key: String) = StructureId("joint:$key")
        fun tissue(key: String) = StructureId("tissue:$key")
    }
}

enum class TissueKind(val labelFr: String) {
    TENDON("Tendon"),
    LIGAMENT("Ligament"),
    FASCIA("Fascia"),
    BONE("Os"),
    NERVE("Nerf"),
}

/** Une structure est soit paire (gauche/droite), soit médiane. */
enum class Laterality { PAIRED, MIDLINE }

/** Côtés de LA PERSONNE, jamais de l'écran. Le miroir écran est l'affaire de [BodyView]. */
enum class BodySide(val code: String, val labelFr: String) {
    LEFT("L", "gauche"),
    RIGHT("R", "droit"),
    MIDLINE("M", "médian");

    companion object {
        fun fromCode(code: String): BodySide? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Vue de la figure. En vue de face, la droite de la personne est à GAUCHE de l'écran ; en vue de
 * dos, elle est à droite. C'est la convention de l'écran actuel de Work (« Votre droite » à gauche
 * en vue avant), conservée.
 */
enum class BodyView(val code: String, val labelFr: String) {
    ANTERIOR("anterior", "Face"),
    POSTERIOR("posterior", "Dos");

    /** Le côté de la personne affiché sur la moitié GAUCHE de l'écran. */
    val screenLeftSide: BodySide get() = if (this == ANTERIOR) BodySide.RIGHT else BodySide.LEFT

    companion object {
        fun fromCode(code: String): BodyView? = entries.firstOrNull { it.code == code }
    }
}

/** SUPERFICIAL : dessinée sur la figure. DEEP : sélectionnable par liste, surlignée via la forme qui la recouvre. */
enum class Depth { SUPERFICIAL, DEEP }

/** Grandes familles de lecture, pour les listes accessibles et les regroupements. */
enum class BodyArea(val labelFr: String) {
    HEAD_NECK("Tête et cou"),
    TRUNK("Tronc"),
    UPPER_LIMB("Membre supérieur"),
    LOWER_LIMB("Membre inférieur"),
}

/** Niveau d'une région : BROAD (« Cuisse ») ou FINE (« Arrière de cuisse »). */
enum class RegionLevel { BROAD, FINE }

data class AnatomyStructure(
    val id: StructureId,
    /** Libellé au singulier, sans côté : « Moyen fessier ». */
    val labelFr: String,
    /** Libellé courant pour une personne non spécialiste, si différent : « Fessier sur le côté de la hanche ». */
    val commonFr: String? = null,
    val laterality: Laterality,
    val area: BodyArea,
    /**
     * Pour une région : sa région parente (FINE → BROAD), nulle au niveau BROAD.
     * Pour une autre structure : la région FINE (ou BROAD) qui la contient principalement.
     */
    val region: StructureId,
    val regionLevel: RegionLevel? = null,
    /** Pour un muscle partie d'un groupe (`muscle:vastus_lateralis` → `muscle:quadriceps`). */
    val group: StructureId? = null,
    /** Vues où la structure est dessinée et sélectionnable sur la figure ; vide = liste seulement. */
    val views: Set<BodyView> = emptySet(),
    val depth: Depth = Depth.SUPERFICIAL,
    val tissueKind: TissueKind? = null,
    /** Synonymes français (minuscules, sans article) pour le lexique. */
    val synonymsFr: List<String> = emptyList(),
    /**
     * Zone de `BodyLocation` (legacy) qui la représente le mieux. Le pont s'en sert pour garder
     * les restrictions d'exercice existantes exactes.
     */
    val legacyZone: String,
    /** Identifiant remplacé par celui-ci, pour lire une ancienne valeur stockée (jamais de renommage silencieux). */
    val replaces: List<String> = emptyList(),
) {
    val kind: StructureKind get() = id.kind
    val paired: Boolean get() = laterality == Laterality.PAIRED
}

/**
 * Un endroit précis du corps : une structure ET un côté. Encodage stable `muscle:soleus@L`.
 * Le constructeur refuse un côté incompatible avec la latéralité de la structure.
 */
data class BodySite(val structure: StructureId, val side: BodySide) {
    fun encode(): String = "${structure.value}@${side.code}"

    override fun toString(): String = encode()

    companion object {
        fun decode(token: String): BodySite? {
            val at = token.lastIndexOf('@')
            if (at <= 0) return null
            val id = token.substring(0, at).takeIf { StructureId.PATTERN.matches(it) } ?: return null
            val side = BodySide.fromCode(token.substring(at + 1)) ?: return null
            return BodySite(StructureId(id), side)
        }
    }
}

/** Ce qui est ressenti, distinct de l'endroit où c'est ressenti. */
enum class SymptomKind(val labelFr: String) {
    PAIN("Douleur"),
    TIGHTNESS("Tension"),
    STIFFNESS("Raideur"),
    CRAMP("Crampe"),
    SWELLING("Gonflement"),
    BRUISING("Hématome"),
    NUMBNESS_TINGLING("Engourdissement ou fourmillements"),
    WEAKNESS("Faiblesse"),
    INSTABILITY("Sensation d'instabilité"),
}

enum class SymptomTiming(val labelFr: String) {
    DURING_EFFORT("pendant l'effort"),
    AFTER_EFFORT("après l'effort"),
    AT_REST("au repos"),
    AT_NIGHT("la nuit"),
    ON_WAKING("au réveil"),
    CONSTANT("en permanence"),
}

/**
 * Un symptôme déclaré par la personne à un ou plusieurs endroits. Donnée de santé : jamais dans
 * un journal de production ([toString] neutralisé).
 */
data class SymptomReport(
    val id: String,
    val sites: AnatomySelection,
    val kind: SymptomKind,
    /** 0–10 déclaré, null si non renseigné (jamais 0 par défaut). */
    val intensity: Int?,
    val timing: Set<SymptomTiming> = emptySet(),
    val at: Long,
    val resolvedAt: Long? = null,
) {
    init {
        require(id.isNotBlank())
        require(intensity == null || intensity in 0..10)
        require(resolvedAt == null || resolvedAt >= at)
    }

    override fun toString() = "SymptomReport(REDACTED)"
}
