package com.programmesport

import java.time.Clock
import java.time.YearMonth
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
data class CloudReservation(val period: String, val maximumMicros: Long)
@Serializable
data class CloudBudgetState(
    val revision: String = "initial",
    val ceilingMicros: Long = 0,
    val period: String = "",
    val spentMicros: Long = 0,
    val reservations: Map<String, CloudReservation> = emptyMap(),
)

/** Device-only store; do not export, restore, sync, or clear with the training journal. */
interface CloudBudgetStore {
    fun read(): CloudBudgetState
    fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean
}

/** Persist the maximum charge BEFORE transport. Unknown network outcomes remain reserved. */
class CloudBudgetLedger(private val store: CloudBudgetStore, private val clock: Clock = Clock.systemUTC()) {
    @Synchronized fun snapshot(): CloudBudgetState = normalize(store.read())
    @Synchronized fun remainingMicros(): Long = remaining(snapshot())
    private fun remaining(state: CloudBudgetState): Long {
        val reserved = state.reservations.values.fold(0L) { a, r -> Math.addExact(a, r.maximumMicros) }
        return Math.subtractExact(Math.subtractExact(state.ceilingMicros, state.spentMicros), reserved)
    }
    @Synchronized fun setCeiling(micros: Long) {
        require(micros in 0..10_000_000_000L)
        update { it.copy(ceilingMicros=micros) }
    }
    @Synchronized fun reserve(maximumMicros: Long): String {
        require(maximumMicros>=0)
        val id=UUID.randomUUID().toString()
        update { state ->
            require(maximumMicros <= remaining(state)) {"Plafond cloud atteint."}
            require(state.reservations.size<1000) {"Des requêtes sans résultat confirmé doivent être vérifiées."}
            state.copy(reservations=state.reservations+(id to CloudReservation(state.period,maximumMicros)))
        }
        return id
    }
    /** Recheck this exact reservation at the last local boundary before body transmission.
     * This does not lock network I/O or make the later provider write atomic with budget edits.
     * The snapshot includes every unresolved reservation, including this one.
     */
    @Synchronized fun ensureCanTransmit(id: String, maximumMicros: Long) {
        require(maximumMicros >= 0)
        val state = snapshot()
        val reservation = requireNotNull(state.reservations[id]) { "Réservation cloud absente avant envoi." }
        require(reservation.maximumMicros == maximumMicros) { "Réservation cloud modifiée avant envoi." }
        require(remaining(state) >= 0L) { "Plafond cloud modifié ou dépassé avant envoi." }
    }
    /** A provider receipt must confirm the final cost; no timeout-based release. */
    @Synchronized fun settle(id: String, actualMicros: Long) {
        settleReceipt(id, actualMicros, allowOverReservation = false)
    }
    /**
     * Record an already incurred, confirmed provider charge without disguising an underestimated reservation.
     * This does not authorize spending: reserve still enforces the unchanged ceiling, including after restart.
     * The transport must stop the current turn when the receipt exceeds its reserved amount.
     */
    @Synchronized fun settleConfirmedReceipt(id: String, actualMicros: Long) {
        settleReceipt(id, actualMicros, allowOverReservation = true)
    }
    private fun settleReceipt(id: String, actualMicros: Long, allowOverReservation: Boolean) {
        update {state ->
            val reservation=requireNotNull(state.reservations[id]) {"Réservation inconnue."}
            require(actualMicros >= 0 && (allowOverReservation || actualMicros <= reservation.maximumMicros))
            // Charge late responses to the current month conservatively. Never create extra headroom.
            state.copy(spentMicros=Math.addExact(state.spentMicros,actualMicros),reservations=state.reservations-id)
        }
    }
    private fun normalize(state: CloudBudgetState): CloudBudgetState {
        require(state.ceilingMicros in 0..10_000_000_000L && state.spentMicros>=0 && state.reservations.size<=1000)
        require(state.reservations.values.all {it.maximumMicros>=0})
        val month=YearMonth.now(clock).toString()
        return if(state.period>=month) state else state.copy(period=month,spentMicros=0)
    }
    private fun update(transform: (CloudBudgetState)->CloudBudgetState) {
        repeat(5) {
            val previous=store.read()
            val next=transform(normalize(previous)).copy(revision=UUID.randomUUID().toString())
            if(store.compareAndSet(previous.revision,next)) return
        }
        error("Budget occupé : aucune requête envoyée.")
    }
}
