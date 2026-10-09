package com.programmesport.media

import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.MuscleRole
import kotlinx.serialization.json.Json

/** Usage d'affichage : il oriente le rôle de média recherché. */
enum class MediaPurpose(val roles: List<MediaRole>) {
    CARD_THUMBNAIL(listOf(MediaRole.THUMBNAIL, MediaRole.HERO, MediaRole.START_POSTURE)),
    DETAIL_HERO(listOf(MediaRole.HERO, MediaRole.MOVEMENT, MediaRole.START_POSTURE)),
    STEP_BY_STEP(listOf(MediaRole.START_POSTURE, MediaRole.MOVEMENT, MediaRole.END_POSTURE, MediaRole.SETUP)),
    LOOP_PREVIEW(listOf(MediaRole.MOVEMENT, MediaRole.HERO)),
    ERRORS(listOf(MediaRole.COMMON_ERROR)),
    MUSCLES(listOf(MediaRole.MUSCLES)),
}

enum class Connectivity { OFFLINE, METERED, UNMETERED }

data class MediaRequest(
    val exerciseId: String,
    val purpose: MediaPurpose,
    /** Largeur d'affichage en pixels physiques (dp × densité). */
    val targetWidthPx: Int,
    val darkTheme: Boolean,
    val reducedMotion: Boolean,
    val connectivity: Connectivity = Connectivity.OFFLINE,
    /** Accord explicite pour un paquet téléchargeable ; faux par défaut (local d'abord). */
    val allowDownload: Boolean = false,
    /** Médias déjà présents dans le cache local (identifiants), utilisables hors ligne. */
    val cachedAssetIds: Set<String> = emptySet(),
)

/** Ce que Work affiche. Chaque cas porte un texte alternatif et, s'il le faut, l'attribution. */
sealed interface ResolvedMedia {
    val altFr: String
    val attributionFr: String?

    data class Asset(
        val asset: MediaAsset,
        val rendition: MediaRendition,
        /** Non nul : le média montre une variante déclarée ; le libellé doit le dire. */
        val variantNoticeFr: String?,
        override val altFr: String,
        override val attributionFr: String?,
    ) : ResolvedMedia

    /** Séquence de postures à dessiner depuis les poses de Work (`media-v2/posed-figure`). */
    data class PoseStoryboard(val exerciseId: String, override val altFr: String) : ResolvedMedia {
        override val attributionFr: String? = null
    }

    /** Carte musculaire générée par ANATOMY-V2 (face et/ou dos selon les muscles). */
    data class MuscleMap(val exerciseId: String, val views: List<BodyView>, override val altFr: String) : ResolvedMedia {
        override val attributionFr: String? = null
    }

    /** Dernier repli : la fiche se lit sans image. Jamais une case vide ou cassée. */
    data class TextOnly(val reason: String, override val altFr: String) : ResolvedMedia {
        override val attributionFr: String? = null
    }
}

enum class FallbackReason(val labelFr: String) {
    NO_ASSET("aucun média pour cet usage"),
    INVALID_ASSET("média invalide"),
    LICENSE_REQUIRES_DECISION("licence en attente de décision"),
    OFFLINE("hors ligne"),
    DOWNLOAD_NOT_ALLOWED("téléchargement non autorisé"),
    REDUCED_MOTION("animations réduites, sans image fixe"),
    NO_POSES("pas de poses pour cet exercice"),
    NO_ANATOMY("anatomie inconnue pour cet exercice"),
}

data class MediaResolution(val media: ResolvedMedia, val refused: List<Pair<String, FallbackReason>>)

/**
 * Index et résolution. Ordre : média exact → média d'une variante déclarée → séquence de poses
 * (si Work en a pour l'exercice) → carte musculaire → texte seul. Aucune ressemblance calculée
 * ne déclenche de substitution d'image.
 */
