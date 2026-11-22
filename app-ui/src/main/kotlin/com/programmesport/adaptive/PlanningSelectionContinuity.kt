package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.planning.*
import java.time.LocalDate
import java.util.UUID
import kotlinx.serialization.encodeToString

/** An agenda key identifies a position, not the prescription or occurrence reviewed there. RAM only. */
internal class PlanningRowSelection(val row: PlanningRow, val revision: List<String>, val zoneId: String,
    val civilDay: LocalDate, engagements: List<SportEngagement>, proposal: SportPlanner.ProposedSession?) {
    val token = UUID.randomUUID().toString()
    val expectedEngagements = Codec.json.decodeFromString<List<SportEngagement>>(Codec.json.encodeToString(engagements))
    val plan = proposal?.proposal?.plan?.plan?.let { Codec.json.decodeFromString<Plan>(Codec.json.encodeToString(it)) }
    val slot = proposal?.slot
    fun current(rows: List<PlanningRow>, revision: List<String>, zoneId: String, day: LocalDate): Boolean =
        this.revision == revision && this.zoneId == zoneId && civilDay == day && rows.singleOrNull { it.key == row.key } == row
    fun proposal(proposals: List<SportPlanner.ProposedSession>): SportPlanner.ProposedSession? =
        proposals.singleOrNull { it.slot == slot && it.proposal.plan?.plan == plan && plan != null }
    override fun toString() = "PlanningRowSelection(REDACTED)"
}
