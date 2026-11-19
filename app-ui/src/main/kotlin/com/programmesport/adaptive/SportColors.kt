package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color

/**
 * Peau 2026-11 : nuit bleue unie, cartes sans bordure, un seul bleu d'action,
 * vert-sarcelle « bon » et violet « à reprendre » (recette 19/11 : plus d’orange). Les surfaces portent la hiérarchie, pas les traits.
 */
internal fun sportColors(dark: Boolean): ColorScheme = if (dark) darkColorScheme(
    primary = Color(0xFF2F6BEF), onPrimary = Color.White,
    primaryContainer = Color(0xFF1A2A4D), onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = Color(0xFF5FD3B5), onSecondary = Color(0xFF00382D),
    secondaryContainer = Color(0xFF16372F), onSecondaryContainer = Color(0xFFC6F4E6),
    tertiary = Color(0xFFC3B5FF), onTertiary = Color(0xFF2A1B66),
    tertiaryContainer = Color(0xFF2B2548), onTertiaryContainer = Color(0xFFE6DEFF),
    background = Color(0xFF0E1420), onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF0E1420), onSurface = Color(0xFFF2F4F8),
    surfaceContainerLowest = Color(0xFF0A0F18), surfaceContainerLow = Color(0xFF141B28),
    surfaceContainer = Color(0xFF182030), surfaceContainerHigh = Color(0xFF1F2839),
    surfaceContainerHighest = Color(0xFF2A3447), onSurfaceVariant = Color(0xFFA3ACBE),
    outline = Color(0xFF7F889B), outlineVariant = Color(0xFF263042),
) else lightColorScheme(
    primary = Color(0xFF2459D6), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE7FF), onPrimaryContainer = Color(0xFF0D2A6B),
    secondary = Color(0xFF16705D), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3F2E8), onSecondaryContainer = Color(0xFF0E3D33),
    tertiary = Color(0xFF5B4BC4), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6DEFF), onTertiaryContainer = Color(0xFF1E1257),
    background = Color(0xFFF4F6FA), onBackground = Color(0xFF161B26),
    surface = Color(0xFFF4F6FA), onSurface = Color(0xFF161B26),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFEDF0F6),
    surfaceContainerHighest = Color(0xFFE4E8F0), onSurfaceVariant = Color(0xFF5A6273),
    outline = Color(0xFF7A8296), outlineVariant = Color(0xFFE1E5EE),
)
