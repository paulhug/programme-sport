package com.programmesport

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.encodeToString

/** WFS extracts explicitly licensed for reuse, never bulk requests to interactive tile servers. */
class OfflineMapService(private val get:suspend (String)->String,private val clock:()->Long=System::currentTimeMillis) {
    private fun url(layer:OfflineMapLayer,box:MapBounds,count:Int,start:Int=0)=
        "https://data.geopf.fr/wfs/ows?"+RouteMath.query(linkedMapOf(
            "SERVICE" to "WFS","VERSION" to "2.0.0","REQUEST" to "GetFeature","TYPENAMES" to layer.source,
            "OUTPUTFORMAT" to "application/json","SRSNAME" to "EPSG:4326",
            "BBOX" to "${box.west},${box.south},${box.east},${box.north},urn:ogc:def:crs:OGC::CRS84",
            "COUNT" to count.toString(),"STARTINDEX" to start.toString(),
            // Stable source order is required for completeness across paginated requests.
            "SORTBY" to if(layer==OfflineMapLayer.CONTOURS)"id" else "cleabs"))
    suspend fun estimate(route:RunningRoute,marginM:Int,progress:(String)->Unit={}):OfflineMapEstimate {
        val bounds=OfflineMapGeometry.area(route,marginM)
        var estimatedStored=0L
        val layers=OfflineMapLayer.entries.map { layer->
            currentCoroutineContext().ensureActive();progress("Estimation · ${layer.label}")
            val text=get(url(layer,bounds,20))
            val response=OfflineMapGeometry.parse(text,layer,bounds)
            // WFS BBOX filters whole features; a contour may extend far beyond the zone.
            // Sample a page, not a single arbitrary feature, and never clamp its byte cost.
            val n=response.returned.coerceAtLeast(1)
            val average=(text.toByteArray().size.toLong()+n-1)/n
            estimatedStored+=(Codec.json.encodeToString(response.page).toByteArray().size.toLong()+n-1)/n*response.matched
            OfflineLayerEstimate(layer,response.matched,average*response.matched)
        }
        require(layers.sumOf { it.count }<=OfflineMapLimits.MAX_FEATURES) {
            "Cette zone contient trop d’objets pour un paquet ; réduisez la marge ou préparez plusieurs sorties"
        }
        return OfflineMapEstimate(route,bounds,marginM,layers,layers.sumOf { it.estimatedBytes },clock(),estimatedStored)
    }
    /** Writes one bounded page at a time; caller atomically publishes the manifest only on success. */
    suspend fun download(estimate:OfflineMapEstimate,write:suspend (OfflineMapLayer,OfflineMapPage)->OfflineMapPageRef,
        progress:(String)->Unit={}):OfflineMapManifest {
        require(clock()-estimate.at in 0..3600000) { "L’estimation a expiré ; vérifiez à nouveau la zone" }
        require(estimate.bounds==OfflineMapGeometry.area(estimate.route,estimate.marginM))
        require(estimate.layers.map { it.layer }==OfflineMapLayer.entries && estimate.layers.sumOf { it.count }<=OfflineMapLimits.MAX_FEATURES)
        val pages=mutableListOf<OfflineMapPageRef>();val counts=linkedMapOf<OfflineMapLayer,Int>()
        var receivedBytes=0L
        for(layer in estimate.layers) {
            var start=0;var matched:Int?=null;val seen=hashSetOf<String>()
            // Recheck empty layers too, rather than treating an old zero count as fresh coverage.
            do {
                currentCoroutineContext().ensureActive();progress("Téléchargement · ${layer.layer.label} · $start objets")
                val text=get(url(layer.layer,estimate.bounds,20,start))
                receivedBytes+=text.toByteArray().size
                require(receivedBytes<=OfflineMapLimits.TRANSFER_BYTES) { "Le transfert dépasse 256 Mio ; l’ancien paquet reste disponible. Réduisez la zone." }
                val response=OfflineMapGeometry.parse(text,layer.layer,estimate.bounds)
                if(matched==null)matched=response.matched else require(matched==response.matched) { "La source a changé pendant le téléchargement ; réessayez" }
                require(response.matched==layer.count) { "La source a changé depuis l’estimation ; vérifiez à nouveau la zone" }
                require(response.returned>0 || matched==0) { "Extraction interrompue avant la fin ; paquet non publié" }
                require(response.sourceIds.all { seen.add(it) }) { "Page IGN répétée ; paquet non publié" }
                if(response.page.features.isNotEmpty()) {
                    require(pages.size<OfflineMapLimits.MAX_PAGES)
                    pages+=write(layer.layer,response.page)
                }
                start+=response.returned
                require(start<=matched)
            } while(start<matched!!)
            counts[layer.layer]=start
        }
        currentCoroutineContext().ensureActive()
        require(pages.isNotEmpty()) { "Aucune géométrie dans cette zone ; aucun paquet cartographique déclaré disponible" }
        val total=pages.sumOf { it.bytes.toLong() }
        require(total<=OfflineMapLimits.PACKAGE_BYTES)
        return OfflineMapManifest(route=estimate.route,bounds=estimate.bounds,marginM=estimate.marginM,pages=pages,
            layerCounts=counts,downloadedAt=clock(),storedBytes=total)
    }
}
