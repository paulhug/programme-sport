package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.programmesport.ProgrammingPriority

/**
 * Small, centralized semantic color roles so priority/intensity read consistently across
 * screens instead of being re-decided ad hoc per composable. Reuses the theme's own palette
 * (see MainActivity's colorScheme) rather than introducing a second, disconnected set of
 * colors: priority is a semantic role on top of the same identity, not a new palette.
 */
object Tokens {
    @Composable
    fun priorityColor(priority: ProgrammingPriority): Color = when (priority) {
        ProgrammingPriority.HIGH -> MaterialTheme.colorScheme.primary
        ProgrammingPriority.MEDIUM -> MaterialTheme.colorScheme.tertiary
        ProgrammingPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
