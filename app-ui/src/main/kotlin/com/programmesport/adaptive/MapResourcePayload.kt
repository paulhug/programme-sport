package com.programmesport.adaptive

import com.programmesport.InputLimits
import com.programmesport.MapTileHttp
import com.programmesport.map.VectorBasemapSource
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.zip.GZIPInputStream

/** Exact public resource identity decides its bound and decoder. Never infer a format from a URL suffix alone. */
internal object MapResourcePayload {
    fun limit(url: String): Int? = VectorBasemapSource.resource(url)?.maxBytes?.toInt()
        ?: MapTileHttp.MAX_BYTES.takeIf { nativeTileRequestAllowed(url) }
    private fun gzip(bytes: ByteArray) = bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()

    fun decoded(url: String, bytes: ByteArray): ByteArray {
        val max = limit(url) ?: throw IOException("Ressource cartographique non autorisée")
        if (bytes.size > max) throw IOException("Ressource cartographique trop volumineuse")
        if (VectorBasemapSource.resource(url) == null || !gzip(bytes)) return bytes
        val plain = try {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { InputLimits.read(it, max) }
        } catch (_: IllegalArgumentException) { throw IOException("Ressource cartographique trop volumineuse") }
        if (gzip(plain)) throw IOException("Ressource cartographique invalide")
        return plain
    }
    /** Check only the bounded outer protobuf envelope; MapLibre retains semantic decoding. */
    private fun protobufEnvelope(kind: VectorBasemapSource.Kind, bytes: ByteArray): Boolean {
        var at = 0
        fun variable(): Long? {
            var value = 0L
            for (shift in 0..63 step 7) {
                if (at >= bytes.size) return null
                val part = bytes[at++].toInt() and 255
                if (shift == 63 && part > 1) return null
                value = value or ((part and 127).toLong() shl shift)
                if (part and 128 == 0) return value
            }
            return null
        }
        var expected = false
        var fields = 0
        while (at < bytes.size) {
            if (++fields > 4096) return false
            val tag = variable() ?: return false
            if (tag <= 0 || tag > 0xffff_ffffL || tag ushr 3 == 0L) return false
            val wire = (tag and 7).toInt()
            when (wire) {
                0 -> if (variable() == null) return false
                1 -> { if (bytes.size - at < 8) return false; at += 8 }
                2 -> {
                    val size = variable() ?: return false
                    if (size < 0 || size > bytes.size - at) return false
                    val wanted = if (kind == VectorBasemapSource.Kind.TILE) 3L else 1L
                    if (tag ushr 3 == wanted) expected = true
                    at += size.toInt()
                }
                5 -> { if (bytes.size - at < 4) return false; at += 4 }
                else -> return false
            }
        }
        return bytes.isEmpty() || expected
    }
    fun cacheable(url: String, bytes: ByteArray): Boolean {
        val vector = VectorBasemapSource.resource(url)
        if (vector != null) return bytes.size <= vector.maxBytes && !gzip(bytes) && protobufEnvelope(vector.kind, bytes)
        return nativeTileRequestAllowed(url) && SafeTileImages.acceptable(bytes)
    }
}
