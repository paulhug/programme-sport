package com.programmesport.adaptive

import androidx.compose.runtime.staticCompositionLocalOf
import com.programmesport.Activity

/** Intentions vers l'hôte existant : aucune écriture, donnée ou navigation persistée ici. */
internal data class ActivityRecordNavigation(
    val correct:(Activity)->Unit,
    val remove:(Activity,()->Unit)->Unit,
    val openTrace:(Activity,String,()->Unit)->Unit,
    val restoreTrace:(Activity)->Unit,
    /** « Refaire avec le fantôme » : ouvre le planificateur sur la trace, la référence reste en mémoire. */
    val ghostReplay:((Activity,GhostReplayPlan,()->Unit)->Unit)?=null,
)
internal val LocalActivityRecordNavigation=staticCompositionLocalOf<ActivityRecordNavigation?> {null}
