package com.programmesport.adaptive

import androidx.compose.runtime.compositionLocalOf
import com.programmesport.ActionKind
import com.programmesport.Session

/** Référence rendue en RAM seulement ; les commandes durables restent les actions métier existantes. */
internal val LocalTrainingSource = compositionLocalOf<Session?> { null }
internal val LocalTrainingSourceCurrent = compositionLocalOf<(Session) -> Boolean> { { true } }

internal fun scopeTrainingCommand(command: TrainingCommand, source: Session?): TrainingCommand {
    if (source == null) return command
    return when (command) {
        is TrainingCommand.Act -> command.copy(expectedSession = source)
        is TrainingCommand.Validate -> command.copy(expectedSession = source)
        is TrainingCommand.Correct -> command.copy(expectedSession = source)
        is TrainingCommand.UndoEdit -> TrainingCommand.Act(ActionKind.UNDO_PLAN_EDIT, expectedSession = source)
    }
}

internal fun expectedTrainingSource(command: TrainingCommand): Session? = when (command) {
    is TrainingCommand.Act -> command.expectedSession
    is TrainingCommand.Validate -> command.expectedSession
    is TrainingCommand.Correct -> command.expectedSession
    is TrainingCommand.UndoEdit -> null
}
