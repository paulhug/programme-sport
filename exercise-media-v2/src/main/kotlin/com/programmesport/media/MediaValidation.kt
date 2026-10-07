package com.programmesport.media

import com.programmesport.anatomy.AnatomyTaxonomy
import java.security.MessageDigest

enum class LicenseVerdict(val eligible: Boolean, val labelFr: String) {
    ACCEPTED(true, "Licence acceptée"),
    ACCEPTED_WITH_ATTRIBUTION(true, "Licence acceptée, attribution affichée"),
    OWNER_DECISION_REQUIRED(false, "Décision du propriétaire requise"),
    REJECTED(false, "Licence refusée"),
}

/**
 * Politique de licence (loi VII, cas 8 : pas de nouvelle condition externe sans accord).
 *
 * - créations du projet, générations du projet, CC0, domaine public : acceptées ;
 * - CC-BY 4.0 / CC-BY-SA 4.0 : acceptées si auteur, source et attribution sont renseignés ;
 * - tout le reste (NC, ND, propriétaire, inconnu) : décision du propriétaire, consignée dans
 *   `MediaManifest.ownerApprovedLicenses` ; d'ici là le média est inéligible.
 */
object LicensePolicy {
    const val ORIGINAL = "LicenseRef-ProgrammeSport-Original"
    const val GENERATED = "LicenseRef-ProgrammeSport-Generated"
    private val free = setOf(ORIGINAL, GENERATED, "CC0-1.0", "LicenseRef-PublicDomain", "PDDL-1.0")
    private val attribution = setOf("CC-BY-4.0", "CC-BY-SA-4.0")

    fun verdict(license: MediaLicense, ownerApproved: Set<String> = emptySet()): LicenseVerdict {
        val id = license.spdx.trim()
        return when {
            id.isEmpty() -> LicenseVerdict.REJECTED
            id in free -> LicenseVerdict.ACCEPTED
            id in attribution ->
                if (license.author.isNullOrBlank() || license.sourceUrl.isNullOrBlank() || license.attribution.isNullOrBlank()) LicenseVerdict.REJECTED
                else LicenseVerdict.ACCEPTED_WITH_ATTRIBUTION
            id in ownerApproved -> if (license.attribution.isNullOrBlank()) LicenseVerdict.ACCEPTED else LicenseVerdict.ACCEPTED_WITH_ATTRIBUTION
            else -> LicenseVerdict.OWNER_DECISION_REQUIRED
        }
    }
}

/** Budgets de poids par rendu, pensés pour un téléphone (contrat §6). */
object MediaBudgets {
    const val VECTOR_BYTES = 96 * 1024L
    const val RASTER_BYTES = 350 * 1024L
    const val THUMBNAIL_BYTES = 60 * 1024L
    const val ANIMATION_BYTES = 512 * 1024L
    const val VIDEO_BYTES = 6L * 1024 * 1024
    const val VIDEO_MAX_MS = 20_000L
    const val RASTER_MIN_SHORT_SIDE = 480
    const val RASTER_MAX_LONG_SIDE = 2400

    fun maxBytes(role: MediaRole, format: MediaFormat): Long = when {
        role == MediaRole.THUMBNAIL -> THUMBNAIL_BYTES
        format.video -> VIDEO_BYTES
        format.animated -> ANIMATION_BYTES
        format.vector -> VECTOR_BYTES
        else -> RASTER_BYTES
    }
}

enum class IssueSeverity { ERROR, WARNING }

data class MediaIssue(val assetId: String, val severity: IssueSeverity, val code: String, val messageFr: String)

/**
 * Validation d'un manifeste et, si on les fournit, des octets de chaque rendu embarqué. Une erreur
 * rend le média inéligible ; un manifeste avec une erreur ne doit pas être embarqué.
 */
class MediaValidator(private val taxonomy: AnatomyTaxonomy, private val catalogueIds: Set<String>) {

