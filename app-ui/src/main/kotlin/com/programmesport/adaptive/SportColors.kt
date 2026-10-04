package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color

/** Shared by the actual shell and its rendered product journeys. */
internal fun sportColors(dark:Boolean):ColorScheme = // Coral primary + teal secondary + amber tertiary: a distinctive sport/energy
                // identity, not another blue-on-dark reskin (see DECISIONS.md, 2026-09-19).
                if (dark)
                    // Cycle 0.38 — « je dois encore chercher pour voir les différences ».
                    // Le fond était un bleu-gris clair (#121820) surmonté de cartes à peine
                    // plus claires : l'écran entier se lisait comme un empilement de
                    // rectangles de la même valeur, ce qui est exactement le reproche.
                    // Le fond descend au quasi-noir, les surfaces ne montent que de quelques
                    // points, et le contraste du texte augmente : la hiérarchie vient de la
                    // typographie et de l'espace, pas d'un dégradé de gris.
                    darkColorScheme(
                        primary = Color(0xFFFF7847),
                        onPrimary = Color(0xFF2A0A00),
                        primaryContainer = Color(0xFF6B2409),
                        onPrimaryContainer = Color(0xFFFFE2D6),
                        tertiary = Color(0xFFFFC46B), onTertiary = Color(0xFF3A2500),
                        secondary = Color(0xFF5EE0BE),
                        onSecondary = Color(0xFF00291F),
                        secondaryContainer = Color(0xFF004537),
                        onSecondaryContainer = Color(0xFFA8F5DE),
                        surface = Color(0xFF07080A),
                        surfaceContainerLow = Color(0xFF101114),
                        surfaceContainer = Color(0xFF15171B),
                        surfaceContainerHigh = Color(0xFF1C1E23),
                        surfaceContainerHighest = Color(0xFF24272D),
                        onSurface = Color(0xFFF2F4F7),
                        onSurfaceVariant = Color(0xFF9AA2AF),
                        outline = Color(0xFF6B7280),
                        outlineVariant = Color(0xFF272A30),
                        background = Color(0xFF07080A),
                    )
                else
                    // Même raisonnement en clair : fond papier franc plutôt que gris bleuté,
                    // encre noire plutôt que gris ardoise, et des surfaces qui se distinguent
                    // de quelques points seulement. Un écran clair se lit alors comme une page
                    // imprimée — titres, chiffres, filets — et non comme des cartes grises
                    // posées sur un gris à peine différent.
                    lightColorScheme(
                        primary = Color(0xFFC03A12),
                        onPrimary = Color.White,
                        primaryContainer = Color(0xFFFFE2D6),
                        onPrimaryContainer = Color(0xFF3A0900),
                        tertiary = Color(0xFF7A4600), onTertiary = Color.White,
                        secondary = Color(0xFF0E6151),
                        secondaryContainer = Color(0xFFCCF3E7),
                        onSecondaryContainer = Color(0xFF002D24),
                        surface = Color(0xFFFFFFFF),
                        surfaceContainerLow = Color(0xFFF7F7F8),
                        surfaceContainer = Color(0xFFF1F2F4),
                        surfaceContainerHigh = Color(0xFFEAECEF),
                        surfaceContainerHighest = Color(0xFFE2E5E9),
                        onSurface = Color(0xFF0C0F14),
                        onSurfaceVariant = Color(0xFF5A6472),
                        outline = Color(0xFF8B94A1),
                        outlineVariant = Color(0xFFE2E5E9),
                        background = Color(0xFFFFFFFF),
                    )
