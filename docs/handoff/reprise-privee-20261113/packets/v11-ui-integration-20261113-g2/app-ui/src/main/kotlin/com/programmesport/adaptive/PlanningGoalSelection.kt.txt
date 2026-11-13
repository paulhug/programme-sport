package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.planning.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** The goal sheet keeps the exact child AND parent which supplied its programme label. RAM only. */
internal class PlanningGoalSelection private constructor(val goal: Goal, val parent: GoalProgram?,
    val sheet: GoalSheet, private val revision: List<String>, val zoneId: String, val civilDay: LocalDate) {
    val token = UUID.randomUUID().toString()
    fun current(snapshot: SportJournalSnapshot, now: Long): Boolean {
        val zone = AmbitionPathFeedClock.presentationZone(snapshot.input.settings)
        return snapshot.revision == revision && zone.id == zoneId &&
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate() == civilDay &&
            rawGoal(snapshot, goal.id) == goal && rawParent(snapshot, goal.programId) == parent
    }
    override fun toString() = "PlanningGoalSelection(REDACTED)"
    companion object {
        private fun rawGoal(snapshot: SportJournalSnapshot, id: String) = snapshot.entries
            .singleOrNull { it.kind == "goal" && it.entity == id && !it.deleted }?.let { Codec.json.decodeFromString<Goal>(it.payload) }
        private fun rawParent(snapshot: SportJournalSnapshot, id: String?) = id?.let { key -> snapshot.entries
            .singleOrNull { it.kind == "goal_program" && it.entity == key && !it.deleted }?.let { Codec.json.decodeFromString<GoalProgram>(it.payload) } }
        fun read(id: String, snapshot: SportJournalSnapshot, scene: PlanningScene, input: PlanningInput2027,
            day: LocalDate, zone: ZoneId): PlanningGoalSelection? {
            val goal = rawGoal(snapshot, id) ?: return null
            val parent = rawParent(snapshot, goal.programId)
            if (goal.programId != null && parent == null) return null
            val sheet = PlanningGoals.sheet(id, scene, input) ?: return null
            return PlanningGoalSelection(goal, parent, sheet, snapshot.revision.toList(), zone.id, day)
        }
    }
}
