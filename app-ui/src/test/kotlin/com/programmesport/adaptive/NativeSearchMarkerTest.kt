package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Renderer/style and publication contracts only; no GPU collision-placement verdict. */
class NativeSearchMarkerTest {
    private data class StylePort(val sameDescription:String)
    private val place=NativeSearchMarker.Selection(GeoPoint(49.2583,4.0317),"Synthetic selected place")
    private fun token(data:String)=Codec.json.parseToJsonElement(data).jsonObject.getValue("features").jsonArray
        .single().jsonObject.getValue("properties").jsonObject.getValue(NativeSearchMarker.TOKEN).jsonPrimitive.content

    @Test fun theRealOutdoorStyleUsesAVisibleSearchSymbolAfterNamesForEveryBaseAndPerspectiveCompatibleStyle() {
        for(base in listOf(MapLayer.OSM,MapLayer.IGN))for(dark in listOf(false,true))for(local in listOf(false,true)) {
            val document=Codec.json.parseToJsonElement(routeMapStyle(listOf(base),null,emptyList(),null,null,
                emptyList(),null,local,dark=dark)).jsonObject
            val layers=document.getValue("layers").jsonArray.map {it.jsonObject}
            val marker=layers.single {it.getValue("id").jsonPrimitive.content==NativeSearchMarker.LAYER}
            assertEquals("symbol",marker.getValue("type").jsonPrimitive.content)
            assertEquals(NativeSearchMarker.SOURCE,marker.getValue("source").jsonPrimitive.content)
            assertTrue(document.getValue("sources").jsonObject.containsKey(NativeSearchMarker.SOURCE))
            val layout=marker.getValue("layout").jsonObject
            assertEquals(NativeSearchMarker.ICON,layout.getValue("icon-image").jsonPrimitive.content)
            assertEquals("bottom",layout.getValue("icon-anchor").jsonPrimitive.content)
            assertEquals("viewport",layout.getValue("icon-pitch-alignment").jsonPrimitive.content)
            assertTrue(layout.getValue("icon-allow-overlap").jsonPrimitive.boolean)
            assertFalse(layout.getValue("icon-ignore-placement").jsonPrimitive.boolean)
            assertFalse(marker.containsKey("filter"));assertFalse(marker.containsKey("paint")) // default visible opacity=1
            val markerIndex=layers.indexOf(marker)
            for(label in layers.filter {it["layout"]?.jsonObject?.containsKey("text-field")==true ||
                it["id"]?.jsonPrimitive?.content=="place-labels"})assertTrue(markerIndex>layers.indexOf(label))
        }
    }

    @Test fun actualPublishedFeatureMustMatchTheCurrentStyleSelectionAndReceiptToReopenTheCard() {
        val publication=NativeSearchMarkerPublication();val style=StylePort("cached same description");var data=""
        publication.publish(style,place) {data=it};val original=token(data)
        val point=Codec.json.parseToJsonElement(data).jsonObject.getValue("features").jsonArray.single().jsonObject
            .getValue("geometry").jsonObject.getValue("coordinates").jsonArray
        assertEquals(listOf(place.point.lon,place.point.lat),point.map {it.jsonPrimitive.double})
        assertTrue(publication.admits(style,place,listOf(original)))
        assertFalse(publication.admits(StylePort("cached same description"),place,listOf(original)))
        assertFalse(publication.admits(style,place.copy(point=GeoPoint(45.764,4.8357)),listOf(original)))
        assertFalse(publication.admits(style,place.copy(label="Corrected result"),listOf(original)))
        publication.publish(style,place) {data=it};val replacement=token(data)
        assertNotEquals(original,replacement)
        assertFalse(publication.admits(style,place,listOf(original)))
        assertTrue(publication.admits(style,place,listOf(replacement)))
        publication.publish(style,null) {data=it}
        assertTrue(Codec.json.parseToJsonElement(data).jsonObject.getValue("features").jsonArray.isEmpty())
        assertFalse(publication.admits(style,place,listOf(replacement)))
    }

    @Test fun retiredOrFailedStylePublicationCannotKeepAnOldMarkerHitLease() {
        val publication=NativeSearchMarkerPublication();val old=Any();val replacement=Any();var first=""
        publication.publish(old,place) {first=token(it)}
        assertTrue(publication.admits(old,place,listOf(first)))
        val failure=runCatching {publication.publish(replacement,place) {error("Synthetic style replacement failure")}}
        assertTrue(failure.isFailure)
        assertFalse(publication.admits(old,place,listOf(first)))
        var latest="";publication.publish(replacement,place) {latest=token(it)}
        assertTrue(publication.admits(replacement,place,listOf(latest)))
        publication.retire()
        assertFalse(publication.admits(replacement,place,listOf(latest)))
    }
}
