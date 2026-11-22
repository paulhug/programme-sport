package com.programmesport.adaptive

import android.content.Context
import com.programmesport.MapTileResponse
import com.programmesport.map.VectorBasemapSource
import com.programmesport.regional.RegionalVectorDownloadPlan
import com.programmesport.regional.RegionalVectorDownloader
import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Invoked only by the explicit download controller. It never enables the online basemap,
 * creates a view/location engine or retries a failed tile. Background consent is independent. */
internal class RegionVectorSdkDownloadTransport(
    private val fetchBody:suspend (String,Int)->MapTileResponse,
    private val initialize:()->Boolean={true},
) {
    constructor(context:Context):this(
        {url,maximum->MapLibreSdkTileTransport().budgetedResponse(url,maximum)},
        {GuardedMapResources.initialize(context.applicationContext)})

    suspend fun fetch(tile:RegionalVectorDownloadPlan.Tile,maximumResponseBytes:Int):RegionalVectorDownloader.FetchedTile {
        currentCoroutineContext().ensureActive()
        val url="https://${VectorBasemapSource.HOST}/planet/latest/${tile.z}/${tile.x}/${tile.y}.pbf"
        val resource=VectorBasemapSource.resource(url) ?: throw IOException("Tuile régionale non autorisée")
        require(tile.z in 0..14 && maximumResponseBytes in 1..resource.maxBytes.toInt())
        if(!initialize())throw IOException("Le moteur cartographique n’est pas disponible")
        currentCoroutineContext().ensureActive()
        val response=fetchBody(url,maximumResponseBytes)
        currentCoroutineContext().ensureActive()
        if(response.status!=200 || response.downloadedBytes !in 1..maximumResponseBytes ||
            response.body.size !in 1..maximumResponseBytes || !MapResourcePayload.cacheable(url,response.body))
            throw IOException("Tuile régionale incomplète")
        return RegionalVectorDownloader.FetchedTile(response.body,response.downloadedBytes)
    }
}
