package com.programmesport.adaptive

import com.programmesport.*
import java.time.ZoneId
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantLiveBudgetTest {
    private val pack = ContentPack.load()
    private val plan = pack.templates.single { it.id == "foundation" }
    private val clock = BenchmarkClock(1_800_000_000_000, 200_000, "SYNTHETIC-budget-boot")
    private val source = SessionReducer.start("SYNTHETIC-live-budget", plan, clock.wall, clock)
    private fun world(sessions: List<Session> = listOf(source)) = AssistantWorld(pack,
        Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(), sessions = sessions), emptyList(),
        now = clock.wall + 120_000, zone = ZoneId.of("Europe/Paris"))

    @Test fun totalAndRemainingAreDifferentClosedIntentsAndNeitherCreatesAResultOrAFinish() {
        val w = world()
        val total = AssistantIntentOrchestrator.resolve("Raccourcis ma séance à vingt minutes au total", w)!!
        val remaining = AssistantIntentOrchestrator.resolve("Il me reste vingt minutes pour finir", w)!!
        val totalIntent = total.intent as AssistantExecutableIntent.LiveBudget
        val remainingIntent = remaining.intent as AssistantExecutableIntent.LiveBudget
        assertEquals(LiveBudgetBasis.TOTAL, totalIntent.basis)
        assertEquals(LiveBudgetBasis.REMAINING, remainingIntent.basis)
        assertEquals(20, totalIntent.minutes)
        assertEquals(20, remainingIntent.minutes)
        assertNotEquals(total.actionBinding(), remaining.actionBinding())
        assertEquals(listOf(source), w.input.sessions)
        assertTrue(source.actual.isEmpty())
        assertNull(source.finished)
        assertEquals(LiveBudgetBasis.REMAINING,
            (AssistantIntentOrchestrator.resolve("Je n’ai plus que 20 minutes pour finir", w)!!.intent as AssistantExecutableIntent.LiveBudget).basis)
    }

    @Test fun anAmbiguousBudgetAsksTwoExplicitSourceBoundChoicesInsteadOfInventingABasis() {
        val resolution = AssistantIntentOrchestrator.resolve("Raccourcis ma séance à 20 minutes", world())!!
        assertNull(resolution.intent)
        val actions = resolution.plan("Raccourcis ma séance à 20 minutes").actions
        assertEquals(2, actions.size)
        assertTrue(actions.all { it.kind == AssistantActions.ASK })
        val choices = actions.map { requireNotNull(AssistantLiveBudget.decodeChoice(it.target)) }
        assertEquals(setOf(LiveBudgetBasis.TOTAL, LiveBudgetBasis.REMAINING), choices.map { it.basis }.toSet())
        choices.forEach { choice ->
            assertEquals(source.id, choice.sessionId)
            assertTrue(AssistantLiveBudget.matchesChoice(choice, source))
            val resolved = AssistantIntentOrchestrator.resolve(choice.prompt, world(), AssistantContextSelection("session", source.id))!!
            assertEquals(choice.basis, (resolved.intent as AssistantExecutableIntent.LiveBudget).basis)
        }
    }

    @Test fun choosingFromAnOldTurnCannotRetargetAnotherSessionOrIgnoreAValidatedSet() {
        val resolution = AssistantLiveBudget.resolve("Raccourcis ma séance à 20 minutes", world(), null)!!
        val choice = AssistantLiveBudget.decodeChoice(resolution.followUps.first().target)!!
        val step = plan.steps.first()
        val revised = source.copy(actual = listOf(SetResult("SYNTHETIC-validated", step.id, step.exercise,
            step.block, 1, clock.wall, step.load, reps = 3)))
        assertFalse(AssistantLiveBudget.matchesChoice(choice, revised))
        assertFalse(AssistantLiveBudget.matchesChoice(choice, source.copy(id = "other")))
        assertFalse(AssistantLiveBudget.matchesChoice(choice, source.copy(finished = clock.wall + 1)))
        assertFalse(AssistantLiveBudget.matchesChoice(choice, null))
        assertNull(AssistantLiveBudget.decodeChoice(AssistantLiveBudget.CHOICE_PREFIX + "{}"))
        assertNull(AssistantLiveBudget.decodeChoice(resolution.followUps.first().target + "x"))
    }

    @Test fun invalidMultipleNegativeAndSubtractiveBudgetsNeverBecomeANewSessionOrAnEdit() {
        listOf("Raccourcis ma séance de 20 minutes", "Raccourcis ma séance à -20 minutes au total",
            "Raccourcis ma séance à 20min ou 30min au total", "Raccourcis ma séance à 20min puis 30min au total",
            "Raccourcis ma séance à 0 minutes au total", "Raccourcis ma séance à 2000 minutes au total").forEach { text ->
            assertNull(text, AssistantIntentOrchestrator.resolve(text, world())?.intent)
        }
        assertNull(AssistantIntentOrchestrator.resolve("Ne raccourcis plus ma séance à 20 minutes au total", world()))
        assertNull(AssistantIntentOrchestrator.resolve("Ne raccourcis pas ma séance à 20 minutes au total", world()))
        assertNull(AssistantLiveBudget.resolve("Raccourcis ma séance à 20 minutes au total", world(emptyList()), null))
        assertNull(AssistantLiveBudget.resolve("Réduis le repos de ma séance à 2 minutes", world(), AssistantContextSelection("session", source.id)))
        assertNull(AssistantLiveBudget.resolve("Il me reste vingt minutes de repos", world(), null))
        assertNull(AssistantLiveBudget.resolve("Pourquoi raccourcir ma séance à 20 minutes au total ?", world(), null))
        assertNull(AssistantLiveBudget.resolve("Il me reste 20 minutes pour préparer ma prochaine séance", world(), null))
    }

    @Test fun aSelectedHistoricalSessionAndMultipleOpenSessionsNeverSilentlyChooseAnActiveTarget() {
        val selected = AssistantContextSelection("session", "historical")
        assertNull(AssistantLiveBudget.resolve("Raccourcis ma séance à 20 minutes au total", world(), selected)!!.intent)
        assertNull(AssistantLiveBudget.resolve("Raccourcis ma séance à 20 minutes au total",
            world(listOf(source, source.copy(id = "other"))), null)!!.intent)
    }

    @Test fun nativeAndLocalUseTheSameBudgetAndTheModelCannotChooseAnUnstatedOrOppositeBasis() {
        val text = "Raccourcis ma séance à 20 minutes au total"
        fun args(quote: String, basis: String? = null, minutes: Int = 20) = buildJsonObject {
            put("operation", "shorten_live_session"); put("quote", quote); put("minutes", minutes)
            basis?.let { put("budget_basis", it) }
        }
        val local = AssistantLiveBudget.resolve(text, world(), null)!!
        assertEquals(local.intent, AssistantStructuredActions.resolve(args(text, "total"), text, world(), null)!!.intent)
        assertNull(AssistantStructuredActions.resolve(args(text, "remaining"), text, world(), null))
        assertNull(AssistantStructuredActions.resolve(args(text, "total", 21), text, world(), null))
        val ambiguous = "Raccourcis ma séance à 20 minutes"
        assertNull(AssistantStructuredActions.resolve(args(ambiguous, "total"), ambiguous, world(), null))
        val native = AssistantStructuredActions.resolve(args(ambiguous), ambiguous, world(), null)!!
        assertNull(native.intent)
        assertEquals(2, native.followUps.size)
    }
}
