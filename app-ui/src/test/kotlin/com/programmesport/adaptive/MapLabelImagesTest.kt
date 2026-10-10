package com.programmesport.adaptive

import android.graphics.Bitmap
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapLabelImagesTest {
    @Test fun temporaryImagesAreReleasedAfterCopyOrFailedStyleApplication()=runBlocking {
        for(failure in listOf(false,true)) {
            val image=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888)
            val result=runCatching {withMapLabelImages { images ->
                images.add(image)
                assertFalse(image.isRecycled)
                if(failure)error("SYNTHETIC_STYLE_REPLACED")
            }}
            assertEquals(failure,result.isFailure)
            assertTrue(image.isRecycled)
        }
    }

    @Test fun cancellingPreparationAlsoReleasesImagesAllocatedOffMain()=runBlocking {
        val allocated=CompletableDeferred<Bitmap>()
        val job=launch {withMapLabelImages { images ->
            withContext(Dispatchers.Default) {
                val image=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888)
                images.add(image);allocated.complete(image)
                awaitCancellation()
            }
        }}
        val image=allocated.await()
        job.cancelAndJoin()
        assertTrue(image.isRecycled)
    }
}
