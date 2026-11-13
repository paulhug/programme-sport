package com.programmesport.adaptive

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.programmesport.anatomy.Bounds
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual source-keyed sheet, rendered bitmap/PNG/FileProvider and synthetic chooser Registry.
 * No recipient, permission grant, system share or personal data is involved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodyShareGestureSourceJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app get()=ApplicationProvider.getApplicationContext<TestSportApplication>()
    @Before fun prepare() {resetFileProviderRoots();ChapterShareImage.purge(app,0)}
    private class Choosers:ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        val launches=mutableListOf<Intent>()
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {
            launches+=input as Intent
        }
        fun uri(index:Int)=requireNotNull(launches[index].getParcelableExtra(Intent.EXTRA_INTENT,Intent::class.java))
            .getParcelableExtra(Intent.EXTRA_STREAM,Uri::class.java)!!
    }
    private fun file(uri:Uri)=File(File(app.cacheDir,ChapterShareImage.DIR),uri.lastPathSegment!!)
    private fun figure()=NativeDrawOps.compile(listOf(emptyList()),listOf(0f to 0f),Bounds(0f,0f,100f,100f))
    private fun ready()=compose.awaitOrDump("Current source bitmap visible",30_000) {
        compose.onAllNodesWithTag("body-share-image").fetchSemanticsNodes().isNotEmpty()
    }
    private fun captured(tag:String):()->Boolean {
        val raw=requireNotNull(compose.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        return {try {raw()} catch(_:IllegalStateException) {false}}
    }
    private fun scenario(oldCancelAfterLaunch:Boolean) {
        val registry=Choosers();val figure=figure()
        var source by mutableStateOf(Any());var visible by mutableStateOf(true);var label by mutableStateOf("SYNTHETIC source A")
        var dismissed=0
        compose.setContent {CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
            MaterialTheme {if(visible)key(source) {BodyShareSheet(label,figure,"SYNTHETIC période") {dismissed++;visible=false}}}
        }}
        ready()
        val oldCancel=captured("body-share-cancel")
        val oldSend=captured("body-share-send")
        compose.runOnIdle {source=Any();label="SYNTHETIC source B"};ready()
        if(!oldCancelAfterLaunch) {
            compose.runOnIdle {oldCancel();oldSend()};compose.waitForIdle()
            assertEquals(0,dismissed);assertTrue(registry.launches.isEmpty())
            compose.onNodeWithTag("body-share-sheet").assertExists()
        }
        compose.onNodeWithTag("body-share-send").performScrollTo().performClick()
        compose.awaitOrDump("One current-source file/chooser",30_000) {registry.launches.size==1}
        val current=file(registry.uri(0));assertTrue(current.isFile)
        val decoded=requireNotNull(BitmapFactory.decodeFile(current.path))
        val expected=ChapterShareImage.renderBody(app,figure,"SYNTHETIC source B")
        try {assertTrue("The provider file is the exact current source bitmap",decoded.sameAs(expected))}
        finally {decoded.recycle();expected.recycle()}
        compose.runOnIdle {oldCancel();oldSend()};compose.waitForIdle()
        assertEquals("An obsolete cancel cannot dismiss the new owner",0,dismissed)
        assertEquals(1,registry.launches.size);assertTrue("Old callbacks cannot delete the new owner's file",current.isFile)
        compose.onNodeWithTag("body-share-sheet").assertExists()
        compose.onNodeWithTag("body-share-cancel").performScrollTo().performClick()
        compose.waitForIdle();assertEquals(1,dismissed);assertFalse(current.exists())
    }
    @Test fun oldSourceCancelAndSendCannotCloseOrPrepareTheNewPreview() {scenario(oldCancelAfterLaunch=false)}
    @Test fun oldSourceCancelCannotRemoveTheNewSourcesAlreadyPreparedProviderFile() {scenario(oldCancelAfterLaunch=true)}
    @Test fun bodyDismissGestureBelongsToExactOwnerAndPauseRevision() {
        val first=PrivateImageShareOwner();val old=first.capture()
        assertTrue(bodyShareGestureCurrent(first,old))
        first.pause();assertFalse(bodyShareGestureCurrent(first,old))
        val fresh=first.capture();assertTrue(bodyShareGestureCurrent(first,fresh))
        val second=PrivateImageShareOwner();assertFalse(bodyShareGestureCurrent(second,fresh))
        first.close();assertFalse(bodyShareGestureCurrent(first,fresh))
        assertTrue(bodyShareGestureCurrent(second,second.capture()))
    }
}
