@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The conversation owns IME space once, before measuring the transcript and composer. */
@Composable
internal fun AssistantConversationLayout(
    modifier: Modifier = Modifier,
    keyboardInsets: WindowInsets = WindowInsets.ime,
    navigation: @Composable () -> Unit,
    conversation: @Composable (Modifier, Boolean) -> Unit,
    composer: @Composable (Dp) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(keyboardInsets)
        .background(MaterialTheme.colorScheme.background).testTag("assistant-viewport")) {
        // In a short landscape/large-text viewport navigation joins the scrollable content.
        val scrollingNavigation = maxHeight < 320.dp
        val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
        val maxInputHeight = maxOf(56.dp, lineHeight + 32.dp, maxHeight * .35f)
        Column(Modifier.fillMaxSize()) {
            if (!scrollingNavigation) navigation()
            conversation(Modifier.weight(1f), scrollingNavigation)
            composer(maxInputHeight)
        }
    }
}
