package com.programmesport.adaptive

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.geojson.FeatureCollection
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Actual SDK bitmap and GeoJSON parsing, not native placement/rendering or a GPU test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class NativeSearchMarkerSdkTest {
    @Test fun theProductionSymbolUsesRealVisibleSdkPixelsAndItsParsedFeatureReopensOnlyTheCurrentSelection() {
        assertTrue(org.maplibre.android.maps.MapLibreMapOptions().crossSourceCollisions(true).getCrossSourceCollisions())
        val image=nativeSearchMarkerBitmap(RuntimeEnvironment.getApplication())
        assertTrue(image.width>0);assertTrue(image.height>0);assertFalse(image.isRecycled)
        var visible=false
        for(y in 0 until image.height)for(x in 0 until image.width) {
            if(android.graphics.Color.alpha(image.getPixel(x,y))>0)visible=true
        }
        assertTrue("The symbol uses the visible pin bitmap, never a transparent proxy",visible)
        val publication=NativeSearchMarkerPublication();val style=Any()
        val selected=NativeSearchMarker.Selection(GeoPoint(49.2583,4.0317),"Synthetic selected result")
        var features=emptyList<org.maplibre.geojson.Feature>()
        publication.publish(style,selected) {features=FeatureCollection.fromJson(it).features().orEmpty()}
        val hits=features.mapNotNull {it.getStringProperty(NativeSearchMarker.TOKEN)}
        var reopened=0
        if(publication.admits(style,selected,hits))reopened++
        assertEquals(1,reopened)
        val corrected=selected.copy(point=GeoPoint(45.764,4.8357)) // same visible name, corrected coordinates
        if(publication.admits(style,corrected,hits))reopened++
        if(publication.admits(Any(),selected,hits))reopened++
        publication.retire()
        if(publication.admits(style,selected,hits))reopened++
        assertEquals("A retired pin must not invoke the newer place's card action",1,reopened)
        // Shared IconFactory owns this bitmap. The renderer must not recycle it.
        assertFalse(image.isRecycled)
    }
}
