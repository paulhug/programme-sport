package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.Goal
import com.programmesport.Observation
import com.programmesport.number
import com.programmesport.GoalLifecycle
import com.programmesport.GoalProgram
import com.programmesport.GoalProgramStatus
import com.programmesport.GoalStatus

/**
 * Le cycle de vie d'un élément — modifier, mettre en pause, archiver, supprimer — écrit une
 * seule fois, pour tous les écrans qui en listent.
 *
 * ## Pourquoi un composant commun
 *
 * « Modifier / Archiver / Supprimer : toujours non livré de façon évidente », demandé depuis
 * plusieurs cycles. Deux raisons distinctes, toutes deux visibles dans le code :
 *
 *  1. **Ce n'était pas découvrable.** Les actions existaient, repliées derrière un lien
 *     « Autres actions » ajouté en 0.36, dans une liste où chaque ligne portait déjà son
 *     libellé complet. Les chercher était le geste normal, pas l'exception.
 *  2. **Archiver n'existait pas.** Entre « mettre en pause » (temporaire) et « supprimer »
 *     (définitif) il n'y avait rien, alors que `GoalStatus.ARCHIVED` était dans le modèle
 *     depuis longtemps et que le moteur le respectait déjà.
 *
 * S'y ajoute une leçon du cycle précédent : `CoachScreen` et `RunningGoalsScreen` listent les
 * mêmes objectifs avec les mêmes actions, et une correction appliquée à l'un avait été oubliée
 * sur l'autre. Deux écrans jumeaux qui se comportent différemment est un défaut de structure,
 * pas d'attention. Ils appellent désormais le même composant : diverger demanderait un effort.
 */
data class LifecycleAction(
    val label: String,
    val detail: String,
    val icon: ImageVector,
    val testTag: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Feuille d'actions d'un élément : son nom, son état, puis une action par ligne.
 *
 * Le contenu défile, comme toute feuille de cette application : une feuille modale n'ouvre pas
 * toujours assez haut sur un téléphone, et sans défilement la dernière action — la plus rare,
 * donc souvent la plus recherchée — devient hors d'atteinte plutôt que simplement plus bas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntityActionsSheet(
    title: String,
    subtitle: String,
    actions: List<LifecycleAction>,
    dismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.pageMargin)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.headingGap),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            actions.forEach { action ->
                val colors = MaterialTheme.colorScheme
                MaterialTheme(colorScheme = if (action.destructive) colors.copy(
                    primary = colors.error, surface = colors.errorContainer, onSurface = colors.onErrorContainer,
                    onSurfaceVariant = colors.onErrorContainer,
                ) else colors) {
                    ListRow("", action.label, action.detail, Modifier.testTag(action.testTag), action.icon, action.onClick)
                }
            }
        }
    }
}

/**
 * Libellé d'état affiché sous le nom, pour que la feuille dise d'où l'on part.
 *
 * `GoalStatus` compte six valeurs, pas cinq : `ABANDONED` existe et n'est pas `ARCHIVED`.
 * Les énumérer toutes plutôt que de fermer sur un `else` : une valeur ajoutée demain doit
 * faire échouer la compilation ici, pas s'afficher sous un libellé qui ne la décrit pas.
 */
private fun statusLabel(status: GoalStatus): String = when (status) {
    GoalStatus.ACTIVE -> "Actif"
    GoalStatus.MAINTAIN -> "En maintien"
    GoalStatus.PAUSED -> "En pause"
    GoalStatus.COMPLETE -> "Terminé"
    GoalStatus.ABANDONED -> "Abandonné"
    GoalStatus.ARCHIVED -> "Archivé"
}

private fun statusLabel(status: GoalProgramStatus): String = when (status) {
    GoalProgramStatus.ACTIVE -> "Actif"
    GoalProgramStatus.PAUSED -> "En pause"
    GoalProgramStatus.COMPLETE -> "Terminé"
    GoalProgramStatus.ARCHIVED -> "Archivé"
}

/**
 * Les quatre actions d'un objectif, dans l'ordre où on les cherche : la plus courante en
 * premier, la définitive en dernier.
 *
 * La confirmation de suppression et sa phrase de conséquences viennent de
 * [GoalLifecycle.deletionConsequences], donc du moteur : deux écrans ne peuvent pas décrire
 * différemment le même geste.
 */
