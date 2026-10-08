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

/** Window-owner transitions only. Actual screenshots/Recents require the Galaxy recipe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthWindowPrivacyLifecycleTest {
    private fun secure(window: Window) =
        window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    @Test fun shellUnlockWhileHealthIsVisibleKeepsPrivacyUntilTheLastOwnerLeaves() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val window = activity.get().window
            HealthWindowPrivacy.lock(window, true)
            val health = HealthWindowPrivacy.acquire(window)
            HealthWindowPrivacy.lock(window, false)
            assertTrue(secure(window))
            health()
            assertFalse(secure(window))
            HealthWindowPrivacy.acquire(null)()
        } finally { activity.pause().stop().destroy() }
    }

    @Test fun recreatedWindowDoesNotInheritReleasedOwnersFromAnOlderActivity() {
        val first = Robolectric.buildActivity(Activity::class.java).setup()
        val second = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val oldWindow = first.get().window
            val newWindow = second.get().window
            HealthWindowPrivacy.lock(oldWindow, false)
            HealthWindowPrivacy.lock(newWindow, true)
            val oldHealth = HealthWindowPrivacy.acquire(oldWindow)
            val newHealth = HealthWindowPrivacy.acquire(newWindow)
            oldHealth()
            assertFalse(secure(oldWindow))
            assertTrue(secure(newWindow))
            HealthWindowPrivacy.lock(newWindow, false)
            assertTrue(secure(newWindow))
            newHealth()
            assertFalse(secure(newWindow))
        } finally {
            first.pause().stop().destroy()
            second.pause().stop().destroy()
        }
    }
}
