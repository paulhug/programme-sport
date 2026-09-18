package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.Codec
import kotlinx.serialization.encodeToString

/** Drafts survive the removal of all sensitive UI while the local lock is displayed. */
@Composable
internal inline fun <reified T> rememberJsonDraft(initial: T): MutableState<T> =
    rememberSaveable(
        stateSaver =
            Saver<T, String>(
                save = { Codec.json.encodeToString(it) },
                restore = { Codec.json.decodeFromString<T>(it) },
            )
    ) {
        mutableStateOf(initial)
    }
