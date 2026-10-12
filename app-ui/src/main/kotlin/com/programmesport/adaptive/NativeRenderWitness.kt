package com.programmesport.adaptive

/** Opt-in, fixed-size SDK witnesses. No URL, coordinate, route, frame image or persistent state.
 * A fully rendered SDK frame does not prove map/ground alignment or visible marker placement. */
internal class NativeRenderWitness {
    private var attached=false
    private var styleReady=false
    private var epoch=0L
    private var enabled=false
    private var frames=0L
    private var fullFrames=0L
    private var failures=0L
    private var lastFrameNanos:Long?=null
    private var baseline:NativeTileCounts?=null
    @Synchronized fun attach() {attached=true;styleReady=false}
    @Synchronized fun detach() {attached=false;styleReady=false;lastFrameNanos=null}
    @Synchronized fun requested(generation:Long) {epoch=generation;styleReady=false;lastFrameNanos=null}
    @Synchronized fun ready(generation:Long) {if(attached && epoch==generation)styleReady=true}
    @Synchronized fun begin(tiles:NativeTileCounts) {
        enabled=true;frames=0;fullFrames=0;failures=0;lastFrameNanos=null;baseline=tiles
    }
    @Synchronized fun end() {enabled=false;frames=0;fullFrames=0;failures=0;lastFrameNanos=null;baseline=null}
    @Synchronized fun frame(fullyRendered:Boolean,nowNanos:Long) {
        if(!enabled || !attached || nowNanos<0)return
        frames++;if(fullyRendered)fullFrames++;lastFrameNanos=nowNanos
    }
    @Synchronized fun failure() {if(enabled && attached)failures++}
    @Synchronized fun snapshot(nowNanos:Long,tiles:NativeTileCounts):NativeRenderSnapshot? {
        if(!enabled)return null
        val age=lastFrameNanos?.takeIf {nowNanos>=it}?.let {(nowNanos-it)/1_000_000}
        return NativeRenderSnapshot(attached,styleReady,frames,fullFrames,failures,age,
            tiles.since(requireNotNull(baseline)))
    }
}
internal data class NativeRenderSnapshot(val attached:Boolean,val styleReady:Boolean,val frames:Long,
    val fullFrames:Long,val failures:Long,val lastFrameAgeMs:Long?,val tiles:NativeTileCounts)
