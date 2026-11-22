package com.programmesport.adaptive
import org.junit.Test
import org.junit.Assert.*
class FirstCaptureContractTest {
 private val neutral=NativeOpeningVectorPixels.Sample(100,100,0,false)
 private val visible=NativeOpeningVectorPixels.Sample(100,100,80,true)
 @Test fun source834LateCaptureRemainsIncompleteAndColdFailure() {
  val w=NativeRasterOpeningWindow()
  w.observeVector(1088,1096,neutral,true)
  w.observeVector(1551,1559,visible,true)
  w.observeVector(9750,9760,visible,true)
  assertFalse(w.complete(10008));assertFalse(w.visibleBeforeOneSecond());assertFalse(w.seenZoneBeforeThreeHundredMs())
 }
 @Test fun observingEarlyNeutralFramePermitsSeenZoneBaselineWithoutTurningColdOpeningGreen() {
  val w=NativeRasterOpeningWindow()
  w.observeVector(100,108,neutral,true)
  w.observeVector(1551,1559,visible,true)
  w.observeVector(9750,9760,visible,true)
  assertTrue(w.complete(10008));assertFalse(w.visibleBeforeOneSecond());assertFalse(w.seenZoneBeforeThreeHundredMs());assertEquals(2,w.visibleSamples)
 }
}
