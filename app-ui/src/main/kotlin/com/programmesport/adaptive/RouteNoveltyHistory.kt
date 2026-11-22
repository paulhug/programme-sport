package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.NoveltyIndex
import com.programmesport.RouteNovelty
import com.programmesport.outing.MeasuredTrace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Historique GPS de l'option « Découvrir » : index de nouveauté construit sur les traces enregistrées.
 *
 * - Lecture seule : les traces sont relues par [read] (même chemin que la carte), jamais écrites.
 * - Hors du fil principal : lecture dans [read] (journal), construction de l'index sur Dispatchers.Default.
 * - Mise en cache en mémoire : l'index n'est reconstruit que si la liste des sorties retenues change.
 * - Au plus [limit] traces, les plus récentes d'abord.
 * - Rien n'est stocké ni envoyé ; aucune coordonnée ne quitte l'appareil.
 */
internal class RouteNoveltyHistory(
    /** Identifiants des sorties enregistrées, la plus récente d'abord. */
    private val ids: suspend () -> List<String>,
    private val read: suspend (String) -> MeasuredTrace.Reading,
    private val limit: Int = MAX_TRACES,
) {
    private val lock = Mutex()
    private var cachedIds: List<String>? = null
    private var cachedIndex: NoveltyIndex? = null
    /** Nombre de reconstructions réelles de l'index (preuve du cache dans les tests). */
    internal var builds = 0
        private set

    /** Index des traces récentes, ou null s'il n'y a aucune trace dessinable. Annulable. */
    suspend fun index(): NoveltyIndex? = lock.withLock {
        val wanted = try { ids().take(limit) } catch (c: CancellationException) { throw c } catch (_: Exception) { return@withLock null }
        if (wanted.isEmpty()) return@withLock null
        if (wanted == cachedIds) return@withLock cachedIndex
        val tracks = ArrayList<List<GeoPoint>>()
        for (id in wanted) {
            currentCoroutineContext().ensureActive()
            val reading = try { read(id) } catch (c: CancellationException) { throw c } catch (_: Exception) { continue }
            if (reading.status == MeasuredTrace.Status.DRAWN) tracks += reading.segments
        }
        val built = if (tracks.isEmpty()) null else withContext(Dispatchers.Default) { RouteNovelty.index(tracks) }
        builds++
        cachedIds = wanted
        cachedIndex = built
        built
    }

    companion object {
        /** « Les 200 dernières traces au plus ». */
        const val MAX_TRACES = 200

        /** Valeur de la préférence pour « Découvrir » ; « Mes classiques » = 0.0 (comportement actuel). */
        const val DISCOVER_PREFERENCE = 0.8

        fun forRuntime(runtime: () -> OutdoorRecordingRuntime): RouteNoveltyHistory = RouteNoveltyHistory(
            ids = {
                val live = runtime()
                if (live.history.value.isEmpty()) runCatching { live.refresh() }
                live.history.value.map { it.id }
            },
            read = { runtime().measuredReading(it) },
        )

        /** « 72 % de rues nouvelles » : pourcentage arrondi, jamais de coordonnées. */
        fun label(newShare: Double): String =
            "${Math.round(newShare.coerceIn(0.0, 1.0) * 100).toInt()} % de rues nouvelles"
    }
}
