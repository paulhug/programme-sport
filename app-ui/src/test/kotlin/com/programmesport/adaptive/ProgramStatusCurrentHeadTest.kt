package com.programmesport.adaptive

import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class ProgramStatusCurrentHeadTest {
    @Test fun pauseAndArchivePreserveNewerProgramEditsAndNeverResurrectDeletion()=runBlocking {
        val repo=ApplicationProvider.getApplicationContext<SportApplication>().repo
        repo.reset()
        val old=GoalProgram("SYNTHETIC_PROGRAM","Ancien titre",created=1,modified=1)
        repo.saveGoalProgram(old,emptyList())
        val current=old.copy(title="Titre modifié",description="Description récente",goalOrder=listOf("CANONICAL_GOAL"),modified=2)
        repo.saveGoalProgram(current,emptyList())
        for(status in listOf(GoalProgramStatus.PAUSED,GoalProgramStatus.ARCHIVED,GoalProgramStatus.ACTIVE)) {
            repo.setGoalProgramStatus(old.id,status)
            val result=Snapshot(repo.current(),true).goalPrograms.single()
            assertEquals(current.title,result.title);assertEquals(current.description,result.description)
            assertEquals(current.goalOrder,result.goalOrder);assertEquals(status,result.status)
        }
        repo.deleteGoalProgram(old.id)
        assertTrue(runCatching {repo.setGoalProgramStatus(old.id,GoalProgramStatus.ACTIVE)}.isFailure)
        assertTrue(Snapshot(repo.current(),true).goalPrograms.isEmpty())
    }
}
