package com.programmesport.adaptive

import com.programmesport.HealthAutoConfig
import com.programmesport.HealthCategory
import com.programmesport.healtharchive.HealthConnectDailyAggregateReader
import com.programmesport.healtharchive.HealthConnectDailyTotal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json

/** Local selection is an authorization boundary, independently of the provider's permissions. */
internal object HealthRecentDailyTotals {
    fun selectedTypes(config: HealthAutoConfig, archiveChoice: String?): Set<String> {
        if (archiveChoice == null) return if (HealthCategory.STEPS in config.categories)
            setOf("StepsRecord") else emptySet()
        val choice = try { Json.decodeFromString(HealthConnectImportChoice.serializer(), archiveChoice) }
            catch (_: Exception) { return emptySet() }
        return if (choice.automatic) choice.types.toSet().intersect(HealthConnectDailyAggregateReader.types)
            else emptySet()
    }

    /** Revalidate after each suspending provider call; a retired selection publishes nothing. */
    suspend fun refresh(types: Set<String>, current: suspend () -> Boolean,
        permitted: suspend (String) -> Boolean,
        read: suspend (String) -> List<HealthConnectDailyTotal>,
        publish: (List<HealthConnectDailyTotal>) -> Unit): Set<String> {
        val completed = mutableSetOf<String>()
        for (type in types.intersect(HealthConnectDailyAggregateReader.types)) {
            currentCoroutineContext().ensureActive()
            if (!current()) return completed
            val rows = try {
                val granted = permitted(type)
                if (!current()) return completed
                if (!granted) continue
                read(type)
            } catch (cancelled: CancellationException) { throw cancelled }
              catch (_: Exception) { continue }
            currentCoroutineContext().ensureActive()
            if (!current()) return completed
            // Permissions can be revoked while the provider is reading, too.
            val granted = try { permitted(type) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { continue }
            if (!granted) continue
            if (!current()) return completed
            if (rows.isNotEmpty()) publish(rows)
            completed += type
        }
        return completed
    }
}
