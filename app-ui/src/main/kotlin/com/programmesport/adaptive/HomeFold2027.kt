package com.programmesport.adaptive

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Recette 18/11 : l'Accueil était trop chargé. Chaque bloc secondaire se replie d'un toucher sur son en-tête ; le choix
 * est retenu sur l'appareil (préférence d'affichage, aucune donnée personnelle). Un bloc replié n'est pas composé du tout :
 * ses calculs ne tournent plus à l'ouverture de l'Accueil.
 */
internal object HomeFolds {
    private const val FILE = "home-folds-2027"
    fun folded(context: Context, key: String): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(key, false)
    fun set(context: Context, key: String, folded: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(key, folded).apply()
    }
}

@Composable
internal fun HomeFold(key: String, titleFr: String, summaryFr: String? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var folded by remember(key) { mutableStateOf(HomeFolds.folded(context, key)) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).heightIn(min = 48.dp)
            .toggleable(!folded, role = Role.Button) { open -> folded = !open; HomeFolds.set(context, key, !open) }
            .semantics { stateDescription = if (folded) "replié" else "déplié" }.testTag("today-fold-$key"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(titleFr, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                if (folded && summaryFr != null) Text(summaryFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(SportIcons.ChevronDown, null, Modifier.size(22.dp).rotate(if (folded) 0f else 180f), c.onSurfaceVariant)
        }
        if (!folded) content()
    }
}

/** Un titre court pour une demande entière : sa première phrase, coupée au mot, 44 caractères au plus. */
internal fun shortTitleFr(full: String, max: Int = 44): String {
    val line = full.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return full.trim()
    val sentence = line.split(Regex("(?<=[.!?:;])\\s+")).first().trimEnd('.', ':', ';')
    if (sentence.length <= max) return sentence
    val cut = sentence.take(max + 1).substringBeforeLast(' ').trimEnd(',', ' ', '-', '—')
    return (if (cut.length >= max / 2) cut else sentence.take(max)).trimEnd() + "…"
}

/** Le sous-onglet de l'espace Corps choisi à la main (« digital » ou « health ») ; une préférence d'affichage locale. */
internal object BodyViewChoice {
    private const val FILE = "body-view-2027"
    fun read(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("view", null)?.takeIf { it == "digital" || it == "health" } ?: "digital"
    fun write(context: Context, view: String) {
        if (view == "digital" || view == "health") context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("view", view).apply()
    }
}