class MediaCatalog(
    val manifest: MediaManifest,
    private val anatomy: AnatomyV2,
    /** Exercices pour lesquels Work fournit des poses (clés de ses storyboards). */
    private val poseExerciseIds: Set<String>,
    catalogueIds: Set<String>,
    bytesOf: (MediaLocation.Bundled) -> ByteArray? = { null },
) {
    val issues: List<MediaIssue> = MediaValidator(anatomy.taxonomy, catalogueIds).validate(manifest, bytesOf)
    private val invalid: Set<String> = issues.filter { it.severity == IssueSeverity.ERROR }.map { it.assetId }.toSet()
    private val byId = manifest.assets.associateBy { it.id }
    private val byExercise: Map<String, List<MediaAsset>> = manifest.assets.flatMap { a -> a.exerciseIds.map { it to a } }.groupBy({ it.first }, { it.second })
    private val byVariant: Map<String, List<MediaAsset>> = manifest.assets.filter { it.variantOf != null }.groupBy { it.variantOf!! }

    fun assetsFor(exerciseId: String): List<MediaAsset> = byExercise[exerciseId].orEmpty()

    fun resolve(request: MediaRequest, exerciseNameFr: String): MediaResolution {
        val refused = mutableListOf<Pair<String, FallbackReason>>()
        val exact = assetsFor(request.exerciseId)
        val variants = byVariant[request.exerciseId].orEmpty()
        for (role in request.purpose.roles) {
            for ((pool, variant) in listOf(exact to false, variants to true)) {
                for (asset in pool.filter { it.role == role }) {
                    val picked = pick(asset, request, refused) ?: continue
                    val notice = if (variant) "Illustration d'une variante proche, déclarée comme telle" else null
                    val attribution = when (LicensePolicy.verdict(asset.license, manifest.ownerApprovedLicenses)) {
                        LicenseVerdict.ACCEPTED_WITH_ATTRIBUTION -> asset.license.attribution
                        else -> null
                    }
                    return MediaResolution(ResolvedMedia.Asset(picked.first, picked.second, notice, picked.first.accessibility.altFr, attribution), refused)
                }
            }
        }
        if (exact.isEmpty() && variants.isEmpty()) refused += request.exerciseId to FallbackReason.NO_ASSET
        if (request.purpose != MediaPurpose.MUSCLES && request.purpose != MediaPurpose.ERRORS) {
            if (request.exerciseId in poseExerciseIds)
                return MediaResolution(ResolvedMedia.PoseStoryboard(request.exerciseId, "$exerciseNameFr : postures de départ et d'arrivée"), refused)
            refused += request.exerciseId to FallbackReason.NO_POSES
        }
        val ea = anatomy.exercises[request.exerciseId]
        if (ea != null) {
            val views = BodyView.entries.filter { v ->
                ea.muscles.filterValues { it == MuscleRole.PRIMARY }.keys.any { anatomy.highlighter.shapesFor(anatomy.geometry[v], it).first.isNotEmpty() }
            }.ifEmpty { listOf(BodyView.ANTERIOR) }
            val names = ea.withRole(MuscleRole.PRIMARY).joinToString(", ") { anatomy.taxonomy[it].let { s -> s.commonFr ?: s.labelFr }.lowercase() }
            return MediaResolution(ResolvedMedia.MuscleMap(request.exerciseId, views, "$exerciseNameFr : muscles principaux — $names"), refused)
        }
        refused += request.exerciseId to FallbackReason.NO_ANATOMY
        return MediaResolution(ResolvedMedia.TextOnly("Pas d'illustration disponible", "$exerciseNameFr : consignes écrites ci-dessous"), refused)
    }

    private fun pick(asset: MediaAsset, request: MediaRequest, refused: MutableList<Pair<String, FallbackReason>>): Pair<MediaAsset, MediaRendition>? {
        if (asset.id in invalid) {
            val reason = if (issues.any { it.assetId == asset.id && it.code == "LICENSE_REQUIRES_DECISION" }) FallbackReason.LICENSE_REQUIRES_DECISION else FallbackReason.INVALID_ASSET
            refused += asset.id to reason
            return null
        }
        // Réduction des animations : on bascule sur l'image fixe déclarée.
        val target = if (asset.animated && request.reducedMotion) {
            val still = asset.stillFallbackId?.let { byId[it] }?.takeIf { it.id !in invalid && !it.animated }
            if (still == null) { refused += asset.id to FallbackReason.REDUCED_MOTION; return null }
            still
        } else asset
        val usable = target.renditions.filter { r ->
            when (val loc = r.location) {
                is MediaLocation.Bundled, is MediaLocation.Generated -> true
                is MediaLocation.Downloadable -> when {
                    target.id in request.cachedAssetIds -> true
                    request.connectivity == Connectivity.OFFLINE -> { refused += target.id to FallbackReason.OFFLINE; false }
                    !request.allowDownload -> { refused += target.id to FallbackReason.DOWNLOAD_NOT_ALLOWED; false }
                    else -> loc.url.startsWith("https://")
                }
            }
        }
        val themed = usable.filter { it.theme == (if (request.darkTheme) ThemeVariant.DARK else ThemeVariant.LIGHT) }
            .ifEmpty { usable.filter { it.theme == ThemeVariant.ANY } }
        if (themed.isEmpty()) return null
        // Le vectoriel couvre toute largeur ; sinon le plus léger qui couvre la cible, à défaut le plus grand.
        val rendition = themed.firstOrNull { it.format.vector }
            ?: themed.filter { (it.widthPx ?: 0) >= request.targetWidthPx }.minByOrNull { it.bytes ?: Long.MAX_VALUE }
            ?: themed.maxBy { it.widthPx ?: 0 }
        return target to rendition
    }

    companion object {
        const val RESOURCE = "/media/exercise-media-v2.json"
        val json = Json { ignoreUnknownKeys = false; classDiscriminator = "type"; encodeDefaults = false }

        fun parseManifest(text: String): MediaManifest = json.decodeFromString(MediaManifest.serializer(), text)

        fun bundledManifest(): MediaManifest =
            parseManifest(checkNotNull(MediaCatalog::class.java.getResourceAsStream(RESOURCE)) { "Manifeste $RESOURCE absent" }.bufferedReader().use { it.readText() })
    }
}
