package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color

/** V2 signature: lilac, mint and warm light; analytical surfaces stay quiet. */
internal fun sportColors(dark: Boolean): ColorScheme = if (dark) darkColorScheme(
    primary = Color(0xFFC3B2FF), onPrimary = Color(0xFF271850),
    primaryContainer = Color(0xFF353050), onPrimaryContainer = Color(0xFFE9E0FF),
    secondary = Color(0xFF84DCCA), onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF173E3A), onSecondaryContainer = Color(0xFFC4F4E8),
    tertiary = Color(0xFFFFBB9E), onTertiary = Color(0xFF4B2415),
    tertiaryContainer = Color(0xFF4A3230), onTertiaryContainer = Color(0xFFFFE0D0),
    background = Color(0xFF0A0D16), onBackground = Color(0xFFF4F2FB),
    surface = Color(0xFF0A0D16), onSurface = Color(0xFFF4F2FB),
    surfaceContainerLowest = Color(0xFF080B12), surfaceContainerLow = Color(0xFF141824),
    surfaceContainer = Color(0xFF1B2030), surfaceContainerHigh = Color(0xFF252A3D),
    surfaceContainerHighest = Color(0xFF30364B), onSurfaceVariant = Color(0xFFB7BED0),
    outline = Color(0xFF858DA4), outlineVariant = Color(0xFF353D54),
) else lightColorScheme(
    primary = Color(0xFF6750B7), onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE2FF), onPrimaryContainer = Color(0xFF302056),
    secondary = Color(0xFF276B5F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F3EB), onSecondaryContainer = Color(0xFF183D36),
    tertiary = Color(0xFF915139), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE5D7), onTertiaryContainer = Color(0xFF4F291F),
    background = Color(0xFFF7F7FC), onBackground = Color(0xFF242332),
    surface = Color(0xFFF7F7FC), onSurface = Color(0xFF242332),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF0EFF8), surfaceContainerHigh = Color(0xFFE9E8F2),
    surfaceContainerHighest = Color(0xFFE2E1ED), onSurfaceVariant = Color(0xFF646577),
    outline = Color(0xFF77788C), outlineVariant = Color(0xFFDADAE7),
)
