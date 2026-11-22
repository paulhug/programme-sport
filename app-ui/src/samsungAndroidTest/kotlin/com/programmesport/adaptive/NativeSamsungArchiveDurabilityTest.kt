package com.programmesport.adaptive

import android.os.SystemClock
import android.util.AtomicFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.*
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.time.Instant
import java.time.ZoneOffset
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/** Five host counterproofs blocked by NTFS directory fsync, on the real Android filesystem.
 * Actual SDK models/builders/readers and production encrypted page storage; scripted source only.
 * No HealthDataStore instance, Health IPC, account, network, permission prompt or Keystore access.
 * The fixed public AES fixture material is not a credential and proves no Keystore/hardware property.
 */
@RunWith(AndroidJUnit4::class)
class NativeSamsungArchiveDurabilityTest {
    private var actualClass = ""
    private var actualMethod = ""
    private val admission = NativeFixtureAdmission()
    private val phases = JSONArray()
    private var phase = "admission"
    private val at = Instant.parse("2026-10-25T00:30:00.123Z")
    private val imported = Instant.parse("2026-10-26T00:00:00Z")
    private val window get() = SamsungWindow.Instants(at, at.plusSeconds(3600))
    private val plan get() = SamsungReadPlan("RECORD:HEART_RATE", "2026-10-25", "2026-10-27", "UTC")
    // Public synthetic bytes, not generated/imported/exported production key material or an alias.
    private val fixtureKey get() = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

    companion object {
        const val SUITE = "com.programmesport.adaptive.NativeSamsungArchiveDurabilityTest"
        const val METHOD = "reviewedSamsungPagesAndReaderCursorsDurablyReopenWithGenuineSdkModels"
    }

    @get:Rule val selected = TestRule { base, description ->
        actualClass = description.className
        actualMethod = description.methodName
        base
    }

    @Test fun reviewedSamsungPagesAndReaderCursorsDurablyReopenWithGenuineSdkModels() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        val app = instrumentation.targetContext.applicationContext
        val run = args.getString("nativeSamsungArchiveRun").orEmpty()
        val root = File(app.noBackupFilesDir, "SYNTHETIC-samsung-fsync-$run")
        val receipt = File(app.filesDir, "native-samsung-fsync-$run.json")
        admission.verify {
            check(actualClass == SUITE && actualMethod == METHOD && args.getString("class") == "$SUITE#$METHOD" &&
                args.getString("nativeD20SamsungArchiveFixture") == "true") { "D20_SAMSUNG_ARCHIVE_EXACT_SELECTION_AND_OPT_IN_REQUIRED" }
            check(Regex("[A-Za-z0-9_-]{8,64}").matches(run)) { "D20_SAMSUNG_ARCHIVE_FRESH_RUN_REQUIRED" }
            requireNativeD20Fixture()
            val config = app.classLoader.loadClass("com.programmesport.adaptive.BuildConfig")
            check(config.getField("SAMSUNG_HEALTH_SDK").get(null) == true) { "OFFICIAL_SAMSUNG_SDK_VARIANT_REQUIRED" }
            check(checkNotNull(root.parentFile).canonicalFile == app.noBackupFilesDir.canonicalFile &&
                !Files.exists(root.toPath(), LinkOption.NOFOLLOW_LINKS) && !Files.exists(receipt.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                "EXISTING_SAMSUNG_ARCHIVE_FIXTURE_OR_RECEIPT_REFUSED" }
        }
        // Every fixture write, including cleanup, is downstream of the complete admission.
        var created = false
        var complete = false
        var cleaned = false
        var failure: Throwable? = null
        val started = SystemClock.elapsedRealtime()
        try {
            check(root.mkdir()); created = true
            runPhase("SamsungReadSessionTest#previewDoesNotPersistAndConfirmationDoes") { previewThenConfirm(root) }
            runPhase("SamsungReadSessionTest#reopenedRunUsesOriginalQueryAndNextCursor") { reopenReviewedSession(root) }
            runPhase("SamsungSdkReaderTest#paginationAndInterruptionResumeFromDurableCursor") { interruptedPagination(root) }
            runPhase("SamsungSdkReaderTest#repeatedProviderTokenFailsWithoutSecondCommit") { repeatedToken(root) }
            runPhase("SamsungSdkReaderTest#changesOfSameUidRetainOrderAndSourceTimes") { orderedChanges(root) }
            runPhase("SamsungUpgradeFixture#archive17RecordsBackendOnly") { reopenSeventeenRecordFixture(root) }
            complete = true
        } catch (error: Throwable) { failure = error; throw error }
        finally {
            try {
                if (admission.admitted && created) {
                    check(checkNotNull(root.parentFile).canonicalFile == app.noBackupFilesDir.canonicalFile)
                    check(root.deleteRecursively() && !root.exists()) { "SYNTHETIC_SAMSUNG_ARCHIVE_CLEANUP_FAILED" }
                    cleaned = true
                }
            } catch (error: Throwable) { if (failure != null) failure.addSuppressed(error) else throw error }
            finally {
                val evidence = JSONObject().put("synthetic", true).put("source", args.getString("nativeSourceSha"))
                    .put("run", run).put("class", SUITE).put("method", METHOD).put("complete", complete)
                    .put("synthetic_files_removed", cleaned).put("phase", phase).put("phases", phases)
                    .put("error_category", failure?.javaClass?.simpleName).put("elapsed_ms", SystemClock.elapsedRealtime() - started)
                    .put("pid", android.os.Process.myPid()).put("device_model", android.os.Build.MODEL)
                    .put("api", android.os.Build.VERSION.SDK_INT).put("source_kind", "SCRIPTED_LOCAL_SAMSUNG_MODELS")
                    .put("real_datastore_constructed_by_fixture", false).put("network_transport_used_by_fixture", false)
                    .put("network_activity_measured", false).put("keystore_access", false)
                    .put("keystore_or_process_death_qualified", false).put("upgrade_ui_lifecycle_qualified", false)
                    .put("legacy_database_copy_qualified", false).put("schema_migration_qualified", false)
                val atomic = AtomicFile(receipt)
                val stream = atomic.startWrite()
                try { stream.write(evidence.toString().toByteArray(Charsets.UTF_8)); atomic.finishWrite(stream) }
                catch (error: Throwable) { atomic.failWrite(stream); if (failure != null) failure.addSuppressed(error) else throw error }
            }
        }
    }

