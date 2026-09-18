package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class CoachCalculationTest {
    @get:Rule val compose=createComposeRule()
    @Test fun LateCalculationCannotReplaceTheResultOfNewerJournalData() {
        val entered=CountDownLatch(1);val release=CountDownLatch(1);val finished=CountDownLatch(1)
        var revision by mutableIntStateOf(1)
        try {
            compose.setContent {
                val current=revision
                val result=computed(current) {
                    if(current==1) {entered.countDown();release.await(15,TimeUnit.SECONDS);finished.countDown()}
                    "Journal $current"
                }
                Text(result.value ?: "Calcul en cours")
            }
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            compose.runOnIdle {revision=2}
            compose.waitUntil(10000) {compose.onAllNodesWithText("Journal 2").fetchSemanticsNodes().isNotEmpty()}
            release.countDown();assertTrue(finished.await(5,TimeUnit.SECONDS));compose.waitForIdle()
            compose.onNodeWithText("Journal 2").assertExists()
            compose.onNodeWithText("Journal 1").assertDoesNotExist()
        } finally {release.countDown()}
    }
}
