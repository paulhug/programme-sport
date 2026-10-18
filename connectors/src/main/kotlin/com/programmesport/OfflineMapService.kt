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
        val areas=OfflineMapGeometry.corridor(route,marginM)
        val bounds=OfflineMapGeometry.envelope(areas)
        var estimatedStored=0L;var receivedBytes=0L;var estimatedFeatures=0L
        val sections=areas.mapIndexed { index,area->
        OfflineMapSection(area,OfflineMapLayer.entries.map { layer->
            currentCoroutineContext().ensureActive();progress("Estimation · section ${index+1}/${areas.size} · ${layer.label}")
            val text=get(url(layer,area,20))
            receivedBytes+=text.toByteArray().size
            require(receivedBytes<=OfflineMapLimits.TRANSFER_BYTES) { "Estimation trop volumineuse ; réduisez la marge" }
            val response=OfflineMapGeometry.parse(text,layer,area)
            estimatedFeatures+=response.matched
            require(estimatedFeatures<=OfflineMapLimits.MAX_FEATURES) { "Cette zone contient trop d’extraits ; réduisez la marge ou préparez plusieurs parcours" }
            // WFS BBOX filters whole features; a contour may extend far beyond the zone.
            // Sample a page, not a single arbitrary feature, and never clamp its byte cost.
            val n=response.returned.coerceAtLeast(1)
            val average=(text.toByteArray().size.toLong()+n-1)/n
            estimatedStored+=(Codec.json.encodeToString(response.page).toByteArray().size.toLong()+n-1)/n*response.matched
            OfflineLayerEstimate(layer,response.matched,average*response.matched)
        }) }
        val layers=OfflineMapLayer.entries.map { layer->
            val values=sections.flatMap { it.layers }.filter { it.layer==layer }
            OfflineLayerEstimate(layer,values.sumOf { it.count },values.sumOf { it.estimatedBytes })
        }
        require(layers.sumOf { it.count }<=OfflineMapLimits.MAX_FEATURES) {
            "Cette zone contient trop d’objets pour un paquet ; réduisez la marge ou préparez plusieurs sorties"
        }
        return OfflineMapEstimate(route,bounds,marginM,layers,layers.sumOf { it.estimatedBytes },clock(),estimatedStored,sections)
    }
    /** Writes one bounded page at a time; caller atomically publishes the manifest only on success. */
    suspend fun download(estimate:OfflineMapEstimate,write:suspend (OfflineMapLayer,OfflineMapPage)->OfflineMapPageRef,
        progress:(String)->Unit={}):OfflineMapManifest {
        require(clock()-estimate.at in 0..3600000) { "L’estimation a expiré ; vérifiez à nouveau la zone" }
        val sections=estimate.sections.ifEmpty { listOf(OfflineMapSection(estimate.bounds,estimate.layers)) }
        val areas=sections.map { it.bounds }
        require(if(estimate.sections.isEmpty())estimate.bounds==OfflineMapGeometry.area(estimate.route,estimate.marginM)
            else areas==OfflineMapGeometry.corridor(estimate.route,estimate.marginM) && estimate.bounds==OfflineMapGeometry.envelope(areas))
        require(sections.all { it.layers.map { l->l.layer }==OfflineMapLayer.entries && it.layers.all { l->l.count>=0 && l.estimatedBytes>=0 } })
        require(estimate.layers.all { layer->layer.count.toLong()==sections.sumOf { section->section.layers.single { it.layer==layer.layer }.count.toLong() } })
        require(estimate.layers.map { it.layer }==OfflineMapLayer.entries && estimate.layers.sumOf { it.count }<=OfflineMapLimits.MAX_FEATURES)
        val pages=mutableListOf<OfflineMapPageRef>();val counts=linkedMapOf<OfflineMapLayer,Int>()
        var receivedBytes=0L
        for((index,section) in sections.withIndex())for(layer in section.layers) {
            var start=0;var matched:Int?=null;val seen=hashSetOf<String>()
            // Recheck empty layers too, rather than treating an old zero count as fresh coverage.
            do {
                currentCoroutineContext().ensureActive();progress("Téléchargement · section ${index+1}/${sections.size} · ${layer.layer.label} · $start objets")
                val text=get(url(layer.layer,section.bounds,20,start))
                receivedBytes+=text.toByteArray().size
                require(receivedBytes<=OfflineMapLimits.TRANSFER_BYTES) { "Le transfert dépasse 256 Mio ; l’ancien paquet reste disponible. Réduisez la zone." }
                val response=OfflineMapGeometry.parse(text,layer.layer,section.bounds)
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
            counts[layer.layer]=(counts[layer.layer] ?: 0)+start
        }
        currentCoroutineContext().ensureActive()
        require(pages.isNotEmpty()) { "Aucune géométrie dans cette zone ; aucun paquet cartographique déclaré disponible" }
        val total=pages.sumOf { it.bytes.toLong() }
        require(total<=OfflineMapLimits.PACKAGE_BYTES)
        return OfflineMapManifest(schema=if(estimate.sections.isEmpty())1 else 2,coverageAreas=if(estimate.sections.isEmpty())emptyList() else areas,route=estimate.route,bounds=estimate.bounds,marginM=estimate.marginM,pages=pages,
            layerCounts=counts,downloadedAt=clock(),storedBytes=total)
    }
}
