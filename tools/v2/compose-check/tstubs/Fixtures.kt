package com.programmesport.adaptive
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.serialization.json.*
class TestSportApplication
/** Même archive pour toutes les lectures d'un test, comme la base SQLite de test réelle. */
internal class StubHelper { fun close() {} }
internal class SyntheticHealthDatabase {
    val helper = StubHelper()
    val data = HealthDataStore()
}
internal data class StubRun(val id: String)
/** Copie des fixtures samsungTest (HealthDataStoreTest.kt), écriture en mémoire. */
internal object EpisodeFixtures {
    val t = Instant.parse("2026-10-01T00:00:00Z")
    fun record(i: Int, type: String = "HeartRateType", fields: JsonObject = buildJsonObject { put("HEART_RATE", buildJsonObject { put("unit", "bpm"); put("value", 100 + i % 30) }) }) =
        RawHealthRecord(RecordKey("samsung_direct", type, "TEST-$i"), MeasureTime(t.plusSeconds(i.toLong()).toString()),
            Provenance("test.synthetic", deviceId = "TEST-WATCH", sdkVersion = "SYNTHETIC", modifiedAt = t.toString()), t.toString(), fields)
    fun put(data: HealthDataStore, records: List<RawHealthRecord>): StubRun { data.add(records); return StubRun("run-${records.size}") }
}
fun ComposeTestRule.awaitOrDump(what: String, timeoutMillis: Long = 15_000, condition: () -> Boolean) {
    try { waitUntil(timeoutMillis) { onAllNodes(isRoot()).fetchSemanticsNodes(); condition() } }
    catch (timeout: ComposeTimeoutException) { throw AssertionError("$what : toujours faux après $timeoutMillis ms.\n" + onAllNodes(isRoot())[0].printToString().lines().filter { "Text =" in it || "Tag =" in it }.joinToString("\n"), timeout) }
}
