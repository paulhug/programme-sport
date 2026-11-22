package com.programmesport.adaptive

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Private fixture cache only; file creation/cancellation uses the real PNG helper. SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class PrivateImageShareFileTest {
    private val app get()=ApplicationProvider.getApplicationContext<TestSportApplication>()
    @Before fun prepare() {resetFileProviderRoots();ChapterShareImage.purge(app,0)}
    private fun image()=Bitmap.createBitmap(48,48,Bitmap.Config.ARGB_8888)
    private fun file(name:String)=File(File(app.cacheDir,ChapterShareImage.DIR),name)

    @Test fun cancellationAfterFileCreationDeletesOnlyTheOwnedPartialImage() {
        val sentinel=File(app.cacheDir,"SYNTHETIC-existing-private").apply {writeText("SYNTHETIC private")}
        val expected=CancellationException("SYNTHETIC cancelled")
        var name:String?=null
        try {
            val failure=assertThrows(CancellationException::class.java) {
                ChapterShareImage.prepare(app,image(),"corps",{if(name!=null)throw expected},{name=it})
            }
            assertSame(expected,failure);assertNotNull(name);assertFalse(file(name!!).exists());assertTrue(sentinel.exists())
        } finally {sentinel.delete()}
    }
    @Test fun retiredOwnerCallbackCannotLeaveACompletedButUntrackedFile() {
        val owner=PrivateImageShareOwner();val ticket=owner.begin(owner.capture())!!;var name:String?=null
        assertThrows(CancellationException::class.java) {
            ChapterShareImage.prepare(app,image(),"corps",{}, {prepared->
                name=prepared;owner.close()
                if(!owner.prepared(ticket,prepared))throw CancellationException("SYNTHETIC source retired")
            })
        }
        assertNotNull(name);assertFalse(file(name!!).exists())
    }
    @Test fun traversalAndUnknownFilesAreNeverExposedOrErased() {
        val sentinel=File(app.cacheDir,"SYNTHETIC-existing-private").apply {writeText("SYNTHETIC")}
        val unknown=file("SYNTHETIC-unrelated.txt").apply {parentFile!!.mkdirs();writeText("SYNTHETIC")}
        try {
            ChapterShareImage.delete(app,"../${sentinel.name}")
            assertThrows(IllegalArgumentException::class.java) {ChapterShareImage.uri(app,"../${sentinel.name}")}
            ChapterShareImage.purge(app,0)
            assertTrue(sentinel.exists());assertTrue(unknown.exists())
        } finally {sentinel.delete();unknown.delete()}
    }
    @Test fun symbolicLinkNamedAsAnImageCannotExposeOrDeleteItsExistingTarget() {
        val sentinel=File(app.cacheDir,"SYNTHETIC-target").apply {writeText("SYNTHETIC private")}
        val link=file("corps-${UUID.randomUUID()}.png");link.parentFile!!.mkdirs()
        try {
            Files.createSymbolicLink(link.toPath(),sentinel.toPath())
            assertThrows(IllegalArgumentException::class.java) {ChapterShareImage.uri(app,link.name)}
            ChapterShareImage.delete(app,link.name);ChapterShareImage.purge(app,0)
            assertTrue(sentinel.exists());assertTrue(Files.isSymbolicLink(link.toPath()))
        } finally {Files.deleteIfExists(link.toPath());sentinel.delete()}
    }
    @Test fun distinctFilesWithTheSameHashUseDistinctChooserCapabilities() {
        // Both are valid v4 UUID names with an exact Java String.hashCode collision.
        val first="corps-6098a821-bbc7-4a9a-a6f0-95c2f9321e29.png"
        val second="corps-a219649a-1519-4220-81fb-dcf6153661fd.png"
        assertEquals(first.hashCode(),second.hashCode())
        val originalA=ChapterShareImage.prepare(app,image(),"corps")
        val originalB=ChapterShareImage.prepare(app,image(),"corps")
        check(file(originalA).renameTo(file(first)));check(file(originalB).renameTo(file(second)))
        try {
            val a=ChapterShareImage.chooser(app,first,"SYNTHETIC").getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT_INTENT_SENDER,android.content.IntentSender::class.java)
            val b=ChapterShareImage.chooser(app,second,"SYNTHETIC").getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT_INTENT_SENDER,android.content.IntentSender::class.java)
            assertNotEquals(a,b)
        } finally {ChapterShareImage.delete(app,first);ChapterShareImage.delete(app,second)}
    }
    @Test fun completePreparationKeepsExactFileForItsTemporaryReadOnlyUri() {
        var adopted:String?=null
        val name=ChapterShareImage.prepare(app,image(),"corps",{}, {adopted=it})
        try {
            assertEquals(name,adopted);assertTrue(file(name).length()>0)
            val chooser=ChapterShareImage.chooser(app,name,"SYNTHETIC")
            assertEquals(Intent.ACTION_CHOOSER,chooser.action)
            val send=chooser.getParcelableExtra(Intent.EXTRA_INTENT,Intent::class.java)!!
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION!=0)
            assertEquals(0,send.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            assertEquals(ChapterShareImage.uri(app,name),send.clipData!!.getItemAt(0).uri)
        } finally {ChapterShareImage.delete(app,name)}
    }
    @Test fun aLateChosenBroadcastCannotRetainAnAlreadyRetiredImageName() {
        val name=ChapterShareImage.prepare(app,image(),"corps")
        ChapterShareImage.delete(app,name)
        ChapterShareChosenReceiver().onReceive(app,Intent().putExtra(ChapterShareImage.EXTRA_FILE,name))
        val retained=ChapterShareImage::class.java.getDeclaredField("chosen").apply {isAccessible=true}.get(ChapterShareImage) as Set<*>
        assertFalse(retained.contains(name));assertFalse(file(name).exists())
    }

}
