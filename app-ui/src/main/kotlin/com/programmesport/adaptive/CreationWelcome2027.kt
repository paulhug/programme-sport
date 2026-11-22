package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Two short screens, then the free phrase. No permission or model download blocks creation. */
@Composable
internal fun CreationWelcome2027(onCreate: () -> Unit, modifier: Modifier = Modifier, onLater: (() -> Unit)? = null) {
    var page by rememberSaveable { mutableStateOf(0) }
    var finishing by remember { mutableStateOf(false) }
    BackHandler(enabled = page > 0 && !finishing) { page = 0 }
    fun finish() { if (!finishing) { finishing = true; onCreate() } }
    val palette = universe(Universe.TRAINING)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
        .testTag("creation-welcome"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("${page + 1} / 2", style = MaterialTheme.typography.labelLarge)
        Surface(shape = RoundedCornerShape(32.dp)) {
            HeroBackground(palette) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    FitText(if (page == 0) "Une ambition. Un programme. Ta prochaine séance."
                        else "On part de ce que tu sais déjà.", MaterialTheme.typography.headlineMedium,
                        color = palette.onHero, modifier = Modifier.semantics { heading() })
                    Text(if (page == 0) "Dis ce que tu veux accomplir. Tu pourras lire la préparation avant de la garder."
                        else "Pas besoin de connaître tes performances. Les premières séances peuvent servir à établir tes repères.",
                        style = MaterialTheme.typography.bodyLarge, color = palette.onHero)
                }
            }
        }
        if (page == 0) {
            Text("Ambition", style = MaterialTheme.typography.titleLarge)
            Text("Ce que tu veux réussir, avec tes mots.")
            Text("Programme", style = MaterialTheme.typography.titleLarge)
            Text("Des séances proposées pour avancer vers ton ambition.")
            Text("Séance", style = MaterialTheme.typography.titleLarge)
            Text("Un effort à la fois, puis des repères pour la suite.")
        } else {
            Text("Trois questions facultatives au maximum", style = MaterialTheme.typography.titleLarge)
            Text("Tu peux les passer et compléter tes repères plus tard.")
            Text("Tu gardes la main", style = MaterialTheme.typography.titleLarge)
            Text("Une proposition devient ton programme après ta confirmation.")
            Text("L'IA du téléphone, quand elle est prête", style = MaterialTheme.typography.titleLarge)
            Text("Si aucun modèle local n'est disponible, l'application prépare une proposition à partir de ta phrase. Le modèle pourra être configuré dans les paramètres.")
        }
        Button({ if (page == 0) page = 1 else finish() }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .testTag("creation-welcome-next"), enabled = !finishing) { Text(if (page == 0) "Continuer" else "Écrire mon ambition") }
        if (page == 0) TextButton(::finish, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !finishing) { Text("Écrire mon ambition maintenant") }
        else TextButton({ page = 0 }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Retour") }
        onLater?.let { later ->
            TextButton({ if (!finishing) { finishing = true; later() } },
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("creation-welcome-later"), enabled = !finishing) {
                Text("Plus tard")
            }
        }
    }
}
