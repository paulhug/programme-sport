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
    @Synchronized fun setCeiling(micros: Long) {
        require(micros in 0..10_000_000_000L)
        update { it.copy(ceilingMicros=micros) }
    }
    @Synchronized fun reserve(maximumMicros: Long): String {
        require(maximumMicros>=0)
        val id=UUID.randomUUID().toString()
        update { state ->
            val reserved=state.reservations.values.fold(0L) {a,r->Math.addExact(a,r.maximumMicros)}
            require(maximumMicros<=Math.subtractExact(Math.subtractExact(state.ceilingMicros,state.spentMicros),reserved)) {"Plafond cloud atteint."}
            require(state.reservations.size<1000) {"Des requêtes sans résultat confirmé doivent être vérifiées."}
            state.copy(reservations=state.reservations+(id to CloudReservation(state.period,maximumMicros)))
        }
        return id
    }
    /** A provider receipt must confirm the final cost; no timeout-based release. */
    @Synchronized fun settle(id: String, actualMicros: Long) {
        update {state ->
            val reservation=requireNotNull(state.reservations[id]) {"Réservation inconnue."}
            require(actualMicros in 0..reservation.maximumMicros)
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