    private suspend fun runPhase(name: String, block: suspend () -> Unit) {
        phase = name
        val began = SystemClock.elapsedRealtime()
        block()
        phases.put(JSONObject().put("host_counterproof", name).put("passed", true)
            .put("elapsed_ms", SystemClock.elapsedRealtime() - began))
    }

    private suspend fun previewThenConfirm(root: File) {
        val directory = File(root, "review-confirm")
        val archive = ReviewedHealthPages(directory) { fixtureKey }
        val transport = SyntheticTransport().apply { records = { SamsungPage(listOf(point("SYNTHETIC-review")), null) } }
        val session = SamsungReadSession(plan, transport, archive, "1".repeat(32))
        assertFalse(directory.exists())
        session.preview()
        assertFalse(archive.hasData()); assertFalse(directory.exists())
        val result = session.confirm()
        assertEquals(1, result.records); assertEquals(1, result.pages)
        assertTrue(archive.hasData()); assertNull(session.pending); assertTrue(session.cursor.complete)
        val reopened = ReviewedHealthPages(directory) { fixtureKey }
        assertEquals(result, reopened.read(session.id))
        assertEquals("SYNTHETIC-review", reopened.page(session.id, 0)!!.upserts.single().key.externalId)
        assertEquals(1, transport.recordCalls)
    }

    private suspend fun reopenReviewedSession(root: File) {
        val directory = File(root, "review-resume")
        val archive = ReviewedHealthPages(directory) { fixtureKey }
        val transport = SyntheticTransport().apply { records = { SamsungPage(listOf(point("SYNTHETIC-resume")), "TEST-NEXT") } }
        val session = SamsungReadSession(plan, transport, archive, "2".repeat(32))
        session.preview(); val receipt = session.confirm()
        val reopenedArchive = ReviewedHealthPages(directory) { fixtureKey }
        val read = requireNotNull(reopenedArchive.read(session.id))
        assertEquals(receipt, read)
        val resumed = SamsungReadSession(SamsungReadPlan.decode(read.context), transport, reopenedArchive, read.id, read)
        assertEquals(plan, resumed.plan); assertEquals("TEST-NEXT", resumed.cursor.token); assertEquals(session.cursor, resumed.cursor)
        assertThrows(IllegalArgumentException::class.java) {
            SamsungReadSession(plan.copy(from = "2026-10-24"), transport, reopenedArchive, read.id, read)
        }
        transport.records = { SamsungPage(listOf(point("SYNTHETIC-resume-next")), null) }
        assertEquals("TEST-NEXT", resumed.preview().before.token)
        val finished = resumed.confirm()
        assertEquals(2, finished.pages); assertEquals(2, finished.records); assertTrue(finished.cursor.complete)
        assertEquals(finished, ReviewedHealthPages(directory) { fixtureKey }.read(session.id))
    }

