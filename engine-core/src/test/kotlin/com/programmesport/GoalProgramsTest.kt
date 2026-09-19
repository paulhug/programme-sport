package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class GoalProgramsTest {
    @Test fun `inactive program stops training without changing children and reactivation restores them`() {
        val child=goal("child").copy(inheritProgramPriority=true)
        val independent=goal("independent",null)
        val goals=listOf(child,independent)
        for(status in listOf(GoalProgramStatus.PAUSED,GoalProgramStatus.COMPLETE,GoalProgramStatus.ARCHIVED)) {
            val input=GoalPrograms.trainingGoals(listOf(program.copy(status=status)),goals)
            assertEquals(listOf(independent),input)
            assertEquals(GoalStatus.ACTIVE,child.status)
        }
        val restored=GoalPrograms.trainingGoals(listOf(program),goals)
        assertEquals(listOf("child","independent"),restored.map {it.id})
        assertEquals(1.4,restored.first().priority,0.0)
        assertEquals(1.0,child.priority,0.0)
    }

    @Test fun `explicit program order survives priority changes and unknown retired ids`() {
        val ordered = program.copy(goalOrder = listOf("retired", "b", "a"))
        val goals = listOf(goal("a").copy(priority = 1.5), goal("b").copy(priority = .5), goal("c"))
        assertEquals(listOf("b", "a", "c"), GoalPrograms.children(ordered, goals).map { it.id })
        assertFalse(GoalPrograms.valid(ordered.copy(goalOrder = listOf("a", "a"))))
    }

    private val now = 1_800_000_000_000L
    private val program = GoalProgram("p", "Préparation sélection", defaultPriority = 1.4, defaultDeadline = now + 1000, created = now, modified = now)
    private fun goal(id: String, programId: String? = "p") = Goal(id,id,"grip","metric",10.0,"rep",1.0,null,GoalStatus.ACTIVE,now,now,programId=programId)

    @Test fun `several programs coexist and expose only their own goals`() {
        val other = program.copy(id="p2",title="Second")
        val goals=listOf(goal("a"),goal("b","p2"),goal("c",null))
        assertEquals(listOf("a"),GoalPrograms.children(program,goals).map {it.id})
        assertEquals(listOf("b"),GoalPrograms.children(other,goals).map {it.id})
    }

    @Test fun `defaults are inherited and an individual override survives later default changes`() {
        val inherited=GoalPrograms.attach(program,goal("a",null),now+1)
        val overridden=GoalPrograms.bulkEdit(listOf(inherited),setOf("a"),now+2,priority=.8,deadline=now+50,editPriority=true,editDeadline=true).single()
        val changed=GoalPrograms.changeDefaults(program,listOf(overridden),now+3,priority=1.2,deadline=now+200).second.single()
        val resolved=GoalPrograms.resolve(program.copy(defaultPriority=1.2,defaultDeadline=now+200),changed)
        assertEquals(.8,resolved.priority,0.0)
        assertEquals(now+50,resolved.deadline)
        assertFalse(resolved.priorityInherited)
        assertFalse(resolved.deadlineInherited)
    }

    @Test fun `apply to all restores inheritance while selected bulk edit creates exceptions`() {
        val goals=listOf(goal("a").copy(inheritProgramPriority=false),goal("b").copy(inheritProgramDeadline=false))
        val changed=GoalPrograms.changeDefaults(program,goals,now+1,priority=1.3,deadline=now+300,applyPriorityToAll=true,applyDeadlineToAll=true).second
        assertTrue(changed.all {it.inheritProgramPriority && it.inheritProgramDeadline})
        val exception=GoalPrograms.bulkEdit(changed,setOf("b"),now+2,deadline=now+25,editDeadline=true)
        assertTrue(exception.first {it.id=="a"}.inheritProgramDeadline)
        assertFalse(exception.first {it.id=="b"}.inheritProgramDeadline)
    }
}
