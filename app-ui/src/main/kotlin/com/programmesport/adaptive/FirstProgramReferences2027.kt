package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.LoadKind

/** The first step stays a preview. The existing placement screen owns time selection and P4 confirmation. */
@Composable
internal fun FirstProgramReferences2027(read: FirstProgramReferenceRead, current: Boolean,
    onSession: (PathSessionCandidate) -> Unit, onPlace: ((PathSessionCandidate) -> Unit)?,
    onRefresh: () -> Unit, onClarify: (() -> Unit)?, onReviewWeek: (() -> Unit)? = LocalWeekReview.current,
    onChooseConditions: ((String) -> Unit)? = null, onOpenTest: ((String) -> Unit)? = null,
    onRecordWeight: (() -> Unit)? = null,
) {
    if (read.unknownLabels.isEmpty()) return
    var alternatives by rememberSaveable(read.measurementSessions.map { it.candidate.id }) { mutableStateOf(false) }
    SignatureSurface(SignatureTone.CALM, Modifier.fillMaxWidth().testTag("first-program-references")) {
        Text("D'abord, tes premiers repères", style = MaterialTheme.typography.titleLarge)
        Text("Niveau encore inconnu : " + read.unknownLabels.joinToString(" · "), Modifier.testTag("first-program-unknown"))
        Text("Tu peux garder ton programme sans connaître ces valeurs. Des séries, tests ou mesures réellement enregistrés pourront préciser tes repères, selon leurs conditions de comparaison.")
        read.noticeFr?.let { Text(it) }
        if (!current || !read.sourceCurrent || !read.actionable) {
            if (read.noticeFr == null) Text("Ton journal a changé. Relis le programme avant de choisir une mesure.")
            OutlinedButton(onRefresh, Modifier.fillMaxWidth().testTag("first-program-refresh")) { Text("Relire mon programme") }
            if (!read.sourceCurrent) onClarify?.let { clarify -> TextButton(clarify,
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first-program-conditions")) { Text("Relire les conditions enregistrées") } }
        } else {
            read.needs.forEach { need ->
                HorizontalDivider()
                Column(Modifier.fillMaxWidth().testTag("first-reference-need-${need.id}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(need.labelFr, style = MaterialTheme.typography.titleMedium)
                    need.explanationFr?.let { Text(it) }
                    val preparations = read.measurementSessions.filter { it.candidate.id in need.calibrationSessionIds }
                    if (preparations.isNotEmpty()) Text("À préparer dans : " + preparations.map { it.titleFr }.distinct().joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall)
                    else if (need.protocols.isEmpty() && need.reference?.kind !in setOf(
                            com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT, com.programmesport.programme.ProgramSheet.Kind.CARDIO))
                        Text("Aucune séance de calibration correspondant à ce repère n’est actuellement disponible. Il reste inconnu.", style = MaterialTheme.typography.bodySmall)
                    if (need.reference?.kind == com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT) {
                        onRecordWeight?.let { record -> OutlinedButton(record,
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first-reference-record-weight")) { Text("Saisir une mesure de poids") } }
                    }
                    if (need.protocols.isNotEmpty()) {
                        Text("Mesure standardisée disponible", style = MaterialTheme.typography.labelLarge)
                        need.protocols.groupBy { it.requirementId }.forEach { (requirement, protocols) ->
                            protocols.forEach { protocol ->
                                Text(protocol.option.labelFr ?: protocol.option.protocol.name, style = MaterialTheme.typography.titleSmall)
                                protocol.conditionsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                                if (!protocol.selected) Text("Le protocole, la prise ou les conditions ne sont pas encore tous confirmés. Aucun choix n’est fait à ta place.")
                                if (protocol.blockersFr.isNotEmpty()) {
                                    Text("Avant ce test", style = MaterialTheme.typography.labelLarge)
                                    protocol.blockersFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                                }
                                if (protocol.canOpen && onOpenTest != null) OutlinedButton({ onOpenTest(protocol.option.protocol.id) },
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first-reference-test-${protocol.requirementId}-${protocol.option.protocol.id}")) {
                                    Text(if (protocol.blockersFr.isEmpty()) "Préparer ce test" else "Voir le test et ses prérequis")
                                }
                            }
                            if (onChooseConditions != null) OutlinedButton({ onChooseConditions(requirement) },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first-reference-conditions-$requirement")) {
                                Text("Choisir le protocole et ses conditions")
                            } else onClarify?.let { clarify -> OutlinedButton(clarify, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text("Choisir le protocole et ses conditions")
                            } }
                        }
                        Text("Le choix est relu avant d’être conservé dans l’ambition. Le test vérifie ensuite ses prérequis et demande une confirmation ; l’ouvrir ne crée aucun résultat.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            val first = read.measurementSessions.firstOrNull()
            if (first != null) {
                Text("Premiers repères en séance", style = MaterialTheme.typography.titleMedium)
                Text("Ces propositions de calibration gardent les consignes du programme. Une sortie facile ne remplace pas le résultat d’un test chronométré.", style = MaterialTheme.typography.bodyMedium)
                if (first.candidate.plan.steps.any { it.load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND) && it.load.kg == null })
                    Text("Une charge inconnue reste à préciser explicitement pour les séries ; aucune charge mesurée n'est supposée.", style = MaterialTheme.typography.bodyMedium)
                Button({ onSession(first.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first-program-measure")) {
                    Text("Voir la séance de repères : ${first.titleFr}")
                }
                if (read.measurementSessions.size > 1) TextButton({ alternatives = !alternatives },
                    Modifier.heightIn(min = 48.dp).testTag("first-program-alternatives")) {
                    Text(if (alternatives) "Replier les autres propositions" else "Autres séances ou jours proposés")
                }
                read.measurementSessions.forEachIndexed { index, session ->
                    if (index == 0 || alternatives) {
                        Column(Modifier.fillMaxWidth().testTag("first-program-session-$index"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(session.titleFr, style = MaterialTheme.typography.titleMedium)
                        Text(session.timingFr, style = MaterialTheme.typography.bodySmall)
                        if (index > 0) OutlinedButton({ onSession(session.candidate) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Voir cette séance de repères") }
                        onPlace?.let { place -> TextButton({ place(session.candidate) }, Modifier.heightIn(min = 48.dp).testTag("first-program-place-$index")) {
                            Text("Choisir son créneau et vérifier")
                        } }
                        }
                    }
                }
                Text("Ouvrir l'aperçu n'enregistre aucun résultat. Choisir un créneau mène à une confirmation séparée.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("Aucune séance de calibration correspondante n’est actuellement proposée. Un test listé ci-dessus garde ses propres conditions et prérequis ; aucune dose n’est inventée pour le débloquer.")
                onClarify?.let { clarify -> OutlinedButton(clarify, Modifier.fillMaxWidth().testTag("first-program-conditions")) { Text("Préciser les conditions de mon programme") } }
            }
            onReviewWeek?.let { review ->
                TextButton(review, Modifier.heightIn(min = 48.dp).testTag("first-program-week")) { Text("Relire la semaine de mes objectifs actifs") }
                Text("La semaine globale peut contenir d'autres objectifs et d'autres séances. Sa proposition est relue avant toute adoption.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
