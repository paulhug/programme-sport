package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.lifecycle.viewmodel.compose.viewModel

/** Private navigation/filter text uses the same RAM registry as unfinished editors.
 * Android retains only the random owner token; rotation keeps the VM's fields, and the
 * existing CentralNavigationMemory data epoch clears every one of these source slots. */
@Composable
internal fun PrivateSurfaceStateHost(prefix:String,content:@Composable ()->Unit) {
    val memory:CentralNavigationMemory=viewModel()
    key(prefix) {
        val owner=rememberVolatileEditorOwner(memory,prefix)
        VolatileUiStateHost(memory.editorUiState(owner),content)
    }
}
