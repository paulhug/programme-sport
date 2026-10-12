package com.programmesport.adaptive

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.experience.discovery.FirstUse
import com.programmesport.experience.discovery.FirstUseFacts
import com.programmesport.experience.discovery.FirstUseHint
import com.programmesport.experience.discovery.FirstUseScreen

/*
 * R21 (décision D6 §8) — l'indication de première fois, côté écran. La règle (quand, laquelle, jamais en séance) vit dans
 * `experience.discovery.FirstUse` ; ici : la forme, et la mémoire des indications fermées.
 */

/**
 * Mémoire des indications fermées : une capacité de l'hôte (D6, part Cursor). Contrat : [closed] est lu au premier
 * affichage d'un écran ; [close] est durable (survit à la fermeture de l'application et à la mort du processus) ; un
 * identifiant inconnu est ignoré. Ce n'est pas une donnée personnelle : pas de sauvegarde portable, pas d'export.
 */
internal interface FirstUseMemory {
    fun closed(): Set<String>
    fun close(id: String)
}

/**
 * Adaptateur CANDIDAT — NON NORMATIF pour Cursor : préférences Android privées, comme les autres mémoires de présentation
 * (`assistant-viewport`, `editorial-2027`). Cursor l'adopte, le remplace (même contrat) ou le fournit par
 * [LocalFirstUseMemory].
 */
internal class PreferencesFirstUseMemory(context: Context) : FirstUseMemory {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    override fun closed(): Set<String> = preferences.getStringSet(KEY, emptySet()).orEmpty().toSet()
    override fun close(id: String) { preferences.edit().putStringSet(KEY, closed() + id).apply() }
    companion object { const val PREFERENCES = "first-use-2027"; private const val KEY = "closed" }
}

/** null : l'adaptateur candidat sur le contexte. Un hôte (ou un test) fournit la sienne. */
internal val LocalFirstUseMemory = staticCompositionLocalOf<FirstUseMemory?> { null }

/**
 * L'indication à montrer sur [screen] pour ces [facts], et le geste qui la ferme (retenu). Lue une fois par entrée sur
 * l'écran ; une indication devenue sans objet (première séance faite) disparaît sans être « fermée ».
 */
@Composable
internal fun rememberFirstUseHint(screen: FirstUseScreen, facts: FirstUseFacts): Pair<FirstUseHint?, (String) -> Unit> {
    val context = LocalContext.current
    val memory = LocalFirstUseMemory.current ?: remember(context) { PreferencesFirstUseMemory(context.applicationContext) }
    var closed by remember(memory) { mutableStateOf(runCatching { memory.closed() }.getOrDefault(emptySet())) }
    val hint = FirstUse.hint(screen, facts, closed)
    return hint to { id: String ->
        closed = closed + id
        runCatching { memory.close(id) } // une mémoire indisponible ne bloque pas le geste ; l'indication reviendra
    }
}

/**
 * Indication en ligne (jamais une surcouche) : un titre, deux phrases au plus, « Compris ». Pas de couleur d'alerte, pas
 * d'icône qui crie ; elle prend la place d'un bloc et la rend en se refermant. Grand texte : elle grandit, rien n'est
 * coupé, « Compris » reste une cible de 48 dp. TalkBack : le titre est un en-tête, le bouton dit ce qu'il ferme.
 */
@Composable
internal fun FirstUseHint2027(hint: FirstUseHint?, close: (String) -> Unit, modifier: Modifier = Modifier) {
    val motion = rememberForegroundMotion()
    // La dernière indication montrée reste dessinée pendant qu'elle se referme (un porteur, pas un état).
    val last = remember { arrayOfNulls<FirstUseHint>(1) }
    if (hint != null) last[0] = hint
    AnimatedVisibility(hint != null, modifier, enter = EnterTransition.None,
        exit = if (motion) shrinkVertically(tween(220)) + fadeOut(tween(160)) else ExitTransition.None) {
        val h = last[0] ?: return@AnimatedVisibility
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .55f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.fillMaxWidth().testTag("first-use-${h.id}")) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(h.titleFr, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(end = 8.dp).semantics { heading() })
                Text(h.bodyFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp).testTag("first-use-body"))
                TextButton({ close(h.id) }, Modifier.align(androidx.compose.ui.Alignment.End).heightIn(min = 48.dp).testTag("first-use-close")
                    .semantics { contentDescription = "${h.closeFr} : fermer l'indication « ${h.titleFr} »" }) { Text(h.closeFr) }
            }
        }
    }
}
