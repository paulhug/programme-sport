package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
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
@Config(sdk = [34, 35, 36], application = TestSportApplication::class)
class LiveEditIntegrationTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    @Test
    fun replacementRoundTripKeepsAllRawVersionsActualAndFrozenRest() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo = Repository(db)
        try {
            val plan = ContentPack.load().templates.first()
            val step = plan.steps.first { it.block == Block.MAIN }
            val original =
                SessionReducer.start("s", plan, 1000)
                    .copy(
                        current = step.id,
                        stage = Stage.PAUSED,
                        previous = Stage.REST,
                        timer = Timer(2000, 2000, "boot", 90, 60),
                        done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet(),
                        actual =
                            listOf(
                                SetResult(
                                    "r",
                                    step.id,
                                    step.exercise,
                                    step.block,
                                    1,
                                    2000,
                                    step.load,
                                    reps = 4,
                                    rir = 4,
                                )
                            ),
                    )
            repo.start(original, Decision("d", 1000, plan.id, emptyList()))
            val pack = ContentPack.load()
            val offer =
                LiveSuggestions(pack, 3000)
                    .propose(
                        Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()),
                        original,
                        PlanEditKind.REPLACE,
                        "incline_pushup",
                        step.id,
                    )
            val proposed = requireNotNull(offer.values)
            val chosen =
                step.copy(
                    id = "new-work",
                    exercise = "incline_pushup",
                    sets = proposed.sets,
                    reps = 8,
                    rest = proposed.rest,
                    tempo = proposed.tempo,
                    rir = proposed.rir,
                    suggestion = offer.trace,
                )
            val edit =
                Action(
                    "edit",
                    "s",
                    ActionKind.EDIT_PLAN,
                    3000,
                    3000,
                    "boot",
                    edit =
                        PlanEdit(
                            PlanEditKind.REPLACE,
                            step.id,
                            chosen,
                        ),
                )
            val heads = repo.current().map { it.id }.toSet()
            repo.act(edit, heads)
            val beforeReplay = repo.backup()
            repo.act(edit, heads)
            assertEquals(beforeReplay.entries, repo.backup().entries)
            val live = Snapshot(repo.current(), true).live!!
            assertEquals(original.actual, live.actual)
            assertEquals(original.timer, live.timer)
            assertTrue(step.id in live.retired)
            assertEquals(8, live.plan.steps.first { it.id == "new-work" }.reps)
            assertEquals(
                6,
                live.plan.steps.first { it.id == "new-work" }.suggestion!!.proposed.reps,
            )
            assertEquals(2, beforeReplay.entries.count { it.kind == "session" })
            val inspected = Journal.inspect(Codec.json.encodeToString(beforeReplay))
            repo.reset()
            restoreOwner.attach(db)
            val restoreReceipt=repo.restore(inspected)
            assertAuthenticatedRestore(repo,restoreReceipt,inspected.entries,emptyList())
            assertEquals(live, Snapshot(repo.current(), true).live)
            repo.act(
                Action("undo", "s", ActionKind.UNDO_PLAN_EDIT, 4000, 4000, "boot"),
                repo.current().map { it.id }.toSet(),
            )
            val restored = Snapshot(repo.current(), true).live!!
            assertEquals(original.plan, restored.plan)
            assertEquals(original.actual, restored.actual)
            assertTrue(restored.retired.isEmpty())
            assertEquals(original.timer, restored.timer)
            assertEquals(3, repo.backup().entries.count { it.kind == "session" })
            assertTrue(Journal.validate(repo.backup().entries).isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun changedJournalBetweenReviewAndCommitRejectsAllWrites() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo = Repository(db)
        try {
            val plan = ContentPack.load().templates.first()
            val s = SessionReducer.start("s", plan, 1000)
            repo.start(s, Decision("d", 1000, plan.id, emptyList()))
            val heads = repo.current().map { it.id }.toSet()
            val add =
                Action(
                    "edit",
                    "s",
                    ActionKind.EDIT_PLAN,
                    3000,
                    3000,
                    "boot",
                    edit =
                        PlanEdit(
                            PlanEditKind.ADD,
                            step = plan.steps.first { it.block == Block.MAIN }.copy(id = "extra"),
                        ),
                )
            repo.put(
                "settings",
                "settings",
                Codec.json.encodeToString(Settings(easyPace = 420)),
                2500,
            )
            val before = repo.backup()
            try {
                repo.act(add, heads)
                fail("Stale review must fail")
            } catch (_: IllegalArgumentException) {}
            assertEquals(before.entries, repo.backup().entries)
            assertEquals(s, Snapshot(repo.current(), true).live)
            try {
                repo.act(add)
                fail("Edit must include a validated snapshot")
            } catch (_: IllegalArgumentException) {}
        } finally {
            db.close()
        }
    }
}
