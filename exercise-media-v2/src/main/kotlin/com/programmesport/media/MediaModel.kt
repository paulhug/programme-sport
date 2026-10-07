package com.programmesport.media

import com.programmesport.anatomy.StructureId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Schéma de métadonnées média V2 (contrat docs/contracts/EXERCISE-MEDIA-V2.md).
 *
 * Un `MediaAsset` est un média LOGIQUE (« posture de départ du squat, vue de profil ») ; ses
 * `renditions` sont les fichiers concrets (tailles, formats, thèmes). Work affiche ce que rend le
 * résolveur sans jamais connaître la source.
 */
const val MEDIA_SCHEMA = 1

@Serializable
enum class MediaKind(val labelFr: String) {
    VECTOR_ILLUSTRATION("Illustration vectorielle"),
    RASTER_IMAGE("Image"),
    ANIMATION("Animation"),
    VIDEO("Vidéo"),
    STORYBOARD("Séquence de postures"),
    MUSCLE_MAP("Carte des muscles"),
}

@Serializable
enum class MediaRole(val labelFr: String) {
    HERO("Illustration principale"),
    THUMBNAIL("Vignette"),
    START_POSTURE("Posture de départ"),
    END_POSTURE("Posture d'arrivée"),
    MOVEMENT("Mouvement"),
    KEY_POINT("Point clé"),
    COMMON_ERROR("Erreur fréquente"),
    SETUP("Installation"),
    MUSCLES("Muscles sollicités"),
}

@Serializable
enum class MediaFormat(val mime: String, val animated: Boolean, val vector: Boolean, val video: Boolean) {
    SVG("image/svg+xml", false, true, false),
    ANDROID_VECTOR("application/vnd.android.vector+xml", false, true, false),
    WEBP("image/webp", false, false, false),
    AVIF("image/avif", false, false, false),
    PNG("image/png", false, false, false),
    JPEG("image/jpeg", false, false, false),
    ANIMATED_WEBP("image/webp", true, false, false),
    LOTTIE_JSON("application/json", true, true, false),
    MP4_H264("video/mp4", true, false, true),
    WEBM_VP9("video/webm", true, false, true),
}

@Serializable
enum class CameraView(val labelFr: String) {
    SIDE("Vue de profil"),
    FRONT("Vue de face"),
    BACK("Vue de dos"),
    THREE_QUARTER("Vue de trois-quarts"),
    TOP("Vue de dessus"),
}

@Serializable
enum class ThemeVariant { ANY, LIGHT, DARK }

/** Où se trouvent les octets. Le module ne télécharge jamais rien lui-même. */
@Serializable
sealed interface MediaLocation {
    /** Fichier embarqué dans l'application (assets ou ressources). */
    @Serializable @SerialName("bundled")
    data class Bundled(val path: String) : MediaLocation

    /** Fabriqué à l'exécution par un générateur du projet (carte musculaire, figure posée). */
    @Serializable @SerialName("generated")
    data class Generated(val generator: String) : MediaLocation

    /** Paquet téléchargeable vérifié par empreinte ; inéligible sans accord explicite (`allowDownload`). */
    @Serializable @SerialName("downloadable")
    data class Downloadable(val url: String, val packId: String) : MediaLocation
}

@Serializable
data class MediaRendition(
    val location: MediaLocation,
    val format: MediaFormat,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val bytes: Long? = null,
    val sha256: String? = null,
    val theme: ThemeVariant = ThemeVariant.ANY,
    val durationMs: Long? = null,
    val loops: Boolean = false,
    val hasAudio: Boolean = false,
)

/**
 * Licence déclarée. `spdx` suit les identifiants SPDX quand ils existent ; les créations du projet
 * utilisent `LicenseRef-ProgrammeSport-Original` ou `LicenseRef-ProgrammeSport-Generated`.
 */
@Serializable
data class MediaLicense(
    val spdx: String,
    val author: String? = null,
    val sourceUrl: String? = null,
    /** Texte d'attribution à afficher tel quel lorsque la licence l'exige. */
    val attribution: String? = null,
    /** Vrai si l'œuvre a été modifiée (exigence d'indication pour CC-BY). */
    val modified: Boolean = false,
)

@Serializable
enum class MediaOrigin { ORIGINAL, GENERATED, THIRD_PARTY }

@Serializable
data class MediaProvenance(
    val origin: MediaOrigin,
    val createdBy: String,
    /** Date ISO-8601 (jour). */
    val createdOn: String,
    val tool: String? = null,
    val notes: String? = null,
)

@Serializable
data class MediaAccessibility(
    /** Texte alternatif français : ce que montre le média, utile à qui ne le voit pas. */
    val altFr: String,
    val captionFr: String? = null,
    /** Transcription d'une vidéo parlée ; aucune piste audio n'est attendue par défaut. */
    val transcriptFr: String? = null,
    val decorative: Boolean = false,
)

/**
 * Relecture pédagogique d'un média. Une illustration synthétique n'est jamais « validée » par sa
 * seule production : elle le devient quand une personne qualifiée l'a relue (nom et date).
 */
@Serializable
enum class PedagogicalReview(val labelFr: String) {
    NOT_REVIEWED("Illustration synthétique, non relue"),
    /** Les poses sources présentent des incohérences mesurées (proportions, contacts) : à reprendre. */
    POSES_TO_REWORK("Poses sources à reprendre"),
    APPROVED("Relue et approuvée"),
}

@Serializable
data class MediaAsset(
    val id: String,
    val exerciseIds: Set<String>,
    /** Exercice dont ce média montre EXPLICITEMENT une variante acceptable (déclaré, jamais déduit). */
    val variantOf: String? = null,
    val kind: MediaKind,
    val role: MediaRole,
    val view: CameraView,
    val renditions: List<MediaRendition>,
    /** Pour un média animé : l'image fixe utilisée en réduction des animations. */
    val stillFallbackId: String? = null,
    /** Structures anatomiques mises en évidence par le média (ANATOMY-V2). */
    val anatomyOverlay: Set<String> = emptySet(),
    val license: MediaLicense,
    val provenance: MediaProvenance,
    val accessibility: MediaAccessibility,
    val version: String = "1.0.0",
    val review: PedagogicalReview = PedagogicalReview.NOT_REVIEWED,
    /** Qui a relu et quand (« Prénom N., AAAA-MM-JJ ») : obligatoire si `review == APPROVED`. */
    val reviewedBy: String? = null,
) {
    val animated: Boolean get() = kind == MediaKind.ANIMATION || kind == MediaKind.VIDEO || renditions.any { it.format.animated }
    fun overlayIds(): List<StructureId?> = anatomyOverlay.map { runCatching { StructureId(it) }.getOrNull() }
}

@Serializable
data class MediaManifest(
    val schema: Int = MEDIA_SCHEMA,
    val version: String,
    /** Décisions de licence prises par le propriétaire (identifiants SPDX acceptés explicitement). */
    val ownerApprovedLicenses: Set<String> = emptySet(),
    val assets: List<MediaAsset>,
)
