package com.programmesport.adaptive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** Canvas presentation only: keep the same name/font, move its actual glyph rectangle around drawn markers. */
internal fun mapLabelBaseline(preferred:Offset,glyphs:Rect,viewport:Size,markers:List<Rect>):Offset {
    val obstacles=markers.distinct()
    fun bounded(at:Offset)=Offset(
        at.x.coerceIn(-glyphs.left,maxOf(-glyphs.left,viewport.width-glyphs.right)),
        at.y.coerceIn(-glyphs.top,maxOf(-glyphs.top,viewport.height-glyphs.bottom)))
    fun overlap(at:Offset):Float {
        val rect=glyphs.translate(at)
        return obstacles.sumOf {marker ->
            val width=maxOf(0f,minOf(rect.right,marker.right)-maxOf(rect.left,marker.left))
            val height=maxOf(0f,minOf(rect.bottom,marker.bottom)-maxOf(rect.top,marker.top))
            (width*height).toDouble()
        }.toFloat()
    }
    val first=bounded(preferred)
    if(overlap(first)==0f)return first
    val choices=mutableListOf(first)
    val blocked=glyphs.translate(first)
    obstacles.filter {it.overlaps(blocked)}.forEach {marker ->
        val xs=listOf(first.x,marker.left-glyphs.right,marker.right-glyphs.left)
        val ys=listOf(first.y,marker.top-glyphs.bottom,marker.bottom-glyphs.top)
        xs.forEach {x -> ys.forEach {y -> choices+=bounded(Offset(x,y))}}
    }
    // If a cramped viewport has no clear placement, keep the name at the least-overlapping
    // position. Never hide it, shrink it, change its feature coordinate or invent an address.
    return choices.distinct().map {at -> Triple(overlap(at),(at-first).getDistanceSquared(),at)}
        .minWith(compareBy<Triple<Float,Float,Offset>> {it.first}.thenBy {it.second}).third
}
