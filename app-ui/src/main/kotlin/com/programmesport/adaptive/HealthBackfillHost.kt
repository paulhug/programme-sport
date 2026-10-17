package com.programmesport.adaptive

import com.programmesport.experience.health.BackfillChannel
import com.programmesport.experience.health.BackfillPlan
import com.programmesport.experience.health.HealthSync
import com.programmesport.healtharchive.HealthDataStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class HealthBackfillSlice(
    val plan: BackfillPlan,
    val from: LocalDate?,
    val untilExclusive: LocalDate?,
)

/**
 * Une tranche à la fois. [launch] marque la fenêtre en attente avant la lecture.
 * Sans lancement, le curseur confirmé ne bouge pas : une simple ouverture n’est pas une lecture.
 */
internal suspend fun HealthDataStore.prepareBackfill(
    channel: BackfillChannel,
    horizon: LocalDate,
    zone: ZoneId,
    anchor: Instant?,
    archiveLastDay: LocalDate?,
    historyAuthorized: Boolean,
    permissionFloor: LocalDate?,
    launch: Boolean,
): HealthBackfillSlice {
    val key = HealthSync.backfillSetting(channel)
    val stored = withContext(Dispatchers.IO) { setting(key) }
    val plan = HealthSync.planBackfill(
        LocalDate.now(zone), anchor, archiveLastDay, zone,
        HealthSync.decodeBackfill(stored), horizon, historyAuthorized, permissionFloor,
    )
    val window = plan.request
    val cursor = if (launch && window != null) {
        HealthSync.markBackfillPending(plan.cursor, window.from, window.untilExclusive)
    } else plan.cursor
    val encoded = HealthSync.encodeBackfill(cursor)
    if (encoded != stored) withContext(Dispatchers.IO) { setting(key, encoded) }
    return HealthBackfillSlice(plan, window?.from, window?.untilExclusive)
}

/** N’avance que si cette tranche est exactement celle encore en attente. */
internal suspend fun HealthDataStore.confirmBackfill(channel: BackfillChannel, from: LocalDate, untilExclusive: LocalDate) {
    val key = HealthSync.backfillSetting(channel)
    withContext(Dispatchers.IO) {
        val updated = HealthSync.confirmBackfillPending(HealthSync.decodeBackfill(setting(key)), from, untilExclusive)
        setting(key, HealthSync.encodeBackfill(updated))
    }
}
