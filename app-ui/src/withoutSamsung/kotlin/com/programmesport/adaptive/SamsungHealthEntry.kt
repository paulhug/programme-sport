package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

internal suspend fun requestSamsungSyncPermissions(activity: android.app.Activity): Boolean =
    error("Le SDK Samsung Health n'est pas disponible dans cette version.")

/** An explicit unavailable screen, never a source that simulates readings. */
@Composable
fun SamsungHealthEntry(historyCatchUpOnly: Boolean = false, dismiss: () -> Unit) {
    Page("Samsung Health direct", "Cette version ne contient pas le SDK Samsung.") {
        Secondary("Retour",dismiss)
        Text("Installez la version de recette Samsung préparée avec le SDK officiel. Health Connect reste disponible dans cette version.")
    }
}
