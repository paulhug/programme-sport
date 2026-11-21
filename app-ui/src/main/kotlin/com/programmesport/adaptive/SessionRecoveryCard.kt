package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.training.SessionClockWording
import java.math.BigDecimal

/** Guidance over the canonical session. A displayed recovery option never executes by itself. */
@Composable
internal fun SessionRecoveryCard(review: SessionRecoveryState, busy: Boolean, clock: () -> BenchmarkClock,
    send: (TrainingCommand) -> Unit, finish: () -> Unit) {
    val gestureCurrent = trainingGestureCurrent()
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val currentBusy by rememberUpdatedState(busy)
    fun accepts(kind: ActionKind) = !currentBusy && gestureCurrent() && sourceCurrent(review.source) &&
        SessionRecovery.accepts(review, review.source, kind, clock())
    fun act(kind: ActionKind) { if (accepts(kind)) send(TrainingCommand.Act(kind, expectedSession = review.source)) }
    fun seconds(millis: Long) = BigDecimal.valueOf(millis).movePointLeft(3).stripTrailingZeros().toPlainString().replace('.', ',')
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().testTag("training-recovery")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Reprendre une séance conservée", style = MaterialTheme.typography.titleLarge)
            Text("${review.source.actual.size.let { n -> if (n <= 1) "$n série enregistrée conservée" else "$n séries enregistrées conservées" }}. Aucun résultat n’est créé par la reprise.")
            review.duration.issue?.let {
                Text("Durée totale inconnue : ${SessionClockWording.reasonFr(it.name)}.", modifier = Modifier.testTag("training-recovery-total-unknown"))
                if (review.duration.measuredMillis > 0) Text("Segments chronométrés conservés : ${seconds(review.duration.measuredMillis)} s. Ils ne couvrent pas l’interruption inconnue.")
            }
            review.rest?.let {
                Text(if (it.millis == null) "Repos restant inconnu : aucun temps restant n’est supposé. Tu peux reprendre manuellement la suite quand tu es prêt."
                    else "Repos restant connu : ${seconds(it.millis!!)} s${if (review.source.stage == Stage.PAUSED) " · figé pendant la pause" else ""}.",
                    modifier = Modifier.testTag("training-recovery-rest"))
            }
            review.work?.let {
                Text(if (it.millis == null) "Minuteur de travail inconnu. Il ne renseigne pas la durée réellement effectuée ; conserve ou ajuste tes valeurs avant de valider."
                    else "Minuteur de travail : ${seconds(it.millis!!)} s encore connues. Aucune durée effectuée n’en est déduite.",
                    modifier = Modifier.testTag("training-recovery-work"))
            }
            if (ActionKind.RESUME in review.actions) OutlinedButton({ act(ActionKind.RESUME) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("training-recovery-resume")) { Text("Reprendre la même séance") }
            if (ActionKind.PAUSE in review.actions) OutlinedButton({ act(ActionKind.PAUSE) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("training-recovery-pause")) { Text("Mettre la séance en pause") }
            if (ActionKind.READY in review.actions) OutlinedButton({ act(ActionKind.READY) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("training-recovery-ready")) { Text("Je suis prêt · reprendre manuellement la suite") }
            if (ActionKind.RESET_TIMER in review.actions) OutlinedButton({ act(ActionKind.RESET_TIMER) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("training-recovery-reset-work")) { Text("Remettre seulement ce minuteur au départ") }
            if (ActionKind.ABORT in review.actions) TextButton({ if (accepts(ActionKind.ABORT)) finish() }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("training-recovery-finish")) { Text("Voir les options de fin de séance") }
            Text("La durée totale restera inconnue si son origine manque. Reprendre un minuteur ou passer à la suite ne réécrit ni tes séries, ni le temps perdu.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
