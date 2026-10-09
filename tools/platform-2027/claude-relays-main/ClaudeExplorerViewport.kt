package com.programmesport.adaptive

import com.programmesport.anatomy.Bounds

/** PRÉPARATION PLATEFORME — NON NORMATIVE. The fitted marker frame and reducer's reference
 * center may differ. Preserve the fit at zoom=1 and the reducer's zoom focus at all zooms.
 * No creative geometry changes; identical transform for replay, labels and inverse hit-test. */
internal data class ClaudeExplorerViewport(val native: AndroidSceneViewport,val replayPanX:Float,val replayPanY:Float) {
    companion object {
        fun create(frame:ClaudePreparedGuide,reference:Bounds,width:Float,height:Float):ClaudeExplorerViewport? {
            val box=frame.scene.scene.viewBox;val state=frame.state
            if(!listOf(reference.left,reference.right,reference.top,reference.bottom,state.zoom,state.panX,state.panY).all {it.isFinite()} || state.zoom<=0)return null
            val k=1.0-1.0/state.zoom
            val dx=((reference.left.toDouble()+reference.right)-(box.left.toDouble()+box.right))/2
            val dy=((reference.top.toDouble()+reference.bottom)-(box.top.toDouble()+box.bottom))/2
            val panX=(state.panX+dx*k).toFloat();val panY=(state.panY+dy*k).toFloat()
            val viewport=AndroidSceneViewport.create(box.left,box.top,box.right,box.bottom,width,height,state.zoom,panX,panY) ?: return null
            return ClaudeExplorerViewport(viewport,panX,panY)
        }
    }
}
