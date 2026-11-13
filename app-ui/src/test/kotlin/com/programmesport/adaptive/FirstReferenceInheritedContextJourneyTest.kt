package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.ambition.*
import com.programmesport.programme.CanonicalProgramContext
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirstReferenceInheritedContextJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun inheritedMetadataWaitsForCanonicalContextAndClearedDeadlineNeverFallsBackToTheOldOwnDate() {
        val pack = ContentPack.load()
        val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
        val own = Instant.parse("2028-02-01T00:00:00Z").toEpochMilli()
        val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", "Améliorer mon grip, échéance le 20/03/2027",
            null, "free", null, "", 0.5, own, GoalStatus.ACTIVE, 10, 20, programId = "parent",
            inheritProgramPriority = true, inheritProgramDeadline = true)
        val parent = GoalProgram("parent", "Destination", defaultPriority = 1.5,
            defaultDeadline = Instant.parse("2030-07-14T00:00:00Z").toEpochMilli(), created = 10, modified = 20)
        fun facts(program: GoalProgram): PathFacts {
            fun entry(kind: String, id: String, text: String) = Entry("head-$kind-$id-${program.modified}", id, kind, now, now, "UTC", text)
            return AmbitionAdoption.facts(pack, listOf(entry("goal", goal.id, Codec.json.encodeToString(goal)),
                entry("goal_program", program.id, Codec.json.encodeToString(program)),
                entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC")))) +
                pack.equipment.map { entry("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }, now)
        }
        val initialFacts = facts(parent)
        val context = CanonicalProgramContext.read(goal.id, initialFacts, ZoneOffset.UTC)
        val project = CanonicalProgramContext.project(context, initialFacts)
        val page = AmbitionPageScenes.read(goal, initialFacts.canonicalRevision, now,
            AmbitionPageProjection(goal, project), ZoneOffset.UTC)
        val initialReading = FirstProgramReferenceBinding.enrich(FirstProgramReferenceRead(emptyList(), emptyList()), goal, initialFacts)
        val changed = facts(parent.copy(defaultDeadline = null, modified = 30))
        val clearedReading = FirstProgramReferenceBinding.enrich(FirstProgramReferenceRead(emptyList(), emptyList()), goal, changed)
        val reading = mutableStateOf<FirstProgramReferenceRead?>(null)
        compose.setContent { MaterialTheme { AmbitionDetail2027(page, {}, {}, {}, {}, {}, {}, {},
            zoneId = "UTC", firstReferences = reading.value) } }
        compose.onNodeWithTag("ambition-detail-destination").assertTextContains("Lecture des valeurs héritées")
        compose.onNodeWithTag("ambition-detail-sheet").assertDoesNotExist()
        compose.runOnIdle {
            reading.value = initialReading
        }
        compose.onNodeWithTag("ambition-detail-destination").assertTextContains("14/07/2030")
        compose.onNodeWithTag("ambition-detail-destination").assertTextContains("héritée")
        compose.onNodeWithTag("ambition-detail-sheet").assertExists()
        compose.runOnIdle {
            reading.value = clearedReading
        }
        compose.onNodeWithTag("ambition-detail-destination").assertTextEquals("Sans date d’échéance enregistrée")
        compose.runOnIdle {
            assertEquals(own, reading.value!!.sourceGoal!!.deadline)
            assertNull(reading.value!!.programContext!!.resolved.deadline)
        }
    }
}
