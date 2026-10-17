package com.programmesport.adaptive

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1200dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirstPullupAssessmentUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun widerGripWithoutCentimetersStartsAnEmptySubmaximalSession() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val snapshot = compose.repositoryFixture { vm.repo.reset(); Snapshot(vm.repo.current(), true) }
        var started = false
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FirstPullupAssessment(vm, snapshot) { started = true }
                }
            }
        }
        compose.onNodeWithText("Préparer ma première évaluation").performClick()
        compose.onNodeWithText("Une barre de traction est disponible ici").performClick()
        compose.onNodeWithTag("first-pullup-grip-WIDER").performClick()
        compose.onNodeWithTag("first-pullup-start").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(10_000) {
            pumpDueMainTask()
            started || vm.message.value != null
        }
        assertTrue("Départ refusé : ${vm.message.value}", started)
        val saved = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }
        assertTrue(saved.tests.isEmpty())
        assertTrue(saved.activities.isEmpty())
        val session = saved.sessions.single()
        assertTrue(session.actual.isEmpty())
        assertTrue(session.plan.steps.none { it.hard })
        assertTrue(session.plan.reasons.any { it.contains("plus large que les épaules") })
        assertTrue(saved.equipment.isEmpty())
    }
}
