package com.programmesport.adaptive

import android.graphics.Bitmap

/** Temporary CPU images only. Style.addImage synchronously copies pixels into MapLibre's
 * Image/native storage. Recycle our copies after apply, failure, stale style or cancellation,
 * including cancellation while withContext returns a prepared result to main. */
internal suspend fun withMapLabelImages(work: suspend (MutableList<Bitmap>) -> Unit) {
    val images = mutableListOf<Bitmap>()
    try { work(images) } finally { images.forEach { it.recycle() } }
}
