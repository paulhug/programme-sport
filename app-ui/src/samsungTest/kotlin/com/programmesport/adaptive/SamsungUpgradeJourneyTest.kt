package com.programmesport.adaptive

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import java.io.File
import androidx.compose.ui.test.*
import androidx.test.core.app.ActivityScenario.launch as launchActivityScenario
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.healtharchive.*
import java.nio.file.Files
import java.time.Instant
import javax.crypto.KeyGenerator
import kotlinx.serialization.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** SYNTHETIC run-44 archive: the real AES-GCM archive format, 17 records, no personal data.
 * Only the database/Keystore boundary is replaced; Activity, lock, routing and migration are real. */
object SamsungUpgradeFixture {
    var failOpen=false
    var failMigration=false
    var count=17
    var openingGate:java.util.concurrent.CountDownLatch?=null
    @Volatile var openingStarted=false
    internal var db:SyntheticHealthDatabase?=null
    var legacy:ReviewedHealthPages?=null
    fun database():HealthDataStore {
        check(!failOpen) { "SYNTHETIC_OPEN_FAILURE" }
        openingGate?.let { openingStarted=true;check(it.await(20,java.util.concurrent.TimeUnit.SECONDS)) }
        val database=db ?: SyntheticHealthDatabase().also { db=it }
        return database.data
    }
    fun archive():ReviewedHealthPages {
        if(failMigration) { failMigration=false;error("SYNTHETIC_MIGRATION_FAILURE") }
        return legacy ?: run {
            val key=KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            ReviewedHealthPages(Files.createTempDirectory("SYNTHETIC-run44-").toFile()) { key }.also { archive ->
                if(count>0) {
                    val before=ArchiveCursor("test","c".repeat(32),null)
                    val records=(0 until count).map { i ->
                        val start=Instant.parse("2026-10-01T00:00:00Z").plusSeconds(i*3600L)
                        EpisodeFixtures.record(i,"ExerciseType",buildJsonObject {
                            put("EXERCISE_TYPE","BIKING")
                            putJsonArray("SESSIONS") { add(buildJsonObject {
                                put("startTime",start.toString());put("endTime",start.plusSeconds(600).toString())
                                put("exerciseType","BIKING");putJsonObject("duration") { put("unit","duration");put("iso8601","PT10M") }
                            }) }
                        }).copy(time=MeasureTime(start.toString(),start.plusSeconds(600).toString()))
                    }
                    archive.confirm(before.generation,ArchiveBatch(before,before.copy(page=1,complete=true),records,
                        requestContext=SamsungReadPlan("RECORD:EXERCISE","2026-10-01","2026-10-02","UTC").json()),true)
                }
                legacy=archive
            }
        }
    }
    fun reset() { openingGate?.countDown();openingGate=null;openingStarted=false;db?.helper?.close();db=null;legacy=null;failOpen=false;failMigration=false;count=17 }
}
@Implements(value=HealthDataFiles::class,isInAndroidSdk=false)
class ShadowUpgradeHealthDataFiles {
    @Implementation fun open(context:Context)=SamsungUpgradeFixture.database()
}
@Implements(value=SamsungArchiveFiles::class,isInAndroidSdk=false)
class ShadowUpgradeArchiveFiles {
    @Implementation fun open(context:Context)=SamsungUpgradeFixture.archive()
}
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class,
    shadows=[ShadowUpgradeHealthDataFiles::class,ShadowUpgradeArchiveFiles::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SamsungUpgradeJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private lateinit var appContext:Context
    // The 17 UTC fixture records span two local dates in America/Los_Angeles.
    // Select all of them using the actual calendar zone, without pretending UTC is local time.
    private val fixtureLocalDay get()=Instant.parse("2026-10-01T00:00:00Z")
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
    private val fixtureLocalUntil get()=Instant.parse("2026-10-01T16:10:00Z")
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate().plusDays(1).toString()
    @Before fun setup() {
        appContext=compose.activity.applicationContext
        appContext.getSharedPreferences("device-lock",0).edit().clear().commit()
        compose.runOnIdle {
            val c=ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
            if(c.state.value.enabled) {
                if(c.state.value.locked)c.success(c.begin(LockAction.UNLOCK)!!)
                c.success(c.begin(LockAction.DISABLE)!!)
            }
        }
        SamsungUpgradeFixture.reset()
    }
    @After fun cleanup() { appContext.getSharedPreferences("device-lock",0).edit().clear().commit();releaseDeviceLock();SamsungUpgradeFixture.reset() }
    private fun waitFor(text:String) {
        try { compose.waitUntil(20000) { compose.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty() } }
        catch(t:ComposeTimeoutException) { throw AssertionError("Missing $text\n"+compose.onAllNodes(isRoot()).fetchSemanticsNodes().joinToString("\n") { it.config.toString() }+"\n"+compose.onRoot().printToString(),t) }
    }
    private fun screenshot(name:String,dialog:Boolean=false) {
        val file=File("build/screenshots/samsung-corrective-$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use { out ->
            (if(dialog)compose.onNode(isDialog()) else compose.onRoot()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,out)
        }
    }
    private fun click(text:String)=compose.onNodeWithText(text).performScrollTo().performClick()
    private fun openFirstArchivedRecord() {
        compose.awaitOrDump("The existing archive is ready to open",20000) {
            compose.onAllNodes(hasText("Voir les 17 éléments") and isEnabled()).fetchSemanticsNodes().size==1
        }
        compose.onNodeWithText("Voir les 17 éléments").performScrollTo()
            .assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        // Reading the encrypted page uses Dispatchers.IO, outside Compose idling.
        // Wait for the actual record, without weakening the archive or restoration checks.
        compose.awaitOrDump("The first of the 17 archived records is ready",20000) {
            compose.onAllNodesWithTag("samsung-record-0").fetchSemanticsNodes().size==1
        }
        compose.onNodeWithTag("samsung-record-0").performScrollTo().performClick()
    }
    private fun navigate() {
        compose.awaitTodayAfterOptionalWelcome()
        compose.awaitOrDump("Today 2027 ready",20000) { compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() };compose.openProductDestination("sync")
        // The hub's local projection can move this row while its IO completes.
        compose.onNodeWithText("Réglages avancés").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.awaitOrDump("Samsung Health source card is composed",20000) {
            compose.onAllNodesWithTag("source-samsung_direct").fetchSemanticsNodes().size==1
        }
        compose.onNodeWithTag("source-samsung_direct").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
    }
    private fun open() {
        navigate()
        waitForLocalOperation()
    }
    private fun waitForLocalOperation() {
        // Dispatchers.IO is not a Compose idling resource. An existing episode count
        // can be visible before refresh has finished; wait for its real busy state.
        compose.waitUntil(20000) { compose.onAllNodesWithText("Mettre en pause").fetchSemanticsNodes().isEmpty() &&
            compose.onAllNodesWithText("Ouverture de tes données locales…").fetchSemanticsNodes().isEmpty() }
    }
    private fun period() {
        click("Sources et imports")
        click("Importer / choisir la période")
        compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().performTextReplacement(fixtureLocalDay)
        compose.onNodeWithText("Jusqu’au (exclu, AAAA-MM-JJ)").performScrollTo().performTextReplacement(fixtureLocalUntil)
        click("Consulter les 28 jours depuis cette date");waitForLocalOperation();waitFor("17 épisodes")
    }
    private fun backgroundAndUnlock() {
        val controller=ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
        compose.runOnIdle { controller.success(controller.begin(LockAction.ENABLE)!!) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Programme Sport verrouillé").assertExists()
        compose.runOnIdle { controller.success(controller.begin(LockAction.UNLOCK)!!) }
    }
    @Test fun migration17AndImportRemainAvailableAfterActivityRecreation() {
        open();waitFor("Tes données sont organisées")
        assertEquals(17,SamsungUpgradeFixture.database().runs().single().records)
        period()
        click("Sources et imports")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        compose.activityRule.scenario.recreate()
        waitFor("Tes données sont organisées")
        compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().assertTextContains(fixtureLocalDay)
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        assertEquals(1,SamsungUpgradeFixture.database().runs().size)
        // A deliberately empty historical window must not jump back to recent data on restore.
        click("Mes données")
        compose.onNodeWithTag("health-browse-date").performScrollTo().performTextReplacement("2020-01-01")
        click("1 j");waitForLocalOperation();waitFor("0 épisodes sur la période")
        compose.activityRule.scenario.recreate();waitFor("Tes données sont organisées");waitForLocalOperation()
        compose.onNodeWithTag("health-tab-data").assertIsSelected()
        compose.onNodeWithTag("health-browse-date").performScrollTo().assertTextContains("2020-01-01")
        compose.onNodeWithText("0 épisodes sur la période",substring=true).assertExists()
        assertEquals(17,SamsungUpgradeFixture.database().runs().single().records)
    }
    @Test @Config(sdk=[36],qualifiers="fr-rFR-w411dp-h891dp")
    fun confirmedImportDetailSurvivesActualActivityBackgroundAndLock() {
        open();waitFor("Tes données sont organisées");period()
        assertEquals(17,SamsungUpgradeFixture.database().runs().single().records)
        compose.onAllNodesWithTag("samsung-episode-BIKE")[0].performScrollTo().performClick()
        waitFor("Enregistrements sources · 1");click("Enregistrements sources · 1")
        click("Ouvrir l’enregistrement 1");waitFor("Données techniques brutes")
        backgroundAndUnlock()
        waitFor("Données techniques brutes")
        screenshot("411x891-confirmed-detail-restored",true)
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Ouvrir l’enregistrement 1").assertExists()
        assertEquals(17,SamsungUpgradeFixture.database().runs().single().records)
    }
    @Test fun failedIndexOpeningCannotDisableRun44ReaderOrHide17Archives() {
        SamsungUpgradeFixture.failOpen=true
        open();waitFor("Les imports sont indisponibles. Réessaie ou consulte les données déjà enregistrées.")
        compose.onAllNodesWithText("0 épisodes",substring=true).assertCountEquals(0)
        compose.onNodeWithText("Importer / choisir la période").performScrollTo().assertIsDisplayed()
        screenshot("360x640-storage-failure-reader-available")
        compose.onNodeWithText("Importer / choisir la période").performScrollTo().assertIsEnabled().performClick()
        waitFor("Archives confirmées (1)")
        compose.onNodeWithText("Lire une page").performScrollTo().assertIsEnabled()
        openFirstArchivedRecord()
        waitFor("Élément 1 / 17")
    }
    @Test fun failedLegacyCopyIsReportedButNewImportAndOriginalArchivesRemainAccessible() {
        SamsungUpgradeFixture.failMigration=true
        open();waitFor("La copie des anciennes archives est incomplète.")
        click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        click("Anciennes archives");waitFor("Archives confirmées (1)")
        openFirstArchivedRecord()
        waitFor("Élément 1 / 17")
    }
    @Test fun backgroundDuringFirstOpeningRetriesOnReturn() {
        SamsungUpgradeFixture.count=0
        val gate=java.util.concurrent.CountDownLatch(1);SamsungUpgradeFixture.openingGate=gate
        navigate();compose.waitUntil(10000) { SamsungUpgradeFixture.openingStarted }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        gate.countDown();SamsungUpgradeFixture.openingGate=null
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("Tes données sont organisées")
        click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
    }
    @Test fun completeActivityRelaunchReopensExisting17RecordsAndReader() {
        open();waitFor("Tes données sont organisées")
        val before=SamsungUpgradeFixture.archive().page("c".repeat(32),0)
        compose.activityRule.scenario.close()
        SamsungUpgradeFixture.db!!.reopen()
        launchActivityScenario(MainActivity::class.java).use {
            open();waitFor("Tes données sont organisées")
            assertEquals(1,SamsungUpgradeFixture.database().runs().size)
            assertEquals(17,SamsungUpgradeFixture.database().runs().single().records)
            click("Sources et imports")
            click("Importer / choisir la période")
            compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
            assertEquals(before,SamsungUpgradeFixture.archive().page("c".repeat(32),0))
        }
    }
    @Test fun emptyInstallationIsExplicitAndStillAllowsFirstImport() {
        SamsungUpgradeFixture.count=0
        open();waitFor("Tes données sont organisées");click("Mes données")
        waitFor("Aucune donnée dans cette période")
        compose.onNodeWithText("0 épisodes sur la période",substring=true).assertExists()
        click("Sources et imports")
        click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        assertTrue(SamsungUpgradeFixture.database().runs().isEmpty())
        click("Anciennes archives");waitFor("Archives confirmées (0)")
        compose.onAllNodesWithText("Lire une page").assertCountEquals(0)
        compose.onAllNodesWithText("Confirmer et conserver cette page").assertCountEquals(0)
    }
    @Test fun pendingReviewAndActionsSurviveActivityRecreationWithoutLosingConfirmedArchives() {
        open();waitFor("Tes données sont organisées")
        val data=SamsungUpgradeFixture.database();val choice=EpisodeFixtures.choice()
        val pending=data.begin(choice.json(),choice.tasks())
        val task=pending.tasks.single();val cursor=ArchiveCursor("test",pending.id,null)
        data.append(pending.id,task.id,ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(EpisodeFixtures.record(1001)),requestContext=task.spec))
        compose.activityRule.scenario.recreate();waitFor("Lecture à reprendre");waitForLocalOperation()
        compose.onNodeWithText("Reprendre la synchronisation").performScrollTo().assertIsEnabled()
        compose.onAllNodesWithText("Importer et conserver").assertCountEquals(0)
        screenshot("360x640-pending-review-actions")
        compose.activityRule.scenario.recreate();waitFor("Lecture à reprendre");waitForLocalOperation()
        click("Annuler cet import");waitFor("Import en attente annulé");waitForLocalOperation()
        click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        assertEquals(17,data.runs().single { it.status==HealthImportStatus.CONFIRMED }.records)
        assertEquals(HealthImportStatus.CANCELLED,data.run(pending.id)!!.status)
    }
    @Test fun episodeSourceListAndPeriodSurviveBackgroundAndRecreation() {
        open();waitFor("Tes données sont organisées");period()
        compose.onAllNodesWithTag("samsung-episode-BIKE")[0].performScrollTo().performClick()
        waitFor("Enregistrements sources · 1") // Detail loads on Dispatchers.IO, outside Compose idling.
        click("Enregistrements sources · 1")
        compose.onNodeWithText("Ouvrir l’enregistrement 1").assertExists()
        backgroundAndUnlock()
        waitFor("Ouvrir l’enregistrement 1")
        compose.activityRule.scenario.recreate()
        val controller=ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
        compose.runOnIdle { controller.success(controller.begin(LockAction.UNLOCK)!!) }
        waitFor("Ouvrir l’enregistrement 1")
        compose.onNodeWithText("Fermer").performClick()
        click("Sources et imports")
        compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().assertTextContains(fixtureLocalDay)
    }
    @Test fun legacyArchiveAndPeriodSurviveActivityRecreation() {
        open();waitFor("Tes données sont organisées");click("Sources et imports");click("Importer / choisir la période")
        compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().performTextReplacement("2026-09-01")
        click("Anciennes archives");waitFor("Archives confirmées (1)")
        compose.onAllNodesWithText("Lire une page").assertCountEquals(0)
        openFirstArchivedRecord()
        waitFor("Élément 1 / 17")
        compose.activityRule.scenario.recreate()
        waitFor("Élément 1 / 17")
        compose.onNodeWithText("Fermer").performClick();compose.onNodeWithText("Archive · 17 éléments").assertExists()
        compose.onNodeWithText("Fermer").performClick()
        click("Retour")
        compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().assertTextContains("2026-09-01")
    }
}
