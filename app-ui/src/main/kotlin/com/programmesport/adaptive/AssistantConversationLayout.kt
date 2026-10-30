@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** The conversation owns IME space once, before measuring the transcript and composer. */
@Composable
internal fun AssistantConversationLayout(
    modifier: Modifier = Modifier,
    keyboardInsets: WindowInsets = WindowInsets.ime,
    navigation: @Composable (Boolean) -> Unit,
    conversation: @Composable (Modifier, Boolean) -> Unit,
    composer: @Composable (Dp, Boolean) -> Unit,
) {
    val activity = LocalContext.current.healthActivity()
    val window = activity?.window
    DisposableEffect(window) {
        // API 30+ supplies IME insets without legacy adjustResize. The transcript
        // consumes that obstruction once; a resized platform window must not subtract it again.
        val previousMode = if (Build.VERSION.SDK_INT >= 30) window?.attributes?.softInputMode else null
        if (previousMode != null && window != null) {
            // Legacy decor fitting consumes IME insets even with adjustNothing. Give
            // them to Compose explicitly while this conversation is present.
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setSoftInputMode(
                (previousMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        }
        onDispose {
            // Restore the caller's policy on navigation; a destroyed Activity is already gone.
            if (previousMode != null && activity?.isDestroyed != true && window != null && window.decorView.isAttachedToWindow) {
                window.setSoftInputMode(previousMode)
                // MainActivity otherwise uses platform-default fitting; target 35+
                // keeps the platform's enforced edge-to-edge policy.
                WindowCompat.setDecorFitsSystemWindows(window, true)
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(keyboardInsets)
        .background(MaterialTheme.colorScheme.background).testTag("assistant-viewport")) {
        // In a short landscape/large-text viewport navigation joins the scrollable content.
        val density = LocalDensity.current
        // The same navigation takes more vertical space with enlarged system text.
        // Treat its available height in text-scaled units, including portrait above IME.
        val scrollingNavigation = maxHeight < 320.dp * density.fontScale.coerceAtLeast(1f)
        val lineHeight = with(density) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
        val maxInputHeight = maxOf(56.dp, lineHeight + 32.dp, maxHeight * .35f)
        Column(Modifier.fillMaxSize()) {
            if (!scrollingNavigation) navigation(false)
            conversation(Modifier.weight(1f), scrollingNavigation)
            composer(maxInputHeight, scrollingNavigation)
        }
    }
}
