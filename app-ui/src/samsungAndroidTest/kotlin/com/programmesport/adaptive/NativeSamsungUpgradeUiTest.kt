package com.programmesport.adaptive

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.util.AtomicFile
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.healtharchive.*
import java.io.File
import java.nio.file.Files
import java.security.KeyStore
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/** Native ports of exactly three SamsungUpgradeJourneyTest cases, using existing D20 owners.
 * Synthetic already-consented pages only. No Samsung Health service/store/reader construction,
 * permission request, network, substitute key owner, lock callback or authentication bypass.
 * Missing owners/authentication are a refusal, never an invitation to initialize or repair keys.
 */
@RunWith(AndroidJUnit4::class)
class NativeSamsungUpgradeUiTest {
    private val admission = NativeFixtureAdmission()
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
    private val args get() = InstrumentationRegistry.getArguments()
    private val epoch = Instant.parse("2026-10-01T00:00:00Z")
    private val generation = "c".repeat(32)
    private var actualMethod = ""
    private var run = ""
    private var phase = "admission"
    private var fixtureReady = false
    private var nativeAuthentications = 0
    private var scenario: ActivityScenario<MainActivity>? = null
    private var observedLock: kotlinx.coroutines.flow.StateFlow<LockState>? = null
    private lateinit var originalPage: ArchiveBatch
    private lateinit var encryptedPageHashes: Map<String, String>
    private lateinit var originalJournal: String
    private lateinit var originalConsent: Map<String, *>
    private lateinit var originalPermissions: Map<String, Int>
    private lateinit var originalAutoSettings: Map<String, String>
    private var originalLock = false
    private val autoSettings = setOf("auto_choice", "auto_last", "hc_auto_choice", "hc_auto_last")
    private val fixtureLocalDay get() = epoch.atZone(ZoneId.systemDefault()).toLocalDate().toString()
    private val fixtureLocalUntil get() = epoch.plusSeconds(16 * 3600 + 600).atZone(ZoneId.systemDefault())
        .toLocalDate().plusDays(1).toString()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    @get:Rule(order = 0) val fixture = TestRule { base, description -> object : Statement() {
        override fun evaluate() {
            actualMethod = description.methodName
            admission.verify {
                requireNativeD20Fixture()
                check(args.getString("class") == "${NativeSamsungUpgradeUiPolicy.SUITE}#$actualMethod") {
                    "D20_SAMSUNG_UPGRADE_EXACT_INSTRUMENTATION_SELECTION_REQUIRED" }
                run = args.getString("nativeSamsungUpgradeUiRun").orEmpty()
                check(Regex("[A-Za-z0-9_-]{8,64}").matches(run)) { "D20_SAMSUNG_UPGRADE_FRESH_RUN_REQUIRED" }
                check(!receipt().exists()) { "D20_SAMSUNG_UPGRADE_EXISTING_RECEIPT_REFUSED" }
                val config = app.classLoader.loadClass("com.programmesport.adaptive.BuildConfig")
                check(config.getField("SAMSUNG_HEALTH_SDK").get(null) == true) { "OFFICIAL_SAMSUNG_SDK_VARIANT_REQUIRED" }
                originalLock = app.getSharedPreferences("device-lock", 0).getBoolean("enabled", false)
                val aliases = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                // Metadata only: no getKey/getEncoded/generate/delete/import, even on a missing alias.
                val existing = NativeSamsungUpgradeUiPolicy.requiredAliases.filterTo(mutableSetOf()) {
                    aliases.containsAlias(it) && aliases.entryInstanceOf(it, KeyStore.SecretKeyEntry::class.java) }
                val owners = NativeSamsungUpgradeUiPolicy.Owners(existing,
                    existingPrivate(app.getDatabasePath("journal-v2-encrypted.db"), 17),
                    existingPrivate(File(app.noBackupFilesDir, "journal-key-v1.bin"), 61, exact = true),
                    existingPrivate(File(app.noBackupFilesDir, "health-data-v1.db"), 17),
                    existingPrivate(File(app.noBackupFilesDir, "health-data-key-v1.bin"), 61, exact = true))
                val refusal = NativeSamsungUpgradeUiPolicy.refusal(description.className, actualMethod,
                    args.getString("nativeD20SamsungUpgradeUiFixture") == "true", owners, originalLock, nativeAuthenticationAvailable())
                check(refusal == null) { "D20_SAMSUNG_UPGRADE_REFUSED:$refusal" }
                requireOffline()
            }
            // No @After cleanup can run on a guard refusal. No owner reset/purge, alias operation,
            // preference mutation or deletion is performed by this fixture, even after admission.
            var failure: Throwable? = null
            try {
                phase = "existing-private-owners"
                prepareAlreadyConsentedArchive()
                base.evaluate()
                phase = "source-provenance-consent-and-journal-preserved"
                assertIndexedArchive()
                assertEquals(originalPage, SamsungArchiveFiles.open(app).page(generation, 0))
                assertEquals(encryptedPageHashes, pageHashes())
                assertEquals(originalJournal, journalDigest())
                assertEquals(originalConsent, app.getSharedPreferences("assistant-cloud", 0).all)
                assertEquals(originalPermissions, permissionState())
                assertEquals(originalLock, app.getSharedPreferences("device-lock", 0).getBoolean("enabled", false))
                assertEquals(originalAutoSettings, data().settingsSnapshot(autoSettings))
            } catch (error: Throwable) { failure = error; throw error }
            finally {
                scenario?.close(); scenario = null
                // Metadata-only evidence is downstream of admission; original archive stays intact.
                val json = JSONObject().put("synthetic", true).put("source", args.getString("nativeSourceSha"))
                    .put("method", actualMethod).put("run", run).put("phase", phase).put("passed", failure == null)
                    .put("error_category", failure?.javaClass?.simpleName).put("device_model", Build.MODEL)
                    .put("pid", android.os.Process.myPid()).put("api", Build.VERSION.SDK_INT)
                    .put("fixture_records", 17).put("already_consented_archive_ready", fixtureReady)
                    .put("production_private_owners", true).put("fixture_key_operations", false)
                    .put("samsung_service_or_store_constructed_by_fixture", false)
                    .put("source_read_or_new_confirmation_qualified", false).put("schema_migration_qualified", false)
                    .put("process_death_qualified", false).put("native_authentication_required", originalLock)
                    .put("native_authentication_completions", nativeAuthentications)
                val output = AtomicFile(receipt()); val stream = output.startWrite()
                try { stream.write(json.toString().toByteArray(Charsets.UTF_8)); output.finishWrite(stream) }
                catch (error: Throwable) { output.failWrite(stream); if (failure != null) failure.addSuppressed(error) else throw error }
            }
        }
    } }

