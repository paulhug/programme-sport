package com.programmesport.adaptive

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Viewport scope owns every request: changes/cancellation cannot publish late images.
 * TileCache bounds network concurrency separately, so cached images do not queue behind HTTP. */
internal suspend fun <K, V> loadVisibleTiles(keys: List<K>, fetch: suspend (K) -> V?, ready: (K, V?) -> Unit) = coroutineScope {
    keys.distinct().forEach { key -> launch { ready(key, fetch(key)) } }
}
