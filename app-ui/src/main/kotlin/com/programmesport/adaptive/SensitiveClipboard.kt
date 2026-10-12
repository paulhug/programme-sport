package com.programmesport.adaptive

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle

/**
 * Copie marquée sensible (relais Work C02, `AssistantCopyPolicy`) : le système masque l'aperçu du
 * presse-papiers. Indice de rendu, pas une protection d'accès ; la copie reste un geste volontaire.
 */
internal object SensitiveClipboard {
    fun copy(context: Context, label: String, text: String) {
        val clip = ClipData.newPlainText(label, text)
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
    }
}
