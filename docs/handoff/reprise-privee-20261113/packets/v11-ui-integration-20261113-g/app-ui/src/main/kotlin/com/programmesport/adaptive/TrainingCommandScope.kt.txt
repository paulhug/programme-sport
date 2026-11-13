package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.programmesport.ActionKind
import com.programmesport.Session
import com.programmesport.AssistantGateway
import com.programmesport.Codec
import com.programmesport.experience.training.LiveScene

/** Référence rendue en RAM seulement ; les commandes durables restent les actions métier existantes. */
internal val LocalTrainingSource = compositionLocalOf<Session?> { null }
internal val LocalTrainingSourceCurrent = compositionLocalOf<(Session) -> Boolean> { { true } }

/** Seule l'empreinte d'autorité peut survivre à une recréation, jamais une copie de la séance. */
internal fun trainingConfirmationRevision(source: Session?, scene: LiveScene, targetId: String): String {
    val payload = source?.let { Codec.json.encodeToString(Session.serializer(), it) } ?: scene.toString()
    return AssistantGateway.digest(("${targetId.length}:$targetId$payload").toByteArray(Charsets.UTF_8))
}

internal fun scopeTrainingCommand(command: TrainingCommand, source: Session?): TrainingCommand {
    if (source == null) return command
    return when (command) {
        is TrainingCommand.Act -> if (command.expectedSession != null) command else command.copy(expectedSession = source)
        is TrainingCommand.Validate -> if (command.expectedSession != null) command else command.copy(expectedSession = source)
        is TrainingCommand.Correct -> if (command.expectedSession != null) command else command.copy(expectedSession = source)
        is TrainingCommand.UndoEdit -> TrainingCommand.Act(ActionKind.UNDO_PLAN_EDIT, expectedSession = source)
    }
}

internal fun expectedTrainingSource(command: TrainingCommand): Session? = when (command) {
    is TrainingCommand.Act -> command.expectedSession
    is TrainingCommand.Validate -> command.expectedSession
    is TrainingCommand.Correct -> command.expectedSession
    is TrainingCommand.UndoEdit -> null
}

internal val LocalTrainingGestureCurrent = compositionLocalOf<(() -> Boolean)?> { null }

/** The captured lease belongs to this rendering, never to a later foreground epoch. */
@Composable
internal fun trainingGestureCurrent(): () -> Boolean {
    LocalTrainingGestureCurrent.current?.let { return it }
    val authority = LocalJournalGestureAuthority.current
    val lease = journalGestureLease()
    return { authority == null || authority.accepts(lease) }
}