@Composable
fun GoalActionsSheet(
    vm: AppModel,
    goal: Goal,
    programs: List<GoalProgram>,
    dismiss: () -> Unit,
    onEdit: () -> Unit,
) {
    var confirmingDeletion by rememberSaveable { mutableStateOf(false) }
    val paused = goal.status == GoalStatus.PAUSED
    val archived = goal.status == GoalStatus.ARCHIVED
    EntityActionsSheet(
        goal.name,
        "Objectif · ${statusLabel(goal.status)}",
        listOf(
            LifecycleAction("Terminer", "Préparer la validation de cet objectif", SportIcons.Edit, "goal-action-complete") {
                vm.setGoalStatus(goal, GoalStatus.COMPLETE); dismiss()
            },
            LifecycleAction("Modifier", "Nom, cible, échéance et priorité", SportIcons.Edit, "goal-action-edit") {
                dismiss(); onEdit()
            },
            if (paused)
                LifecycleAction("Réactiver", "Revient dans les propositions du moteur", SportIcons.Resume, "goal-action-resume") {
                    vm.setGoalStatus(goal, GoalStatus.ACTIVE); dismiss()
                }
            else
                LifecycleAction("Mettre en pause", "Suspendu temporairement ; rien n'est perdu", SportIcons.Pause, "goal-action-pause") {
                    vm.setGoalStatus(goal, GoalStatus.PAUSED); dismiss()
                },
            if (archived)
                LifecycleAction("Désarchiver", "Redevient un objectif actif", SportIcons.Unarchive, "goal-action-unarchive") {
                    vm.archiveGoal(goal, archived = false); dismiss()
                }
            else
                LifecycleAction("Archiver", "Quitte les propositions et les objectifs suivis, reste consultable", SportIcons.Archive, "goal-action-archive") {
                    vm.archiveGoal(goal, archived = true); dismiss()
                },
            LifecycleAction("Supprimer", "Définitif : l'objectif disparaît, ton journal est conservé", SportIcons.Delete, "goal-action-delete", destructive = true) {
                confirmingDeletion = true
            },
        ),
        dismiss,
    )
    if (confirmingDeletion) Confirm(
        "Supprimer « ${goal.name} » ?",
        GoalLifecycle.deletionConsequences(goal, programs),
        "Supprimer définitivement",
        { confirmingDeletion = false },
    ) {
        vm.deleteGoal(goal.id)
        confirmingDeletion = false
        dismiss()
    }
}

/** Les mêmes quatre actions pour un programme d'objectifs. */
@Composable
fun GoalProgramActionsSheet(
    vm: AppModel,
    program: GoalProgram,
    goals: List<Goal>,
    dismiss: () -> Unit,
    onEdit: () -> Unit,
) {
    key(program.id) {
        val memory: CentralNavigationMemory = androidx.lifecycle.viewmodel.compose.viewModel()
        val owner = rememberVolatileEditorOwner(memory, "program-actions:${program.id}")
        VolatileUiStateHost(memory.editorUiState(owner)) {
            val source = rememberSaveable { program }
            GoalProgramActionsForSource(vm, source, goals, { memory.releaseEditor(owner); dismiss() }, onEdit)
        }
    }
}

