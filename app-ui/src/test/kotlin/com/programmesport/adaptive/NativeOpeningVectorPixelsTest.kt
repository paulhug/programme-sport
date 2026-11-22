package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeOpeningVectorPixelsTest {
    private val background=0xfff0eee5.toInt()
    private fun sample(color:(Int,Int)->Int)=NativeOpeningVectorPixels.inspect(160,335,background,color)
    private fun varied()=sample {x,_ -> if(x<80)background else 0xffcddcc8.toInt()}

    @Test fun opaqueStyleBackgroundSupportsHexAndNativeCssSerialization() {
        assertEquals(background,NativeOpeningVectorPixels.opaqueBackground("#F0EEE5"))
        assertEquals(background,NativeOpeningVectorPixels.opaqueBackground("rgb(240,238,229)"))
        assertEquals(background,NativeOpeningVectorPixels.opaqueBackground("rgba(240, 238, 229, 1.0)"))
        listOf("rgba(240,238,229,0.5)","rgba(240,238,229,NaN)","rgb(256,0,0)","#fff","[background-expression]","#00f0eee5")
            .forEach {assertNull(it,NativeOpeningVectorPixels.opaqueBackground(it))}
    }

    @Test fun aSolidBackgroundOrOtherUniformColorCannotCertifyVectorGeography() {
        listOf(background,0xffe0e0e0.toInt(),0xffff0000.toInt()).forEach {color ->
            val pixels=sample {_,_ -> color}
            assertFalse(pixels.atLeastTwoColors)
            assertFalse(pixels.visible)
        }
    }

    @Test fun aLoadingLabelOrProductMarkerWithoutNativeBasemapFeaturesIsRejected() {
        val pixels=sample {x,y -> if(x in 60..100 && y in 160..175)0xff222222.toInt() else background}
        assertTrue(pixels.visible) // Pixel variation alone deliberately cannot certify a basemap.
        val window=NativeRasterOpeningWindow()
        window.observeVector(100,120,pixels,fixtureMatches=false)
        window.observeVector(9750,9780,pixels,fixtureMatches=false)
        assertTrue(window.complete(10_000))
        assertEquals(0,window.visibleSamples)
        assertFalse(window.visibleBeforeOneSecond())
        assertFalse(window.seenZoneBeforeThreeHundredMs())
    }

    @Test fun nonuniformPixelsWithActualStableNativeGeographyKeepTheStrictDeadlines() {
        val pixels=varied()
        assertTrue(pixels.visible)
        val fast=NativeRasterOpeningWindow()
        fast.observeVector(250,299,pixels,true)
        fast.observeVector(9750,9780,pixels,true)
        assertTrue(fast.complete(10_000))
        assertTrue(fast.visibleBeforeOneSecond())
        assertTrue(fast.seenZoneBeforeThreeHundredMs())
        val exactThreeHundred=NativeRasterOpeningWindow()
        exactThreeHundred.observeVector(280,300,pixels,true)
        assertFalse(exactThreeHundred.seenZoneBeforeThreeHundredMs())
        val exactOneSecond=NativeRasterOpeningWindow()
        exactOneSecond.observeVector(990,1000,pixels,true)
        assertFalse(exactOneSecond.visibleBeforeOneSecond())
    }

    @Test fun aLateVisibleColdZoneRemainsADeadlineFailureButIsReallyObservedForReopen() {
        val window=NativeRasterOpeningWindow()
        window.observeVector(20,40,sample {_,_ -> background},false)
        window.observeVector(1300,1315,varied(),true)
        window.observeVector(9750,9780,varied(),true)
        assertTrue(window.complete(10_000))
        assertEquals(1315L,window.firstVisibleCallbackMs)
        assertEquals(2,window.visibleSamples)
        assertFalse(window.visibleBeforeOneSecond())
        assertFalse(window.seenZoneBeforeThreeHundredMs())
    }

    @Test fun changingTheCameraStyleOrSourceCannotCertifyEitherDeadline() {
        val pixels=varied()
        val window=NativeRasterOpeningWindow()
        window.observeVector(100,120,pixels,false)
        window.observeVector(9750,9780,pixels,false)
        assertTrue(window.complete(10_000))
        assertEquals(0,window.visibleSamples)
        assertNull(window.firstVisibleCallbackMs)
    }

    @Test fun transparentPixelsAreNotOpaqueMapContent() {
        val pixels=sample {x,y -> if(x==16 && y==33)0x00f0eee5 else if(x<80)background else 0xffcddcc8.toInt()}
        assertTrue(pixels.atLeastTwoColors)
        assertFalse(pixels.visible)
        val dark=NativeOpeningVectorPixels.inspect(160,335,0xff1e211f.toInt()) {x,_ -> if(x<80)0xff1e211f.toInt() else 0xff25332a.toInt()}
        assertTrue(dark.visible)
    }
    @Test fun geographyUsesTheSameIntegerBitmapRoiRatherThanWholeViewOrRoundedViewPercentages() {
        assertEquals(NativeOpeningVectorPixels.PixelRoi(16,33,144,284),NativeOpeningVectorPixels.pixelRoi(160,335))
        val roi=NativeOpeningVectorPixels.viewRoi(0,0,1080,2265,160,335)
        assertEquals(108.0,roi.left,0.0)
        assertEquals(223.11940298507463,roi.top,0.000000001)
        assertEquals(972.0,roi.right,0.0)
        assertEquals(1920.1791044776119,roi.bottom,0.000000001)
        // 10%/85% of the unscaled view is NOT the ROI of the integer-sized bitmap.
        assertNotEquals(226.5,roi.top,0.0001)
        assertNotEquals(1925.25,roi.bottom,0.0001)
    }

    @Test fun clippedVisibleBoundsAndClampedWitnessHeightRemainCoLocated() {
        val clipped=NativeOpeningVectorPixels.viewRoi(7,19,1071,2237,160,334)
        assertEquals(114.1,clipped.left,0.000000001)
        assertEquals(240.02095808383234,clipped.top,0.000000001)
        assertEquals(970.9,clipped.right,0.000000001)
        assertEquals(1914.4221556886228,clipped.bottom,0.000000001)
        val clamped=NativeOpeningVectorPixels.viewRoi(0,0,1080,4000,160,512)
        assertEquals(398.4375,clamped.top,0.0)
        assertEquals(3398.4375,clamped.bottom,0.0)
    }

    @Test fun geographicContentOutsideTheInspectedRoiCannotQualifyAnInsideLoadingLabel() {
        val roi=NativeOpeningVectorPixels.viewRoi(0,0,1080,2265,160,335)
        // A geographic point in the left frame edge was inside the old whole-view
        // query, but is outside every pixel inspected by the opening classifier.
        val featureX=50.0;val featureY=300.0
        assertTrue(featureX in 0.0..1080.0 && featureY in 0.0..2265.0)
        assertFalse(roi.contains(featureX,featureY))
        val query=roi.queryRoi()
        assertFalse(featureX>=query.left && featureX<query.right && featureY>=query.top && featureY<query.bottom)
        assertTrue(roi.contains(540.0,1132.5)) // A central loading label is in a different spatial witness.
    }

    @Test fun floatSdkQueryCoordinatesNeverRoundOutsideTheInspectedPixelFootprint() {
        val roi=NativeOpeningVectorPixels.viewRoi(7,19,1071,2237,160,334)
        val query=roi.queryRoi()
        assertTrue(query.left.toDouble()>=roi.left)
        assertTrue(query.top.toDouble()>=roi.top)
        assertTrue(query.right.toDouble()<=roi.right)
        assertTrue(query.bottom.toDouble()<=roi.bottom)
        assertTrue(query.left<query.right && query.top<query.bottom)
        // Each inward correction is only the necessary representable float bound,
        // not an invented viewport margin or a new geographic coverage threshold.
        assertTrue(Math.nextDown(query.left).toDouble()<roi.left)
        assertTrue(Math.nextDown(query.top).toDouble()<roi.top)
        assertTrue(Math.nextUp(query.right).toDouble()>roi.right)
        assertTrue(Math.nextUp(query.bottom).toDouble()>roi.bottom)
    }

}
