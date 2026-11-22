package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DetailedBodyJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createAndroidComposeRule<MainActivity>()
    private fun click(text:String)=compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()
    private fun field(label:String,value:String)=compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun capture(name:String) {
        val file=File("build/screenshots/024-$name-api${android.os.Build.VERSION.SDK_INT}.png")
        file.parentFile!!.mkdirs()
        val bitmap=compose.runOnIdle {
            val view=org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
            Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888).also { view.draw(android.graphics.Canvas(it)) }
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }

    @Test fun AdductorThenThighCanBeSelectedFromTheOverviewAndRestoredWithoutChangingTheSide() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("nav-training").fetchSemanticsNodes().isNotEmpty() && vm.state.value.pain.isEmpty() }
        compose.openProductDestination("body")
        try {
            compose.waitUntil(15000) { compose.onAllNodesWithTag("body-layer-detailed").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("body-layer-detailed never appeared after shortcut-body click.\n" + compose.onRoot().printToString(), e)
        }
        compose.onNodeWithTag("body-layer-detailed").performScrollTo().performClick()
        compose.onNodeWithTag("body-front-adducteurs-gauche").performScrollTo().performClick()
        compose.onNodeWithTag("body-selection").assertTextEquals("Sélection : Intérieur de cuisse / adducteurs · Gauche")
        capture("adducteurs")
        click("Signaler sur cette zone")
        field("Intensité de 0 à 10","3")
        field("Contexte d’apparition","Après la séance · données d’essai")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("body-layer-detailed").assertIsSelected()
        compose.onNodeWithTag("body-selection").assertTextEquals("Sélection : Intérieur de cuisse / adducteurs · Gauche")
        click("Enregistrer")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); !vm.busy.value && vm.state.value.pain.size==1 }
        val p=vm.state.value.pain.single()
        assertEquals("adducteurs",p.zone);assertEquals("gauche",p.side);assertEquals("front",p.bodyView)
        assertTrue("zone" in p.rules)
        // ActivityScenario access must stay on the test thread, outside repository IO.
        val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
        compose.repositoryFixture {
            val backup=vm.repo.backup()
            vm.repo.reset()
            restoreOwner.attach(database)
            val receipt=vm.repo.restore(Journal.inspect(Codec.json.encodeToString(Backup.serializer(),backup)))
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(database,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),vm.repo.automaticJournalBackups())
        }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.pain.singleOrNull()==p }
        compose.mainClock.advanceTimeBy(5000)
        compose.openProductDestination("body")
        try {
            compose.waitUntil(15000) { compose.onAllNodesWithTag("body-layer-detailed").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("body-layer-detailed never appeared after shortcut-body click (second time).\n" + compose.onRoot().printToString(), e)
        }
        compose.onNodeWithTag("body-layer-detailed").performScrollTo().performClick()
        compose.onNodeWithTag("body-front-cuisse-droit").performScrollTo().performClick()
        compose.onNodeWithTag("body-selection").assertTextEquals("Sélection : Cuisse / quadriceps · Droit")
        compose.onNodeWithTag("body-view-back").performScrollTo().performClick()
        compose.onNodeWithTag("body-back-ischios-droit").performScrollTo().performClick()
        capture("ischios")
        compose.onNodeWithTag("body-selection").assertTextEquals("Sélection : Arrière de cuisse / ischio-jambiers · Droit")
        assertEquals(listOf(p),vm.state.value.pain)
    }
}
