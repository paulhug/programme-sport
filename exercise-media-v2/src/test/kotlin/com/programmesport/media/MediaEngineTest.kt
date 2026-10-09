package com.programmesport.media

import com.programmesport.ContentPack
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.BodyView
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaEngineTest {
    private val anatomy = AnatomyV2.default
    private val pack = ContentPack.load()
    private val ids = pack.exercises.map { it.id }.toSet()
    private val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10"><path d="M0 0 L10 10"/></svg>""".toByteArray()
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private fun asset(
        id: String, exercise: String = "squat", role: MediaRole = MediaRole.HERO, kind: MediaKind = MediaKind.VECTOR_ILLUSTRATION,
        renditions: List<MediaRendition> = listOf(MediaRendition(MediaLocation.Bundled("media/$id.svg"), MediaFormat.SVG, bytes = svg.size.toLong(), sha256 = sha(svg))),
        license: MediaLicense = MediaLicense(LicensePolicy.ORIGINAL), variantOf: String? = null, still: String? = null,
        origin: MediaOrigin = MediaOrigin.ORIGINAL, exercises: Set<String> = setOf(exercise),
    ) = MediaAsset(
        id, exercises, variantOf, kind, role, CameraView.SIDE, renditions, still, setOf("muscle:quadriceps"), license,
        MediaProvenance(origin, "Programme Sport", "2026-10-07"), MediaAccessibility("Squat vu de profil, bassin en arrière"),
    )

    private fun catalog(vararg assets: MediaAsset, poses: Set<String> = emptySet(), approved: Set<String> = emptySet()) =
        MediaCatalog(MediaManifest(version = "test", ownerApprovedLicenses = approved, assets = assets.toList()), anatomy, poses, ids) { if (it.path.endsWith(".svg")) svg else null }

    private fun request(exercise: String = "squat", purpose: MediaPurpose = MediaPurpose.DETAIL_HERO, dark: Boolean = false, reduced: Boolean = false,
                        connectivity: Connectivity = Connectivity.OFFLINE, allowDownload: Boolean = false, cached: Set<String> = emptySet(), width: Int = 720) =
        MediaRequest(exercise, purpose, width, dark, reduced, connectivity, allowDownload, cached)

    @Test
    fun `le manifeste embarque est valide et ne contient aucun media tiers`() {
        val manifest = MediaCatalog.bundledManifest()
        assertEquals(emptyList<MediaIssue>(), MediaValidator(anatomy.taxonomy, ids).validate(manifest))
        assertTrue(manifest.assets.none { it.provenance.origin == MediaOrigin.THIRD_PARTY })
    }

    @Test
    fun `politique de licence`() {
        assertEquals(LicenseVerdict.ACCEPTED, LicensePolicy.verdict(MediaLicense(LicensePolicy.ORIGINAL)))
        assertEquals(LicenseVerdict.ACCEPTED, LicensePolicy.verdict(MediaLicense("CC0-1.0")))
        assertEquals(LicenseVerdict.REJECTED, LicensePolicy.verdict(MediaLicense("CC-BY-4.0")))
        assertEquals(LicenseVerdict.ACCEPTED_WITH_ATTRIBUTION, LicensePolicy.verdict(MediaLicense("CC-BY-4.0", "A. Auteur", "https://example.org/x", "Illustration A. Auteur, CC BY 4.0")))
        assertEquals(LicenseVerdict.OWNER_DECISION_REQUIRED, LicensePolicy.verdict(MediaLicense("CC-BY-NC-4.0", "A", "https://e.org", "A")))
        assertEquals(LicenseVerdict.ACCEPTED_WITH_ATTRIBUTION, LicensePolicy.verdict(MediaLicense("CC-BY-NC-4.0", "A", "https://e.org", "A"), setOf("CC-BY-NC-4.0")))
        assertEquals(LicenseVerdict.REJECTED, LicensePolicy.verdict(MediaLicense(" ")))
    }

    @Test
    fun `validation - chaque defaut connu est nomme`() {
        val v = MediaValidator(anatomy.taxonomy, ids)
        fun codes(a: MediaAsset, bytes: ByteArray? = svg) = v.validateAsset(a, mapOf(a.id to a)) { bytes }.map { it.code }.toSet()
        assertEquals(emptySet<String>(), codes(asset("squat-hero")))
        assertTrue("PLACEHOLDER" in codes(asset("squat-placeholder")))
        assertTrue("UNKNOWN_EXERCISE" in codes(asset("x-hero", exercise = "inexistant")))
        assertTrue("LICENSE_REQUIRES_DECISION" in codes(asset("squat-nc", license = MediaLicense("CC-BY-NC-4.0", "A", "https://e.org", "A"), origin = MediaOrigin.THIRD_PARTY)))
        assertTrue("NO_STILL" in codes(asset("squat-loop", kind = MediaKind.ANIMATION, renditions = listOf(MediaRendition(MediaLocation.Bundled("m/l.json"), MediaFormat.LOTTIE_JSON, bytes = 10, sha256 = sha(svg))))))
        assertTrue("SHA_MISMATCH" in codes(asset("squat-hero"), "<svg>autre</svg>".toByteArray()))
        assertTrue("UNSAFE_VECTOR" in codes(asset("squat-hero"), """<svg><script>alert(1)</script></svg>""".toByteArray().also { }))
        assertTrue("UNSAFE_VECTOR" in codes(asset("squat-hero"), """<svg><image href="https://tracker.example/p.png"/></svg>""".toByteArray()))
        assertTrue("VARIANT_SELF" in codes(asset("squat-v", variantOf = "squat")))
        assertTrue("AUDIO" in codes(asset("squat-video", kind = MediaKind.VIDEO, still = "squat-hero",
            renditions = listOf(MediaRendition(MediaLocation.Bundled("m/v.mp4"), MediaFormat.MP4_H264, 720, 1280, 100, sha(svg), durationMs = 8000, hasAudio = true))), null))
        assertTrue("DIMENSIONS" in codes(asset("squat-photo", kind = MediaKind.RASTER_IMAGE, renditions = listOf(MediaRendition(MediaLocation.Bundled("m/p.webp"), MediaFormat.WEBP, bytes = 10, sha256 = sha(svg)))), null))
    }

    @Test
    fun `sondes de format - PNG, WebP, JPEG, MP4 avec piste son`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 0, 0, 0, 13, 'I'.code.toByte(), 'H'.code.toByte(), 'D'.code.toByte(), 'R'.code.toByte(), 0, 0, 2, 0, 0, 0, 1, 0x80.toByte())
        assertEquals(MediaProbe.Result(MediaProbe.Kind.PNG, 512, 384), MediaProbe.probe(png))
        val vp8x = "RIFF".toByteArray() + ByteArray(4) + "WEBPVP8X".toByteArray() + ByteArray(8) + byteArrayOf(0xff.toByte(), 0x02, 0, 0xdf.toByte(), 0x01, 0)
        assertEquals(MediaProbe.Result(MediaProbe.Kind.WEBP, 768, 480), MediaProbe.probe(vp8x))
        val jpeg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xc0.toByte(), 0, 17, 8, 1, 0xe0.toByte(), 2, 0x80.toByte(), 3, 0, 0, 0, 0, 0, 0, 0, 0)
        assertEquals(MediaProbe.Result(MediaProbe.Kind.JPEG, 640, 480), MediaProbe.probe(jpeg))
        val mp4 = ByteArray(4) + "ftypisom".toByteArray() + ByteArray(20) + ByteArray(4) + "hdlr".toByteArray() + ByteArray(8) + "soun".toByteArray() + ByteArray(12)
        assertTrue(MediaProbe.probe(mp4).hasAudioTrack)
        assertEquals(MediaProbe.Kind.SVG, MediaProbe.probe(svg).kind)
    }

    @Test
    fun `resolution - exact, variante declaree, poses, carte musculaire, texte`() {
        val exact = catalog(asset("squat-hero"))
        val r1 = exact.resolve(request(), "Squat").media as ResolvedMedia.Asset
        assertEquals("squat-hero", r1.asset.id)
        assertNull(r1.variantNoticeFr)
        // Variante déclarée par le média (jamais déduite).
        val variant = catalog(asset("goblet-hero", exercise = "goblet_squat", variantOf = "squat"))
        val r2 = variant.resolve(request(), "Squat").media as ResolvedMedia.Asset
        assertTrue(r2.variantNoticeFr!!.contains("variante"))
        // Rien pour l'exercice : séquence de poses si Work en a, sinon carte musculaire.
        assertTrue(catalog(poses = setOf("squat")).resolve(request(), "Squat").media is ResolvedMedia.PoseStoryboard)
        val map = catalog().resolve(request(), "Squat").media as ResolvedMedia.MuscleMap
        assertTrue(BodyView.ANTERIOR in map.views && BodyView.POSTERIOR in map.views)
        assertTrue(map.altFr.contains("quadriceps"))
        // Usage « muscles » : directement la carte, même avec des poses.
        assertTrue(catalog(poses = setOf("squat")).resolve(request(purpose = MediaPurpose.MUSCLES), "Squat").media is ResolvedMedia.MuscleMap)
        // Un exercice sans anatomie connue ne laisse jamais une case vide.
        assertTrue(catalog().resolve(request(exercise = "inconnu"), "?").media is ResolvedMedia.TextOnly)
    }

    @Test
    fun `resolution - licence en attente, animations reduites, hors ligne, theme et taille`() {
        val nc = asset("squat-nc", license = MediaLicense("CC-BY-NC-4.0", "A", "https://e.org", "A"), origin = MediaOrigin.THIRD_PARTY)
        val res = catalog(nc).resolve(request(), "Squat")
        assertTrue(res.media is ResolvedMedia.MuscleMap)
        assertTrue(res.refused.any { it.second == FallbackReason.LICENSE_REQUIRES_DECISION })
        val approved = catalog(nc, approved = setOf("CC-BY-NC-4.0")).resolve(request(), "Squat").media as ResolvedMedia.Asset
        assertEquals("A", approved.attributionFr)

        val still = asset("squat-still")
        val loop = asset("squat-loop", role = MediaRole.MOVEMENT, kind = MediaKind.ANIMATION, still = "squat-still",
            renditions = listOf(MediaRendition(MediaLocation.Bundled("m/l.json"), MediaFormat.LOTTIE_JSON, bytes = svg.size.toLong(), sha256 = sha(svg))))
        val reduced = catalog(still.copy(role = MediaRole.START_POSTURE), loop).resolve(request(purpose = MediaPurpose.LOOP_PREVIEW, reduced = true), "Squat").media as ResolvedMedia.Asset
        assertEquals("squat-still", reduced.asset.id)

        val remote = asset("squat-remote", renditions = listOf(MediaRendition(MediaLocation.Downloadable("https://media.example/s.svg", "pack1"), MediaFormat.SVG, sha256 = sha(svg))))
        val offline = catalog(remote).resolve(request(), "Squat")
        assertTrue(offline.media is ResolvedMedia.MuscleMap)
        assertTrue(offline.refused.any { it.second == FallbackReason.OFFLINE })
        assertTrue(catalog(remote).resolve(request(connectivity = Connectivity.UNMETERED), "Squat").refused.any { it.second == FallbackReason.DOWNLOAD_NOT_ALLOWED })
        assertTrue(catalog(remote).resolve(request(cached = setOf("squat-remote")), "Squat").media is ResolvedMedia.Asset)

        fun raster(w: Int, theme: ThemeVariant, bytes: Long) = MediaRendition(MediaLocation.Bundled("m/p-$w-$theme.webp"), MediaFormat.WEBP, w, w * 5 / 4, bytes, sha(svg), theme)
        val photo = asset("squat-photo", kind = MediaKind.RASTER_IMAGE, renditions = listOf(raster(720, ThemeVariant.ANY, 90_000), raster(1440, ThemeVariant.ANY, 200_000), raster(1080, ThemeVariant.DARK, 150_000)))
        val c = MediaCatalog(MediaManifest(version = "t", assets = listOf(photo)), anatomy, emptySet(), ids)
        assertEquals(1080, (c.resolve(request(dark = true, width = 900), "Squat").media as ResolvedMedia.Asset).rendition.widthPx)
        assertEquals(720, (c.resolve(request(width = 700), "Squat").media as ResolvedMedia.Asset).rendition.widthPx)
        assertEquals(1440, (c.resolve(request(width = 2000), "Squat").media as ResolvedMedia.Asset).rendition.widthPx)
    }
}
