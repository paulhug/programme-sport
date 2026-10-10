package com.programmesport.healtharchive

/** A bounded page of current source revisions, never a partial total. No offsets or raw arrays. */
data class HealthOverviewPage(val records:List<VersionedHealthRecord>,val next:String?,val scanned:Int) {
    val exhausted get() = next==null
    override fun toString() = "HealthOverviewPage(REDACTED)"
}
