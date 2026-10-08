package com.programmesport.adaptive

import android.app.Activity
import android.view.WindowManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthWindowPrivacyTest {
    @Test fun shellRecompositionAndNestedDisposalCannotExposeHealthWindow() {
        val controller=Robolectric.buildActivity(Activity::class.java).setup();val w=controller.get().window
        fun secure()=w.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0
        try {
            HealthWindowPrivacy.lock(w,false);assertFalse(secure())
            val samsung=HealthWindowPrivacy.acquire(w);val hc=HealthWindowPrivacy.acquire(w)
            HealthWindowPrivacy.lock(w,false);assertTrue(secure()) // shell recomposition
            samsung();assertTrue(secure()) // nested destination still owns protection
            HealthWindowPrivacy.lock(w,true);hc();assertTrue(secure())
            hc();assertTrue(secure()) // idempotent disposal
            HealthWindowPrivacy.lock(w,false);assertFalse(secure())
        } finally { controller.pause().stop().destroy() }
    }
}
