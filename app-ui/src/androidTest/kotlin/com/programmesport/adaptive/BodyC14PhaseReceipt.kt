package com.programmesport.adaptive

/** Test-only ledger. Never accepts world objects, text, region identities or device context.
 * All action intervals use the SAME elapsedRealtimeNanos clock. nanoTime draw spans
 * are durations supplied separately, never subtracted from an elapsedRealtime anchor.
 */
internal class BodyC14PhaseReceipt(val source: String, private val now: () -> Long) {
    enum class Phase {
        OPEN_KNOWN_FACTS_SEMANTICS, OPEN_MINIMAL_HARDWARE_COMMIT,
        OPEN_MINIMAL_DRAW_DURATION, OPEN_INTERACTIVE_DETAILS_SEMANTICS,
        REGION_MINIMAL_HARDWARE_COMMIT, REGION_MINIMAL_DRAW_DURATION,
        REGION_HISTORY_SEMANTICS
    }
    private val values = linkedMapOf<Phase, Long>()
    private var open: Long? = null
    private var region: Long? = null
    internal class Ticket(val owner:Any,val generation:Long,val region:Boolean)
    private val owner=Any()
    private var generation=0L
    init { require(source.matches(Regex("[0-9a-f]{40}")) && source != "0".repeat(40)) }
    @Synchronized fun beginOpen():Ticket {
        check(open == null);open=now().also {require(it>=0)}
        return Ticket(owner,++generation,false)
    }
    @Synchronized fun beginRegion():Ticket {
        check(open != null && region == null && Phase.entries.filter {it.name.startsWith("OPEN_")}.all {it in values})
        check(ordered())
        region = now().also {require(it>=checkNotNull(open))}
        return Ticket(owner,++generation,true)
    }
    @Synchronized fun observe(ticket:Ticket,phase: Phase, at: Long = now()):Boolean {
        if(ticket.owner!==owner || ticket.generation!=generation || ticket.region!=phase.name.startsWith("REGION_"))return false
        check(phase != Phase.OPEN_MINIMAL_DRAW_DURATION && phase != Phase.REGION_MINIMAL_DRAW_DURATION)
        val anchor = checkNotNull(if (phase.name.startsWith("REGION_")) region else open)
        val duration = at - anchor
        require(at>=anchor && duration in 0..120_000_000_000L)
        values.putIfAbsent(phase, duration)
        return true
    }
    @Synchronized fun draw(ticket:Ticket, startedNano: Long, finishedNano: Long):Boolean {
        if(ticket.owner!==owner || ticket.generation!=generation)return false
        require(startedNano>=0 && finishedNano>=startedNano && finishedNano-startedNano<=120_000_000_000L)
        check(if (ticket.region) this.region != null else open != null)
        values.putIfAbsent(if (ticket.region) Phase.REGION_MINIMAL_DRAW_DURATION else Phase.OPEN_MINIMAL_DRAW_DURATION,
            finishedNano - startedNano)
        return true
    }
    private fun ordered():Boolean {
        fun before(a:Phase,b:Phase)=values[a]?.let {first->values[b]?.let {first<=it}} ?: true
        return before(Phase.OPEN_KNOWN_FACTS_SEMANTICS,Phase.OPEN_INTERACTIVE_DETAILS_SEMANTICS) &&
            before(Phase.OPEN_MINIMAL_HARDWARE_COMMIT,Phase.OPEN_INTERACTIVE_DETAILS_SEMANTICS) &&
            before(Phase.OPEN_MINIMAL_DRAW_DURATION,Phase.OPEN_MINIMAL_HARDWARE_COMMIT) &&
            before(Phase.REGION_MINIMAL_DRAW_DURATION,Phase.REGION_MINIMAL_HARDWARE_COMMIT) &&
            before(Phase.REGION_MINIMAL_HARDWARE_COMMIT,Phase.REGION_HISTORY_SEMANTICS)
    }
    @Synchronized fun complete(): Boolean = values.keys == Phase.entries.toSet() && ordered()
    @Synchronized fun snapshot(): Map<Phase, Long> = values.toMap()
}
