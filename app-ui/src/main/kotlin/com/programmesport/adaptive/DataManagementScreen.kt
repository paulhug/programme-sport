package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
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

    Page(
        "Gestion des données",
        "Tout est stocké sur cet appareil. Rien n'est envoyé ailleurs sans une action explicite de votre part.",
    ) {
        Secondary("Retour", back)

        Panel("Ce qui est enregistré") {
            Metric(total.toString(), "entrées", "Total effaçable")
            Empty(
                "Le compte porte sur les entrées actuelles. Vos réglages, vos intégrations et " +
                    "vos préférences n'en font pas partie et ne sont jamais effacés par catégorie."
            )
        }

        Panel("Avant d'effacer") {
            Empty("Un effacement ne peut pas être annulé depuis l'application. Une sauvegarde chiffrée, elle, se restaure.")
            Empty("Deux fichiers complémentaires : le journal sportif (programmes, objectifs, parcours et préférences enregistrées), puis les sources santé et leurs corrections. Les boutons du journal ci-dessous ne sauvegardent pas l’archive santé.")
            WideButton("Créer une sauvegarde chiffrée", onClick = openBackup)
            Secondary("Exporter un CSV non chiffré", openCsvExport)
            Secondary("Vérifier et restaurer une sauvegarde", openRestore)
            WideButton("Sauvegarde des sources santé et corrections", onClick = openHealthBackup)
        }

        Panel("Effacer par catégorie") {
            Empty(
                "Pour nettoyer les objectifs et programmes créés pendant un test sans perdre " +
                    "le reste. Chaque effacement demande une authentification."
            )
            counts.forEach { (category, count) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(category.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (count == 0) "aucune" else "$count entrée(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Empty(category.consequence)
                if (count > 0) Secondary("Effacer : ${category.title}") { confirming = category.id }
                else Empty("Rien à effacer dans cette catégorie.")
                GroupDivider()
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
                "Le modèle local installé, lui, reste : ce ne sont pas vos données, et le " +
                    "retélécharger coûterait plusieurs centaines de mégaoctets. Pour le " +
                    "supprimer, passez par Assistant → outils → Modèle local."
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
