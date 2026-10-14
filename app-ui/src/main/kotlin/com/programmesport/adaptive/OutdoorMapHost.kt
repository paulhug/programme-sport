package com.programmesport.adaptive

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

/** One native subtree moves between planner and outing; updated inputs do not own its lifetime. */
@Composable
internal fun rememberRetainedOutdoorMap(
    content: @Composable (Modifier, Boolean, PaddingValues) -> Unit,
): @Composable (Modifier, Boolean, PaddingValues) -> Unit {
    val current by rememberUpdatedState(content)
    return remember {
        movableContentOf<Modifier, Boolean, PaddingValues> { modifier, compact, padding ->
            current(modifier, compact, padding)
        }
    }
}

/** Local counters only: no coordinates, data, context or View retained. */
internal object NativeMapDiagnostics {
    val created = java.util.concurrent.atomic.AtomicInteger()
    val destroyed = java.util.concurrent.atomic.AtomicInteger()
}
