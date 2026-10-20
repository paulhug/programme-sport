package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class WorkoutStudioBlocksTest {
    private val a = Step("a", "squat", Block.MAIN, 3, reps = 8, rest = 60,
        instruction = "Contrôler le geste.", purpose = "Choix personnel.")
    private val b = a.copy(id = "b", exercise = "pushup", reps = 6, perSide = true,
        load = Load(LoadKind.PAIR, 8.0))
    private val group = WorkoutBlock("g", "Alternance choisie", listOf("a", "b"), WorkoutBlockMode.SUPERSET, 10, 90)

    @Test fun supersetActuallyAlternatesPreservingDoseConventionAndDistinctResults() {
        val expanded = WorkoutStudio.expand(listOf(a,b), listOf(group))
        assertEquals(listOf("squat","pushup","squat","pushup","squat","pushup"), expanded.map { it.exercise })
        assertEquals(listOf(10,90,10,90,10,90), expanded.map { it.rest })
        assertEquals(6, expanded.map { it.id }.distinct().size)
        assertEquals(expanded, WorkoutStudio.expand(listOf(a,b), listOf(group)))
        assertTrue(expanded.all { it.sets == 1 })
        assertTrue(expanded.filter { it.exercise == b.exercise }.all { it.load == b.load && it.perSide && it.reps == 6 })
        var session = SessionReducer.start("s",Plan("p","Alternance","strength",expanded),1000)
        val performed = mutableListOf<String>()
        repeat(6) { n ->
            val step = session.plan.steps.single { it.id == session.current }
            performed += step.exercise
            session = SessionReducer.apply(session, Action("v$n","s",ActionKind.VALIDATE,2000L+n*2000,2000L+n*2000,"boot",
                result = SetResult("r$n",step.id,step.exercise,step.block,1,reps=step.reps,load=step.load,
                    perSide=step.perSide,at=2000L+n*2000)))
            assertEquals(step.rest,session.timer!!.seconds)
            session = SessionReducer.apply(session,Action("ready$n","s",ActionKind.READY,3000L+n*2000,3000L+n*2000,"boot"))
        }
        assertEquals(expanded.map { it.exercise },performed)
        assertEquals(6,session.actual.size)
        val undone = SessionReducer.apply(session,Action("undo","s",ActionKind.UNDO_LAST,20000,20000,"boot"))
        assertEquals(5,undone.actual.size)
        assertEquals(expanded.last().id,undone.current)
        assertEquals(session.actual.dropLast(1),undone.actual)
    }

    @Test fun groupsMoveAsUnitsAndRemovingAMemberDoesNotKeepABrokenSuperset() {
        val c=a.copy(id="c")
        assertEquals(listOf("c","a","b"),WorkoutStudio.move(listOf(a,b,c),listOf(group),"b",1).map { it.id })
        assertEquals(listOf("a","b","c"),WorkoutStudio.move(listOf(c,a,b),listOf(group),"a",-1).map { it.id })
        assertTrue(WorkoutStudio.withoutStep(listOf(group),"a").isEmpty())
        assertFalse(WorkoutStudio.blocksValid(listOf(a,c,b),listOf(group)))
        assertFalse(WorkoutStudio.blocksValid(listOf(a,b.copy(sets=2)),listOf(group)))
        assertFalse(WorkoutStudio.blocksValid(listOf(a,b),listOf(group,group.copy(id="other"))))
    }

    @Test fun largeSessionsStayWithinCanonicalEditingBoundsAndOldModelsDecode() {
        val steps=(1..100).map { a.copy(id="s$it",sets=20) }
        val groups=steps.chunked(2).mapIndexed { n,pair -> group.copy(id="g$n",steps=pair.map { it.id }) }
        assertFalse(WorkoutStudio.blocksValid(steps,groups))
        assertTrue(WorkoutStudio.blocksValid(steps,emptyList()))
        val old=Codec.json.decodeFromString<WorkoutTemplate>(
            """{"id":"old","name":"Ancien","steps":[]}""")
        assertTrue(old.blocks.isEmpty())
    }
}