    private fun receipt() = File(app.filesDir, "native-samsung-upgrade-ui-$run-$actualMethod.json")
    private fun existingPrivate(file: File, bytes: Long, exact: Boolean = false): Boolean =
        !Files.isSymbolicLink(file.toPath()) && file.isFile && (if (exact) file.length() == bytes else file.length() >= bytes)
    private fun nativeAuthenticationAvailable(): Boolean = Build.VERSION.SDK_INT >= 30 &&
        app.getSystemService(KeyguardManager::class.java).isDeviceSecure &&
        app.getSystemService(BiometricManager::class.java).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
    private fun requireOffline() {
        check(Settings.Global.getInt(app.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1 &&
            Settings.Global.getInt(app.contentResolver, "wifi_on", 1) == 0) { "SAMSUNG_UPGRADE_AIRPLANE_MODE_AND_WIFI_OFF_REQUIRED" }
        val manager = app.getSystemService(ConnectivityManager::class.java)
        check(manager.allNetworks.none { manager.getNetworkCapabilities(it)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true }) {
            "SAMSUNG_UPGRADE_NO_INTERNET_NETWORK_REQUIRED" }
    }
    private fun data() = checkNotNull(HealthDataFiles.openExisting(app)) { "SAMSUNG_UPGRADE_EXISTING_LOCAL_OWNER_REQUIRED" }
    private fun permissionState(): Map<String, Int> {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty()
        val flags = info.requestedPermissionsFlags ?: intArrayOf()
        check(permissions.size == flags.size) { "SAMSUNG_UPGRADE_PERMISSION_METADATA_UNAVAILABLE" }
        return permissions.mapIndexed { index, name -> name to flags[index] }.toMap()
    }
    private fun journalDigest(): String = digest(Json.encodeToString(ListSerializer(com.programmesport.Entry.serializer()),
        runBlocking { app.repo.backup().entries }).toByteArray(Charsets.UTF_8))
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun pageHashes(): Map<String, String> {
        val root = File(app.noBackupFilesDir, "samsung-confirmed-v1")
        return root.walkTopDown().filter { it.isFile }.associate { it.relativeTo(root).invariantSeparatorsPath to digest(it.readBytes()) }
    }
    private fun expectedBatch(): ArchiveBatch {
        val cursor = ArchiveCursor("test", generation, null)
        val records = (0 until 17).map { index ->
            val start = epoch.plusSeconds(index * 3600L)
            RawHealthRecord(RecordKey("samsung_direct", "ExerciseType", "TEST-$index"),
                MeasureTime(start.toString(), start.plusSeconds(600).toString()),
                Provenance("test.synthetic", deviceId = "TEST-WATCH", sdkVersion = "SYNTHETIC", modifiedAt = epoch.toString()),
                epoch.toString(), buildJsonObject {
                    put("EXERCISE_TYPE", "BIKING")
                    putJsonArray("SESSIONS") { add(buildJsonObject {
                        put("startTime", start.toString()); put("endTime", start.plusSeconds(600).toString()); put("exerciseType", "BIKING")
                        putJsonObject("duration") { put("unit", "duration"); put("iso8601", "PT10M") }
                    }) }
                })
        }
        return ArchiveBatch(cursor, cursor.copy(page = 1, complete = true), records,
            requestContext = SamsungReadPlan("RECORD:EXERCISE", "2026-10-01", "2026-10-02", "UTC").json())
    }
    private fun prepareAlreadyConsentedArchive() {
        check(admission.admitted)
        val local = data()
        originalAutoSettings = local.settingsSnapshot(autoSettings)
        check(originalAutoSettings.isEmpty()) { "SAMSUNG_UPGRADE_AUTOMATIC_SOURCE_READ_MUST_ALREADY_BE_DISABLED" }
        check(local.pendingRuns().isEmpty()) { "SAMSUNG_UPGRADE_UNRELATED_PENDING_IMPORT_REFUSED" }
        val runs = local.runs()
        if (runs.isEmpty()) {
            check(local.current(Instant.parse("1900-01-01T00:00:00Z"), Instant.parse("2200-01-01T00:00:00Z"), 18).records.isEmpty()) {
                "SAMSUNG_UPGRADE_NONEMPTY_UNRELATED_LOCAL_ARCHIVE_REFUSED" }
        } else assertIndexedArchive()
        val root = File(app.noBackupFilesDir, "samsung-confirmed-v1")
        check(!Files.isSymbolicLink(root.toPath()) && root.listFiles().orEmpty().all { it.name == generation && it.isDirectory && !Files.isSymbolicLink(it.toPath()) }) {
            "SAMSUNG_UPGRADE_UNRELATED_SOURCE_ARCHIVE_REFUSED" }
        val archive = SamsungArchiveFiles.open(app)
        val expected = expectedBatch()
        val existing = archive.receipts()
        if (existing.isEmpty()) {
            check(root.walkTopDown().none { it.isFile }) { "SAMSUNG_UPGRADE_UNREADABLE_EXISTING_ARCHIVE_REFUSED" }
            phase = "synthetic-prior-consent-fixture"
            // Exactly the original host fixture's prior consent, through the existing production
            // owner. This is not a new import UI/permission/confirmation test.
            archive.confirm(generation, expected, userConfirmed = true)
        } else {
            check(existing.size == 1 && existing.single().id == generation && archive.page(generation, 0) == expected) {
                "SAMSUNG_UPGRADE_SOURCE_FIXTURE_MISMATCH" }
        }
        originalPage = checkNotNull(archive.page(generation, 0))
        encryptedPageHashes = pageHashes()
        originalJournal = journalDigest()
        originalConsent = app.getSharedPreferences("assistant-cloud", 0).all.toMap()
        originalPermissions = permissionState()
        fixtureReady = true
    }
    private fun assertIndexedArchive() {
        val local = data()
        val imported = local.runs().single()
        assertEquals(17, imported.records); assertEquals(HealthImportStatus.CONFIRMED, imported.status)
        assertEquals(HealthImportSource.LEGACY_ARCHIVE, HealthImportIdentity.source(imported))
        assertEquals(generation, imported.request["legacyArchive"]?.jsonPrimitive?.content)
        val records = local.current(epoch.minusSeconds(1), epoch.plusSeconds(86400), 18).records
        assertEquals(expectedBatch().upserts, records.map { it.raw })
    }
    private fun launch() {
        phase = "real-main-activity"
        scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        checkNotNull(scenario).onActivity { activity ->
            // Observe the real state only. The fixture never calls begin/success/error or writes it.
            observedLock = ViewModelProvider(activity)[AppLockModel::class.java].controller.state
        }
        if (originalLock) unlockNatively()
    }
    private fun waitFor(text: String, timeout: Long = 30_000) = compose.waitUntil(timeout) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
    private fun waitForLocalOperation() = compose.waitUntil(30_000) {
        compose.onAllNodesWithText("Mettre en pause").fetchSemanticsNodes().isEmpty() &&
            compose.onAllNodesWithText("Ouverture de tes données locales.").fetchSemanticsNodes().isEmpty() }
    private fun open() {
        compose.waitUntil(30_000) { compose.onAllNodesWithTag("top-sync").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("top-sync").performClick()
        waitFor("Ton historique, relié à ses origines.")
        click("Samsung Health direct"); waitFor("Tes données sont organisées"); waitForLocalOperation()
        assertIndexedArchive()
    }
    private fun period() {
        click("Sources et imports"); click("Importer / choisir la période")
        compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().performTextReplacement(fixtureLocalDay)
        compose.onNodeWithText("Jusqu'au (exclu, AAAA-MM-JJ)").performScrollTo().performTextReplacement(fixtureLocalUntil)
        click("Consulter depuis cette date (fenêtre de 28 j)"); waitForLocalOperation(); waitFor("17 épisodes")
    }
    private fun unlockNatively() {
        phase = "real-native-authentication-required"
        waitFor("Programme Sport verrouillé")
        assertTrue(checkNotNull(observedLock).value.locked)
        click("Déverrouiller")
        // Operator authenticates in Android's real BiometricPrompt/device credential UI.
        // No UIAutomator credential injection, controller.success or app preference mutation.
        // A missing Compose node while Android owns the foreground is not authentication proof.
        compose.waitUntil(120_000) { checkNotNull(observedLock).value.let { it.enabled && !it.locked && !it.busy } }
        compose.onAllNodesWithText("Programme Sport verrouillé").assertCountEquals(0)
        nativeAuthentications++
    }

    @Test fun migration17AndImportRemainAvailableAfterActivityRecreation() {
        launch(); open(); period(); click("Sources et imports")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        phase = "activity-recreation"
        checkNotNull(scenario).recreate(); waitFor("Tes données sont organisées")
        compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().assertTextContains(fixtureLocalDay)
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        assertEquals(1, data().runs().size)
        click("Mes données")
        compose.onNodeWithTag("health-browse-date").performScrollTo().performTextReplacement("2020-01-01")
        click("1 j"); waitForLocalOperation(); waitFor("0 épisodes sur la période")
        checkNotNull(scenario).recreate(); waitFor("Tes données sont organisées"); waitForLocalOperation()
        compose.onNodeWithTag("health-tab-data").assertIsSelected()
        compose.onNodeWithTag("health-browse-date").performScrollTo().assertTextContains("2020-01-01")
        compose.onNodeWithText("0 épisodes sur la période", substring = true).assertExists()
        assertIndexedArchive()
    }
    @Test fun completeActivityRelaunchReopensExisting17RecordsAndReader() {
        launch(); open()
        val before = SamsungArchiveFiles.open(app).page(generation, 0)
        phase = "complete-activity-close-and-local-owner-reopen"
        checkNotNull(scenario).close(); scenario = null
        HealthDataFiles.close()
        assertIndexedArchive() // Existing envelope and native SQLCipher owner reopened, no replacement.
        launch(); open(); click("Sources et imports"); click("Importer / choisir la période")
        compose.onNodeWithText("Lire toute la période").performScrollTo().assertIsEnabled()
        assertEquals(before, SamsungArchiveFiles.open(app).page(generation, 0))
    }
    @Test fun confirmedImportDetailSurvivesActualActivityBackgroundAndLock() {
        launch(); open(); period(); click("Sources et imports")
        click("Sources de cet import · 17 records"); waitFor("Détail de l'import")
        compose.onNodeWithTag("samsung-record-0").performScrollTo().performClick(); waitFor("Données techniques brutes")
        phase = "actual-activity-background-and-lock"
        checkNotNull(scenario).moveToState(Lifecycle.State.CREATED)
        checkNotNull(scenario).moveToState(Lifecycle.State.RESUMED)
        unlockNatively()
        waitFor("Données techniques brutes")
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Détail de l'import").assertExists()
    }
}
