package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.max

/**
 * Recopie privée d'une image choisie explicitement. Le décodage puis la réécriture
 * JPEG abandonnent les métadonnées, dont un éventuel GPS EXIF. Aucun journal.
 */
internal object OutdoorPhotoIntake {
    const val MAX_SOURCE_BYTES = 20 * 1024 * 1024
    const val MAX_EDGE = 1600
    private const val MAX_STORED = com.programmesport.experience.outdoor.OutdoorUniverseStore.MAX_PHOTO

    fun privateCopy(bytes: ByteArray): ByteArray? {
        if (bytes.isEmpty() || bytes.size > MAX_SOURCE_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (!com.programmesport.experience.outdoor.ImageBounds2027.readable(bounds.outWidth, bounds.outHeight)) return null
        var sample = 1
        while (bounds.outWidth / sample > MAX_EDGE * 2 || bounds.outHeight / sample > MAX_EDGE * 2) sample *= 2
        // ImageDecoder applies EXIF orientation to the pixels before JPEG drops the metadata.
        // Software allocation keeps the bitmap compressible and outside the hardware cache.
        val decoded = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, _, _ ->
                decoder.setTargetSampleSize(sample)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } catch (_: java.io.IOException) { return null }
        var image = decoded
        try {
            val longest = max(decoded.width, decoded.height).coerceAtLeast(1)
            val scale = if (longest > MAX_EDGE) MAX_EDGE.toFloat() / longest else 1f
            image = if (scale < 1f) Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true) else decoded
            val out = ByteArrayOutputStream()
            val ok = image.compress(Bitmap.CompressFormat.JPEG, 82, out)
            if (!ok) return null
            val copy = out.toByteArray()
            return copy.takeIf { it.isNotEmpty() && it.size <= MAX_STORED }
        } finally {
            if (image !== decoded) image.recycle()
            decoded.recycle()
        }
    }

    /** Miniature bornée. Ne décode pas l'image entière si les dimensions déclarées dépassent la garde. */
    fun thumbnail(bytes: ByteArray, edge: Int): Bitmap? {
        if (bytes.isEmpty() || bytes.size > MAX_SOURCE_BYTES || edge !in 16..800) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (!com.programmesport.experience.outdoor.ImageBounds2027.readable(bounds.outWidth, bounds.outHeight)) return null
        var sample = 1
        while (bounds.outWidth / sample > edge * 2 || bounds.outHeight / sample > edge * 2) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val longest = max(decoded.width, decoded.height).coerceAtLeast(1)
        if (longest <= edge) return decoded
        val scale = edge.toFloat() / longest
        var image: Bitmap? = null
        try {
            image = Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
            return image
        } finally {
            if (image !== decoded) decoded.recycle()
        }
    }
}
