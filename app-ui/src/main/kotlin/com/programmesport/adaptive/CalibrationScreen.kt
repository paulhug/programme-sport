package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.time.Clock
import java.util.UUID

@Composable
fun CalibrationForm(
    vm: AppModel,
    state: Snapshot,
    dismiss: () -> Unit,
    preview: (Plan) -> Unit,
    exercise: (Exercise) -> Unit,
    equipment: (Equipment) -> Unit,
) {
    val planner = remember(vm.pack) { CalibrationPlanning(vm.pack) }
    val id by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var selected by rememberSaveable { mutableStateOf("wall_pushup") }
    var query by rememberSaveable { mutableStateOf("") }
    var kg by rememberSaveable(selected) { mutableStateOf("") }
    var warmKg by rememberSaveable(selected) { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("6") }
    var rest by rememberSaveable { mutableStateOf("90") }
    var acknowledged by rememberSaveable(selected, kg, warmKg) { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val e = vm.pack.exercises.first { it.id == selected }
    val inventory = state.input(vm.pack).equipment
    val needed = inventory.filter { it.id in e.equipment }
    val missing = needed.filter { !it.confirmed }
    val weighted = needed.firstOrNull { it.kind != LoadKind.BODYWEIGHT }

    FormDialog("Prendre des repères", dismiss) {
        SignatureSurface(SignatureTone.WARM) {
            Text("Un point de départ, à votre mesure", style = MaterialTheme.typography.headlineSmall)
            Text("Choisissez un mouvement que vous savez exécuter et une difficulté facile aujourd’hui. Les anciens records ne préremplissent pas la charge.")
        }
        Text("01 · Choisir le geste", style = MaterialTheme.typography.titleMedium)
        Field("Rechercher un mouvement", query, { query = it })
        Choose(
            "Exercice à évaluer",
            selected,
            vm.pack.exercises
                .filter {
                    it.id in planner.exerciseIds &&
                        (it.id == selected ||
                            searchText(it.fr + " " + it.en).contains(searchText(query)))
                }
                .associate { it.id to it.fr },
        ) {
            selected = it
            error = null
        }
        // CV-GUIDES-8 : un exercice sans démonstration n'a pas de grand cadre vide ; « Voir l'exercice en détail » reste.
        ExerciseSketchLarge(e.id, Modifier.fillMaxWidth().height(180.dp))
        ExerciseDetailsTag { exercise(e) }
        Text("02 · Régler la dose", style = MaterialTheme.typography.titleMedium)
        missing.forEach { item ->
            Secondary("Confirmer le matériel : ${item.name}") { equipment(item) }
        }
        if (weighted != null) {
            EquipmentLoadField("Charge de travail choisie", kg, weighted) { kg = it }
            EquipmentLoadField("Charge d’échauffement choisie", warmKg, weighted, decimal(kg)) {
                warmKg = it
            }
            Empty(
                "La charge d’échauffement utilise le même matériel et ne dépasse pas celle du travail. Si ces charges ne sont pas faciles à contrôler, choisissez un autre mouvement ou confirmez une charge plus légère."
            )
            if (weighted.confirmed)
                Secondary("Modifier les charges disponibles") { equipment(weighted) }
        } else Text("Poids du corps · aucune charge externe")
        Field(
            "Répétitions par série · 4 à 10",
            reps,
            { reps = it },
            keyboardType = KeyboardType.Number,
        )
        Field(
            "Repos en secondes · 60 à 300",
            rest,
            { rest = it },
            keyboardType = KeyboardType.Number,
        )
        SignatureSurface(SignatureTone.CALM) {
            Text("Votre cadre de travail", style = MaterialTheme.typography.titleMedium)
            Text("2 séries de travail · RIR cible 4 · tempo 2 / 1 / 2")
            Text(TempoInput.example(e.id), style = MaterialTheme.typography.bodySmall)
        }
        Empty(
            "RIR 4 signifie terminer la série en pensant pouvoir faire encore environ 4 répétitions propres. Le RIR réellement ressenti sera à renseigner après chaque série ; il n’est jamais copié depuis la cible."
        )
        Text("03 · Vérifier avant de démarrer", style = MaterialTheme.typography.titleMedium)
        FilterChip(
            acknowledged,
            { acknowledged = !acknowledged },
            label = { Text("J’ai choisi une difficulté facile à contrôler aujourd’hui") },
            modifier = Modifier.testTag("calibration-confirm"),
        )
        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("calibration-error"),
            )
        }
        WideButton("Vérifier la prise de repères", acknowledged && missing.isEmpty()) {
            try {
                fun load(value: String): Load =
                    if (weighted == null) Load(LoadKind.BODYWEIGHT)
                    else
                        Load(
                            weighted.kind,
                            requireNotNull(decimal(value)) {
                                "Choisissez une charge confirmée."
                            },
                            weighted.id,
                            weighted.tare,
                        )
                val p =
                    planner.create(
                        id,
                        selected,
                        load(kg),
                        load(warmKg),
                        inventory,
                        requireNotNull(reps.toIntOrNull()) { "Répétitions invalides." },
                        requireNotNull(rest.toIntOrNull()) { "Repos invalide." },
                        acknowledged,
                    )
                val recommendation =
                    Engine(vm.pack.copy(templates = listOf(p)), Clock.systemUTC())
                        .recommend(state.input(vm.pack))
                val approved = recommendation.plans.find { it.id == p.id }
                requireNotNull(approved) {
                    recommendation.excluded[p.id]?.joinToString(" ; ") ?: recommendation.message
                }
                error = null
                preview(approved)
            } catch (e: IllegalArgumentException) {
                error = e.message ?: "Vérifiez la charge et les quantités."
            } catch (e: IllegalStateException) {
                error = e.message ?: "Matériel à confirmer."
            }
        }
        Empty(
            "Ce parcours établit une dose de travail déclarée, pas un record maximal ni un test réglementaire. Les mouvements complexes, la course et les résultats séparés gauche/droite nécessitent encore des parcours dédiés."
        )
    }
}

@Composable
fun CalibrationSummary(plan: Plan, activity: Activity) {
    val review = CalibrationPlanning.review(plan, activity, System.currentTimeMillis())
    SignatureSurface(SignatureTone.CALM) {
        Text("Bilan de la prise de repères", style = MaterialTheme.typography.labelLarge)
        Text(date(activity.at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (review.usable) "Repère exploitable pour préparer la suite"
            else "Repère à compléter",
            modifier = Modifier.testTag("calibration-summary"),
            style = MaterialTheme.typography.headlineSmall,
        )
        if (review.usable)
            Empty(
                if (System.currentTimeMillis() - activity.at >= 7L * 86400000)
                    "Le repère est documenté. Une reprise progressive sera contrôlée avant de reproposer la séance ; consulter ce bilan ne fait pas avancer les étapes."
                else
                    "Les séries, la technique et la marge déclarées permettent de proposer une séance habituelle à la même dose. La charge n’augmente pas après ce seul repère."
            )
        review.items.forEach { item ->
            if (item.issues.isNotEmpty()) {
                Text(item.step.label())
                item.issues.forEach { Empty(it) }
            }
        }
        if (review.items.isEmpty()) Empty("Aucun travail principal dans cette séance.")
        Empty(
            "Le réalisé reste conservé même si le repère est incomplet. Corrigez uniquement une erreur de saisie ; une valeur non relevée reste inconnue."
        )
    }
}
