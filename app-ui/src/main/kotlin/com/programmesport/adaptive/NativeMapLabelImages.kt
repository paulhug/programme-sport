package com.programmesport.adaptive

import com.programmesport.regional.RegionalLabels

/** Bitmap identity deliberately excludes label position; panning does not reshape unchanged text. */
internal data class NativeMapLabelImageKey(val text: String, val density: Float, val dark: Boolean, val role: RegionalLabels.Role)
internal data class NativeMapLabelImagePlan(val keys: List<NativeMapLabelImageKey>, val changed: List<Int>, val removed: List<Int>)
internal class NativeMapLabelImages {
    private var owner: Any? = null
    private var keys: List<NativeMapLabelImageKey> = emptyList()
    fun snapshot(style: Any): List<NativeMapLabelImageKey> = if(owner===style)keys else emptyList()
    fun published(style: Any, plan: NativeMapLabelImagePlan) {owner=style;keys=plan.keys}
    companion object {
        fun plan(previous: List<NativeMapLabelImageKey>, current: List<NativeMapLabelImageKey>) = NativeMapLabelImagePlan(
            current,current.indices.filter {previous.getOrNull(it)!=current[it]},
            (current.size until previous.size).toList())
    }
}
