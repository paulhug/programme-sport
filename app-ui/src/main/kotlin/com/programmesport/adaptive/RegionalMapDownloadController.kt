package com.programmesport.adaptive

import com.programmesport.regional.RegionalVectorDownloadPlan
import com.programmesport.regional.RegionalVectorDownloader

/** Preparation performs no network I/O. startExplicit is called only by the second
 * user action after displaying state.plan.maximumNoticeFr. Uses the import owner's
 * single task and busy flag, so document import/delete and download cannot overlap. */
internal class RegionalMapDownloadController(
    private val regions:RegionalMapController,
    private val fetch:suspend (RegionalVectorDownloadPlan.Tile,Int)->RegionalVectorDownloader.FetchedTile,
) {
    val state=regions.state
    fun prepare(west:Double,south:Double,east:Double,north:Double)=regions.prepareDownload(west,south,east,north)
    fun startExplicit(reviewedPlan:RegionalVectorDownloadPlan,titleFr:String)=regions.downloadRegion(reviewedPlan,titleFr,fetch)
    fun cancel()=regions.cancel()
}
