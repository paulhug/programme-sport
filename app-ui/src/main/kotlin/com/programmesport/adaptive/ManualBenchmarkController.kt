package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.c5.ManualBenchmarkProtocols
import com.programmesport.chemin.c5.D37PersonalDescent
import com.programmesport.chemin.c5.D38PersonalLoadedWalk
import java.time.Instant
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Volatile input, never a saved measurement or a guided attempt. No value/date/attestation defaults. */
internal data class ManualBenchmarkDraft(
    val protocolId: String,
    val value: String,
    val measuredDay: String,
    val measuredTime: String,
    val conditions: ManualProtocolConditions,
    val warmupConfirmed: Boolean = false,
    val protocolConfirmed: Boolean = false,
    val offsetSeconds: Int? = null,
    val reportedEffort: String = "",
) {
    override fun toString() = "ManualBenchmarkDraft(REDACTED)"
}

internal class ManualBenchmarkReview internal constructor(val protocol: TestProtocol, val result: TestResult, val zone: ZoneId) {
    override fun toString() = "ManualBenchmarkReview(REDACTED)"
}

/** A manual fact is only written by confirm on this controller's current, explicitly reviewed result.
 * Canonical persistence is injected so the host appends a confirmed fact without a new journal or schema.
 */
internal class ManualBenchmarkController(
    private val pack: Pack,
    private val write: suspend (TestResult) -> Unit,
    private val clock: Clock = Clock.systemUTC(),
    val zone: ZoneId = ZoneId.systemDefault(),
    private val nextId: () -> String = { UUID.randomUUID().toString() },
) {
    private val monitor = Any()
    private val commit = Mutex()
    private var pending: ManualBenchmarkReview? = null
    private var completed: ManualBenchmarkReview? = null
    private var writing = false

    fun discard() = synchronized(monitor) { if (!writing) pending = null }

    fun review(draft: ManualBenchmarkDraft): ManualBenchmarkReview = synchronized(monitor) {
        check(!writing) { "L'enregistrement est en cours." }
        pending = null
        val protocol = requireNotNull(pack.tests.singleOrNull { it.id == draft.protocolId && ManualBenchmarkProtocols.supports(it) }) {
            "Ce protocole manuel et sa version ne sont plus disponibles."
        }
        require(draft.conditions.protocol == protocol.id && ManualBenchmarkProtocols.valid(draft.conditions)) {
            "Renseigne les conditions réellement utilisées pour cette mesure."
        }
        require(draft.warmupConfirmed && draft.protocolConfirmed) {
            "Confirme l'échauffement et le respect du protocole seulement si tu les as réellement faits."
        }
        val value = draft.value.trim().replace(',', '.').toDoubleOrNull()
        require(value != null && value.isFinite()) { "Saisis la valeur réellement mesurée, dans l'unité du protocole." }
        require(draft.measuredDay.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && draft.measuredTime.matches(Regex("\\d{2}:\\d{2}"))) {
            "Indique la date et l'heure réelles de la mesure (AAAA-MM-JJ et HH:mm)."
        }
        val local = try { LocalDateTime.of(LocalDate.parse(draft.measuredDay), LocalTime.parse(draft.measuredTime)) }
            catch (_: Exception) { throw IllegalArgumentException("La date ou l'heure de mesure n'est pas valide.") }
        val resolution = CivilInstant.resolve(local.toLocalDate(), local.hour * 60 + local.minute, zone)
        val at = when (resolution) {
            is CivilInstant.Resolution.Nonexistent -> throw IllegalArgumentException("Cette heure n'existe pas dans ce fuseau. Vérifie la date, l'heure et le fuseau réellement utilisés.")
            is CivilInstant.Resolution.Exact -> {
                require(draft.offsetSeconds == null || draft.offsetSeconds == zone.rules.getOffset(Instant.ofEpochMilli(resolution.at)).totalSeconds) {
                    "Le décalage choisi ne correspond pas à cette heure et à ce fuseau." }
                resolution.at
            }
            is CivilInstant.Resolution.Ambiguous -> requireNotNull(listOf(resolution.earlier, resolution.later).singleOrNull {
                zone.rules.getOffset(Instant.ofEpochMilli(it)).totalSeconds == draft.offsetSeconds
            }) { "Cette heure a eu lieu deux fois. Choisis le décalage correspondant à ta mesure." }
        }
        require(at <= clock.millis()) { "La mesure doit déjà avoir eu lieu." }
        val effort = if (protocol.id == D38PersonalLoadedWalk.ID) {
            requireNotNull(draft.reportedEffort.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..10.0 }) {
                "Saisis ton ressenti réel de 0 à 10 ; une case vide reste inconnue."
            }
        } else {
            require(draft.reportedEffort.isBlank()) { "Ce protocole ne demande pas de ressenti d’effort." }
            null
        }
        val result = TestResult(nextId(), protocol.id, value, at, true, true,
            context = "standardized", version = protocol.version, attempt = null,
            conditions = ManualBenchmarkProtocols.benchmarkConditions(draft.conditions),
            lowerIsBetter = protocol.id in setOf("split_longitudinal_gap", "split_straddle_gap"),
            seconds = if (protocol.id in setOf(D37PersonalDescent.ID, D38PersonalLoadedWalk.ID)) value else null, rpe = effort)
        require(ManualBenchmarkProtocols.qualified(pack, result, clock.millis()) != null) {
            "La valeur ne respecte pas les limites de ce protocole. Aucun résultat n'est enregistré."
        }
        ManualBenchmarkReview(protocol, result, zone).also { pending = it }
    }

    suspend fun confirm(review: ManualBenchmarkReview): TestResult = commit.withLock {
        synchronized(monitor) {
            if (completed === review) return@withLock review.result
            require(pending === review && !writing) { "Relis cette mesure avant de l'enregistrer." }
            require(ManualBenchmarkProtocols.qualified(pack, review.result, clock.millis()) != null) { "Le protocole a changé : relis la mesure." }
            writing = true
        }
        try {
            withContext(Dispatchers.IO) { write(review.result) }
            synchronized(monitor) { completed = review; pending = null }
            review.result
        } finally { synchronized(monitor) { writing = false } }
    }
}

/** Same canonical test stream as guided results; sourceId makes a retry of this confirmed fact idempotent. */
internal fun manualBenchmarkWriter(repo: Repository, pack: Pack): suspend (TestResult) -> Unit = { result ->
    repo.appendManualTest(pack, result)
    Unit
}
