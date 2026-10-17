package com.programmesport.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/** Preserve reading below an asynchronous guide without freezing its size or changing its images. */
internal class GuideReadingAnchor2027 {
    private var previousHeight: Int? = null
    private var previousScroll: Int = 0
    private var previousTop: Float = 0f
    fun resized(height: Int, top: Float, viewportTop: Float, scrolled: Int): Int {
        val old = previousHeight
        // The parent may already have clamped scroll after shrink. Restore the
        // previous reading offset, accounting for that clamp exactly once.
        val delta = if (old != null && old != height && previousScroll > 0 && previousTop + old <= viewportTop + 1f)
            previousScroll + height - old - scrolled else 0
        previousHeight = height
        previousScroll = scrolled + delta
        previousTop = top - delta
        return delta
    }

}

@Composable
internal fun StableGuideReading2027(scroll: ScrollState, viewportTop: Float, content: @Composable () -> Unit) {
    val anchor = remember { GuideReadingAnchor2027() }
    Box(Modifier.fillMaxWidth().onGloballyPositioned { coordinates ->
        val delta = anchor.resized(coordinates.size.height, coordinates.positionInRoot().y, viewportTop, scroll.value)
        // A layout correction, not a new user scroll: keep ongoing gestures/animations owned by the user.
        if (delta != 0) scroll.dispatchRawDelta(delta.toFloat())
    }) { content() }
}
