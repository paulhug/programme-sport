// ADOPTÉ PAR CLAUDE (2026-10-09) : préparation Work `57467b9`, relue et intégrée au produit.

package com.programmesport.adaptive

import androidx.compose.runtime.saveable.Saver
import com.programmesport.Codec
import com.programmesport.experience.today.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** IDs only; no plan/health/quote payload in Activity saved state. Unknown versions are ignored. */
@Serializable
internal data class ClaudeTodayCheckpoint(
    val version: Int = 1, val key: String, val page: Int, val pageKey: String? = null, val sheet: String? = null,
    val quick: Boolean = false, val why: Boolean = false, val rhythm: Int? = null,
    val segment: Int? = null, val plan: String? = null,
) {
    fun resolve(scene: TodayScene): TodayUi {
        val resolvedPage = scene.pages.indexOfFirst { it.key == pageKey }.takeIf { it >= 0 } ?: page.coerceIn(scene.pages.indices)
        val hero = (scene.pages.getOrNull(resolvedPage) as? DayPage.Today)?.hero as? Hero.Session
        return TodayUi(resolvedPage,sheet,quick,why,
            rhythm?.takeIf { it in scene.rhythm?.days.orEmpty().indices },
            segment?.takeIf { hero != null && hero.planId == plan && it in hero.timeline.segments.indices })
    }
    companion object {
        fun of(key: String,scene: TodayScene,ui: TodayUi) = ClaudeTodayCheckpoint(key=key,page=ui.page,pageKey=scene.pages.getOrNull(ui.page)?.key,sheet=ui.sheet,
            quick=ui.quickActions,why=ui.why,rhythm=ui.rhythmFocus,segment=ui.segmentFocus,
            plan=((scene.pages.getOrNull(ui.page) as? DayPage.Today)?.hero as? Hero.Session)?.planId)
        fun decode(text: String,key: String): ClaudeTodayCheckpoint? = runCatching {
            require(text.length <= 8192)
            Codec.json.decodeFromString<ClaudeTodayCheckpoint>(text).takeIf { it.version == 1 && it.key == key &&
                it.page in 0..100 && (it.sheet == null || it.sheet.length <= 200) && (it.plan == null || it.plan.length <= 200) }
        }.getOrNull()
        fun saver(key: String) = Saver<ClaudeTodayCheckpoint,String>(save={Codec.json.encodeToString(it)},restore={decode(it,key)})
    }
}
