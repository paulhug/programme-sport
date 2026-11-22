package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AmbitionRevisionFailureNoticeTest {
    @Test fun aFailedComparisonKeepsItsDiagnosticPrivateAndCanBeReadAgainWithoutWriting() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db)
        val pack = ContentPack.load()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val errors = CopyOnWriteArrayList<String>()
        val receipts = CopyOnWriteArrayList<ActionReceipt>()
        val fail = AtomicBoolean(true)
        val renderCalls = AtomicInteger()
        val diagnostic = "C:\\SYNTHETIC-private-comparison\\facts: SYNTHETIC_DO_NOT_DISPLAY"
        try {
            val now = System.currentTimeMillis()
            val project = CheminProjector.project(AmbitionUnderstanding.understand("Me mettre au kitesurf cet été"),
                repo.ambitionFacts(pack))
            val goal = AmbitionAdoption.goal(project, 0, now)
            repo.put("goal", goal.id, Codec.json.encodeToString(goal), now)
            val before = repo.backup()
            val controller = AmbitionRevisionController(scope, repo, pack, { read, proposed, assessment ->
                renderCalls.incrementAndGet()
                if (fail.get()) throw IOException(diagnostic)
                AmbitionRevisionBinding.scene(read, proposed, assessment)
            }, receipts::add, errors::add)
            controller.open(goal.id)
            withTimeout(15_000) { while (controller.busy.value || errors.isEmpty()) delay(10) }
            assertEquals("The private diagnostic was actually raised by the comparison renderer", 1, renderCalls.get())
            val expected = "La comparaison du chemin n'est pas disponible."
            assertEquals(listOf(expected), errors.toList())
            assertEquals(expected, controller.errorFr.value)
            assertFalse(controller.errorFr.value.orEmpty().contains("SYNTHETIC_DO_NOT_DISPLAY"))
            assertNull(controller.presentation.value)
            assertNull(controller.action.value)
            assertNull(controller.decidedGoalId.value)
            assertTrue(receipts.isEmpty())
            assertEquals(before.entries, repo.backup().entries)

            fail.set(false)
            controller.open(goal.id)
            withTimeout(15_000) { while (controller.busy.value) delay(10) }
            assertNotNull(controller.presentation.value)
            assertNull(controller.errorFr.value)
            assertEquals(2, renderCalls.get())
            assertTrue(receipts.isEmpty())
            assertEquals(before.entries, repo.backup().entries)
            controller.close()
        } finally {
            scope.cancel()
            scope.coroutineContext[Job]!!.join()
            db.close()
        }
    }
}
