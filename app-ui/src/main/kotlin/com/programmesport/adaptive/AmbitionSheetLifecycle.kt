@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.*

/** A sheet hidden by Android/Material must also leave its host composition.
 * Initial Hidden is not a dismissal: Material animates the first presentation from that state.
 * The shared callback delivers dismissal once and retains the canonical-writing guard.
 */
@Composable
internal fun rememberAmbitionSheetDismissal(
    sheetState: SheetState,
    writing: Boolean,
    onDismissRequest: () -> Unit,
): () -> Unit {
    val writingNow by rememberUpdatedState(writing)
    val closeNow by rememberUpdatedState(onDismissRequest)
    var presented by remember(sheetState) { mutableStateOf(false) }
    var delivered by remember(sheetState) { mutableStateOf(false) }
    val dismiss = remember(sheetState) {
        {
            if (!writingNow && !delivered) {
                delivered = true
                closeNow()
            }
        }
    }
    LaunchedEffect(sheetState) {
        snapshotFlow { sheetState.currentValue to writingNow }.collect { (value, _) ->
            if (value != SheetValue.Hidden) presented = true
            else if (presented) dismiss()
        }
    }
    return dismiss
}
