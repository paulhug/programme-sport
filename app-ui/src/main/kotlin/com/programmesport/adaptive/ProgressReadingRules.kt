package com.programmesport.adaptive

/** Display geometry and identity only; no score, forecast, source lookup or inferred measurement. */
internal object ProgressReadingRules {
    fun pointY(value: Double, low: Double, high: Double, lowerIsBetter: Boolean): Float? {
        if (!value.isFinite() || !low.isFinite() || !high.isFinite() || high < low) return null
        if (high == low) return .5f
        val fraction=((value-low)/(high-low)).coerceIn(0.0,1.0)
        return (if(lowerIsBetter)fraction else 1.0-fraction).toFloat()
    }
    /** No explicit choice follows the latest record. A deleted/ambiguous choice never changes its source. */
    fun selectedId(ids: List<String>, requested: String?): String? {
        val candidate=requested ?: ids.lastOrNull() ?: return null
        return candidate.takeIf {id -> ids.count {it==id}==1}
    }
    fun neighbor(ids: List<String>, requested: String?, offset: Int): String? {
        val current=selectedId(ids,requested) ?: return null
        val candidate=ids.getOrNull(ids.indexOf(current)+offset) ?: return null
        return selectedId(ids,candidate)
    }
}
