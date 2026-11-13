package com.programmesport.adaptive

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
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
import com.programmesport.anatomy.*
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real sheet/render/PNG/FileProvider, synthetic chooser registry; no recipient/app/device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodyPrivateShareJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Before fun prepare() {resetFileProviderRoots();ChapterShareImage.purge(app,0)}
    private val app get()=ApplicationProvider.getApplicationContext<TestSportApplication>()
    private class Choosers:ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        data class Launch(val code:Int,val intent:Intent)
        val launches=mutableListOf<Launch>()
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {
            launches+=Launch(requestCode,input as Intent)
        }
        fun returned(index:Int) {dispatchResult(launches[index].code,ActivityResult(android.app.Activity.RESULT_CANCELED,null))}
        fun uri(index:Int):Uri=launches[index].intent.getParcelableExtra(Intent.EXTRA_INTENT,Intent::class.java)!!
            .getParcelableExtra(Intent.EXTRA_STREAM,Uri::class.java)!!
    }
    private fun figure()=NativeDrawOps.compile(listOf(emptyList()),listOf(0f to 0f),Bounds(0f,0f,100f,100f))
    private fun file(uri:Uri)=File(File(app.cacheDir,ChapterShareImage.DIR),uri.lastPathSegment!!)

    @Test fun twoCapturedTapsPrepareOneFileAndCancelRevokesOnlyThatFile() {
        val dialogs=Choosers();val figure=figure();var visible by mutableStateOf(true)
        compose.setContent {CompositionLocalProvider(LocalActivityResultRegistryOwner provides dialogs) {
            MaterialTheme {if(visible)BodyShareSheet("SYNTHETIC period",figure,"SYNTHETIC") {visible=false}}
        }}
        compose.awaitOrDump("real share bitmap ready",15000) {compose.onAllNodesWithTag("body-share-image").fetchSemanticsNodes().isNotEmpty()}
        val tap=requireNotNull(compose.onNodeWithTag("body-share-send").performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.runOnIdle {tap();tap()}
        compose.awaitOrDump("one exact chooser launched",15000) {dialogs.launches.isNotEmpty()}
        assertEquals(1,dialogs.launches.size);val uri=dialogs.uri(0);assertTrue(file(uri).isFile)
        compose.onNodeWithTag("body-share-cancel").performScrollTo().performClick()
        compose.waitForIdle();assertFalse(file(uri).exists())
        compose.runOnIdle {dialogs.returned(0)}
        assertFalse(file(uri).exists());assertEquals(1,dialogs.launches.size)
    }

    @Test fun replacingTheSourceClosesOldFileAndOldChooserCannotDismissNewSheet() {
        val dialogs=Choosers();var source by mutableStateOf(Any());val figure=figure();var dismissed=0
        compose.setContent {CompositionLocalProvider(LocalActivityResultRegistryOwner provides dialogs) {
            MaterialTheme {key(source) {BodyShareSheet("SYNTHETIC same period text",figure,"SYNTHETIC") {dismissed++}}}
        }}
        fun ready()=compose.awaitOrDump("exact source share ready",15000) {compose.onAllNodesWithTag("body-share-image").fetchSemanticsNodes().isNotEmpty()}
        ready();compose.onNodeWithTag("body-share-send").performScrollTo().performClick()
        compose.awaitOrDump("old source chooser pending",15000) {dialogs.launches.size==1}
        val old=dialogs.uri(0)
        compose.runOnIdle {source=Any()};ready()
        assertFalse(file(old).exists())
        compose.onNodeWithTag("body-share-send").performScrollTo().performClick()
        compose.awaitOrDump("new source chooser pending",15000) {dialogs.launches.size==2}
        val fresh=dialogs.uri(1);assertTrue(file(fresh).exists())
        compose.runOnIdle {dialogs.returned(0)}
        assertEquals(0,dismissed);assertTrue(file(fresh).exists())
        compose.onNodeWithTag("body-share-cancel").performScrollTo().performClick()
        assertFalse(file(fresh).exists())
    }
}
