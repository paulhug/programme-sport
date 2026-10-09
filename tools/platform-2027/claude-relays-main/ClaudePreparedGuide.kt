package com.programmesport.adaptive

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.visual.explorer.ExerciseExplorer
import com.programmesport.visual.explorer.ExplorerState
import com.programmesport.visual.guide.GuideScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Worker-built scene, labels and hit zones belong to this exact state. Never apply a stale scene to a new gesture. */
internal data class ClaudePreparedGuide(val owner: ExerciseExplorer,val state: ExplorerState,val scene: GuideScene,val replay: NativeDrawOps)
internal suspend fun prepareClaudeGuide(explorer: ExerciseExplorer,state: ExplorerState,theme: AnatomyTheme) = withContext(Dispatchers.Default) {
    val scene=explorer.scene(state,theme)
    requireNativeGuide(scene)
    ClaudePreparedGuide(explorer,state,scene,NativeDrawOps.compile(listOf(scene.scene.ops),listOf(0f to 0f),scene.scene.viewBox))
}
