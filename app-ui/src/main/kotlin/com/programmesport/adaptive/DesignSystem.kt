package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The application's design system: one place that decides type, shape, rhythm and the handful of
 * primitives every screen is assembled from.
 *
 * ## Why this file exists
 *
 * Three recettes in a row asked for a real redesign and got adjustments. The reason is visible
 * in the code rather than in taste: until this cycle the theme was `MaterialTheme(colorScheme =
 * colors)` — **a palette and nothing else**. Type, shape and density were Material 3 defaults,
 * so every screen looked like a default Android application no matter which colours it wore,
 * and the only available move was to retouch screens one at a time.
 *
 * ## The intent, in one line
 *
 * *Simplicity on the surface, depth underneath.* A person opening the application should know
 * within seconds what to do today, why, where they stand and what deserves attention. Expert
 * detail stays one gesture away, never removed.
 *
 * ## What that means concretely here
 *
 * - **Numbers are the subject.** A sports application is read for its figures, so the scale
 *   gives them their own styles ([SportType.metric], [SportType.metricUnit]) — large, tight,
 *   with the unit demoted — instead of rendering a pace the same way as a paragraph.
 * - **Labels are quiet and structural.** Small, uppercase, widely tracked: they organise a
 *   screen without competing with it.
 * - **Body text is set for reading**, with line height that Material's default does not give.
 * - **Restraint with the accent colour.** One accent, spent on the single most important action
 *   of a screen. Everything else is surface and type.
 * - **One rhythm.** A 4 dp grid, applied through [Spacing], so density is a decision taken once.
 */

/**
 * Spacing and corner scale for the two primitives every screen is built from (`Panel`, `Page`).
 * Changing density here changes the whole application at once — the pattern this codebase
 * already uses for navigation and form-height fixes (`docs/DIAGNOSTIC-RECETTE-0.33.md`, défaut F).
 */
object Spacing {
    /** The grid everything else is a multiple of. */
    val unit = 4.dp

    val panelCorner = 26.dp
    val panelPadding = 20.dp
    val panelGap = 12.dp
    /**
     * Entre deux groupes d'une page.
     *
     * Passé de 20 à 28 dp au cycle 0.38 : depuis que `Panel` est plat, c'est cet écart — et
     * plus le bord d'une carte — qui dit où un groupe finit et où le suivant commence. Vingt
     * points suffisaient à séparer deux cartes ; ils ne suffisent pas à séparer deux blocs de
     * texte posés sur le même fond.
     */
    val pageGap = 24.dp
    val pageMargin = 16.dp

    /** Between a section heading and its content: tighter than between sections. */
    val headingGap = 8.dp

    /** Between two items of the same list. */
    val rowGap = 2.dp
}

/**
 * Type styles the standard Material roles do not cover, and which a sports application needs
 * most: a figure meant to be read across a room, and a label meant to disappear.
 */
/**
 * Peau 2026-11 : une seule famille ronde et humaine, Figtree, pour les titres, les chiffres et le texte.
 * Les chiffres en tabulaire gardent les colonnes alignées. Police OFL, fichiers dans `res/font`,
 * licence dans `docs/licenses/fonts`.
 */
val Figtree = FontFamily(Font(R.font.figtree_400, FontWeight.Normal), Font(R.font.figtree_400, FontWeight.Medium),
    Font(R.font.figtree_600, FontWeight.SemiBold), Font(R.font.figtree_700, FontWeight.Bold),
    Font(R.font.figtree_800, FontWeight.ExtraBold), Font(R.font.figtree_800, FontWeight.Black))
val Display2027 = Figtree
val Numerals2027 = Figtree

object SportType {
    /** A pace, a distance, a chrono: the reason the screen exists. */
    val metric = TextStyle(
        fontFamily = Numerals2027,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.2).sp,
    )

    /** Le chiffre héros : une répétition, un chrono, un total. Lu à bout de bras, en plein effort. */
    val hero = TextStyle(fontFamily = Numerals2027, fontWeight = FontWeight.ExtraBold, fontSize = 120.sp, lineHeight = 112.sp, letterSpacing = (-1).sp)

    /** Demoted unit set beside a [metric], so "4:34" reads first and "/km" second. */
    val metricUnit = TextStyle(
        fontFamily = Figtree,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    )

    /** Structural label: quiet, uppercase at the call site, widely tracked. */
    val overline = TextStyle(
        fontFamily = Display2027,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp,
    )
}

/**
 * The full Material scale, restated. Only the roles the application actually uses are tuned —
 * an inventory of the codebase showed `bodySmall`, `titleSmall`, `labelSmall`, `titleMedium` and
 * `bodyMedium` carrying almost everything — but the whole scale is defined so a role introduced
 * later inherits the same intent instead of falling back to a Material default.
 */
val SportTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.Bold, fontSize = 50.sp, lineHeight = 56.sp, letterSpacing = (-1.2).sp),
    displayMedium = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.8).sp),
    displaySmall = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),

    headlineLarge = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),

    titleLarge = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),

    // Body is set for reading: Material's defaults are tighter than a paragraph of explanation
    // deserves, and this application explains a great deal.
    bodyLarge = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.1.sp),
    bodySmall = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.1.sp),

    labelLarge = TextStyle(fontFamily = Display2027, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.5.sp),
)

/** Softer, more consistent corners than the Material defaults, matching [Spacing.panelCorner]. */
val SportShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

// ---------------------------------------------------------------------------------------------
// Primitives
// ---------------------------------------------------------------------------------------------

/**
 * Quiet structural label above a group. Replaces the habit of using a `titleMedium` for
 * everything, which made every group look as important as every other one — the recette's
 * complaint about "une succession de rectangles" and "un tableau de bord sans priorité".
 */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier) {
    // Peau 2026-11 : plus de capitales espacées ; un libellé discret en casse normale.
    Text(
        text,
        modifier = modifier,
        style = SportType.overline,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * A figure and its unit, set so the figure reads first. The single most repeated element of a
 * sports application, and until now written ad hoc at each call site.
 */
@Composable
fun Metric(
    value: String,
    unit: String? = null,
    label: String? = null,
    emphasis: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.unit)) {
        label?.let { Overline(it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.unit), verticalArrangement = Arrangement.spacedBy(Spacing.unit)) {
            Text(
                value,
                style = SportType.metric,
                color = if (emphasis) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            unit?.let {
                Text(
                    it,
                    style = SportType.metricUnit,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Bottom).padding(bottom = 5.dp),
                )
            }
        }
    }
}

/**
 * Heading of a section inside a page, with an optional action on the right.
 *
 * Exists so a screen can group content without wrapping every group in its own card: the
 * recette asked for fewer large empty cards, and a heading plus a divider carries a group at a
 * fraction of the visual weight.
 */
@Composable
fun SectionHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
    // Texte agrandi : l'action passe sous le titre plutôt que de le réduire à quelques lettres par ligne.
    if (trailing == null) Text(title, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    else LabelAndTrailing(Modifier.fillMaxWidth(), label = { Text(title, style = MaterialTheme.typography.titleMedium) }, trailing = trailing)
}

/** Vrai à l'intérieur d'un groupe de lignes (Réglages) : la ligne n'a plus sa propre surface. */
internal val LocalListRowFlat = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * Compact list row: a glyph, a title, a subtitle, one tap.
 *
 * The "Plus" sheet was nine destinations of identical visual weight, reported twice as a wall of
 * large cards. A row is the honest shape for a list of destinations — a card announces
 * something worth its own surface, and a menu entry is not that.
 */
@Composable
fun ListRow(
    glyph: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        // Peau 2026-11 : chaque ligne est posée sur une surface douce, comme une liste One UI ; dans un groupe, elle est à plat.
        color = if (LocalListRowFlat.current) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
    ) {
        // L'icône et le chevron se centrent sur la tête de la ligne (titre + première ligne du sous-titre), pas sur
        // toute sa hauteur (CL-13) : une ligne qui grandit à 200 % (CL-12) ne les éloigne pas du titre. Sur une ligne de
        // deux lignes, rien ne change.
        val typography = MaterialTheme.typography
        val head = with(LocalDensity.current) {
            typography.bodyLarge.lineHeight.toDp() + if (subtitle != null) 3.dp + typography.bodySmall.lineHeight.toDp() else 0.dp
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Une icône dessinée quand l'appelant en fournit une, le glyphe typographique
            // sinon : la conversion se fait écran par écran sans casser ceux qui restent
            // (SportIcons explique pourquoi les glyphes s'en vont).
            Box(Modifier.heightIn(min = head).testTag("list-row-lead"), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(icon, null, Modifier.size(22.dp), MaterialTheme.colorScheme.primary)
                else Text(glyph, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            // Rien n'est tronqué (CL-12) : le sous-titre porte des faits (le pays qui distingue deux homonymes, ce qui
            // reste vrai après un échec) ; une ligne grandit plutôt que de cacher un mot derrière « … ».
            Column(Modifier.weight(1f).widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box(Modifier.heightIn(min = head).testTag("list-row-chevron"), contentAlignment = Alignment.Center) {
                Icon(SportIcons.ChevronForward, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * A real empty state: says what is missing, why it matters, and offers the one action that
 * resolves it — instead of a grey sentence, which is what `Empty` alone produces and what made
 * several screens read as unfinished rather than as not-yet-used.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    // Un état vide est un moment de l'application, pas un trou : un médaillon lumineux, un titre posé, une phrase vraie.
    val tint = MaterialTheme.colorScheme.primary
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.headingGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(104.dp).background(tint.copy(alpha = .12f),
            androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(40.dp), tint)
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (actionLabel != null && onAction != null) WideButton(actionLabel, onClick = onAction)
    }
}

/** Hairline used to separate groups without adding another surface. */
@Composable
fun GroupDivider() {
    HorizontalDivider(
        Modifier.padding(vertical = Spacing.headingGap),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
