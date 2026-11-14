package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Whole MainActivity navigation; health archive facts are independently exercised by real reader journeys. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExperienceConvergenceJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @org.junit.After fun restoreFontScale() { org.robolectric.RuntimeEnvironment.setFontScale(1f) }
    private fun ready():AppModel {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Today integrated",20000) { compose.onAllNodesWithTag("today-2027").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded }
        return vm
    }
    private fun waitTag(tag:String)=compose.awaitOrDump(tag,20000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun assertDisplayed(tag:String) {
        val node=compose.onNodeWithTag(tag)
        try { node.performScrollTo().assertIsDisplayed() }
        catch(error:AssertionError) {
            val item=runCatching { node.fetchSemanticsNode().boundsInRoot }.getOrNull()
            val root=runCatching { compose.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot }.getOrNull()
            throw AssertionError("$tag bounds=$item visibleRoot=$root", error)
        }
    }
    @Test fun todayPhraseFavoritesHistorySearchAndReturnShareTheDurableEditorialBinding() {
        val vm=ready()
        val today=java.time.LocalDate.now()
        val entries=com.programmesport.editorial.EditorialCorpus.default.daily
        val history=(1..1600).map { i ->
            val day=today.minusDays(i.toLong())
            com.programmesport.EditorialShown(entries[i%entries.size].id,day.toString(),com.programmesport.EditorialSlot.DAILY,com.programmesport.EditorialUserData.week(day))
        }
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.importEditorialInterim(com.programmesport.EditorialUserState(history,emptyList()))
        }
        compose.runOnIdle { org.robolectric.RuntimeEnvironment.setFontScale(2f) }
        val begin=System.nanoTime()
        waitTag("today-epigraph")
        // Coque 2027 : le Corps vivant ouvre l'accueil ; la phrase du jour est plus bas, on y descend comme une personne.
        // Choose the current day explicitly after importing pages into the pager.
        compose.onNode(hasText("Aujourd'hui") and hasAnyAncestor(hasTestTag("today-2027")) and hasClickAction())
            .performScrollTo().performClick()
        compose.waitForIdle()
        repeat(20) {
            if(!compose.onNodeWithTag("today-epigraph").isDisplayed()) {
                compose.onRoot().performTouchInput { swipeUp(startY=height*.55f,endY=height*.35f,durationMillis=1000) }
                compose.waitForIdle()
            }
        }
        assertDisplayed("today-epigraph")
        compose.onNodeWithTag("today-epigraph").performClick()
        waitTag("today-quote-sheet")
        // Actions stay above the citation. The long "Montrée le" list arrives after the sheet
        // opens; the favorite must remain displayed at 200 % once that delayed text exists.
        assertDisplayed("today-quote-favorite")
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("historique retardé de la citation", 20000) {
            compose.onAllNodesWithText("Montrée le", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertDisplayed("today-quote-favorite")
        compose.onNodeWithTag("today-quote-favorite").performClick()
        assertDisplayed("today-quote-library")
        compose.onNodeWithTag("today-quote-library").performClick()
        waitTag("editorial-library")
        println("CONVERGENCE_ROBOLECTRIC phrase_to_library_ms="+(System.nanoTime()-begin)/1_000_000)
        compose.onNodeWithTag("editorial-library-scope-favorites").performClick()
        compose.awaitOrDump("Durable favorite",15000) { compose.repositoryFixture { vm.repo.editorialState() }.favorites.isNotEmpty() }
        compose.onNodeWithTag("editorial-library-scope-history").performClick()
        compose.onNodeWithTag("editorial-library-search").performTextInput("zzzzSyntheticNoMatchingPhrase")
        waitTag("editorial-library-empty")
        compose.onNodeWithTag("editorial-library-search").performTextClearance()
        waitTag("editorial-library-list")
        compose.onNodeWithTag("editorial-library-close").performClick()
        // Claude dismisses the quote when its library opens; closing the library returns to Today.
        waitTag("today-2027")
        val durable=compose.repositoryFixture { vm.repo.editorialState() }
        assertTrue(durable.history.size>=1600);assertTrue(durable.favorites.isNotEmpty())
    }
    @Test fun todayHealthAssistantAndReturnNeverPassAnImplicitHealthContext() {
        val vm=ready();val begin=System.nanoTime()
        compose.openProductDestination("health")
        compose.onNodeWithTag("nav-health").assertIsSelected()
        compose.openProductDestination("assistant")
        waitTag("assistant-input")
        assertNull(vm.assistantPendingContext.value)
        compose.onAllNodesWithText("Retirer").assertCountEquals(0)
        compose.onNodeWithTag("nav-today").performClick();waitTag("today-2027")
        println("CONVERGENCE_ROBOLECTRIC today_health_assistant_return_ms="+(System.nanoTime()-begin)/1_000_000)
    }
    @Test fun horizontalDaySwipeAndVerticalScrollUseTheActualNestedTodayHierarchy() {
        ready()
        waitTag("today-open-session")
        compose.onNodeWithTag("today-day-0").performScrollTo().performClick()
        val pager = compose.onNodeWithTag("today-days")
        fun pagePosition() = pager.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange].value()
        compose.awaitOrDump("First day settled") { pagePosition() < .1f }
        pager.performScrollTo()
        // Le geste part de la partie visible du sélecteur de jours (le Corps vivant le place plus bas qu'avant).
        pager.performTouchInput { val y = top + visibleSize.height / 2f; swipe(androidx.compose.ui.geometry.Offset(right * .9f, y), androidx.compose.ui.geometry.Offset(left + 10f, y), 300) }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Swipe changes the day") { pagePosition() > .9f }
        compose.onNodeWithTag("today-day-2").performScrollTo().performClick()
        compose.awaitOrDump("Return to Today") { pagePosition() > 1.9f }
        val vertical = compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))
        val before = vertical.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
        pager.performTouchInput { val y = top + visibleSize.height * .8f; swipeUp(startY = y, endY = top + visibleSize.height * .1f) }
        compose.awaitOrDump("Vertical gesture reaches the outer page") {
            vertical.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value() > before
        }
        assertTrue("Vertical scrolling must keep the selected day", pagePosition() > 1.9f)
    }

    @Test fun theOutdoorOutingOccupiesTheShellAndBackReturnsToTheTrackedRoute() {
        val vm=ready()
        val a=com.programmesport.GeoPoint(45.0,6.0,1000.0)
        val route=com.programmesport.RunningRoute("shell-outing-fixture","SYNTHETIC sortie",a,
            listOf(a,a.copy(lat=45.01,elevation=1020.0)),1110.0,null,null,mode=com.programmesport.RunMode.TRAIL,computedAt=1,imported=true,closed=false)
        compose.openProductDestination("routes")
        compose.runOnIdle { vm.routeController.showSaved(route) }
        openOutdoorPlannerForTest(compose)
        compose.onNodeWithTag("recording-start").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("outing-start-follow").performScrollTo().performClick()
        waitTag("outing")
        compose.onNodeWithTag("nav-training").assertDoesNotExist()
        compose.onNodeWithTag("top-settings").assertDoesNotExist()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("outing").assertDoesNotExist()
        compose.onNodeWithTag("nav-training").assertExists()
        compose.onNodeWithTag("recording-start").assertIsDisplayed().assertTextEquals("Revenir à la sortie")
        assertEquals(route.id,vm.routeController.state.value.selected!!.id)
    }
}
