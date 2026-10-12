package com.programmesport.adaptive

import android.app.Activity
import android.view.Window
import android.view.WindowManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Window bits/independent leases only; no screenshot or Recents/Galaxy claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class PrivacyOwnerRecoveryTest {
    private fun secure(w:Window)=w.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0
    @Test fun threeOwnersGlobalLockAndOldWindowReleaseRemainIndependent() {
        val old=Robolectric.buildActivity(Activity::class.java).setup();val fresh=Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val a=old.get().window;val b=fresh.get().window
            HealthWindowPrivacy.lock(a,false);HealthWindowPrivacy.lock(b,false)
            val health=HealthWindowPrivacy.acquire(a);val assistant=HealthWindowPrivacy.acquire(a);val nested=HealthWindowPrivacy.acquire(a)
            HealthWindowPrivacy.lock(a,true);assistant();assistant();nested();assertTrue(secure(a))
            HealthWindowPrivacy.lock(a,false);assertTrue(secure(a))
            val newHealth=HealthWindowPrivacy.acquire(b);val newAssistant=HealthWindowPrivacy.acquire(b)
            old.pause().stop().destroy();health();health()
            assertTrue(secure(b));newHealth();assertTrue(secure(b))
            HealthWindowPrivacy.lock(b,true);newAssistant();assertTrue(secure(b))
            HealthWindowPrivacy.lock(b,false);assertFalse(secure(b))
        } finally {fresh.pause().stop().destroy()}
    }
}
