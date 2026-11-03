package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.DataInventory

/**
 * Gestion des données : ce qui est stocké, combien, et comment en effacer une partie.
 *
 * ## Pourquoi cet écran
 *
 * La recette le déclare bloquant : « effacer les données de test / réinitialiser les données
 * locales sans devoir désinstaller l'application ». Seule la seconde moitié existait, sous la
 * forme d'un lien discret en bas des Paramètres, qui ne disait ni ce qu'il allait effacer ni
 * combien. Créer des objectifs et des programmes fictifs pour tester, puis devoir choisir
 * entre les garder pour toujours et tout perdre, n'est pas un choix raisonnable à proposer.
 *
 * ## Ce qui protège quoi
 *
 * Chaque effacement passe par [ProtectedActionAuthentication], la couche d'authentification système
 * indépendante du modèle de langage. Aucune conversation, aucun texte reçu et aucun document
 * ne peut déclencher ce chemin : il commence par un geste de l'utilisateur sur cet écran et se
 * poursuit par une authentification que l'application ne contourne pas. Le découpage en
 * catégories, lui, vit dans [DataInventory] — donc les réglages ne sont dans aucune catégorie
 * effaçable, et un `kind` oublié est détecté par un test plutôt qu'effacé en silence.
 */
@Composable
internal fun DataManagementScreen(
    vm: AppModel,
    state: Snapshot,
    protectedAction: ProtectedActionAuthentication,
    back: () -> Unit,
    openBackup: () -> Unit,
    openCsvExport: () -> Unit,
    openRestore: () -> Unit,
    openReset: () -> Unit,
    openHealthBackup: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf<String?>(null) }
    val counts = DataInventory.counts(state.entries)
    val total = DataInventory.totalErasable(state.entries)
    val recoveryPoints by vm.journalRecoveryPoints.collectAsStateWithLifecycle()
    val recoveryError by vm.journalRecoveryError.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    Page(
        "Gestion des données",
        "Tout est stocké sur cet appareil. Rien n'est envoyé ailleurs sans une action explicite de ta part.",
    ) {
        Secondary("Retour", back)

        SignatureSurface(SignatureTone.CALM) {
            Overline("CE QUI EST ENREGISTRÉ")
            Text(total.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            Text("entrées actuelles effaçables", style = MaterialTheme.typography.titleMedium)
            Text("Tes réglages, intégrations et préférences ne sont jamais effacés par catégorie.", style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("Sauvegarder et restaurer")
        Text("Deux archives complémentaires : le journal sportif et les sources santé avec leurs corrections.",
            style = MaterialTheme.typography.bodyLarge)
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Journal sportif", style = MaterialTheme.typography.titleLarge)
                Text("Programmes, objectifs, parcours et préférences enregistrées. Les boutons du journal ne sauvegardent pas l’archive santé.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                WideButton("Créer une sauvegarde chiffrée", onClick = openBackup)
                Secondary("Vérifier et restaurer une sauvegarde", openRestore)
                Secondary("Exporter un CSV non chiffré", openCsvExport)
            }
        }
        AutomaticJournalRecoveryPanel(
            points = recoveryPoints?.map { JournalRecoveryPointView(it.id, date(it.at), "${it.entryCount} événement(s)") },
            busy = busy,
            errorFr = recoveryError,
            onLoad = vm::loadJournalRecovery,
            onInspect = vm::inspectJournalRecovery,
        )
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Sources santé", style = MaterialTheme.typography.titleLarge)
                Text("Les données originales et tes corrections, dans leur propre sauvegarde.", style = MaterialTheme.typography.bodyMedium)
                WideButton("Sauvegarde des sources santé et corrections", onClick = openHealthBackup)
            }
        }
        SectionHeader("Effacer par catégorie")
        Text("Un effacement demande une authentification et ne peut pas être annulé depuis l'application. Les états précédents conservés sur cet appareil sont aussi effacés. Un fichier de sauvegarde exporté reste restaurable.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        counts.forEach { (category, count) ->
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(category.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(if (count == 0) "aucune" else "$count entrée(s)", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(category.consequence, style = MaterialTheme.typography.bodyMedium)
                    if (count > 0) Secondary("Effacer : ${category.title}") { confirming = category.id }
                    else Text("Rien à effacer dans cette catégorie.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Panel("Tout réinitialiser") {
            Empty(
                "Efface l'intégralité du journal local, ses révisions et les caches, et remet " +
                    "les intégrations à zéro, sans passer par une désinstallation."
            )
            // « L'application redevient celle du premier lancement » était faux d'un détail, et
            // c'est exactement le genre de détail qu'une recette signale comme un bug : au
            // premier lancement il n'y a aucun modèle, et la réinitialisation n'en supprime
            // pas. Le taire aurait fait passer un choix délibéré pour un oubli.
            Empty(
                "Le modèle local installé, lui, reste : ce ne sont pas tes données, et le " +
                    "retélécharger coûterait plusieurs centaines de mégaoctets. Pour le " +
                    "supprimer, passe par Paramètres → Assistant / IA."
            )
            Secondary("Réinitialiser toutes les données locales", openReset)
        }
    }

    confirming?.let { id ->
        DataInventory.categories.firstOrNull { it.id == id }?.let { category ->
            val count = DataInventory.count(state.entries, category)
            Confirm(
                "Effacer « ${category.title} » ?",
                "$count entrée(s) seront effacées. ${category.consequence} " +
                    "Cette action ne peut pas être annulée depuis l'application.",
                "Effacer $count entrée(s)",
                { confirming = null },
            ) {
                // L'authentification système est la barrière, pas la boîte de dialogue :
                // une confirmation visuelle seule serait franchissable par n'importe quel
                // chemin qui appellerait ce composable.
                protectedAction.request("Effacer la catégorie « ${category.title} »") {
                    vm.deleteCategory(category.id)
                }
                confirming = null
            }
        }
    }
}