@Composable
private fun GoalProgramActionsForSource(
    vm: AppModel, program: GoalProgram, goals: List<Goal>, dismiss: () -> Unit, onEdit: () -> Unit,
) {
    var failure by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmingDeletion by rememberSaveable { mutableStateOf(false) }
    var confirmingArchive by rememberSaveable { mutableStateOf(false) }
    val paused = program.status == GoalProgramStatus.PAUSED
    val archived = program.status == GoalProgramStatus.ARCHIVED
    EntityActionsSheet(
        program.title,
        "Programme · ${statusLabel(program.status)} · ${goals.count { it.programId == program.id }} objectif(s)" + failure?.let { "\n$it" }.orEmpty(),
        listOf(
            LifecycleAction("Modifier", "Titre, description, priorité et échéance par défaut", SportIcons.Edit, "program-action-edit") {
                dismiss(); onEdit()
            },
            if (paused)
                LifecycleAction("Réactiver", "Ses objectifs reviennent dans les propositions", SportIcons.Resume, "program-action-resume") {
                    vm.setProgramStatus(program, GoalProgramStatus.ACTIVE, onError = { failure = it }, onSaved = dismiss)
                }
            else
                LifecycleAction("Mettre en pause", "Ses objectifs sortent des propositions, sans être modifiés", SportIcons.Pause, "program-action-pause") {
                    vm.setProgramStatus(program, GoalProgramStatus.PAUSED, onError = { failure = it }, onSaved = dismiss)
                },
            if (archived)
                LifecycleAction("Désarchiver", "Redevient un programme actif", SportIcons.Unarchive, "program-action-unarchive") {
                    vm.setProgramStatus(program, GoalProgramStatus.ACTIVE, onError = { failure = it }, onSaved = dismiss)
                }
            else
                LifecycleAction("Archiver", "Sort des listes courantes, reste consultable", SportIcons.Archive, "program-action-archive") {
                    confirmingArchive = true
                },
            LifecycleAction("Supprimer", "Définitif : le programme disparaît, ses objectifs restent", SportIcons.Delete, "program-action-delete", destructive = true) {
                confirmingDeletion = true
            },
        ),
        dismiss,
    )
    if(confirmingArchive)Confirm("Archiver « ${program.title} » ?",
        "Le programme quitte les propositions actives. Ses objectifs et tes séances restent disponibles. Tu pourras le désarchiver." + failure?.let { "\n$it" }.orEmpty(),
        "Archiver", {confirmingArchive=false}) { vm.setProgramStatus(program, GoalProgramStatus.ARCHIVED, onError = { failure = it }, onSaved = { confirmingArchive = false; dismiss() }) }
    if (confirmingDeletion) Confirm(
        "Supprimer « ${program.title} » ?",
        GoalLifecycle.deletionConsequences(program, goals),
        "Supprimer définitivement",
        { confirmingDeletion = false },
    ) {
        vm.deleteGoalProgram(program.id)
        confirmingDeletion = false
        dismiss()
    }
}

/**
 * Les deux actions d'une mesure : la corriger, ou la supprimer.
 *
 * Ni pause ni archive : une mesure est un fait daté, pas un projet. Lui inventer un cycle de
 * vie d'objectif ajouterait deux actions sans signification — et un écran qui propose ce qui
 * n'a pas de sens est aussi trompeur qu'un écran qui cache ce qui en a.
 *
 * Identifié au cycle 0.35, resté ouvert jusqu'ici : les mesures étaient créables, et ni
 * modifiables ni supprimables à l'unité. Une valeur saisie de travers n'avait que deux issues,
 * fausser toutes les tendances ou effacer la catégorie entière.
 */
@Composable
fun ObservationActionsSheet(
    observation: Observation,
    label: String,
    dismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmingDeletion by rememberSaveable { mutableStateOf(false) }
    EntityActionsSheet(
        "$label · ${number(observation.value)} ${observation.unit}",
        "Mesure · ${date(observation.at)} · ${observation.source.name}",
        listOf(
            LifecycleAction("Corriger", "Valeur, date, mesure ou contexte", SportIcons.Edit, "measure-action-edit") {
                dismiss(); onEdit()
            },
            LifecycleAction(
                "Supprimer", "Définitif : cette mesure quitte tes tendances",
                SportIcons.Delete, "measure-action-delete", destructive = true,
            ) { confirmingDeletion = true },
        ),
        dismiss,
    )
    if (confirmingDeletion) Confirm(
        "Supprimer cette mesure ?",
        "${number(observation.value)} ${observation.unit}, enregistrée le ${date(observation.at)} " +
            "depuis « ${observation.source.name} ». Elle disparaît des courbes, des moyennes et " +
            "des tendances. Les autres mesures ne bougent pas.",
        "Supprimer définitivement",
        { confirmingDeletion = false },
    ) {
        onDelete()
        confirmingDeletion = false
        dismiss()
    }
}
