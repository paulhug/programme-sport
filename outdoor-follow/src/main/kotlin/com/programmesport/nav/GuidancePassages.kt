package com.programmesport.nav

import com.programmesport.map.RouteIndex

/** Equally close projections may belong to separate visits of a crossing/return path. */
internal object GuidancePassages {
    const val NOISE_BACK_M=3.0
    const val CONFIRM_FIXES=3

    fun hasSeparatePassages(near:List<RouteIndex.RoutePosition>,toleranceM:Double,backtrackM:Double):Boolean {
        val gap=maxOf(2*toleranceM,backtrackM)
        for(index in 1 until near.size)if(near[index].distanceM-near[index-1].distanceM>gap)return true
        return false
    }

    /** Sorted projections from RouteIndex; retain the passage nearest the previous route position.
     * Within one passage the existing forward-first/noise rule is preserved exactly. */
    fun choose(near:List<RouteIndex.RoutePosition>,previous:Double,toleranceM:Double,backtrackM:Double):RouteIndex.RoutePosition? {
        if(near.isEmpty())return null
        val gap=maxOf(2*toleranceM,backtrackM)
        var from=0;var selectedFrom=0;var selectedTo=near.size;var closest=Double.POSITIVE_INFINITY
        for(to in 1..near.size) {
            if(to<near.size && near[to].distanceM-near[to-1].distanceM<=gap)continue
            val first=near[from].distanceM;val last=near[to-1].distanceM
            val distance=when {previous<first->first-previous;previous>last->previous-last;else->0.0}
            if(distance<closest) {closest=distance;selectedFrom=from;selectedTo=to}
            from=to
        }
        for(index in selectedFrom until selectedTo) {
            if(near[index].distanceM>=previous-NOISE_BACK_M)return near[index]
        }
        return near[selectedTo-1]
    }
}