    fun validate(manifest: MediaManifest, bytesOf: (MediaLocation.Bundled) -> ByteArray? = { null }): List<MediaIssue> {
        val issues = mutableListOf<MediaIssue>()
        if (manifest.schema != MEDIA_SCHEMA) issues += MediaIssue("*", IssueSeverity.ERROR, "SCHEMA", "Schéma de manifeste ${manifest.schema} inconnu")
        val ids = manifest.assets.groupBy { it.id }
        ids.filter { it.value.size > 1 }.keys.forEach { issues += MediaIssue(it, IssueSeverity.ERROR, "DUPLICATE_ID", "Identifiant de média en double") }
        val byId = manifest.assets.associateBy { it.id }
        manifest.assets.forEach { issues += validateAsset(it, byId, manifest.ownerApprovedLicenses, bytesOf) }
        return issues
    }

    fun validateAsset(
        asset: MediaAsset,
        byId: Map<String, MediaAsset> = emptyMap(),
        ownerApproved: Set<String> = emptySet(),
        bytesOf: (MediaLocation.Bundled) -> ByteArray? = { null },
    ): List<MediaIssue> {
        val out = mutableListOf<MediaIssue>()
        fun error(code: String, msg: String) { out += MediaIssue(asset.id, IssueSeverity.ERROR, code, msg) }
        fun warn(code: String, msg: String) { out += MediaIssue(asset.id, IssueSeverity.WARNING, code, msg) }

        if (!ID.matches(asset.id)) error("ID", "Identifiant attendu en minuscules, chiffres, « - », « _ » ou « . »")
        if (PLACEHOLDER.containsMatchIn(asset.id) || asset.renditions.any { r -> (r.location as? MediaLocation.Bundled)?.path?.let(PLACEHOLDER::containsMatchIn) == true })
            error("PLACEHOLDER", "Un média provisoire (placeholder, todo, dummy…) n'est jamais embarqué")
        if (asset.exerciseIds.isEmpty()) error("NO_EXERCISE", "Le média ne couvre aucun exercice")
        (asset.exerciseIds - catalogueIds).forEach { error("UNKNOWN_EXERCISE", "Exercice inconnu du catalogue : $it") }
        asset.variantOf?.let { v ->
            if (v !in catalogueIds) error("UNKNOWN_VARIANT", "Variante d'un exercice inconnu : $v")
            if (v in asset.exerciseIds) error("VARIANT_SELF", "Un média ne peut pas être la variante de son propre exercice")
        }
        if (asset.renditions.isEmpty()) error("NO_RENDITION", "Aucun rendu")
        when (LicensePolicy.verdict(asset.license, ownerApproved)) {
            LicenseVerdict.REJECTED -> error("LICENSE_REJECTED", "Licence absente ou attribution incomplète (${asset.license.spdx})")
            LicenseVerdict.OWNER_DECISION_REQUIRED -> error("LICENSE_REQUIRES_DECISION", "Licence ${asset.license.spdx} : décision du propriétaire requise")
            else -> Unit
        }
        if (asset.provenance.origin == MediaOrigin.THIRD_PARTY && asset.license.sourceUrl.isNullOrBlank())
            error("PROVENANCE", "Un média tiers indique sa source")
        if (!DATE.matches(asset.provenance.createdOn)) error("PROVENANCE_DATE", "Date de création attendue au format AAAA-MM-JJ")
        if (!asset.accessibility.decorative && asset.accessibility.altFr.trim().length < 12)
            error("ALT_TEXT", "Texte alternatif français manquant ou trop court")
        if (asset.animated) {
            val still = asset.stillFallbackId?.let { byId[it] }
            when {
                asset.stillFallbackId == null -> error("NO_STILL", "Un média animé déclare son image fixe (réduction des animations)")
                byId.isNotEmpty() && still == null -> error("STILL_MISSING", "Image fixe ${asset.stillFallbackId} introuvable")
                still != null && still.animated -> error("STILL_ANIMATED", "L'image fixe ne peut pas être animée")
            }
        }
        asset.overlayIds().forEachIndexed { i, id ->
            val raw = asset.anatomyOverlay.elementAt(i)
            if (id == null || taxonomy.resolveStored(id.value) == null) error("UNKNOWN_ANATOMY", "Structure anatomique inconnue : $raw")
        }
        if (asset.review == PedagogicalReview.APPROVED && asset.reviewedBy.isNullOrBlank())
            error("REVIEW_UNSIGNED", "Une relecture approuvée indique qui l'a faite et quand")
        if (asset.review == PedagogicalReview.POSES_TO_REWORK)
            warn("POSES_TO_REWORK", "Poses sources incohérentes : illustration à reprendre avant de servir d'illustration principale")
        asset.renditions.forEachIndexed { i, r -> out += validateRendition(asset, i, r, bytesOf) }
        if (asset.renditions.map { it.theme }.toSet().let { ThemeVariant.ANY !in it && !(ThemeVariant.LIGHT in it && ThemeVariant.DARK in it) })
            warn("THEME", "Ni rendu commun ni paire clair/sombre complète")
        return out
    }

