package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.programmesport.InputLimits
import java.io.File

/** Read dimensions before allocating pixels, for network responses and cached tiles alike. */
object SafeTileImages {
    const val MAX_BYTES = 1_000_000
    const val MAX_SIDE = 512

    fun decode(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..MAX_SIDE || bounds.outHeight !in 1..MAX_SIDE) return null
        val bitmap =
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inScaled = false },
            ) ?: return null
        if (bitmap.width !in 1..MAX_SIDE || bitmap.height !in 1..MAX_SIDE) {
            bitmap.recycle()
            return null
        }
        return bitmap
    }

    fun cached(file: File): Bitmap? =
        try {
            if (!file.isFile || file.length() !in 1..MAX_BYTES.toLong()) null
            else file.inputStream().use { decode(InputLimits.read(it, MAX_BYTES)) }
        } catch (_: Exception) {
            null
        }
}
