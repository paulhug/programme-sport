package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import java.util.UUID

/** Regroupement des vrais protocoles Benchmark ; aucun score de substitution. */
@Composable
internal fun AssessmentBatteryScreen(vm: AppModel, back: () -> Unit, protocol: (String, Boolean) -> Unit) {
    val snapshot by vm.sportState.collectAsState()
    val busy by vm.busy.collectAsState()
    var creating by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("Mes repères") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val current = snapshot
    BackHandler(onBack = back)
    Page("Batteries d’évaluation", "Chaque résultat conserve son protocole et ses conditions. Les épreuves manquantes restent manquantes.") {
        Secondary("Retour aux tests", back)
        ExplainedAction("Créer une batterie Luc Léger, tractions et gainage", buildList {
            if (current == null) add("Lecture du journal en cours")
            if (busy) add("Une opération est en cours")
            if (listOf("leger_20m", "pullup_max", "plank_120").any { id -> vm.pack.tests.none { it.id == id && it.guided != null } }) add("Un protocole de cette batterie manque au catalogue.")
        }, Modifier.testTag("battery-create")) { creating = true }
        if (current != null) {
            if (current.batteries.isEmpty()) Empty("Aucune batterie enregistrée. Créer une batterie ne réalise aucune épreuve.")
            current.batteries.forEach { battery ->
                Secondary(battery.name) { selected = battery.id }
            }
            val battery = current.batteries.firstOrNull { it.id == selected }
            if (battery != null) {
                val results = current.resultsFor(battery.id)
                val calculated = computed(current.revision, battery.id) {
                    AssessmentBatteryEngine.build(vm.pack, current.input, current.tests, battery, results, System.currentTimeMillis())
                }
                val report = calculated.value
                SectionHeader(battery.name)
                Text(when (battery.status) {
                    AssessmentBattery.Status.PLANNED -> "Prévue"
                    AssessmentBattery.Status.IN_PROGRESS -> "En cours"
                    AssessmentBattery.Status.PARTIAL -> "Interrompue · résultats conservés"
                    AssessmentBattery.Status.COMPLETED -> "Terminée"
                    AssessmentBattery.Status.ABANDONED -> "Abandonnée · résultats conservés"
                }, Modifier.testTag("battery-status"))
                report?.let { Text(it.overall, Modifier.testTag("battery-review")) }
                calculated.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                battery.items.sortedBy { it.order }.forEach { item ->
                    val p = vm.pack.tests.firstOrNull { it.id == item.protocolId }
                    val attached = results.singleOrNull { it.itemId == item.id }
                    SignatureSurface(SignatureTone.CALM) {
                        Text("${item.order}. ${p?.name ?: "Protocole indisponible"}", style = MaterialTheme.typography.titleMedium)
                        Text(attached?.let { "Résultat : ${number(it.result.value)} ${p?.unit.orEmpty()} · ${date(it.result.at)}" }
                            ?: "Épreuve non réalisée · aucun zéro ni échec", Modifier.testTag("battery-result-${item.id}"))
                        report?.stages?.firstOrNull { it.item.id == item.id }?.let { stage ->
                            Text(stage.briefing)
                            stage.preparation.forEach { Text(it) }
                            stage.blockers.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                        if (attached != null) {
                            Secondary("Consulter ou corriger ce résultat") { protocol(item.protocolId, true) }
                        } else if (battery.status != AssessmentBattery.Status.ABANDONED) {
                            ExplainedAction("Passer l’épreuve : ${p?.name.orEmpty()}", buildList {
                                addAll(report?.stages?.firstOrNull { it.item.id == item.id }?.blockers.orEmpty())
                                if (report == null) add("Préparation de la batterie en cours.")
                                if (p?.guided == null) add("Ce protocole n’est pas disponible en test guidé.")
                                if (current.input.live) add("Terminez la séance ou le test en cours.")
                                if (busy) add("Une opération est en cours")
                            }) { protocol(item.protocolId, false) }
                            // Association volontaire, y compris après fermeture du processus : la mesure existe déjà.
                            current.tests.filter { it.protocol == item.protocolId }.sortedByDescending { it.at }.take(5).forEach { result ->
                                TextButton({ vm.run { vm.repo.recordBatteryResult(vm.pack, battery.id, item.id, result) } }, enabled = !busy) {
                                    Text("Associer le relevé du ${date(result.at)} : ${number(result.value)} ${p?.unit.orEmpty()}")
                                }
                            }
                            if (current.missingResultLinks.any { it.batteryId == battery.id && it.itemId == item.id })
                                Text("Le résultat associé a été retiré du journal. Il reste manquant.")
                        }
                    }
                }
                if (battery.status != AssessmentBattery.Status.ABANDONED) {
                    if (battery.status == AssessmentBattery.Status.PARTIAL) Secondary("Reprendre la batterie") {
                        vm.run { vm.repo.setAssessmentBatteryStatus(battery.id, AssessmentBattery.Status.IN_PROGRESS) }
                    } else Secondary("Interrompre · conserver les résultats") {
                        vm.run { vm.repo.setAssessmentBatteryStatus(battery.id, AssessmentBattery.Status.PARTIAL) }
                    }
                    ExplainedAction("Terminer la batterie", buildList {
                        if (results.size != battery.items.size) add("Des épreuves restent manquantes.")
                        if (busy) add("Une opération est en cours")
                    }) { vm.run { vm.repo.setAssessmentBatteryStatus(battery.id, AssessmentBattery.Status.COMPLETED) } }
                }
                TextButton({ removing = battery.id }, enabled = !busy) { Text("Retirer ce regroupement") }
            }
        }
    }
    if (creating) FormDialog("Nouvelle batterie", { creating = false }) {
        Field("Nom de la batterie", title, { title = it })
        Text("Luc Léger, tractions, gainage. Les tests conservent leurs préparations, conditions et gardes de récupération.")
        ExplainedAction("Créer", if (title.isBlank() || title.length > 200) listOf("Indiquez un nom de 1 à 200 caractères.") else if (busy) listOf("Une opération est en cours") else emptyList()) {
            val battery = AssessmentBattery(UUID.randomUUID().toString(), title.trim(), listOf(
                BatteryItem("leger", "leger_20m", 1), BatteryItem("pullup", "pullup_max", 2), BatteryItem("plank", "plank_120", 3)), createdAt = System.currentTimeMillis())
            vm.run { vm.repo.saveAssessmentBattery(vm.pack, battery); selected = battery.id; creating = false }
        }
    }
    removing?.let { id -> Confirm("Retirer cette batterie ?", "Les résultats de tests sont conservés. Seul leur regroupement est retiré.", "Retirer", { removing = null }) {
        vm.run { vm.repo.delete("assessment_battery", id); removing = null; selected = null }
    } }
}
