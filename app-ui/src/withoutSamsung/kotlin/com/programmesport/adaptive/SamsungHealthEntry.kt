package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

internal suspend fun requestSamsungSyncPermissions(activity: android.app.Activity): Boolean =
    error("Samsung Health n’est pas disponible dans cette version.")

/** An explicit unavailable screen, never a source that simulates readings. */
@Composable
fun SamsungHealthEntry(historyCatchUpOnly: Boolean = false, dismiss: () -> Unit) {
    Page("Samsung Health", "Health Connect reste disponible.") {
        Secondary("Retour",dismiss)
        Text("Utilise Health Connect pour retrouver tes données Santé.")
    }
}