    private suspend fun interruptedPagination(root: File) {
        val directory = File(root, "sdk-pagination")
        val archive = EncryptedArchiveJournal(directory, "SYNTHETIC-pagination") { fixtureKey }
        var attempts = 0
        val transport = SyntheticTransport().apply { records = {
            attempts++
            if (attempts == 2) error("SYNTHETIC_INTERRUPTION")
            SamsungPage(listOf(point("SYNTHETIC-page-$attempts")), if (attempts == 1) "TEST-next" else null)
        } }
        val reader = SamsungSnapshotReader(transport, SamsungRecordType.HEART_RATE, window, now = { imported })
        val start = ArchiveCursor(reader.stream, "SYNTHETIC-generation", null)
        assertThrows(IllegalStateException::class.java) { runBlocking { ArchiveIngestion(reader, archive).collect(start) } }
        assertEquals(1L, archive.cursor(reader.stream)!!.page)
        assertEquals("TEST-next", archive.cursor(reader.stream)!!.token)
        val reopened = EncryptedArchiveJournal(directory, "SYNTHETIC-pagination") { fixtureKey }
        assertTrue(ArchiveIngestion(reader, reopened).collect(start).complete)
        val pages = mutableListOf<ArchiveBatch>(); reopened.replay { pages += it }
        assertEquals(2, pages.size); assertEquals("TEST-next", pages.last().before.token)
        assertEquals(listOf("SYNTHETIC-page-1", "SYNTHETIC-page-3"), pages.flatMap { it.upserts }.map { it.key.externalId })
        assertEquals(3, attempts)
    }

    private suspend fun repeatedToken(root: File) {
        val directory = File(root, "sdk-repeat")
        val archive = EncryptedArchiveJournal(directory, "SYNTHETIC-repeat") { fixtureKey }
        val transport = SyntheticTransport().apply { records = { SamsungPage(emptyList(), "TEST-repeat") } }
        val reader = SamsungSnapshotReader(transport, SamsungRecordType.HEART_RATE, window, now = { imported })
        assertThrows(HealthImportFailure::class.java) {
            runBlocking { ArchiveIngestion(reader, archive).collect(ArchiveCursor(reader.stream, "SYNTHETIC-generation", null)) }
        }
        val reopened = EncryptedArchiveJournal(directory, "SYNTHETIC-repeat") { fixtureKey }
        assertEquals(1L, reopened.cursor(reader.stream)!!.page)
        val pages = mutableListOf<ArchiveBatch>(); reopened.replay { pages += it }
        assertEquals(1, pages.size); assertEquals("TEST-repeat", pages.single().after.token)
        assertEquals(1, directory.listFiles()!!.count { it.name.endsWith(".hpage") })
        assertEquals(2, transport.recordCalls)
    }

    private suspend fun orderedChanges(root: File) {
        val directory = File(root, "sdk-changes")
        val archive = EncryptedArchiveJournal(directory, "SYNTHETIC-changes") { fixtureKey }
        var n = 0
        val transport = SyntheticTransport().apply { changes = {
            n++
            SamsungPage(listOf(change(n == 2, at.plusSeconds(n.toLong()))), if (n < 3) "TEST-$n" else null)
        } }
        val reader = SamsungChangesReader(transport, SamsungRecordType.SLEEP, window, now = { imported })
        assertTrue(ArchiveIngestion(reader, archive).collect(ArchiveCursor(reader.stream, "SYNTHETIC-generation", null)).complete)
        val reopened = EncryptedArchiveJournal(directory, "SYNTHETIC-changes") { fixtureKey }
        val pages = mutableListOf<ArchiveBatch>(); reopened.replay { pages += it }
        assertEquals(3, pages.size); assertEquals(1, pages[0].upserts.size); assertEquals(1, pages[1].deletions.size); assertEquals(1, pages[2].upserts.size)
        assertEquals("TEST-UID", pages[0].upserts.single().key.externalId)
        assertEquals("TEST-UID", pages[1].deletions.single().key.externalId)
        assertEquals("TEST-UID", pages[2].upserts.single().key.externalId)
        assertEquals(at.plusSeconds(2).toString(), pages[1].deletions.single().sourceDeletedAt)
        assertEquals(imported.toString(), pages[1].deletions.single().detectedAt)
        assertEquals(at.plusSeconds(3).toString(), pages[2].upserts.single().sourceChangedAt)
        assertEquals(3L, reopened.cursor(reader.stream)!!.page); assertTrue(reopened.cursor(reader.stream)!!.complete)
    }

