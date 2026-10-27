package com.programmesport.adaptive

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** C-17 : cycle de vie du fichier temporaire, hors parcours (le parcours réel est dans ChaptersJourneyTest). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ChapterShareImageTest {
    @Before fun freshFileProviderRoots() = resetFileProviderRoots()
    private val app get() = ApplicationProvider.getApplicationContext<TestSportApplication>()
    private fun file(name: String) = File(File(app.cacheDir, ChapterShareImage.DIR), name)
    private fun image() = Bitmap.createBitmap(ChapterShareImage.WIDTH, ChapterShareImage.HEIGHT, Bitmap.Config.ARGB_8888)
    private fun waitMs(ms: Long) { Thread.sleep(ms) }

    @Test fun aChosenTargetKeepsTheFileForReadingAndAnUnchosenOneIsErased() {
        val chosen = ChapterShareImage.prepare(app, image())
        val cancelled = ChapterShareImage.prepare(app, image())
        assertTrue(chosen.matches(Regex("chapitre-[0-9a-f-]{36}\\.png")))
        val intent = ChapterShareImage.chooser(app, chosen, "Octobre 2026")
        assertEquals(Intent.ACTION_CHOOSER, intent.action)
        assertNotNull(intent.getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT_INTENT_SENDER, android.content.IntentSender::class.java))
        ChapterShareChosenReceiver().onReceive(app, Intent().putExtra(ChapterShareImage.EXTRA_FILE, chosen))
        // Un nom forgé n'est jamais retenu comme choix.
        ChapterShareChosenReceiver().onReceive(app, Intent().putExtra(ChapterShareImage.EXTRA_FILE, "../$cancelled"))
        ChapterShareImage.finished(app, chosen)
        ChapterShareImage.finished(app, cancelled)
        waitMs(4_500)
        assertTrue("la cible choisie peut encore lire l'image", file(chosen).exists())
        assertFalse("annulé : effacé", file(cancelled).exists())
        ChapterShareImage.purge(app, 0)
        assertFalse(file(chosen).exists())
    }

    @Test fun purgeLeavesRecentImagesAndErasesExpiredOnes() {
        val recent = ChapterShareImage.prepare(app, image())
        val old = ChapterShareImage.prepare(app, image())
        file(old).setLastModified(System.currentTimeMillis() - ChapterShareImage.KEEP_MS - 60_000)
        ChapterShareImage.purge(app)
        assertTrue(file(recent).exists()); assertFalse(file(old).exists())
        ChapterShareImage.purge(app, 0)
        assertTrue(File(app.cacheDir, ChapterShareImage.DIR).listFiles().isNullOrEmpty())
    }
}
