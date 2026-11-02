package com.programmesport.adaptive

/** Opt-in, fixed-size SDK witnesses. No URL, coordinate, route, frame image or persistent state.
 * A fully rendered SDK frame does not prove map/ground alignment or visible marker placement. */
internal class NativeRenderWitness(
    private val clock:()->Long = {android.os.SystemClock.elapsedRealtimeNanos()},
) {
    private var attached=false
    private var styleReady=false
    private var epoch=0L
    private var enabled=false
    private var frames=0L
    private var fullFrames=0L
    private var failures=0L
    private var lastFrameNanos:Long?=null
    private var baseline:NativeTileCounts?=null
    private var openedAt:Long?=null
    private var requestedAt:Long?=null
    private var styleAt:Long?=null
    private var firstFrameAt:Long?=null
    private var firstFullFrameAt:Long?=null
    private var firstTileLoadedAt:Long?=null
    private val tileEvents=LongArray(NativeTileOperation.entries.size)
    private var intervals=NativeFrameIntervals()
    @Synchronized fun attach() {attached=true;styleReady=false}
    @Synchronized fun detach() {attached=false;styleReady=false;lastFrameNanos=null;requestedAt=null}
    @Synchronized fun requested(generation:Long) {
        epoch=generation;styleReady=false;lastFrameNanos=null
        requestedAt=clock().takeIf {enabled && attached && validTime(it)}
        styleAt=null;firstFrameAt=null;firstFullFrameAt=null;firstTileLoadedAt=null
    }
    @Synchronized fun ready(generation:Long) {
        if(!attached || epoch!=generation)return
        styleReady=true
        val now=clock()
        if(enabled && styleAt==null && validTime(now) && requestedAt?.let {now>=it}==true)styleAt=now
    }
    @Synchronized fun begin(tiles:NativeTileCounts) {
        end()
        openedAt=clock().takeIf {it>=0};enabled=true;baseline=tiles
    }
    @Synchronized fun end() {
        enabled=false;frames=0;fullFrames=0;failures=0;lastFrameNanos=null;baseline=null
        openedAt=null;requestedAt=null;styleAt=null;firstFrameAt=null;firstFullFrameAt=null
        firstTileLoadedAt=null;tileEvents.fill(0);intervals=NativeFrameIntervals()
    }
    @Synchronized fun frame(fullyRendered:Boolean,nowNanos:Long=clock()) {
        if(!enabled || !attached || !validTime(nowNanos) || lastFrameNanos?.let {nowNanos<it}==true)return
        frames=nativeRenderAdd(frames,1)
        if(fullyRendered)fullFrames=nativeRenderAdd(fullFrames,1)
        lastFrameNanos?.let {intervals=intervals.add(nowNanos-it)}
        lastFrameNanos=nowNanos
        // A pre-style/background frame is not a loaded map, even if the SDK calls it complete.
        if(styleReady && styleAt?.let {nowNanos>=it}==true) {
            if(firstFrameAt==null)firstFrameAt=nowNanos
            if(fullyRendered && firstFullFrameAt==null)firstFullFrameAt=nowNanos
        }
    }
    @Synchronized fun tile(operation:NativeTileOperation) {
        val now=clock()
        if(!enabled || !attached || !validTime(now))return
        val index=operation.ordinal
        tileEvents[index]=nativeRenderAdd(tileEvents[index],1)
        if(firstTileLoadedAt==null && requestedAt?.let {now>=it}==true &&
            (operation==NativeTileOperation.LoadFromCache || operation==NativeTileOperation.LoadFromNetwork))
            firstTileLoadedAt=now
    }
    @Synchronized fun failure() {if(enabled && attached)failures=nativeRenderAdd(failures,1)}
    @Synchronized fun snapshot(nowNanos:Long,tiles:NativeTileCounts):NativeRenderSnapshot? {
        if(!enabled)return null
        val age=lastFrameNanos?.takeIf {nowNanos>=it}?.let {(nowNanos-it)/1_000_000}
        return NativeRenderSnapshot(attached,styleReady,frames,fullFrames,failures,age,
            tiles.since(requireNotNull(baseline)),elapsed(openedAt,nowNanos),elapsed(openedAt,styleAt),
            elapsed(openedAt,firstFrameAt),elapsed(openedAt,firstFullFrameAt),
            elapsed(styleAt,firstFullFrameAt),elapsed(openedAt,firstTileLoadedAt),
            NativeTileOperation.entries.associateWith {tileEvents[it.ordinal]},intervals)
    }
    private fun validTime(now:Long)=openedAt?.let {now>=it}==true
    private fun elapsed(start:Long?,end:Long?)=
        if(start!=null && end!=null && end>=start)(end-start)/1_000_000 else null
}
internal data class NativeRenderSnapshot(val attached:Boolean,val styleReady:Boolean,val frames:Long,
    val fullFrames:Long,val failures:Long,val lastFrameAgeMs:Long?,val tiles:NativeTileCounts,
    val observedMs:Long?,val styleReadyMs:Long?,val firstFrameMs:Long?,val firstFullFrameMs:Long?,
    val styleToFirstFullFrameMs:Long?,val firstTileLoadedMs:Long?,
    val tileEvents:Map<NativeTileOperation,Long>,val intervals:NativeFrameIntervals)

/** SDK operation names, not network/cache-hit attribution. Spatial callback arguments never enter here. */
internal enum class NativeTileOperation {
    RequestedFromCache,RequestedFromNetwork,LoadFromNetwork,LoadFromCache,StartParse,EndParse,Error,Cancelled,NullOp,
}

/** Constant space, saturating totals. Callback spacing is NOT display/GPU FPS or frame execution time. */
internal data class NativeFrameIntervals(val count:Long=0,val totalNanos:Long=0,
    val minNanos:Long?=null,val maxNanos:Long?=null,val saturated:Boolean=false) {
    fun add(nanos:Long):NativeFrameIntervals {
        if(nanos<0)return this
        return NativeFrameIntervals(nativeRenderAdd(count,1),nativeRenderAdd(totalNanos,nanos),
            minNanos?.coerceAtMost(nanos) ?: nanos,maxNanos?.coerceAtLeast(nanos) ?: nanos,
            saturated || count==Long.MAX_VALUE || nanos>Long.MAX_VALUE-totalNanos)
    }
}
internal fun nativeRenderAdd(value:Long,increment:Long)=
    if(increment>Long.MAX_VALUE-value)Long.MAX_VALUE else value+increment
