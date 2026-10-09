package com.programmesport.adaptive

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.visual.explorer.Selection
import com.programmesport.visual.guide.TouchTarget
import com.programmesport.visual.explorer.ExerciseExplorer
import com.programmesport.visual.explorer.ExplorerState
import com.programmesport.visual.guide.GuideScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** ADOPTÉ PAR CLAUDE (2026-10-09, préparation Work `7c90ff3`). Worker-built scene, labels and hit zones belong to this exact state. Never apply a stale scene to a new gesture. */
internal data class ClaudePreparedGuide(val owner: ExerciseExplorer,val state: ExplorerState,val scene: GuideScene,val replay: NativeDrawOps,val requested: ExplorerState=state,val theme: AnatomyTheme=AnatomyTheme.LIGHT,val restoreValidated: Boolean=false)
internal suspend fun prepareClaudeGuide(explorer: ExerciseExplorer,state: ExplorerState,theme: AnatomyTheme,referenceBounds: Bounds?=null,validateRestoredSelection: Boolean=false,selectionAllowed: (ExplorerState,TouchTarget)->Boolean={s,t->t !is TouchTarget.Muscle || com.programmesport.visual.explorer.Layer.MUSCLES in s.layers}) = withContext(Dispatchers.Default) {
    require(listOf(state.t,state.zoom,state.panX,state.panY).all {it.isFinite()} && state.zoom in ExerciseExplorer.MIN_ZOOM..ExerciseExplorer.MAX_ZOOM)
    var resolved=state
    referenceBounds?.let {box->
        val mx=box.width/2*(1-1/state.zoom);val my=box.height/2*(1-1/state.zoom)
        resolved=resolved.copy(panX=state.panX.coerceIn(-mx,mx),panY=state.panY.coerceIn(-my,my))
    }
    fun sceneFor(s: ExplorerState)=explorer.scene(s,theme).let {it.copy(touch=it.touch.filter {zone->selectionAllowed(s,zone.target)})}
    var scene=sceneFor(resolved)
    val target=when(val selection=resolved.selection) {
        is Selection.Muscle->TouchTarget.Muscle(selection.structure)
        is Selection.Marker->TouchTarget.Marker(selection.anchor)
        is Selection.Joint->TouchTarget.Joint(selection.code)
        else->null
    }
    if(validateRestoredSelection && target!=null && scene.touch.none {it.target==target}) {
        resolved=resolved.copy(selection=null);scene=sceneFor(resolved)
    }
    requireNativeGuide(scene)
    ClaudePreparedGuide(explorer,resolved,scene,NativeDrawOps.compile(listOf(scene.scene.ops),listOf(0f to 0f),scene.scene.viewBox),state,theme,validateRestoredSelection)
}
