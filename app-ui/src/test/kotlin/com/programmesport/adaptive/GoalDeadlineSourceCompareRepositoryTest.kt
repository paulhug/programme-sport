package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class GoalDeadlineSourceCompareRepositoryTest {
    @Test fun deadlineReviewCannotQuietlyRebaseTheDisplayedSourceAfterLastUiCheck() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val original = Goal("deadline-source", "Source affichée", null, "weight", 75.0, "kg", 1.0,
                1_900_000_000_000L, GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true)
            repo.saveGoal(null, original)
            // Race: canonical facts change after the UI checked, BEFORE capability evaluation.
            val current = original.copy(baseline = 78.5) // Same id and modified timestamp.
            repo.saveGoal(original, current)
            val request = CapabilityRequest.ExtendGoalDeadline(original.id, 1_900_086_400_000L)
            val capability = CapabilityUi.invoke(request, Snapshot(repo.current(), true), ContentPack.load())
            assertTrue(capability.message, capability.succeeded)
            val value = requireNotNull(capability.value) // Deliberately evaluated on the NEW source.
            val before = repo.current()
            try {
                repo.prepareAction(value, expectedGoal = original)
                fail("L’évaluation récente ne doit pas remplacer le consentement sur l’ancienne source")
            } catch (_: IllegalArgumentException) { }
            assertEquals(before, repo.current())
            val review = repo.prepareAction(value, expectedGoal = current)
            assertEquals("extend_goal_deadline", review.capability)
            assertEquals(before, repo.current()) // Re-reading P4 is never an adoption.
            assertEquals(current, Snapshot(before, true).goals.single())
        } finally { db.close() }
    }
}