    private fun validateRendition(asset: MediaAsset, index: Int, r: MediaRendition, bytesOf: (MediaLocation.Bundled) -> ByteArray?): List<MediaIssue> {
        val out = mutableListOf<MediaIssue>()
        val tag = "rendu $index"
        fun error(code: String, msg: String) { out += MediaIssue(asset.id, IssueSeverity.ERROR, code, "$tag : $msg") }
        val kindOk = when (asset.kind) {
            MediaKind.VECTOR_ILLUSTRATION -> r.format.vector && !r.format.animated
            MediaKind.RASTER_IMAGE -> !r.format.vector && !r.format.animated
            MediaKind.ANIMATION -> r.format.animated && !r.format.video
            MediaKind.VIDEO -> r.format.video
            MediaKind.STORYBOARD, MediaKind.MUSCLE_MAP -> r.format.vector
        }
        if (!kindOk) error("FORMAT_KIND", "format ${r.format} incompatible avec ${asset.kind}")
        if (r.hasAudio) error("AUDIO", "piste audio refusée par défaut (lecture silencieuse, pas de transcription requise)")
        if (r.format.video && (r.durationMs == null || r.durationMs > MediaBudgets.VIDEO_MAX_MS)) error("DURATION", "durée vidéo absente ou > ${MediaBudgets.VIDEO_MAX_MS / 1000} s")
        if (!r.format.vector) {
            val w = r.widthPx; val h = r.heightPx
            if (w == null || h == null) error("DIMENSIONS", "dimensions requises pour un rendu matriciel")
            else {
                if (minOf(w, h) < MediaBudgets.RASTER_MIN_SHORT_SIDE && asset.role != MediaRole.THUMBNAIL) error("TOO_SMALL", "petit côté ${minOf(w, h)} px < ${MediaBudgets.RASTER_MIN_SHORT_SIDE}")
                if (maxOf(w, h) > MediaBudgets.RASTER_MAX_LONG_SIDE) error("TOO_LARGE", "grand côté ${maxOf(w, h)} px > ${MediaBudgets.RASTER_MAX_LONG_SIDE}")
            }
        }
        when (val loc = r.location) {
            is MediaLocation.Bundled -> {
                if (r.sha256 == null || !SHA.matches(r.sha256)) error("SHA", "empreinte SHA-256 requise pour un fichier embarqué")
                if (r.bytes == null) error("BYTES", "taille requise")
                r.bytes?.let { if (it > MediaBudgets.maxBytes(asset.role, r.format)) error("BUDGET", "$it octets > budget ${MediaBudgets.maxBytes(asset.role, r.format)}") }
                bytesOf(loc)?.let { data -> out += validateBytes(asset, tag, r, data) }
            }
            is MediaLocation.Downloadable -> {
                if (!loc.url.startsWith("https://")) error("URL", "téléchargement HTTPS uniquement")
                if (r.sha256 == null || !SHA.matches(r.sha256)) error("SHA", "empreinte SHA-256 requise pour un téléchargement")
            }
            is MediaLocation.Generated -> if (loc.generator !in KNOWN_GENERATORS) error("GENERATOR", "générateur inconnu : ${loc.generator}")
        }
        return out
    }

