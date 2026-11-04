package com.programmesport.adaptive

import android.content.Context
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotoMapTypefacesTest {
    @Test fun theThreePackagedFacesHaveThePinnedOfficialBytes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for ((id, expected) in listOf(
            R.font.map_noto_sans_regular to "b85c38ecea8a7cfb39c24e395a4007474fa5a4fc864f6ee33309eb4948d232d5",
            R.font.map_noto_sans_bold to "c976e4b1b99edc88775377fcc21692ca4bfa46b6d6ca6522bfda505b28ff9d6a",
            R.font.map_noto_sans_italic to "36cff144df01309dab648bea71baff9bb074026914afe63aeacc8bc90b67a28b",
        )) {
            val bytes = context.resources.openRawResource(id).use { it.readBytes() }
            assertEquals(expected, MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        }
    }
    @Test fun rolesUseRealNotoFacesIncludingItalicWithoutCreatingASyntheticStyle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        withContext(Dispatchers.Default) {
            val faces = NotoMapTypefaces.load(context)
            assertFalse(faces.regular.isBold); assertFalse(faces.regular.isItalic)
            assertTrue(faces.bold.isBold); assertFalse(faces.bold.isItalic)
            assertTrue(faces.italic.isItalic); assertFalse(faces.italic.isBold)
            for (layer in com.programmesport.OfflineMapLayer.entries) {
                val expected = when (layer) {
                    com.programmesport.OfflineMapLayer.SUMMIT_POI, com.programmesport.OfflineMapLayer.WATER,
                    com.programmesport.OfflineMapLayer.STREAMS, com.programmesport.OfflineMapLayer.HYDRO_POI -> faces.italic
                    com.programmesport.OfflineMapLayer.SETTLEMENTS, com.programmesport.OfflineMapLayer.LOCALITIES -> faces.bold
                    else -> faces.regular
                }
                assertSame(expected, faces.forOfflineLayer(layer))
            }
            for (role in com.programmesport.regional.RegionalLabels.Role.entries) {
                val style = localMapLabelStyle(role, false)
                val chosen = faces.select(style.italic, style.demiBold)
                val expected = when (role) {
                    com.programmesport.regional.RegionalLabels.Role.SETTLEMENT -> faces.bold
                    com.programmesport.regional.RegionalLabels.Role.PEAK,
                    com.programmesport.regional.RegionalLabels.Role.WATER -> faces.italic
                    else -> faces.regular
                }
                assertSame(expected, chosen)
                assertTrue(Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = chosen; textSize = 24f }
                    .measureText("Forêt · Étang · Cœur · L'Haÿ · 2 318 m") > 0f)
            }
        }
    }
}
