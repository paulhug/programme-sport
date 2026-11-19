package com.programmesport.adaptive

import kotlin.math.ceil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Why the remote fund cannot be drawn. No URL and no coordinate. */
internal enum class MapTileBlock {
    AUCUN,
    RESEAU,
    TROP_DE_DEMANDES,
    REFUS_CLIENT,
    SERVICE,
    CONSENTEMENT_ABSENT,
}

/**
 * What Codex can show for §7.3. `localFund` is a regional archive or an offline pack already
 * on the device. Otherwise the style's neutral ground is the first paint and does not wait
 * for a tile. Counters are the current attempt; [retry] starts another one.
 */
internal enum class TileProvider(val label: String) { OSM("OpenStreetMap"), IGN("IGN"), OPEN_FREE_MAP("OpenFreeMap"), TERRAIN("Relief Terrarium"), OVERLAY("Surcouches CyclOSM · Waymarked Trails") }

/** Bounded, memory-only observations. No URL, tile coordinate, location or exception message. */
internal data class TileObservation(val provider: TileProvider, val httpStatus: Int?, val effectiveStatus: Int?,
    val bytes: Int, val networkMs: Long, val queueMs: Long, val memory: Boolean = false, val cancelled: Boolean = false)

internal data class MapLoadSnapshot(
    val localFund: Boolean = false,
    val neutralFund: Boolean = true,
    val expected: Int = 0,
    val completed: Int = 0,
    val observations: List<TileObservation> = emptyList(),
    val requested: Int = 0,
    val received: Int = 0,
    val revalidated: Int = 0,
    val refused: Int = 0,
    val block: MapTileBlock = MapTileBlock.AUCUN,
    val reason: String? = null,
    val retries: Int = 0,
)

internal data class FirstPaint(
    val kind: String,
    val waitedForNetwork: Boolean,
    val elapsedNanos: Long,
)

/** CSS viewport → number of raster requests at one zoom. Used to compare the old grid. */
internal fun viewportTiles(cssWidth: Int, cssHeight: Int, tileSize: Int): Int {
    fun span(pixels: Int) = ceil(pixels.toDouble() / tileSize).toInt().coerceAtLeast(1)
    return span(cssWidth) * span(cssHeight)
}

/**
 * Session state of the fund. Tile bodies stay in [SeenTiles] (memory). A disk cache of tiles
 * would be a position trace; PROJECT-LAWS allows caches in general but requires explicit
 * consent for location and forbids persisting a live trace. No new tile file is written here.
 */
internal object MapLoadCenter {
    private val mutable = MutableStateFlow(MapLoadSnapshot())
    val state: StateFlow<MapLoadSnapshot> = mutable.asStateFlow()
    private val retryFlow = MutableStateFlow(0)
    val retries: StateFlow<Int> = retryFlow.asStateFlow()

    /** Neutral or regional ground, before any tile request. */
    fun firstPaint(regionalCoversCenter: Boolean): FirstPaint {
        val started = System.nanoTime()
        noteFund(regionalCoversCenter)
        return FirstPaint(
            kind = if (regionalCoversCenter) "regional" else "neutral",
            waitedForNetwork = false,
            elapsedNanos = System.nanoTime() - started,
        )
    }

    fun noteFund(local: Boolean) = mutable.update {
        it.copy(localFund = local, neutralFund = !local)
    }

    fun expect(attempt: Int = retryFlow.value) = mutable.update { if (it.retries == attempt) it.copy(expected = it.expected + 1) else it }

    fun observe(row: TileObservation, attempt: Int = retryFlow.value) {
        var accepted = false
        mutable.update {
            accepted = it.retries == attempt
            if (!accepted) it else it.copy(completed = it.completed + 1,
                observations = (it.observations + row).takeLast(8))
        }
        // StateFlow.update may retry its lambda. Count only once, after its accepted CAS.
        if (accepted) NativeMapLoadWitness.observe(row)
    }

    fun noteRequest(attempt: Int = retryFlow.value) = mutable.update { if (it.retries == attempt) it.copy(requested = it.requested + 1) else it }

    fun noteSessionHit() = mutable.update {
        val reachable = it.block != MapTileBlock.CONSENTEMENT_ABSENT
        it.copy(
            received = it.received + 1,
            block = if (reachable) MapTileBlock.AUCUN else it.block,
            reason = if (reachable) null else it.reason,
        )
    }

    fun noteStatus(status: Int, attempt: Int = retryFlow.value) = mutable.update {
        if (it.retries != attempt) return@update it
        when (status) {
            304 -> it.copy(revalidated = it.revalidated + 1)
            200 -> {
                val reachable = it.block != MapTileBlock.CONSENTEMENT_ABSENT
                it.copy(
                    received = it.received + 1,
                    block = if (reachable) MapTileBlock.AUCUN else it.block,
                    reason = if (reachable) null else it.reason,
                )
            }
            // Recette 19/11 : une tuile absente (hors couverture IGN, mer, zoom non publié) n'est pas un refus du serveur.
            204, 400, 404, 410 -> it.copy(refused = it.refused + 1)
            // Une carte déjà servie ne devient pas « indisponible » pour quelques refus isolés.
            429 -> if (it.received > 0) it.copy(refused = it.refused + 1) else it.copy(refused = it.refused + 1, block = MapTileBlock.TROP_DE_DEMANDES, reason = "429")
            408, in 500..599 -> if (it.received > 0) it.copy(refused = it.refused + 1) else it.copy(refused = it.refused + 1, block = MapTileBlock.SERVICE, reason = status.toString())
            in 400..499 -> if (it.received > 0) it.copy(refused = it.refused + 1) else it.copy(refused = it.refused + 1, block = MapTileBlock.REFUS_CLIENT, reason = status.toString())
            else -> it
        }
    }

    fun consentAbsent() = mutable.update {
        it.copy(block = MapTileBlock.CONSENTEMENT_ABSENT, reason = "consentement absent")
    }

    fun clearConsentBlock() = mutable.update {
        if (it.block != MapTileBlock.CONSENTEMENT_ABSENT) it
        else it.copy(block = MapTileBlock.AUCUN, reason = null)
    }

    fun network(attempt: Int = retryFlow.value) = mutable.update {
        if (it.retries != attempt) return@update it
        it.copy(refused = it.refused + 1, block = MapTileBlock.RESEAU, reason = "réseau")
    }

    fun unreadableTile(attempt: Int = retryFlow.value) = mutable.update {
        if (it.retries != attempt) return@update it
        it.copy(refused = it.refused + 1, block = MapTileBlock.REFUS_CLIENT, reason = "tuile illisible")
    }

    /** Codex calls this from the retry button. The renderer reinstalls the style. */
    fun retry() {
        val current = mutable.value
        val next = current.retries + 1
        retryFlow.value = next
        mutable.value = MapLoadSnapshot(
            localFund = current.localFund,
            neutralFund = !current.localFund,
            retries = next,
        )
    }

    internal fun resetForTest() {
        retryFlow.value = 0
        mutable.value = MapLoadSnapshot()
    }
}
