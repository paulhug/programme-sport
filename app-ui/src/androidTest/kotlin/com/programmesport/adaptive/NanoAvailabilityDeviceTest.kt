package com.programmesport.adaptive

import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/** Reports support, never asserts that every S25+ has an available AICore model. No generation/download. */
@RunWith(AndroidJUnit4::class)
class NanoAvailabilityDeviceTest {
    @Test fun reportActualAvailabilityWithoutDownloadingOrGenerating() = runBlocking {
        val started = System.nanoTime()
        val status = NanoAssistant().refresh()
        Log.i("NanoAvailability", "sha=${BuildConfig.SOURCE_REVISION} device=${Build.MODEL} api=${Build.VERSION.SDK_INT} status=$status elapsedMs=${(System.nanoTime()-started)/1_000_000}")
    }
}
