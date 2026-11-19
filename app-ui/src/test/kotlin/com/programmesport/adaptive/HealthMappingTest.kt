package com.programmesport.adaptive

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Mass
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class HealthMappingTest {
    private val time = Instant.parse("2020-09-14T10:00:00Z")
    private val window =
        HealthWindow(
            time.minusSeconds(3600).toEpochMilli(),
            time.plusSeconds(7200).toEpochMilli(),
            "Europe/Paris",
        )
    private val metadata = Metadata.manualEntryWithId("source-record")

    @Test
    fun sdkMeasurementsRetainValueUnitIdAndSourceTimezoneWithoutCurrentValueInvention() {
        val weight = WeightRecord(time, ZoneOffset.ofHours(2), Mass.kilograms(80.25), metadata)
        val r = HealthRecordMapping.map(weight, window, "own.app")!!
        val o = Codec.json.decodeFromString<Observation>(r.payload)
        assertEquals(80.25, o.value, 0.0)
        assertEquals("kg", o.unit)
        assertEquals("+02:00", o.zone)
        assertEquals(Origin.IMPORTED, o.source.origin)
        assertEquals("record/source-record", o.source.recordId)
        assertEquals(time.toEpochMilli(), o.at)
        assertEquals(metadata.lastModifiedTime.toEpochMilli(), o.source.at)
        val heart = RestingHeartRateRecord(time, null, 55, Metadata.manualEntryWithId("heart"))
        val variability =
            HeartRateVariabilityRmssdRecord(time, null, 42.0, Metadata.manualEntryWithId("hrv"))
        assertEquals(
            "rhr",
            Codec.json
                .decodeFromString<Observation>(
                    HealthRecordMapping.map(heart, window, "own.app")!!.payload
                )
                .metric,
        )
        assertEquals(
            "hrv",
            Codec.json
                .decodeFromString<Observation>(
                    HealthRecordMapping.map(variability, window, "own.app")!!.payload
                )
                .metric,
        )
        assertNull(
            HealthRecordMapping.map(weight, window.copy(until = time.toEpochMilli()), "own.app")
        )
        assertNull(
            HealthRecordMapping.map(
                WeightRecord(time, null, Mass.kilograms(80.0), Metadata.manualEntry()),
                window,
                "own.app",
            )
        )
    }

    @Test
    fun knownRecordCanBeCorrectedOutsideInitialWindowButFutureDataIsStillExcluded() {
        val old = WeightRecord(time.minusSeconds(86400), null, Mass.kilograms(79.0), metadata)
        assertNull(HealthRecordMapping.map(old, window, "own.app"))
        assertNotNull(HealthRecordMapping.map(old, window, "own.app", known = true))
        val future = WeightRecord(time.plusSeconds(8000), null, Mass.kilograms(79.0), metadata)
        assertNull(HealthRecordMapping.map(future, window, "own.app", known = true))
    }

    @Test
    fun changeCreatedDuringTheReadIsKeptWithoutAcceptingFutureSourceData() {
        val arrivedAt = Instant.ofEpochMilli(window.until).plusSeconds(10)
        val arrived = WeightRecord(arrivedAt, null, Mass.kilograms(80.0), metadata)
        assertNull(HealthRecordMapping.map(arrived, window, "own.app"))
        assertNotNull(
            HealthRecordMapping.mapChange(
                arrived,
                window,
                "own.app",
                false,
                arrivedAt.plusSeconds(1).toEpochMilli(),
            )
        )
        assertNull(
            HealthRecordMapping.mapChange(
                arrived,
                window,
                "own.app",
                false,
                arrivedAt.minusSeconds(1).toEpochMilli(),
            )
        )
    }

    @Test
    fun sdkSessionsUseElapsedTimeKeepUnknownsAndExcludeUnfinishedOrSelfRecords() {
        fun record(
            type: Int = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            end: Instant = time.plusSeconds(1200),
        ) = ExerciseSessionRecord(time, null, end, null, metadata, type)
        val r = HealthRecordMapping.map(record(), window, "own.app")!!
        val a = Codec.json.decodeFromString<Activity>(r.payload)
        assertEquals("run", a.sport)
        assertEquals(1200L, a.duration)
        assertNull(a.rpe)
        assertNull(a.distanceM)
        assertTrue(a.sets.isEmpty())
        assertTrue(a.notes!!.contains("pauses comprises"))
        assertEquals("Europe/Paris", a.zone)
        val unknown =
            HealthRecordMapping.map(
                record(ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT),
                window,
                "own.app",
            )!!
        assertEquals("other", Codec.json.decodeFromString<Activity>(unknown.payload).sport)
        assertNull(HealthRecordMapping.map(record(end = time.plusSeconds(7201)), window, "own.app"))
        // Synthetic metadata has an empty origin; using it as the own origin must also be excluded.
        assertNull(HealthRecordMapping.map(record(), window, ""))
    }

    @Test
    fun manifestDeclaresArchiveReadFamiliesAndSeparateHistoryBackgroundCapabilities() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info =
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_PERMISSIONS,
            )
        val health =
            info.requestedPermissions
                .orEmpty()
                .filter { it.startsWith("android.permission.health.") }
                .toSet()
        assertEquals(
            com.programmesport.healtharchive.AndroidHealthConnectArchiveTransport.types.keys.map(com.programmesport.healtharchive.AndroidHealthConnectArchiveTransport::permission).toSet() +
                androidx.health.connect.client.permission.HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND +
                androidx.health.connect.client.permission.HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY,
            health,
        )
        assertEquals(31, health.size) // sport-only Health (owner decision): 29 metric READ permissions + history + optional background.
        assertEquals(setOf("android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION"),
            info.requestedPermissions.orEmpty().filter { it.startsWith("android.permission.ACCESS_") && it.endsWith("_LOCATION") }.toSet())
        assertFalse(info.requestedPermissions.orEmpty().contains("android.permission.ACCESS_WIFI_STATE"))
        assertFalse(
            info.requestedPermissions.orEmpty().any {
                it.contains("EXACT_ALARM") ||
                    it.contains("WRITE_")
            }
        )
        // Services explicitement autorisés : séance et enregistrement Outdoor démarrés depuis l'interface.
        // Aucun accès permanent à la localisation ni service de capteurs Santé.
        assertEquals(setOf("android.permission.FOREGROUND_SERVICE", "android.permission.FOREGROUND_SERVICE_SPECIAL_USE", "android.permission.FOREGROUND_SERVICE_LOCATION"),
            info.requestedPermissions.orEmpty().filter { it.contains("FOREGROUND_SERVICE") }.toSet())
        assertFalse(info.requestedPermissions.orEmpty().contains("android.permission.ACCESS_BACKGROUND_LOCATION"))
        val outdoor = context.packageManager.getServiceInfo(android.content.ComponentName(context, OutdoorRecordingService::class.java), 0)
        assertFalse(outdoor.exported)
        assertEquals(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION, outdoor.foregroundServiceType)
        // Tour de l'Assistant en cours (validé le 19/11) : privé, service court uniquement, aucune permission en plus.
        val turn = context.packageManager.getServiceInfo(android.content.ComponentName(context, AssistantTurnService::class.java), 0)
        assertFalse(turn.exported)
        assertEquals(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE, turn.foregroundServiceType)
        val rationale =
            Intent(Intent.ACTION_VIEW_PERMISSION_USAGE)
                .addCategory("android.intent.category.HEALTH_PERMISSIONS")
                .setPackage(context.packageName)
        val resolved = context.packageManager.resolveActivity(rationale, 0)!!.activityInfo
        assertEquals("android.permission.START_VIEW_PERMISSION_USAGE", resolved.permission)
        assertEquals(HealthPrivacyActivity::class.java.name, resolved.targetActivity)
    }
}
