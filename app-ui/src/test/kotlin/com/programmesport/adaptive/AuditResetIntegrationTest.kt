package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Implementation

/** This suite checks journal/form/cache reset. Real Keystore is unavailable on this JVM.
 * Independent health/offline-map file purges are delegated explicitly, never claimed as
 * Keystore device tests. Encrypted map files and cancellation are covered by OfflineMapStoreTest
 * and OfflineMapJourneyTest. */
@Implements(value=SamsungArchiveFiles::class,isInAndroidSdk=false)
class ShadowResetHealthArchivePurge {
    @Implementation fun purge(context:android.content.Context) { calls++ }
    companion object { var calls=0 }
}

@Implements(value=OfflineMapFiles::class,isInAndroidSdk=false)
class ShadowResetOfflineMapPurge {
    @Implementation fun purge(context:android.content.Context) { calls++ }
    companion object { var calls=0 }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class,
    shadows=[ShadowResetHealthArchivePurge::class,ShadowResetOfflineMapPurge::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AuditResetIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun resetClearsPreparedBackupAndBothLocationCaches() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { model.repo.reset() }
        val pending = Backup(Versions.DB, 1, emptyList())
        compose.runOnIdle { model.prepared.value = pending }
        // Robolectric may retain a ViewModel factory's Application from an earlier test.
        // Seed the cache actually owned by this model and its RouteController.
        val modelCache = model.getApplication<android.app.Application>().cacheDir
        println("reset_cache_fixture activity=${compose.activity.cacheDir}; model=$modelCache")
        val caches =
            listOf("map-responses", "map-tiles").map { File(modelCache, it) }
        caches.forEach {
            it.mkdirs()
            File(it, "location-cache").writeText("test")
        }
        val purgeCalls=ShadowResetHealthArchivePurge.calls
        val offlinePurgeCalls=ShadowResetOfflineMapPurge.calls
        compose.runOnIdle { model.reset() }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !model.busy.value
        }
        assertNull("A preview must not survive erasing local data", model.prepared.value)
        assertTrue(
            "Remaining cache files: ${caches.flatMap { it.walkTopDown().filter { f -> f.isFile }.toList() }}; reset result: ${model.message.value}; model cache before=$modelCache; after=${model.getApplication<android.app.Application>().cacheDir}; activity=${compose.activity.cacheDir}",
            caches.all { dir -> dir.walkTopDown().none { it.isFile } },
        )
        assertEquals(purgeCalls+1,ShadowResetHealthArchivePurge.calls)
        assertEquals(offlinePurgeCalls+1,ShadowResetOfflineMapPurge.calls)
        assertEquals(1L, model.dataEpoch.value)
    }

    @Test
    fun erasingTheJournalAlsoClosesAndDiscardsAnUnvalidatedHealthForm() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { model.repo.reset() }
        compose.openProgressAnalysis("Évolution corporelle")
        compose.onNodeWithText("Ajouter une mesure").performScrollTo().performClick()
        compose.onNodeWithText("Valeur en kg").performTextReplacement("81,25")
        val purgeCalls=ShadowResetHealthArchivePurge.calls
        val offlinePurgeCalls=ShadowResetOfflineMapPurge.calls
        val autoAdvance = compose.mainClock.autoAdvance
        val terminalResetSentences = setOf(
            "Données locales effacées",
            "Données locales effacées. Le nettoyage du fond de carte se poursuit.",
            "Données locales effacées. Le nettoyage du fond de carte reste incomplet ; ferme la carte puis réessaie la réinitialisation.",
        )
        var displayedResetSentence:String? = null
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { model.reset() }
            // busy=false follows the final cache outcome, but its snackbar may still
            // show the earlier in-progress sentence until collectAsState/LaunchedEffect
            // gets a frame. Wait for the same terminal text in model and UI, then keep
            // that observed sentence rather than rereading a later model value.
            compose.waitUntil(15000) {
                pumpDueMainTask()
                compose.mainClock.advanceTimeByFrame()
                val candidate=model.message.value
                val displayed=!model.busy.value && model.dataEpoch.value == 1L &&
                    candidate in terminalResetSentences &&
                    compose.onAllNodesWithText(requireNotNull(candidate)).fetchSemanticsNodes().size == 1
                if(displayed)displayedResetSentence=candidate
                displayed
            }
            assertEquals(purgeCalls+1,ShadowResetHealthArchivePurge.calls)
            assertEquals(offlinePurgeCalls+1,ShadowResetOfflineMapPurge.calls)
            assertEquals("Reset failed: ${model.message.value}", 1L, model.dataEpoch.value)
            compose.onNodeWithText("Valeur en kg").assertDoesNotExist()
            // This journey proves journal/form erasure. SDK cache acknowledgement has
            // its own result and must remain honestly visible when pending or incomplete.
            val resetSentence = requireNotNull(displayedResetSentence)
            assertTrue("Unexpected reset result: $resetSentence", resetSentence in terminalResetSentences)
            compose.onNodeWithText(resetSentence).assertExists()
        } finally {
            compose.mainClock.autoAdvance = autoAdvance
        }
        // The short reset-confirmation snackbar overlaps the button on the
        // 320x470 test display. Let it expire before sending another touch.
        compose.mainClock.advanceTimeBy(5000)
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Données locales effacées", substring = true).fetchSemanticsNodes().isEmpty()
        }
        compose.openProgressAnalysis("Évolution corporelle")
        compose.onNodeWithText("Ajouter une mesure").performScrollTo().performClick()
        // A new Android dialog window may attach after Compose becomes idle.
        // Keep the empty-value assertion; wait for the window, never for the value.
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Valeur en kg").fetchSemanticsNodes().size == 1
        }
        compose
            .onNodeWithText("Valeur en kg")
            .assert(
                SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.EditableText,
                    androidx.compose.ui.text.AnnotatedString(""),
                )
            )
    }
}
