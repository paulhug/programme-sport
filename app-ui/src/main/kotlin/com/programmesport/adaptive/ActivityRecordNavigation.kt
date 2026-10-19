package com.programmesport.adaptive

import androidx.compose.runtime.staticCompositionLocalOf
import com.programmesport.Activity

/** Intentions vers l'hôte existant : aucune écriture, donnée ou navigation persistée ici. */
internal data class ActivityRecordNavigation(
    val correct:(Activity)->Unit,
    val remove:(Activity,()->Unit)->Unit,
    val openTrace:(Activity,String,()->Unit)->Unit,
    val restoreTrace:(Activity)->Unit,
)
internal val LocalActivityRecordNavigation=staticCompositionLocalOf<ActivityRecordNavigation?> {null}
