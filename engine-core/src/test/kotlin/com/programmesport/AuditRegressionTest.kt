package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class AuditRegressionTest {
    private val pack = ContentPack.load()
    private val now = 1_789_646_400_000L
    private val day = 86_400_000L

    private fun entry(s: Session) =
        Entry("event-${s.id}", s.id, "session", now, now, "UTC", Codec.json.encodeToString(s))

    @Test
    fun aBackupCannotRestoreTwoSimultaneousLiveSessions() {
        val first = SessionReducer.start("first", pack.templates.first(), now)
        val second = first.copy(id = "second")
        val text =
            Codec.json.encodeToString(Backup(Versions.DB, now, listOf(entry(first), entry(second))))
        assertThrows(IllegalArgumentException::class.java) { Journal.inspect(text) }
    }

    @Test
    fun brokenDependenciesCannotEnterAnActiveSessionThroughBackup() {
        val plan = pack.templates.first()
        val broken =
            plan.copy(
                steps =
                    plan.steps.mapIndexed { index, step ->
                        if (index == 0) step.copy(dependsOn = setOf("missing-step")) else step
                    }
            )
        val text =
            Codec.json.encodeToString(
                Backup(Versions.DB, now, listOf(entry(SessionReducer.start("broken", broken, now))))
            )
        assertThrows(IllegalArgumentException::class.java) { Journal.inspect(text) }
    }

    @Test
    fun projectionsUseABoundedRecentWindowInsteadOfAllHistoricalPairs() {
        val ancient = (0 until 300).map { Point(now - (480 - it) * day, 1000.0 - it) }
        val recent = (0 until 180).map { Point(now - (180 - it) * day, 10.0 + it) }
        val expected = Analytics.forecast(recent, 195.0, pack.policy)
        assertNotNull(expected)
        assertEquals(expected, Analytics.forecast(ancient + recent, 195.0, pack.policy))
    }

    @Test(timeout = 3000)
    fun largeImportedHistoryKeepsForecastWorkBounded() {
        val points = (0 until 50_000).map { Point(now - (50_000L - it) * day, 10.0 + it) }
        assertEquals(
            Analytics.forecast(points.takeLast(180), 50_015.0, pack.policy),
            Analytics.forecast(points, 50_015.0, pack.policy),
        )
    }

    @Test
    fun nonFiniteDerivedSlopesCannotProduceAFalseOneDayForecast() {
        val points = (0..20).map { Point(now - (20L - it) * day, (it - 10) * 1e307) }
        assertNull(Analytics.forecast(points, 1.5e308, pack.policy))
    }
}
