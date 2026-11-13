package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.Goal
import com.programmesport.GoalProgram
import java.util.UUID

/** One draft in the private RAM registry. Sources and submission receipts never enter SavedState. */
internal class ProgramComposerContinuity {
    val id = UUID.randomUUID().toString()
    val created = System.currentTimeMillis()
    data class Row(val value: Goal, val source: Goal?)
    data class Editor(val token: String, val source: Goal?)
    data class Submission(val token: String, val program: GoalProgram, val goals: List<Goal>, val expected: Map<String, Goal?>)
    var rows by mutableStateOf<List<Row>>(emptyList())
        private set
    var editor by mutableStateOf<Editor?>(null)
        private set
    var pending by mutableStateOf<Submission?>(null)
        private set
    var committed by mutableStateOf<Submission?>(null)
        private set
    private var acknowledged: Submission? = null
    var error by mutableStateOf<String?>(null)
        private set
    var revision by mutableLongStateOf(0L)
        private set
    fun replace(expectedRevision: Long, values: List<Goal>): Boolean {
        if (revision != expectedRevision || pending != null || committed != null || editor != null) return false
        replace(values)
        return true
    }
    fun replace(values: List<Goal>) {
        if (pending != null || committed != null) return
        require(values.map { it.id }.distinct().size == values.size) { "Un objectif ne peut figurer qu’une fois." }
        rows = values.map { value -> Row(value, rows.find { it.value.id == value.id }?.source) }
        revision++
        error = null
    }
    fun attach(source: Goal): Boolean {
        if (pending != null || committed != null || editor != null || source.programId != null || rows.any { it.value.id == source.id }) return false
        rows = rows + Row(source.copy(programId = id, modified = System.currentTimeMillis()), source)
        revision++
        return true
    }
    fun open(source: Goal?, expectedRevision: Long = revision): Editor? {
        if (revision != expectedRevision || pending != null || committed != null || editor != null ||
            source != null && rows.none { it.value == source }) return null
        return Editor(UUID.randomUUID().toString(), source).also { editor = it; revision++ }
    }
    fun cancel(lease: Editor?): Boolean {
        if (lease == null || editor != lease) return false
        editor = null
        revision++
        return true
    }
    fun accept(lease: Editor?, value: Goal, useCommon: Boolean): Boolean {
        if (lease == null || editor != lease || pending != null || committed != null) return false
        if (lease.source != null && (value.id != lease.source.id || rows.singleOrNull { it.value.id == value.id }?.value != lease.source)) return false
        if (lease.source == null && rows.any { it.value.id == value.id }) return false
        val child = value.copy(programId = id,
            inheritProgramPriority = if (useCommon) true else value.inheritProgramPriority,
            inheritProgramDeadline = if (useCommon) true else value.inheritProgramDeadline)
        val values = if (lease.source == null) rows.map { it.value } + child else rows.map { if (it.value.id == child.id) child else it.value }
        editor = null
        replace(values)
        return true
    }
    fun conflicts(current: List<Goal>): Set<String> = rows.filter { row ->
        current.singleOrNull { it.id == row.value.id } != row.source
    }.map { it.value.id }.toSet()
    fun begin(program: GoalProgram, current: List<Goal>, expectedRevision: Long = revision): Submission? {
        if (revision != expectedRevision) {
            error = "L’ordre ou les objectifs du brouillon ont changé. Relis-les avant de confirmer."
            return null
        }
        if (pending != null || committed != null || editor != null) return null
        if (conflicts(current).isNotEmpty()) {
            error = "Un objectif source a changé ou a été retiré. Retire-le du brouillon puis rattache sa version actuelle pour la relire."
            return null
        }
        require(program.id == id && program.created == created && program.goalOrder == rows.map { it.value.id })
        return Submission(UUID.randomUUID().toString(), program, rows.map { it.value }, rows.associate { it.value.id to it.source })
            .also { pending = it; revision++; error = null }
    }
    fun fail(ticket: Submission, reason: String) {
        if (pending?.token == ticket.token) { pending = null; revision++; error = reason }
    }
    fun complete(ticket: Submission) {
        if (pending?.token == ticket.token) { pending = null; committed = ticket; revision++; error = null }
    }
    fun acknowledge(ticket: Submission): Boolean {
        if (committed !== ticket || acknowledged === ticket) return false
        acknowledged = ticket
        return true
    }
}
