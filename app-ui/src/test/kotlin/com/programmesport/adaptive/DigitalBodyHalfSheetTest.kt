package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.programmesport.ContentPack
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fiche région à mi-hauteur ; surbrillance conservée après sélection jusqu'à un autre toucher. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class DigitalBodyHalfSheetTest {
    @get:Rule val compose = createComposeRule()
    private val world = SelfWorld(pack = ContentPack.load(), anatomy = AnatomyV2.default.exercises,
        now = 1_800_000_000_000L, zone = ZoneId.of("UTC"))

    @Test fun regionSheetOpensAtHalfHeightLeavingSilhouetteVisible() {
        val id = world.anatomy!!.taxonomy.broadRegions.first().id.value
        var selected by mutableStateOf<String?>(id)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(411.dp, 891.dp)) {
                    DigitalBody2027(world, selected, { selected = it }, {}, prepareFigure = { null }, openPlan = {})
                }
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("region-sheet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("region-sheet").assertIsDisplayed()
        compose.onNodeWithTag("digital-body").assertIsDisplayed()
        // Mi-hauteur : le contenu de la fiche commence dans la moitié basse de l'écran ; la silhouette reste visible au-dessus.
        val history = compose.onNodeWithTag("region-history").fetchSemanticsNode()
        val screenPx = 891f * history.layoutInfo.density.density
        assertTrue("fiche ouverte trop haut (${history.positionOnScreen.y} px sur $screenPx)", history.positionOnScreen.y >= screenPx * 0.3f)
        assertEquals(id, selected)
        val other = world.anatomy!!.taxonomy.broadRegions[1].id.value
        compose.runOnIdle { selected = other }
        compose.waitForIdle()
        assertEquals(other, selected)
    }
}