    /** Contrôles sur les octets réels : empreinte, taille, signature du format, dimensions, sûreté SVG. */
    fun validateBytes(asset: MediaAsset, tag: String, r: MediaRendition, data: ByteArray): List<MediaIssue> {
        val out = mutableListOf<MediaIssue>()
        fun error(code: String, msg: String) { out += MediaIssue(asset.id, IssueSeverity.ERROR, code, "$tag : $msg") }
        val sha = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
        if (r.sha256 != null && sha != r.sha256) error("SHA_MISMATCH", "empreinte réelle différente de celle déclarée")
        if (r.bytes != null && r.bytes != data.size.toLong()) error("SIZE_MISMATCH", "taille réelle ${data.size} ≠ ${r.bytes}")
        val probe = MediaProbe.probe(data)
        val expected = when (r.format) {
            MediaFormat.SVG -> MediaProbe.Kind.SVG
            MediaFormat.ANDROID_VECTOR -> MediaProbe.Kind.ANDROID_VECTOR
            MediaFormat.WEBP, MediaFormat.ANIMATED_WEBP -> MediaProbe.Kind.WEBP
            MediaFormat.AVIF -> MediaProbe.Kind.AVIF
            MediaFormat.PNG -> MediaProbe.Kind.PNG
            MediaFormat.JPEG -> MediaProbe.Kind.JPEG
            MediaFormat.LOTTIE_JSON -> MediaProbe.Kind.JSON
            MediaFormat.MP4_H264 -> MediaProbe.Kind.MP4
            MediaFormat.WEBM_VP9 -> MediaProbe.Kind.WEBM
        }
        if (probe.kind != expected) error("SIGNATURE", "contenu ${probe.kind}, attendu $expected")
        probe.width?.let { w -> if (r.widthPx != null && w != r.widthPx) error("WIDTH_MISMATCH", "largeur réelle $w ≠ ${r.widthPx}") }
        probe.height?.let { h -> if (r.heightPx != null && h != r.heightPx) error("HEIGHT_MISMATCH", "hauteur réelle $h ≠ ${r.heightPx}") }
        if (probe.kind == MediaProbe.Kind.MP4 && probe.hasAudioTrack) error("AUDIO", "piste audio présente dans le fichier")
        if (probe.kind == MediaProbe.Kind.SVG || probe.kind == MediaProbe.Kind.ANDROID_VECTOR) {
            SvgSafety.problems(data.decodeToString()).forEach { error("UNSAFE_VECTOR", it) }
        }
        return out
    }

    companion object {
        val KNOWN_GENERATORS = setOf("anatomy-v2/muscle-map", "media-v2/posed-figure", "media-factory-v2")
        private val ID = Regex("^[a-z0-9][a-z0-9._-]{2,95}$")
        private val SHA = Regex("^[0-9a-f]{64}$")
        private val DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        private val PLACEHOLDER = Regex("(?i)(placeholder|todo|dummy|lorem|temp[-_.]|sample[-_.]|fixme)")
    }
}

/** Refuse ce qui transformerait une image vectorielle en programme ou en traceur réseau. */
object SvgSafety {
    private val rules = listOf(
        Regex("(?i)<script") to "élément <script>",
        Regex("(?i)\\son[a-z]+\\s*=") to "gestionnaire d'événement (on…=)",
        Regex("(?i)<foreignObject") to "élément <foreignObject>",
        Regex("(?i)(xlink:)?href\\s*=\\s*[\"'](?!#)") to "référence externe (href hors ancre locale)",
        Regex("(?i)url\\(\\s*['\"]?(https?:|data:|//)") to "ressource externe dans url()",
        Regex("(?i)<!ENTITY") to "entité XML",
        Regex("(?i)<iframe|<embed|<object") to "contenu embarqué",
        Regex("(?i)javascript:") to "URL javascript:",
    )

