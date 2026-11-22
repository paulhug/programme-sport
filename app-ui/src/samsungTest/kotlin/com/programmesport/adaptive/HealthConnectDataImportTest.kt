@file:OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)

package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.HealthAutoStatus
import com.programmesport.HealthCategory
import com.programmesport.experience.health.*
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.response.ChangesResponse
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SYNTHETIC transport + real SQLite transactions, not an IPC/Keystore/Galaxy validation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthConnectDataImportTest {
    @Test fun allHealthHistoryCanStartAtTheEpochWithoutRemovingTheHardWindowLimit() {
        val choice=HealthConnectImportChoice("1970-01-01","2026-11-08","UTC",listOf("WeightRecord"))
        assertEquals(Instant.EPOCH,choice.bounds().first)
        assertEquals(Instant.parse("2026-11-08T00:00:00Z"),choice.bounds().second)
        assertThrows(IllegalArgumentException::class.java) {
            HealthConnectImportChoice("1900-01-01","2026-11-08","UTC",listOf("WeightRecord"))
        }
    }

    @Test fun allFortyFamiliesOfFullHistoryCanBeSavedReopenedAndExplicitlyConfirmed()=runBlocking {
        val db=SyntheticHealthDatabase()
        val transport=Fake(emptyList())
        val catalog=AndroidHealthConnectArchiveTransport.types.keys.toList()
        try {
            val initial=HealthConnectDataImport(db.data,transport).begin(
                HealthConnectImportChoice("1970-01-01","2026-11-08","UTC",catalog))
            assertEquals(catalog.toSet(),initial.tasks.map { it.spec.getValue("type").jsonPrimitive.content }.toSet())
            assertEquals(catalog,HealthConnectImportChoice.decode(initial.request).types)
            db.reopen()
            val importer=HealthConnectDataImport(db.data,transport)
            val read=importer.collect(initial.id)
            assertEquals(HealthImportStatus.REVIEW,read.status)
            assertFalse(read.partial)
            assertNull(db.data.healthConnectCheckpoint("Vo2MaxRecord"))
            assertEquals(0,importer.confirm(initial.id).records)
            assertEquals(HealthImportStatus.CONFIRMED,db.data.run(initial.id)!!.status)
            assertEquals("TEST-TOKEN-1",db.data.healthConnectCheckpoint("Vo2MaxRecord"))
        } finally { db.helper.close() }
    }

    @Test fun aCanonicalVo2CheckpointCanBeSaved() {
        val db = SyntheticHealthDatabase()
        try {
            db.data.setting("hc_checkpoint.vo2maxrecord", "SYNTHETIC-OPAQUE-VO2")
            assertEquals("SYNTHETIC-OPAQUE-VO2", db.data.setting("hc_checkpoint.vo2maxrecord"))
            assertEquals("SYNTHETIC-OPAQUE-VO2", db.data.healthConnectCheckpoint("Vo2MaxRecord"))
        } finally { db.helper.close() }
    }

    @Test fun malformedAndUnrelatedNumericSettingNamesRemainRejected() {
        val db = SyntheticHealthDatabase()
        try {
            for (name in listOf("personal_corrections2", "arbitrary.2value", "hc_checkpoint.2vo2maxrecord", "hc_checkpoint.vo2_maxrecord",
                "hc_checkpoint..vo2maxrecord", "hc_checkpoint.vo2maxrecord/../", "hc_checkpoint.vo2maxrecord\n", "hc_checkpoint.Vo2MaxRecord",
                "hc_checkpoint." + "a".repeat(60) + "2", "x".repeat(81))) {
                assertThrows(IllegalArgumentException::class.java) { db.data.setting(name, "SYNTHETIC") }
            }
        } finally { db.helper.close() }
    }

    @Test fun theSupportedVo2MaxRecordCanHaveACheckpoint() {
        val db = SyntheticHealthDatabase()
        try {
            assertTrue("Vo2MaxRecord" in AndroidHealthConnectArchiveTransport.types)
            assertNull(db.data.healthConnectCheckpoint("Vo2MaxRecord"))
        } finally { db.helper.close() }
    }

    @Test fun malformedCheckpointTypeNamesRemainRejected() {
        val db = SyntheticHealthDatabase()
        try {
            for (type in listOf("", "2Vo2MaxRecord", "Vo2 MaxRecord", "Vo2MaxRecord/../WeightRecord", "_Vo2MaxRecord", "Vo2MaxRecord\n", "PoidsÉ", "A".repeat(61))) {
                assertThrows(IllegalArgumentException::class.java) { db.data.healthConnectCheckpoint(type) }
            }
        } finally { db.helper.close() }
    }

    @Test fun allFortyFamiliesOverThirtyDatesRetainTheirPendingRunWhenMindfulnessIsUnavailable() = fortyFamilyRead(confirmRead = true)
    @Test fun anUnavailableCapabilityDoesNotRemoveTheNeedToReviewTheManualImport() = fortyFamilyRead(confirmRead = false)

    private fun manualSyncFacts() = SyncFacts(SyncAvailability.AVAILABLE,
        HealthCategory.entries.map { SyncCategory(it.title, true, true) },
        false, HealthAutoStatus.DISABLED, false, false, false, null, null,
        0, false, false, null, null, Instant.now().toEpochMilli(), ZoneId.of("UTC"))

    private fun fortyFamilyRead(confirmRead: Boolean) = runBlocking {
        val db = SyntheticHealthDatabase()
        val types = AndroidHealthConnectArchiveTransport.types.keys.toList()
        val granted = types.map(AndroidHealthConnectArchiveTransport::permission).toSet()
        val snapshots = mutableListOf<String>()
        var reservations = 0
        var changes = 0
        val permissions = object : PermissionController {
            override suspend fun getGrantedPermissions() = granted
            override suspend fun revokeAllPermissions() = error("No permission is revoked by this fixture")
        }
        val features = object : HealthConnectFeatures {
            override fun getFeatureStatus(feature: Int) = if (feature == HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION)
                HealthConnectFeatures.FEATURE_STATUS_UNAVAILABLE else HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }
        val client = Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader, arrayOf(HealthConnectClient::class.java)) { proxy, method, args ->
            when (method.name) {
                "getPermissionController" -> permissions
                "getFeatures" -> features
                "getChangesToken" -> "SYNTHETIC-OPAQUE-RESERVATION-${++reservations}"
                "readRecords" -> {
                    val request = requireNotNull(args?.firstOrNull() as? ReadRecordsRequest<*>)
                    snapshots += requireNotNull(request.recordType.simpleName)
                    ReadRecordsResponse(emptyList<Record>(), null)
                }
                "getChanges" -> { changes++; ChangesResponse(emptyList(), "SYNTHETIC-OPAQUE-NEXT", false, false) }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "SyntheticFortyFamilyClient"
                else -> error("Unexpected SDK operation: ${method.name}")
            }
        } as HealthConnectClient
        try {
            assertEquals(31, types.size) // V1.1 : familles hors sport et cycle féminin retirées (décision du 12/11)
            val importer = HealthConnectDataImport(db.data, AndroidHealthConnectArchiveTransport(client) { Instant.parse("2026-11-07T12:00:00Z") })
            // The actual default: today minus 29 dates through tomorrow, split at 28 days.
            val initial = importer.begin(HealthConnectImportChoice("2026-10-09", "2026-11-08", "UTC", types))
            assertEquals(92, initial.tasks.size) // 62 snapshots, 30 real Changes reservations.
            assertTrue(initial.partial)
            val pending = db.data.pendingImports(HealthImportSource.HEALTH_CONNECT).single()
            assertNull(pending.problem)
            assertEquals(initial.id, pending.run?.id)
            val collected = importer.collect(initial.id)
            assertEquals(HealthImportStatus.REVIEW, collected.status)
            assertTrue(collected.partial)
            assertEquals(30, reservations)
            assertEquals(60, snapshots.size)
            assertEquals(30, changes)
            val unavailable = collected.tasks.filter { it.spec["type"]?.jsonPrimitive?.content == "MindfulnessSessionRecord" }
            assertEquals(2, unavailable.size)
            assertTrue(unavailable.all { it.result == HealthTaskResult.UNAVAILABLE && it.diagnostic?.fault?.reason == HealthFailureReason.SDK_UNSUPPORTED_OPERATION })
            assertTrue(collected.tasks.filterNot { it in unavailable }.all { it.cursor?.complete == true && !it.failed })
            assertNull(db.data.pendingImports(HealthImportSource.HEALTH_CONNECT).single().problem)
            assertEquals(0, db.data.review(initial.id).newRecords)
            // First manual import: no automatic success or automatic consent is invented.
            val facts = manualSyncFacts()
            val review = healthSyncResultFacts(db.data, Snapshot(), facts)
            assertNull("A partial preview is not a confirmed synchronization",
                review.result?.synchronizedAt)
            if (!confirmRead) {
                assertEquals(SyncResultState.REVIEW, HealthSync.result(review).state)
                assertEquals(HealthImportStatus.REVIEW, db.data.run(initial.id)?.status)
                assertNull(db.data.healthConnectCheckpoint("Vo2MaxRecord"))
                return@runBlocking
            }
            assertEquals(0, importer.confirm(initial.id).newRecords)
            assertEquals("SYNTHETIC-OPAQUE-NEXT", db.data.healthConnectCheckpoint("Vo2MaxRecord"))
            assertNull(db.data.healthConnectCheckpoint("MindfulnessSessionRecord"))
            assertEquals("The unavailable family stays resumable after the complete families commit",
                HealthImportStatus.REVIEW, db.data.run(initial.id)?.status)
            assertTrue(requireNotNull(db.data.run(initial.id)).partial)
            assertTrue(db.data.current(Instant.parse("2026-10-09T00:00:00Z"), Instant.parse("2026-11-08T00:00:00Z")).records.isEmpty())
            val projected = healthSyncResultFacts(db.data, Snapshot(), facts)
            val result = HealthSync.result(projected)
            val missing = requireNotNull(projected.result).families.single { it.key == "health_connect:MindfulnessSessionRecord" }
            assertEquals("Pas à jour", result.titleFr)
            assertEquals(SyncResultState.LATE, result.state)
            assertEquals(SyncTone.PROBLEM, result.tone)
            assertEquals(SyncAction.READ_NOW,result.action)
            assertEquals("non disponible sur ce téléphone", missing.reasonFr)
            assertEquals("non disponible sur ce téléphone", result.families.single { it.first.key == missing.key }.second)
            assertTrue(result.synchronizationFr.contains(requireNotNull(missing.reasonFr)))
            assertTrue(result.cardLines.single().contains(requireNotNull(missing.reasonFr)))
            assertTrue(result.families.none { (_, label) -> label.startsWith("✓") })
            assertNull(projected.result?.synchronizedAt)
            assertNull(projected.lastSuccess)
            assertFalse(projected.autoEnabled)
            assertNull(db.data.setting("hc_auto_choice"))
            assertNull(db.data.setting("hc_auto_last"))
        } finally { db.helper.close() }
    }

    @Test fun aFamilyPermissionRefusalDoesNotPreventOtherFamiliesFromBeingRead() = isolatedFamilyFailure("permission")
    @Test fun aFamilyReservationFailureDoesNotPreventOtherFamiliesFromBeingRead() = isolatedFamilyFailure("reserve")
    @Test fun aFamilySnapshotFailureDoesNotPreventOtherFamiliesFromBeingRead() = isolatedFamilyFailure("snapshot")
    @Test fun aFamilyChangesFailureDoesNotPreventOtherFamiliesFromBeingRead() = isolatedFamilyFailure("changes")
    @Test fun anInvalidSourcePageDoesNotPreventOtherFamiliesFromBeingRead() = isolatedFamilyFailure("page")
    @Test fun anUnavailableFamilyIsDistinctFromAMissingPermissionAndDoesNotBlockOtherFamilies() = isolatedFamilyFailure("unavailable")
    @Test fun aTransientUnavailableSourceStillNeedsAttention() = isolatedFamilyFailure("transient")
    @Test fun retryingAnUnreservedFamilyDoesNotReadSuccessfulFamiliesAgain() = isolatedFamilyFailure("reserve", retry = true)
    @Test fun retryingARefusedFamilyDoesNotReadSuccessfulFamiliesAgain() = isolatedFamilyFailure("permission", retry = true)
    @Test fun localAppendFailureStopsEveryFamilyWithoutPublishingOrAdvancingAnyCursor() = globalFailure("append")
    @Test fun localQuotaFailureStopsEveryFamilyWithoutBeingClassifiedAsASourceFailure() = globalFailure("quota")
    @Test fun cancellationStopsEveryFamilyWithoutBeingClassifiedAsASourceFailure() = globalFailure("cancel")
    @Test fun anOwnershipMismatchStopsEveryFamilyWithoutBeingClassifiedAsASourceFailure() = globalFailure("owner")

    @Test fun unavailableProviderFeaturesRemainDistinctFromMissingPermissionsEvenWhenEveryReadPermissionIsGranted() = runBlocking {
        val types = listOf("SkinTemperatureRecord", "MindfulnessSessionRecord")
        val granted = types.map(AndroidHealthConnectArchiveTransport::permission).toMutableSet()
        var available = false
        val permissions = object : PermissionController {
            override suspend fun getGrantedPermissions() = granted.toSet()
            override suspend fun revokeAllPermissions() { granted.clear() }
        }
        val features = object : HealthConnectFeatures {
            override fun getFeatureStatus(feature: Int) = if (available) HealthConnectFeatures.FEATURE_STATUS_AVAILABLE else HealthConnectFeatures.FEATURE_STATUS_UNAVAILABLE
        }
        val client = Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader, arrayOf(HealthConnectClient::class.java)) { proxy, method, args ->
            when (method.name) {
                "getPermissionController" -> permissions
                "getFeatures" -> features
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "SyntheticFeatureClient"
                else -> error("No provider read expected: ${method.name}")
            }
        } as HealthConnectClient
        val transport = AndroidHealthConnectArchiveTransport(client)
        for (type in types) {
            val refused = assertThrows(HealthImportFailure::class.java) { runBlocking { transport.allowed(type) } }
            assertEquals(HealthTaskResult.UNAVAILABLE, refused.fault.result)
            assertEquals(HealthFailureReason.SDK_UNSUPPORTED_OPERATION, refused.fault.reason)
        }
        available = true
        for (type in types) assertTrue(transport.allowed(type))
        granted.clear()
        for (type in types) assertFalse(transport.allowed(type))
    }

    private fun globalFailure(stage: String) = runBlocking {
        val db = SyntheticHealthDatabase()
        val transport = Fake(listOf(raw()))
        try {
            val importer = HealthConnectDataImport(db.data, transport)
            val run = importer.begin(choice().copy(types = listOf("DistanceRecord", "WeightRecord")))
            when (stage) {
                "append" -> db.helper.writableDatabase.execSQL("CREATE TRIGGER SYNTHETIC_fail BEFORE INSERT ON chunks BEGIN SELECT RAISE(ABORT,'SYNTHETIC PRIVATE PAYLOAD'); END")
                "quota" -> db.data.setting("raw_bytes", HealthDataStore.MAX_BYTES.toString())
                "cancel" -> transport.readFailure = CancellationException("SYNTHETIC_CANCEL")
                "owner" -> transport.wrongOwner = true
            }
            if (stage == "cancel") assertThrows(CancellationException::class.java) { runBlocking { importer.collect(run.id) } }
            else {
                val failure = assertThrows(HealthImportFailure::class.java) { runBlocking { importer.collect(run.id) } }
                assertTrue(failure.fault.stopImport)
                assertEquals(HealthTaskResult.LOCAL_ERROR, failure.fault.result)
            }
            val stopped = requireNotNull(db.data.run(run.id))
            assertEquals(HealthImportStatus.PAUSED, stopped.status)
            assertEquals(0, stopped.pages)
            assertEquals(1, transport.calls.count { it == "snapshot" })
            assertTrue(stopped.tasks.all { it.cursor == null })
            assertTrue(db.data.current(t, t.plusSeconds(3600)).records.isEmpty())
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertNull(db.data.healthConnectCheckpoint("WeightRecord"))
            assertEquals(if (stage == "quota") HealthDataStore.MAX_BYTES.toString() else "0", db.data.setting("raw_bytes"))
            for (table in listOf("pages", "chunks", "pending_keys")) db.helper.writableDatabase.query("SELECT COUNT(*) FROM $table").use {
                assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0))
            }
        } finally { db.helper.close() }
    }

    @Test fun partialConfirmationStillRefusesAChangedCheckpointAtomically() = runBlocking {
        val db = SyntheticHealthDatabase()
        val transport = Fake(listOf(raw()))
        try {
            val isolated = object : HealthConnectArchiveTransport by transport {
                override suspend fun allowed(type: String) = type != "WeightRecord"
            }
            val importer = HealthConnectDataImport(db.data, isolated)
            val run = importer.begin(choice().copy(types = listOf("WeightRecord", "DistanceRecord")))
            assertTrue(importer.collect(run.id).partial)
            // A competing confirmed owner moves the real checkpoint after this preview.
            advanceCheckpoint(db.data, "DistanceRecord")
            val failure = assertThrows(IllegalStateException::class.java) { runBlocking { importer.confirm(run.id) } }
            assertEquals("HEALTH_CHANGE_CHECKPOINT_CONFLICT", failure.message)
            assertEquals("SYNTHETIC_COMPETING", db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(t, t.plusSeconds(3600)).records.isEmpty())
            assertEquals(HealthImportStatus.REVIEW, db.data.run(run.id)?.status)
        } finally { db.helper.close() }
    }

    private fun advanceCheckpoint(data: HealthDataStore, type: String) {
        val request = buildJsonObject {
            put("hcChoice", choice().copy(types = listOf(type)).json())
            putJsonObject("hcExpected") { put(type, data.healthConnectCheckpoint(type)?.let(::JsonPrimitive) ?: JsonNull) }
        }
        val changes = HealthImportTask("SYNTHETIC_CHANGES", buildJsonObject {
            put("channel", "health_connect"); put("type", type); put("mode", "changes"); put("token", "SYNTHETIC_BEFORE")
        })
        val other = data.begin(request, listOf(changes))
        val cursor = ArchiveCursor("SYNTHETIC_CHANGES", other.id, null)
        data.append(other.id, changes.id, ArchiveBatch(cursor, cursor.copy(page = 1, complete = true, token = "SYNTHETIC_COMPETING"), emptyList(), requestContext = changes.spec))
        data.confirm(other.id, true)
    }

    @Test fun retryReservationRefusesACheckpointAdvancedWhileTheProviderWasReserving() = runBlocking {
        val db = SyntheticHealthDatabase()
        val base = Fake(emptyList())
        var refusing = true
        var advanceDuringReserve = false
        val transport = object : HealthConnectArchiveTransport by base {
            override suspend fun reserve(type: String): String {
                if (type == "WeightRecord" && refusing) throw IllegalStateException("SYNTHETIC_RESERVATION_FAILURE")
                if (type == "WeightRecord" && advanceDuringReserve) advanceCheckpoint(db.data, type)
                return base.reserve(type)
            }
        }
        try {
            val importer = HealthConnectDataImport(db.data, transport)
            val initial = importer.begin(choice().copy(types = listOf("WeightRecord", "DistanceRecord")))
            val partial = importer.collect(initial.id)
            assertTrue(partial.partial)
            refusing = false; advanceDuringReserve = true
            val refusal = assertThrows(IllegalStateException::class.java) { runBlocking { importer.collect(initial.id) } }
            assertEquals("HEALTH_CHANGE_CHECKPOINT_CONFLICT", refusal.message)
            val unchanged = requireNotNull(db.data.run(initial.id))
            assertEquals(HealthImportStatus.PAUSED, unchanged.status)
            assertEquals(partial.pages, unchanged.pages)
            assertEquals(1, base.calls.count { it == "snapshot" })
            assertFalse(unchanged.tasks.any { it.spec["type"]?.jsonPrimitive?.content == "WeightRecord" && it.spec["mode"]?.jsonPrimitive?.content == "changes" })
            assertFalse("WeightRecord" in unchanged.request.getValue("hcExpected").jsonObject)
            assertEquals("SYNTHETIC_COMPETING", db.data.healthConnectCheckpoint("WeightRecord"))
            assertTrue(db.data.current(t, t.plusSeconds(3600)).records.isEmpty())
        } finally { db.helper.close() }
    }

    private fun isolatedFamilyFailure(stage: String, retry: Boolean = false) = runBlocking {
        val db = SyntheticHealthDatabase()
        val calls = mutableListOf<String>()
        val failed = "WeightRecord"
        val good = "DistanceRecord"
        var refusing = true
        val transport = object : HealthConnectArchiveTransport {
            override suspend fun allowed(type: String): Boolean {
                if (refusing && type == failed && stage in setOf("unavailable", "transient")) throw HealthImportFailure(HealthImportFault(
                    HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR, HealthImportStage.PERMISSION,
                    if (stage == "transient") HealthFailureReason.SDK_UNAVAILABLE else HealthFailureReason.SDK_UNSUPPORTED_OPERATION, HealthTaskResult.UNAVAILABLE))
                return !(refusing && type == failed && stage == "permission")
            }
            override suspend fun reserve(type: String): String {
                calls += "reserve:$type"
                if (refusing && type == failed && stage == "reserve") throw IllegalStateException("SYNTHETIC_RESERVATION_FAILURE")
                return "SYNTHETIC_RESERVED_$type"
            }
            override suspend fun snapshot(type: String, from: Instant, until: Instant, cursor: ArchiveCursor): ArchiveBatch {
                calls += "snapshot:$type"
                if (refusing && type == failed && stage == "snapshot") throw IllegalStateException("SYNTHETIC_SNAPSHOT_FAILURE")
                val records = when {
                    type == good -> listOf(raw())
                    stage == "changes" -> listOf(raw("SYNTHETIC_WEIGHT").copy(key = RecordKey("health_connect", failed, "SYNTHETIC_WEIGHT"),
                        time = MeasureTime(t.toString()), fields = buildJsonObject { putJsonObject("weight") { put("value", 70); put("unit", "kg") } }))
                    else -> emptyList()
                }
                return ArchiveBatch(cursor, cursor.copy(page = cursor.page + if (type == failed && stage == "page") 2 else 1, complete = true), records)
            }
            override suspend fun changes(type: String, token: String): HealthConnectSourceChanges {
                calls += "changes:$type"
                if (refusing && type == failed && stage == "changes") throw IllegalStateException("SYNTHETIC_CHANGES_FAILURE")
                return HealthConnectSourceChanges(emptyList(), "SYNTHETIC_NEXT_$type", false, false)
            }
        }
        try {
            val importer = HealthConnectDataImport(db.data, transport)
            // Refused family comes first: the other family's success cannot precede the failure.
            val run = importer.begin(choice().copy(types = listOf(failed, good)))
            val read = importer.collect(run.id)
            assertEquals(HealthImportStatus.REVIEW, read.status)
            assertTrue("A refused family must never appear fully synchronized", read.partial)
            assertTrue(read.tasks.filter { it.spec["type"]?.jsonPrimitive?.content == failed }.any { it.failed && it.diagnostic?.fault != null })
            if (stage in setOf("unavailable", "transient")) assertTrue(read.tasks.filter { it.spec["type"]?.jsonPrimitive?.content == failed }.all { it.result == HealthTaskResult.UNAVAILABLE })
            assertTrue(read.tasks.filter { it.spec["type"]?.jsonPrimitive?.content == good }.all { it.cursor?.complete == true && !it.failed })
            assertTrue(calls.contains("snapshot:$good"))
            assertTrue(calls.contains("changes:$good"))
            if (stage == "changes") assertEquals(2, read.records)
            assertTrue("Reading only stages data", db.data.current(t, t.plusSeconds(3600)).records.isEmpty())
            assertNull(db.data.healthConnectCheckpoint(good))
            assertNull(db.data.healthConnectCheckpoint(failed))
            if (retry) {
                refusing = false
                val recovered = importer.collect(run.id)
                assertFalse(recovered.partial)
                assertTrue(recovered.tasks.all { it.cursor?.complete == true && !it.failed })
                assertEquals(1, calls.count { it == "snapshot:$good" })
                assertEquals(1, calls.count { it == "changes:$good" })
                assertTrue(db.data.current(t, t.plusSeconds(3600)).records.isEmpty())
            }
            val report = importer.confirm(run.id)
            if (!retry && stage in setOf("changes", "transient")) {
                val facts = healthSyncResultFacts(db.data, Snapshot(), manualSyncFacts())
                val failedFamily = requireNotNull(facts.result).families.single { it.key == "health_connect:$failed" }
                assertEquals(true, failedFamily.authorized)
                assertEquals(SyncResultState.LATE, HealthSync.result(facts).state)
            }
            assertEquals(1, report.records)
            assertEquals(1, report.newRecords)
            assertEquals(listOf(raw().key), db.data.current(t, t.plusSeconds(3600)).records.map { it.raw.key })
            assertEquals("SYNTHETIC_NEXT_$good", db.data.healthConnectCheckpoint(good))
            if (retry) assertEquals("SYNTHETIC_NEXT_$failed", db.data.healthConnectCheckpoint(failed))
            else assertNull("A failed family must not advance its checkpoint", db.data.healthConnectCheckpoint(failed))
            assertEquals(!retry, requireNotNull(db.data.run(run.id)).partial)
        } finally { db.helper.close() }
    }

    @Test fun aLatePageFailureRetriesItsCursorWithoutRepeatingOtherFamiliesOrPublishingThePartialFamily() = runBlocking {
        val db = SyntheticHealthDatabase()
        val calls = mutableListOf<String>()
        var refusing = true
        val transport = object : HealthConnectArchiveTransport {
            override suspend fun allowed(type: String) = true
            override suspend fun reserve(type: String) = "SYNTHETIC_RESERVED_$type"
            override suspend fun snapshot(type: String, from: Instant, until: Instant, cursor: ArchiveCursor): ArchiveBatch {
                calls += "$type:${cursor.page}"
                if (type == "DistanceRecord" && cursor.page == 1L && refusing) throw java.io.IOException("SYNTHETIC_LATE_PAGE_FAILURE")
                val first = type == "DistanceRecord" && cursor.page == 0L
                return ArchiveBatch(cursor, cursor.copy(page = cursor.page + 1, token = if (first) "SYNTHETIC_NEXT_PAGE" else null, complete = !first), if (first) listOf(raw()) else emptyList())
            }
            override suspend fun changes(type: String, token: String) = HealthConnectSourceChanges(emptyList(), "SYNTHETIC_NEXT_$type", false, false)
        }
        try {
            val importer = HealthConnectDataImport(db.data, transport)
            val run = importer.begin(choice().copy(types = listOf("DistanceRecord", "WeightRecord")))
            val partial = importer.collect(run.id)
            assertTrue(partial.partial)
            assertEquals(1, partial.records)
            assertTrue(partial.tasks.filter { it.spec["type"]?.jsonPrimitive?.content == "WeightRecord" }.all { it.cursor?.complete == true })
            assertEquals(0, db.data.review(run.id).newRecords)
            assertTrue(db.data.current(t, t.plusSeconds(3600)).records.isEmpty())
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            refusing = false
            val recovered = importer.collect(run.id)
            assertFalse(recovered.partial)
            assertEquals(1, recovered.records)
            assertEquals(1, calls.count { it == "DistanceRecord:0" })
            assertEquals(2, calls.count { it == "DistanceRecord:1" })
            assertEquals(1, calls.count { it == "WeightRecord:0" })
            assertEquals(1, importer.confirm(run.id).newRecords)
            assertEquals(listOf(raw().key), db.data.current(t, t.plusSeconds(3600)).records.map { it.raw.key })
            assertEquals("SYNTHETIC_NEXT_DistanceRecord", db.data.healthConnectCheckpoint("DistanceRecord"))
        } finally { db.helper.close() }
    }

    private val t=Instant.parse("2026-10-01T12:00:00Z")
    private fun raw(id: String="TEST-HC",value: Int=5000,version: Long=1)=RawHealthRecord(
        RecordKey("health_connect","DistanceRecord",id),MeasureTime(t.toString(),t.plusSeconds(1800).toString()),
        Provenance("TEST-TECHNOGYM",deviceType=12,recordingMethod=1,clientRecordId="TEST-ORIGIN-$id",clientRecordVersion=version,
            modifiedAt=t.plusSeconds(version).toString(),sdkVersion="SYNTHETIC"),t.toString(),
        buildJsonObject { putJsonObject("distance") { put("value",value);put("unit","m") } })
    private class Fake(private val records: List<RawHealthRecord>): HealthConnectArchiveTransport {
        var permitted=true;var expire=false;var failChanges=false;var revokeAfterRead=false
        var readFailure: Throwable? = null
        var wrongOwner = false
        var modifications=emptyList<HealthConnectSourceChange>();var token="TEST-TOKEN-1"
        val calls=mutableListOf<String>()
        override suspend fun allowed(type: String)=permitted
        override suspend fun reserve(type: String): String { calls.add("reserve");return "TEST-RESERVED" }
        override suspend fun snapshot(type: String,from: Instant,until: Instant,cursor: ArchiveCursor): ArchiveBatch {
            calls.add("snapshot");readFailure?.let { throw it };if(revokeAfterRead)permitted=false
            val before = if (wrongOwner) cursor.copy(generation = "SYNTHETIC_WRONG_OWNER") else cursor
            return ArchiveBatch(before,before.copy(page=before.page+1,complete=true),records)
        }
        override suspend fun changes(type: String,token: String): HealthConnectSourceChanges {
            calls.add("changes");if(failChanges)throw IllegalStateException("TEST-FAIL")
            return HealthConnectSourceChanges(modifications,this.token,false,expire)
        }
    }
    private fun choice()=HealthConnectImportChoice("2026-10-01","2026-10-02","UTC",listOf("DistanceRecord"))
    @Test fun theCompleteSupportedCatalogIsAcceptedButUnknownDuplicateAndEmptyTypesAreRejected() {
        val catalog=AndroidHealthConnectArchiveTransport.types.keys.toList()
        val complete=choice().copy(types=catalog)
        assertEquals(catalog,complete.types)
        assertThrows(IllegalArgumentException::class.java) { choice().copy(types=catalog.dropLast(1)+"SYNTHETIC_UNKNOWN_TYPE") }
        assertThrows(IllegalArgumentException::class.java) { choice().copy(types=catalog.dropLast(1)+catalog.first()) }
        assertThrows(IllegalArgumentException::class.java) { choice().copy(types=emptyList()) }
    }
    @Test fun reservePrecedesSnapshotAndConfirmationCommitsTokenWithSources()=runBlocking {
        val db=SyntheticHealthDatabase();val fake=Fake(listOf(raw()));val importer=HealthConnectDataImport(db.data,fake)
        val run=importer.begin(choice());val read=importer.collect(run.id)
        assertEquals(listOf("reserve","snapshot","changes"),fake.calls)
        assertEquals(HealthImportStatus.REVIEW,read.status)
        assertTrue(db.data.current(t,t.plusSeconds(3600)).records.isEmpty())
        assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
        val report=importer.confirm(run.id);assertEquals(1,report.newRecords)
        assertEquals("TEST-TOKEN-1",db.data.healthConnectCheckpoint("DistanceRecord"))
        db.reopen();assertEquals(raw().fields,db.data.current(t,t.plusSeconds(3600)).records.single().raw.fields)
        assertEquals(1,db.data.review(run.id).newRecords);db.helper.close()
    }
    private fun boundaryClient(reads: java.util.concurrent.atomic.AtomicInteger,
        response: (ReadRecordsRequest<*>) -> ReadRecordsResponse<Record>): HealthConnectClient {
        val permissions=object:PermissionController {
            override suspend fun getGrantedPermissions()=AndroidHealthConnectArchiveTransport.types.keys
                .map(AndroidHealthConnectArchiveTransport::permission).toSet()+
                androidx.health.connect.client.permission.HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
            override suspend fun revokeAllPermissions()=error("Fixture never revokes a permission")
        }
        return Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,
            arrayOf(HealthConnectClient::class.java)) { proxy,method,args->when(method.name) {
            "getPermissionController"->permissions
            "getChangesToken"->"SYNTHETIC-boundary-token"
            "readRecords"->{reads.incrementAndGet();response(args!!.first() as ReadRecordsRequest<*>)}
            "equals"->proxy===args?.firstOrNull()
            "hashCode"->System.identityHashCode(proxy)
            "toString"->"SYNTHETIC-boundary-client"
            else->error("Unexpected fixture SDK operation")
        }} as HealthConnectClient
    }

    @Test fun aRejectedSnapshotCursorIsClassifiedBeforeAnySdkCall()=runBlocking {
        val reads=java.util.concurrent.atomic.AtomicInteger()
        val client=boundaryClient(reads) {error("Cursor rejection must precede SDK access")}
        val reader=HealthConnectArchiveReader(client,androidx.health.connect.client.records.DistanceRecord::class,
            t,t.plusSeconds(3600)) {t.plusSeconds(7200)}
        for(cursor in listOf(ArchiveCursor("SYNTHETIC-stale-stream","SYNTHETIC",null),
            ArchiveCursor(reader.stream,"SYNTHETIC",null,complete=true))) {
            val failure=assertThrows(HealthImportFailure::class.java) {runBlocking {reader.page(cursor)}}
            assertEquals(HealthImportStage.PAGE_VALIDATION,failure.fault.stage)
            assertEquals(HealthFailureReason.ASSOCIATION_MISMATCH,failure.fault.reason)
            assertEquals(HealthExceptionClass.ILLEGAL_ARGUMENT,failure.fault.exceptionClass)
            assertNull(failure.cause)
        }
        assertEquals(0,reads.get())
    }

    @Test fun invalidSnapshotBoundsAreClassifiedAsRequestConstructionBeforeSdkAccess()=runBlocking {
        val reads=java.util.concurrent.atomic.AtomicInteger()
        val transport=AndroidHealthConnectArchiveTransport(boundaryClient(reads) {
            error("Invalid request must never reach SDK")
        }) {t.plusSeconds(7200)}
        val failure=assertThrows(HealthImportFailure::class.java) {runBlocking {
            transport.snapshot("DistanceRecord",t,t,ArchiveCursor("SYNTHETIC","SYNTHETIC",null))
        }}
        assertEquals(HealthImportStage.REQUEST,failure.fault.stage)
        assertEquals(HealthExceptionClass.ILLEGAL_ARGUMENT,failure.fault.exceptionClass)
        assertEquals(0,reads.get())
    }

    @Test fun sdkSnapshotRejectionPreservesOnlyItsClosedPhaseAndExceptionClass()=runBlocking {
        val reads=java.util.concurrent.atomic.AtomicInteger()
        val marker="SYNTHETIC_PRIVATE_BOUNDARY_MESSAGE_93642"
        val client=boundaryClient(reads) {request->
            assertEquals(250,request.pageSize)
            throw IllegalArgumentException(marker)
        }
        val reader=HealthConnectArchiveReader(client,androidx.health.connect.client.records.DistanceRecord::class,
            t,t.plusSeconds(3600)) {t.plusSeconds(7200)}
        val failure=assertThrows(HealthImportFailure::class.java) {runBlocking {
            reader.page(ArchiveCursor(reader.stream,"SYNTHETIC",null))
        }}
        assertEquals(HealthImportStage.SDK_READ,failure.fault.stage)
        assertEquals(HealthExceptionClass.ILLEGAL_ARGUMENT,failure.fault.exceptionClass)
        assertEquals(1,reads.get())
        assertNull(failure.cause)
        assertFalse(failure.toString().contains(marker))
        assertFalse(Json.encodeToString(HealthImportFault.serializer(),failure.fault).contains(marker))
    }

    @Test fun actualMappingRejectionsKeepTheirPhaseAcrossStorageAndClosedLogging()=runBlocking {
        val reads=java.util.concurrent.atomic.AtomicInteger()
        val metadata=androidx.health.connect.client.records.metadata.Metadata.manualEntry()
        // The SDK accepts these unsaved synthetic models; the archive correctly rejects
        // their absent provider IDs. This tests attribution, not a claimed S25 root cause.
        val records=listOf<Record>(
            androidx.health.connect.client.records.DistanceRecord(t,null,t.plusSeconds(60),null,
                androidx.health.connect.client.units.Length.meters(1.0),metadata),
            androidx.health.connect.client.records.StepsRecord(t,null,t.plusSeconds(60),null,1L,metadata),
            androidx.health.connect.client.records.ActiveCaloriesBurnedRecord(t,null,t.plusSeconds(60),null,
                androidx.health.connect.client.units.Energy.kilocalories(1.0),metadata))
        val byType=records.associateBy {it::class}
        val client=boundaryClient(reads) {request->
            ReadRecordsResponse(listOf(requireNotNull(byType[request.recordType])),null)
        }
        val db=SyntheticHealthDatabase()
        org.robolectric.shadows.ShadowLog.clear()
        try {
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(client) {t.plusSeconds(7200)})
            val run=importer.begin(choice().copy(types=records.map {requireNotNull(it::class.simpleName)}))
            val failed=importer.collect(run.id)
            assertTrue(failed.partial)
            assertEquals(0,failed.pages)
            assertEquals(3,reads.get())
            db.reopen()
            val faults=requireNotNull(db.data.run(run.id)).tasks.mapNotNull {it.diagnostic?.fault}
            assertTrue(faults.isNotEmpty())
            assertTrue(faults.all {it.stage==HealthImportStage.MAPPING &&
                it.exceptionClass==HealthExceptionClass.ILLEGAL_ARGUMENT})
            val logs=org.robolectric.shadows.ShadowLog.getLogsForTag("HealthConnectImport")
            assertTrue(logs.isNotEmpty())
            assertTrue(logs.all {it.msg.contains("stage=MAPPING") &&
                it.msg.contains("exception=java.lang.IllegalArgumentException") && it.throwable==null})
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertEquals(0,db.data.review(run.id).newRecords)
        } finally {db.helper.close()}
    }

    @Test fun committingTheReadableFamilyKeepsTheFailedFamilyResumableWithoutRecommittingKnownPages()=runBlocking {
        val db=SyntheticHealthDatabase()
        var failing=true
        val calls=mutableListOf<String>()
        val weight=raw().copy(key=raw().key.copy(type="WeightRecord",externalId="SYNTHETIC-good-weight"),
            fields=buildJsonObject {putJsonObject("weight") {put("value",70);put("unit","kg")}})
        val transport=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)="SYNTHETIC-reserved-$type"
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                calls+=type
                if(type=="DistanceRecord" && failing)throw java.io.IOException("SYNTHETIC transient failure")
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),
                    listOf(if(type=="WeightRecord")weight else raw()))
            }
        }
        try {
            var importer=HealthConnectDataImport(db.data,transport)
            val run=importer.begin(choice().copy(types=listOf("WeightRecord","DistanceRecord")))
            assertTrue(importer.collect(run.id).partial)
            val first=importer.confirm(run.id)
            assertEquals(1,first.newRecords)
            assertEquals(listOf(weight.key),db.data.current(t,t.plusSeconds(3600)).records.map {it.raw.key})
            assertEquals("A successful family cannot retire the failed family's durable cursor",
                HealthImportStatus.REVIEW,db.data.run(run.id)!!.status)
            db.reopen();failing=false
            importer=HealthConnectDataImport(db.data,transport)
            assertFalse(importer.collect(run.id).partial)
            val final=importer.confirm(run.id)
            assertEquals(2,final.newRecords)
            assertEquals(2,final.records)
            assertEquals(1,calls.count {it=="WeightRecord"})
            assertEquals(2,calls.count {it=="DistanceRecord"})
            assertEquals(HealthImportStatus.CONFIRMED,db.data.run(run.id)!!.status)
            assertEquals(setOf(weight.key,raw().key),db.data.current(t,t.plusSeconds(3600)).records.map {it.raw.key}.toSet())
        } finally {db.helper.close()}
    }

    @Test fun eightYearsKeepHighVolumeFamiliesInShortResumableWindowsWithoutExceedingRunMetadata()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val shortTypes=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
            val selection=HealthConnectImportChoice("2018-11-08","2026-11-09","UTC",
                AndroidHealthConnectArchiveTransport.types.keys.sorted())
            val calls=mutableMapOf<String,MutableList<Pair<Instant,Instant>>>()
            var continued=false
            val transport=object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String)=true
                override suspend fun reserve(type:String)="SYNTHETIC-reserved-$type"
                override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(
                    emptyList(),"SYNTHETIC-next-$type",false,false)
                override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                    if(type in shortTypes) require(java.time.Duration.between(from,until)<=java.time.Duration.ofDays(30)) {
                        "SYNTHETIC provider refuses this long temporal request"
                    }
                    calls.getOrPut(type) {mutableListOf()}.add(from to until)
                    val twoPages=type=="StepsRecord" && from==selection.bounds().first
                    val after=if(twoPages && cursor.token==null)cursor.copy(token="SYNTHETIC-page-2",page=cursor.page+1)
                        else cursor.copy(token=null,page=cursor.page+1,complete=true)
                    if(twoPages && cursor.token!=null) {
                        assertEquals("SYNTHETIC-page-2",cursor.token);assertEquals(1L,cursor.page);continued=true
                    }
                    return ArchiveBatch(cursor,after,emptyList())
                }
            }
            val importer=HealthConnectDataImport(db.data,transport)
            val started=importer.begin(selection)
            val finished=importer.collect(started.id)
            assertTrue("Every family must finish; a long request must not become a partial import",finished.tasks.all {it.settled && !it.failed})
            assertTrue(continued)
            assertEquals(selection.types.toSet(),calls.keys)
            shortTypes.forEach {type->
                val windows=calls.getValue(type).distinct()
                assertEquals(selection.bounds().first,windows.first().first)
                assertEquals(selection.bounds().second,windows.last().second)
                windows.zipWithNext().forEach {(left,right)->assertEquals(left.second,right.first)}
            }
            // The other 37 families retain the compact long-history path.
            (selection.types-shortTypes).forEach {type->assertEquals(listOf(selection.bounds()),calls.getValue(type))}
            importer.confirm(started.id)
            db.reopen()
            assertEquals(HealthImportStatus.CONFIRMED,db.data.run(started.id)!!.status)
            assertEquals(finished.pages,db.data.run(started.id)!!.pages)
        } finally {db.helper.close()}
    }

    @Test fun legacyLongHighVolumeWindowsSplitOnlyBeforeTheirFirstPageAndNeverMergeAgain()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val selection=HealthConnectImportChoice("2018-11-08","2026-11-09","UTC",
                AndroidHealthConnectArchiveTransport.types.keys.sorted())
            val (from,until)=selection.bounds()
            fun snapshot(type:String,id:String,a:Instant,b:Instant)=HealthImportTask(id,buildJsonObject {
                put("channel","health_connect");put("type",type);put("mode","snapshot")
                put("from",a.toString());put("until",b.toString())
            })
            val firstEnd=from.plus(java.time.Duration.ofDays(28))
            val tasks=selection.types.flatMap {type->
                val snapshots=if(type=="StepsRecord")listOf(snapshot(type,"hc.$type.0",from,firstEnd),snapshot(type,"hc.$type.1",firstEnd,until))
                    else listOf(snapshot(type,"hc.$type.0",from,until))
                snapshots+HealthImportTask("hc.$type.changes",buildJsonObject {
                    put("channel","health_connect");put("type",type);put("mode","changes");put("token","SYNTHETIC-reserved-$type")
                })
            }
            val request=buildJsonObject {
                put("hcChoice",selection.json());putJsonObject("hcExpected") {selection.types.forEach {put(it,JsonNull)}}
            }
            val initial=db.data.begin(request,tasks,source=HealthImportSource.HEALTH_CONNECT)
            // One normal short cursor and one old long cursor have already been issued:
            // neither can be moved to a query with different bounds.
            listOf("StepsRecord","ActiveCaloriesBurnedRecord").forEach {type->
                val task=initial.tasks.first {it.spec["type"]?.jsonPrimitive?.content==type}
                val a=Instant.parse(task.spec.getValue("from").jsonPrimitive.content)
                val b=Instant.parse(task.spec.getValue("until").jsonPrimitive.content)
                val before=ArchiveCursor(AndroidHealthConnectArchiveTransport.snapshotStream(type,a,b),initial.id,null)
                db.data.append(initial.id,task.id,ArchiveBatch(before,before.copy(token="SYNTHETIC-retained-$type",page=1),emptyList(),requestContext=task.spec))
            }
            val owner=buildJsonObject {put("token","a".repeat(32));put("runId",initial.id);put("phase","RUNNING")}.toString()
            db.data.setting(HealthConnectDurableImport.SETTING,owner)
            val before=db.data.run(initial.id)!!
            val protected=before.tasks.filter {it.cursor!=null || it.spec["mode"]?.jsonPrimitive?.content=="changes"}
            val pages=(0 until before.pages).map {db.data.pendingPage(initial.id,it)}
            val reduced=HealthConnectDataImport(db.data,Fake(emptyList())).compactLegacyPending(initial.id,owner)
            protected.forEach {task->assertEquals(task,reduced.tasks.single {it.id==task.id})}
            val untouched=reduced.tasks.filter {it.cursor==null && it.spec["type"]?.jsonPrimitive?.content in setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord") && it.spec["mode"]?.jsonPrimitive?.content=="snapshot"}
            assertTrue(untouched.isNotEmpty())
            assertTrue("Unread high-volume windows must be split, not coalesced",untouched.all {
                java.time.Duration.between(Instant.parse(it.spec.getValue("from").jsonPrimitive.content),Instant.parse(it.spec.getValue("until").jsonPrimitive.content))<=java.time.Duration.ofDays(28)
            })
            assertEquals(before.pages,reduced.pages);assertEquals(before.request,reduced.request)
            assertEquals(pages,(0 until reduced.pages).map {db.data.pendingPage(initial.id,it)})
            assertEquals(reduced,db.data.compactUnstartedHealthConnectSnapshots(initial.id,owner))
            db.reopen();assertEquals(reduced,db.data.run(initial.id))
        } finally {db.helper.close()}
    }

    @Test fun eightYearsAcrossFortyFamiliesKeepCompletedEmptyTaskMetadataPersistable()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val selection=HealthConnectImportChoice("2018-11-08","2026-11-09","UTC",
                AndroidHealthConnectArchiveTransport.types.keys.toList())
            val started=HealthConnectDataImport(db.data,Fake(emptyList())).begin(selection)
            assertTrue(started.tasks.size<=50_000)
            // Exercise the actual metadata save guard without executing thousands of empty
            // pages. The synthetic complete envelope is rolled back, never published.
            val completed=started.copy(status=HealthImportStatus.REVIEW,pages=started.tasks.size,
                tasks=started.tasks.map {task->
                    val type=task.spec.getValue("type").jsonPrimitive.content
                    val snapshot=task.spec.getValue("mode").jsonPrimitive.content=="snapshot"
                    val stream=if(snapshot)AndroidHealthConnectArchiveTransport.snapshotStream(type,
                        Instant.parse(task.spec.getValue("from").jsonPrimitive.content),
                        Instant.parse(task.spec.getValue("until").jsonPrimitive.content)) else "hc.changes.$type"
                    task.copy(cursor=ArchiveCursor(stream,started.id,
                        if(snapshot)null else "SYNTHETIC-next-$type",page=1,complete=true),
                        result=HealthTaskResult.EMPTY,records=0,deletions=0)
                })
            val save=HealthDataStore::class.java.getDeclaredMethod("save",HealthImportRun::class.java)
                .apply {isAccessible=true}
            val sql=db.helper.writableDatabase
            sql.beginTransaction()
            try {
                try {save.invoke(db.data,completed)}
                catch(error:java.lang.reflect.InvocationTargetException) {throw error.targetException}
            } finally {sql.endTransaction()}
            assertEquals(0,db.data.run(started.id)!!.pages)
            assertTrue(db.data.current(Instant.parse("2018-11-08T00:00:00Z"),Instant.parse("2026-11-09T00:00:00Z")).records.isEmpty())
        } finally {db.helper.close()}
        val year=SyntheticHealthDatabase()
        try {
            val selection=HealthConnectImportChoice("2025-11-08","2026-11-08","UTC",
                AndroidHealthConnectArchiveTransport.types.keys.toList())
            val run=HealthConnectDataImport(year.data,Fake(emptyList())).begin(selection)
            val snapshots=run.tasks.filter {it.spec["mode"]?.jsonPrimitive?.content=="snapshot"}
            assertTrue(snapshots.isNotEmpty())
            snapshots.groupBy {it.spec.getValue("type").jsonPrimitive.content}.forEach { (_,tasks)->
                assertEquals(selection.bounds().first,Instant.parse(tasks.first().spec.getValue("from").jsonPrimitive.content))
                assertEquals(selection.bounds().second,Instant.parse(tasks.last().spec.getValue("until").jsonPrimitive.content))
                assertTrue(tasks.all {task->
                    val from=Instant.parse(task.spec.getValue("from").jsonPrimitive.content)
                    val until=Instant.parse(task.spec.getValue("until").jsonPrimitive.content)
                    java.time.Duration.between(from,until)<=java.time.Duration.ofDays(28)
                })
            }
        } finally {year.helper.close()}
    }

    @Test fun sourceExceptionClassSurvivesReopenWithoutItsPrivateMessageOrCause()=runBlocking {
        val db=SyntheticHealthDatabase()
        val marker="SYNTHETIC_PRIVATE_SDK_MESSAGE_73451"
        val fake=Fake(emptyList()).apply {readFailure=IllegalArgumentException(marker)}
        try {
            val importer=HealthConnectDataImport(db.data,fake)
            val initial=importer.begin(choice())
            val failed=importer.collect(initial.id)
            assertEquals(0,failed.pages)
            assertEquals(HealthImportStatus.REVIEW,failed.status)
            db.reopen()
            val stored=requireNotNull(db.data.run(initial.id))
            val faults=stored.tasks.mapNotNull {it.diagnostic?.fault}
            assertTrue(faults.isNotEmpty())
            assertTrue(faults.all {it.code==HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR &&
                it.stage==HealthImportStage.SDK_READ && it.exceptionClass==HealthExceptionClass.ILLEGAL_ARGUMENT})
            assertFalse(Json.encodeToString(HealthImportRun.serializer(),stored).contains(marker))
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
        } finally {db.helper.close()}
    }
    @Test fun interruptedImportReopensAndResumesAtChangesWithoutRepeatingSnapshot()=runBlocking {
        val db=SyntheticHealthDatabase();val fake=Fake(listOf(raw()));fake.failChanges=true
        val importer=HealthConnectDataImport(db.data,fake);val run=importer.begin(choice())
        assertTrue(importer.collect(run.id).partial)
        assertEquals(HealthImportStatus.REVIEW,db.data.run(run.id)!!.status);db.reopen();fake.failChanges=false
        val resumed=HealthConnectDataImport(db.data,fake);resumed.collect(run.id);resumed.confirm(run.id)
        assertEquals(1,fake.calls.count { it=="snapshot" });assertEquals(1,db.data.current(t,t.plusSeconds(3600)).records.size)
        db.helper.close()
    }
    @Test fun tenRepeatedImportsKeepOneLogicalHeadAndSourceRevision()=runBlocking {
        val db=SyntheticHealthDatabase();val fake=Fake(listOf(raw()));val importer=HealthConnectDataImport(db.data,fake)
        repeat(10) { val run=importer.begin(choice());importer.collect(run.id);importer.confirm(run.id) }
        assertEquals(1,db.data.current(t,t.plusSeconds(3600)).records.size);assertEquals(1,db.data.history(raw().key).size)
        assertTrue(db.data.pendingRuns().isEmpty());db.helper.close()
    }
    @Test fun deletionWithoutSourceTimestampIsAppliedOnlyThroughConfirmedTokenChain()=runBlocking {
        val db=SyntheticHealthDatabase();val fake=Fake(listOf(raw()));val importer=HealthConnectDataImport(db.data,fake)
        val first=importer.begin(choice());importer.collect(first.id);importer.confirm(first.id)
        fake.modifications=listOf(HealthConnectSourceChange(deletion=RawDeletion(raw().key,t.plusSeconds(200).toString())))
        fake.token="TEST-TOKEN-2"
        val second=importer.begin(choice());importer.collect(second.id)
        assertEquals(1,db.data.current(t,t.plusSeconds(3600)).records.size)
        assertEquals(1,importer.confirm(second.id).deletions);assertTrue(db.data.current(t,t.plusSeconds(3600)).records.isEmpty())
        assertEquals(1,db.data.history(raw().key).size)
        val page=db.data.pendingPage(second.id,1);assertNull(page.deletions.single().sourceDeletedAt)
        fake.modifications=emptyList();val third=importer.begin(choice());importer.collect(third.id);importer.confirm(third.id)
        assertTrue(db.data.current(t,t.plusSeconds(3600)).records.isEmpty()) // snapshot cannot resurrect deletion
        db.helper.close()
    }
    @Test fun repeatedIdChangesAreOrderedAtomicallyAndNewerUpsertCanFollowDeletion()=runBlocking {
        val db=SyntheticHealthDatabase();val fake=Fake(listOf(raw()));val importer=HealthConnectDataImport(db.data,fake)
        fake.modifications=listOf(HealthConnectSourceChange(deletion=RawDeletion(raw().key,t.plusSeconds(2).toString())),
            HealthConnectSourceChange(record=raw(value=5020,version=3)))
        val run=importer.begin(choice());val read=importer.collect(run.id)
        assertEquals(3,read.pages);assertEquals(1,importer.confirm(run.id).deletions)
        assertEquals(raw(value=5020,version=3).fields,db.data.current(t,t.plusSeconds(3600)).records.single().raw.fields)
        assertEquals(2,db.data.history(raw().key).size);db.helper.close()
    }
    @Test fun revokedPermissionDoesNotPersistItsResponseOrAdvanceToken()=runBlocking {
        val db=SyntheticHealthDatabase();val fake=Fake(listOf(raw()));val importer=HealthConnectDataImport(db.data,fake)
        val run=importer.begin(choice());fake.revokeAfterRead=true
        assertTrue(importer.collect(run.id).partial)
        assertEquals(0,db.data.run(run.id)!!.pages);assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
        assertTrue(db.data.current(t,t.plusSeconds(3600)).records.isEmpty());db.helper.close()
    }
    @Test fun expiredTokenIsExplicitAndRebootstrapNeverDeletesMissingData()=runBlocking {
        val db=SyntheticHealthDatabase();val fake=Fake(listOf(raw()));val importer=HealthConnectDataImport(db.data,fake)
        val first=importer.begin(choice());importer.collect(first.id);importer.confirm(first.id)
        fake.expire=true;val expired=importer.begin(choice())
        assertTrue(importer.collect(expired.id).partial)
        assertTrue("CHANGE_TOKEN_EXPIRED" in db.data.run(expired.id)!!.errorCodes)
        db.data.cancel(expired.id,true);fake.expire=false
        val rebootstrap=importer.begin(choice(),true);importer.collect(rebootstrap.id);importer.confirm(rebootstrap.id)
        assertTrue(rebootstrap.request.getValue("historyGapAcknowledged").jsonPrimitive.boolean)
        assertEquals(1,db.data.current(t,t.plusSeconds(3600)).records.size);db.helper.close()
    }
    @Test fun atomicGroupRollsBackFirstPageIfLaterPageIsInvalid() {
        val db=SyntheticHealthDatabase();val spec=buildJsonObject {};val run=db.data.begin(spec,listOf(HealthImportTask("TEST",spec)))
        val before=ArchiveCursor("TEST",run.id,null)
        val first=ArchiveBatch(before,before.copy(page=1,token="STAGED"),listOf(raw()),requestContext=spec)
        val invalid=first.copy(before=first.after,after=first.after.copy(page=3,complete=true))
        val failure=assertThrows(HealthImportFailure::class.java) { db.data.appendGroup(run.id,"TEST",listOf(first,invalid)) }
        assertEquals(HealthImportCode.HEALTH_PAGE_VALIDATION_ERROR,failure.fault.code)
        assertEquals(HealthImportStage.PAGE_VALIDATION,failure.fault.stage)
        assertEquals(0,db.data.run(run.id)!!.pages);assertEquals("0",db.data.setting("raw_bytes"));assertFalse(db.data.knowsPending(run.id,raw().key))
        db.reopen();assertEquals(0,db.data.run(run.id)!!.pages);db.helper.close()
    }
    @Test fun changesRespectExclusiveIntervalEdgesButKeepPointAtWindowStart()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val start=choice().bounds().first
            val end=choice().bounds().second
            fun interval(id:String,a:Instant,b:Instant)=raw(id).copy(time=MeasureTime(a.toString(),b.toString()))
            val before=interval("ENDS-AT-START",start.minusSeconds(60),start)
            val overlap=interval("OVERLAPS-START",start.minusSeconds(60),start.plusNanos(1))
            val upper=interval("STARTS-AT-END",end,end.plusSeconds(60))
            val point=raw("POINT-AT-START").copy(key=RecordKey("health_connect","WeightRecord","POINT-AT-START"),
                time=MeasureTime(start.toString()),fields=buildJsonObject {putJsonObject("weight") {put("value",70);put("unit","kg")}})
            val fake=Fake(emptyList())
            // The transport returns each type's changes, just as the provider's type-scoped token does.
            fake.modifications=listOf(before,overlap,upper).map {HealthConnectSourceChange(record=it)}
            val importer=HealthConnectDataImport(db.data,fake)
            val run=importer.begin(choice());importer.collect(run.id)
            assertFalse("an unknown interval ending at from must not enter preview",db.data.knowsPending(run.id,before.key))
            assertTrue(db.data.knowsPending(run.id,overlap.key))
            assertFalse(db.data.knowsPending(run.id,upper.key))
            importer.confirm(run.id)
            assertTrue(db.data.history(before.key).isEmpty())
            assertEquals(1,db.data.history(overlap.key).size)
            fake.modifications=listOf(HealthConnectSourceChange(record=point))
            val points=importer.begin(choice().copy(types=listOf("WeightRecord")))
            importer.collect(points.id)
            assertTrue("an instantaneous measure at from is in scope",db.data.knowsPending(points.id,point.key))
            importer.confirm(points.id)
            assertEquals(1,db.data.history(point.key).size)
            val pending=raw("PENDING")
            fun moved(record:RawHealthRecord)=record.copy(time=MeasureTime(start.minusSeconds(60).toString(),start.toString()),
                provenance=record.provenance.copy(clientRecordVersion=2,modifiedAt=t.plusSeconds(2).toString()))
            val knownMoved=moved(overlap);val pendingMoved=moved(pending)
            // The confirmed overlap is known; this snapshot establishes the other pending identity.
            val secondFake=Fake(listOf(pending)).apply {modifications=listOf(knownMoved,pendingMoved).map {HealthConnectSourceChange(record=it)}}
            val secondImporter=HealthConnectDataImport(db.data,secondFake)
            val second=secondImporter.begin(choice());secondImporter.collect(second.id)
            assertTrue(db.data.knowsPending(second.id,overlap.key))
            assertTrue(db.data.knowsPending(second.id,pending.key))
            secondImporter.confirm(second.id)
            assertEquals(knownMoved.time,db.data.history(overlap.key).first().raw.time)
            assertEquals(pendingMoved.time,db.data.history(pending.key).first().raw.time)
        } finally {db.helper.close()}
    }

}
