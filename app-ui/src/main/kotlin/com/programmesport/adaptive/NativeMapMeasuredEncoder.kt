package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.outing.MeasuredTrace

/** Two bounded, view-local render values. Source geometry is never reduced or written back. */
internal class NativeMapMeasuredEncoder {
    private var previousTrace: List<List<GeoPoint>>? = null
    private var traceJson: String? = null
    private var previousAnchors: List<GeoPoint>? = null
    private var anchorJson: String? = null
    @Synchronized fun trace(segments: List<List<GeoPoint>>, checkActive: () -> Unit): String {
        checkActive()
        traceJson?.takeIf {previousTrace == segments}?.let {return it}
        val prepared = MeasuredTrace.geoJson(segments,checkActive)
        checkActive()
        previousTrace=segments;traceJson=prepared
        return prepared
    }
    @Synchronized fun anchors(points: List<GeoPoint>, checkActive: () -> Unit): String {
        checkActive()
        anchorJson?.takeIf {previousAnchors == points}?.let {return it}
        val prepared = MeasuredTrace.anchorJson(points,checkActive)
        checkActive()
        previousAnchors=points;anchorJson=prepared
        return prepared
    }
}
