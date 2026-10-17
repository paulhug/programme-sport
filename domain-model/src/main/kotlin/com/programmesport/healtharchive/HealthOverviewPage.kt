package com.programmesport.healtharchive

/** A bounded page of current source revisions, never a partial total. No offsets or raw arrays. */
data class HealthOverviewPage(val records:List<VersionedHealthRecord>,val next:String?,val scanned:Int) {
    val exhausted get() = next==null
    override fun toString() = "HealthOverviewPage(REDACTED)"
}

/** One keyset page of overlapping current heads, raw records released by the caller.
 * [end] means this page exhausted the window. The cursor is the last indexed row, even if
 * precise instants later discard it. Not a complete multi-year result. */
data class HealthOverlapPage(val records: List<VersionedHealthRecord>, val cursorPage: String,
    val cursorItem: Int, val end: Boolean) {
    override fun toString() = "HealthOverlapPage(REDACTED)"
}