    /** Exact 17-record archive shape shared by the three blocked Upgrade journeys, without their UI/database boundary. */
    private fun reopenSeventeenRecordFixture(root: File) {
        val directory = File(root, "upgrade-fixture-17")
        val archive = ReviewedHealthPages(directory) { fixtureKey }
        val epoch = Instant.parse("2026-10-01T00:00:00Z")
        val records = (0 until 17).map { index ->
            val start = epoch.plusSeconds(index * 3600L)
            // SamsungUpgradeFixture.archive + EpisodeFixtures.record, with no shadow/provider/store.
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
        val before = ArchiveCursor("test", "c".repeat(32), null)
        val original = ArchiveBatch(before, before.copy(page = 1, complete = true), records,
            requestContext = SamsungReadPlan("RECORD:EXERCISE", "2026-10-01", "2026-10-02", "UTC").json())
        assertFalse(archive.hasData())
        val confirmed = archive.confirm(before.generation, original, userConfirmed = true)
        assertEquals(17, confirmed.records); assertEquals(1, confirmed.pages)
        val stored = directory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(directory).path to it.readBytes().toList() }
        val reopened = ReviewedHealthPages(directory) { fixtureKey }
        assertEquals(confirmed, reopened.receipts().single())
        assertEquals(original, reopened.page(before.generation, 0))
        assertEquals(17, reopened.page(before.generation, 0)!!.upserts.size)
        assertEquals(stored, directory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(directory).path to it.readBytes().toList() })
    }

    /** Same genuine-SDK fixture technique already used by SamsungFixtures; read metadata has no public builder. */
    private fun point(uid: String = "TEST-UID"): HealthDataPoint {
        val builder = HealthDataPoint.builder()
        val fields = builder.javaClass.declaredFields.single { it.type.name.endsWith(".FieldDataMap") }
            .apply { isAccessible = true }.get(builder)
        val source = DataSource::class.java.constructors.single().newInstance("test.synthetic.app", "SYNTHETIC-WATCH", null)
        return HealthDataPoint::class.java.constructors.single().newInstance(fields, uid, "SYNTHETIC-CLIENT", 2,
            source, at.plusSeconds(5), at, at.plusSeconds(3600), ZoneOffset.UTC, DataTypes.HEART_RATE, null) as HealthDataPoint
    }

    @Suppress("UNCHECKED_CAST")
    private fun change(delete: Boolean, time: Instant): Change<HealthDataPoint> =
        Change::class.java.constructors.single().newInstance(if (delete) ChangeType.DELETE else ChangeType.UPSERT,
            time, if (delete) null else point(), if (delete) "TEST-UID" else null, null) as Change<HealthDataPoint>

    private class SyntheticTransport : SamsungReadTransport {
        var recordCalls = 0
        var records: (ReadDataRequest<HealthDataPoint>) -> SamsungPage<HealthDataPoint> = { error("SYNTHETIC_UNEXPECTED_RECORD_READ") }
        var changes: (ChangedDataRequest<HealthDataPoint>) -> SamsungPage<Change<HealthDataPoint>> = { error("SYNTHETIC_UNEXPECTED_CHANGE_READ") }
        override suspend fun granted(required: Set<Permission>): Set<Permission> {
            check(required.all { it.accessType == AccessType.READ }) { "SYNTHETIC_READ_ONLY_REQUIRED" }
            return required
        }
        override suspend fun records(request: ReadDataRequest<HealthDataPoint>): SamsungPage<HealthDataPoint> { recordCalls++; return records.invoke(request) }
        override suspend fun changes(request: ChangedDataRequest<HealthDataPoint>) = changes.invoke(request)
        override suspend fun aggregates(request: AggregateRequest<*>): SamsungPage<AggregatedData<*>> = error("SYNTHETIC_UNEXPECTED_AGGREGATE_READ")
        override suspend fun profile(request: ReadDataRequest<UserDataPoint>): SamsungPage<UserDataPoint> = error("SYNTHETIC_UNEXPECTED_PROFILE_READ")
        override suspend fun associated(request: AssociatedReadRequest): SamsungPage<AssociatedDataPoints> = error("SYNTHETIC_UNEXPECTED_ASSOCIATED_READ")
    }
}
