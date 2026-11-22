package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Refonte de novembre 2026, au niveau des grandes applications de santé : des cartes calmes.
 *
 * Une carte est une surface douce, sans trait ni dégradé ; elle porte une icône dans une pastille teintée, un titre,
 * une phrase au plus. Le détail s'ouvre sur demande. Les libellés gardent leur casse (jamais de capitales calculées).
 */
internal object Calm {
    val cardShape = RoundedCornerShape(22.dp)
    val padding = 16.dp
}

/** Une carte sans contour. Touchable si [onClick] est fourni. */
@Composable
internal fun CalmCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit,
) {
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(Calm.padding), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
    if (onClick != null) Surface(onClick = onClick, shape = Calm.cardShape, color = color, modifier = modifier.fillMaxWidth()) { body() }
    else Surface(shape = Calm.cardShape, color = color, modifier = modifier.fillMaxWidth()) { body() }
}

/** Une icône dans une pastille ronde à peine teintée de sa couleur. */
@Composable
internal fun IconBadge(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary, size: Dp = 36.dp) {
    Box(Modifier.size(size).background(tint.copy(alpha = .13f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * .55f), tint)
    }
}

/** L'en-tête d'une carte : la pastille, le titre et, à droite, ce que l'appelant veut (chevron, valeur). */
@Composable
internal fun CalmCardHeader(icon: ImageVector?, title: String, tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        icon?.let { IconBadge(it, tint) }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        trailing?.invoke()
    }
}

/** Un libellé discret de section, en casse normale. */
@Composable
internal fun CalmLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, modifier, style = MaterialTheme.typography.labelLarge, color = color)
}

/** Le chevron qui dit « ça s'ouvre ». */
@Composable
internal fun CalmChevron() {
    Icon(SportIcons.ChevronForward, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
}