    fun problems(text: String): List<String> = rules.filter { it.first.containsMatchIn(text) }.map { it.second }
}

/** Lecture minimale des signatures de format et des dimensions, sans décodeur. */
object MediaProbe {
    enum class Kind { PNG, JPEG, WEBP, AVIF, SVG, ANDROID_VECTOR, JSON, MP4, WEBM, UNKNOWN }

    data class Result(val kind: Kind, val width: Int? = null, val height: Int? = null, val hasAudioTrack: Boolean = false)

    fun probe(d: ByteArray): Result {
        fun u8(i: Int) = d[i].toInt() and 0xff
        fun be16(i: Int) = (u8(i) shl 8) or u8(i + 1)
        fun be32(i: Int) = (u8(i) shl 24) or (u8(i + 1) shl 16) or (u8(i + 2) shl 8) or u8(i + 3)
        fun le16(i: Int) = u8(i) or (u8(i + 1) shl 8)
        fun le24(i: Int) = u8(i) or (u8(i + 1) shl 8) or (u8(i + 2) shl 16)
        fun ascii(i: Int, n: Int) = if (d.size >= i + n) String(d, i, n, Charsets.ISO_8859_1) else ""
        if (d.size >= 24 && u8(0) == 0x89 && ascii(1, 3) == "PNG") return Result(Kind.PNG, be32(16), be32(20))
        if (d.size >= 4 && u8(0) == 0xff && u8(1) == 0xd8) {
            var i = 2
            while (i + 9 < d.size) {
                if (u8(i) != 0xff) { i++; continue }
                val marker = u8(i + 1)
                if (marker in 0xc0..0xcf && marker !in setOf(0xc4, 0xc8, 0xcc)) return Result(Kind.JPEG, be16(i + 7), be16(i + 5))
                i += 2 + be16(i + 2)
            }
            return Result(Kind.JPEG)
        }
        if (ascii(0, 4) == "RIFF" && ascii(8, 4) == "WEBP") {
            return when (ascii(12, 4)) {
                "VP8 " -> Result(Kind.WEBP, le16(26) and 0x3fff, le16(28) and 0x3fff)
                "VP8L" -> { val b = be32(21).let { Integer.reverseBytes(it) }; Result(Kind.WEBP, (b and 0x3fff) + 1, ((b shr 14) and 0x3fff) + 1) }
                "VP8X" -> Result(Kind.WEBP, le24(24) + 1, le24(27) + 1)
                else -> Result(Kind.WEBP)
            }
        }
        if (ascii(4, 4) == "ftyp") {
            val brand = ascii(8, 4)
            if (brand == "avif" || brand == "avis") return Result(Kind.AVIF)
            return Result(Kind.MP4, hasAudioTrack = mp4HasAudio(d))
        }
        if (d.size >= 4 && u8(0) == 0x1a && u8(1) == 0x45 && u8(2) == 0xdf && u8(3) == 0xa3) return Result(Kind.WEBM)
        val head = d.decodeToString(0, minOf(d.size, 512)).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (head.startsWith("{")) return Result(Kind.JSON)
        if (head.startsWith("<")) {
            val text = d.decodeToString(0, minOf(d.size, 4096))
            if (Regex("<svg[\\s>]").containsMatchIn(text)) return Result(Kind.SVG)
            if (Regex("<vector[\\s>]").containsMatchIn(text)) return Result(Kind.ANDROID_VECTOR)
        }
        return Result(Kind.UNKNOWN)
    }

    /** Cherche une boîte `hdlr` de type `soun` dans l'arbre MP4 (moov/trak/mdia/hdlr). */
    private fun mp4HasAudio(d: ByteArray): Boolean {
        val needle = "hdlr".toByteArray()
        var i = 0
        while (i + 16 < d.size) {
            if (d[i] == needle[0] && d[i + 1] == needle[1] && d[i + 2] == needle[2] && d[i + 3] == needle[3]) {
                if (String(d, i + 12, 4, Charsets.ISO_8859_1) == "soun") return true
            }
            i++
        }
        return false
    }
}
