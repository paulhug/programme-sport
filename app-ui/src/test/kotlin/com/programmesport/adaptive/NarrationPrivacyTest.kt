package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.health.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Réserves de réception Codex (PR #273) : révocation immédiate des récits, et aucun récit écrit sur le disque. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class NarrationRevocationRaceTest {
    @get:Rule val compose = createComposeRule()
    private val scene = HealthBriefScene(BriefMoment.MORNING, "Synthétique", "fixture", listOf(BriefLine("Fait synthétique", null)), null, "fixture", "fixture")

    @Test fun aReplyThatArrivesAfterTheRevocationIsNeverShown() {
        val reply = CompletableDeferred<String?>()
        var policy by mutableStateOf(NarrationPolicy(online = true, health = true))
        var asked = 0
        val narrator: suspend (FactNarrator.Scene, List<String>, String) -> String? = { _, _, _ -> asked++; reply.await() }
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalNarrate provides narrator, LocalNarrationPolicy provides policy) { HealthBrief2027(scene) {} }
        } }
        compose.waitUntil(5_000) { asked == 1 }
        compose.runOnIdle { policy = policy.copy(health = false) }   // consentement Santé retiré pendant l'appel
        compose.runOnIdle { reply.complete("Lecture arrivée trop tard") }
        compose.waitForIdle()
        compose.onNodeWithTag("health-brief-narrated").assertDoesNotExist()
        compose.onAllNodesWithText("Lecture arrivée trop tard", substring = true).assertCountEquals(0)
    }

    @Test fun theConsentPolicyHidesTheNarrativeEvenWhenTheNarratorStays() {
        var policy by mutableStateOf(NarrationPolicy(online = true, health = true))
        val narrator: suspend (FactNarrator.Scene, List<String>, String) -> String? = { _, _, _ -> "Lecture autorisée" }
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalNarrate provides narrator, LocalNarrationPolicy provides policy) { HealthBrief2027(scene) {} }
        } }
        compose.onNodeWithTag("health-brief-narrated").assertExists()
        compose.runOnIdle { policy = policy.copy(online = false) }
        compose.onNodeWithTag("health-brief-narrated").assertDoesNotExist()
    }
}

/** Le vrai parcours Paramètres : la politique d'AppModel, alimentée par les mêmes écritures que les interrupteurs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class NarrationSettingsRevocationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private val scene = HealthBriefScene(BriefMoment.MORNING, "Synthétique", "fixture", listOf(BriefLine("Fait synthétique", null)), null, "fixture", "fixture")

    @Test fun withdrawingTheHealthConsentInSettingsRemovesTheShownNarrativeAndBlocksNewOnes() {
        val vm = vm()
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitOrDump("journal", 20_000) { vm.state.value.loaded }
        // L'interrupteur « Accès Santé de l'Assistant » écrit les préférences de cette façon (AssistantSettingsScreen.update).
        // V1.1 (c26de146e) : le modèle du téléphone rédige par défaut, sans rien envoyer ; ce parcours porte sur le
        // consentement Santé EN LIGNE, donc le modèle local est désactivé pour que seul le chemin en ligne reste.
        compose.runOnIdle { vm.save("settings", "preferences", Codec.json.encodeToString(vm.state.value.settings.copy(assistantHealthAccess = true, localAssistantEnabled = false))) }
        compose.awaitOrDump("accès Santé enregistré", 20_000) { vm.state.value.settings.assistantHealthAccess && !vm.state.value.settings.localAssistantEnabled }
        compose.runOnIdle { vm.cloudPreferences.enabled = true; vm.cloudPreferences.healthConsent = true }
        compose.awaitOrDump("politique Santé ouverte", 10_000) { vm.narrationPolicy.value.health }
        val narrator: suspend (FactNarrator.Scene, List<String>, String) -> String? = { _, _, _ -> "Lecture synthétique autorisée" }
        compose.activity.setContent { MaterialTheme {
            // V1.1 (61e49f3ce) : remplacer le contenu de MainActivity ferme son autorité de gestes du journal, et la
            // politique de narration devient inactive. Cet hôte réinstalle la même liaison que MainActivity (autorité
            // liée à l'activité au premier plan, observation de présentation), sans rien contourner d'autre.
            val activity = compose.activity
            val gestures = remember { JournalGestureAuthority(generation = { 0L },
                allowed = { activity.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) },
                sourceGeneration = { vm.dataEpoch.value }) }
            SideEffect { vm.bindJournalGestureAuthority(gestures) }
            ObserveNarrationPresentation(vm)
            DisposableEffect(gestures) { onDispose { gestures.close() } }
            val policy by vm.narrationPolicy.collectAsState()
            CompositionLocalProvider(LocalNarrate provides narrator, LocalNarrationPolicy provides policy) { HealthBrief2027(scene) {} }
        } }
        compose.onNodeWithTag("health-brief-narrated").assertExists()
        // Même écriture que l'interrupteur « Santé avec l'Assistant en ligne » (AssistantSettingsScreen).
        compose.runOnIdle { vm.cloudPreferences.healthConsent = false }
        compose.onNodeWithTag("health-brief-narrated").assertDoesNotExist()
        // Et le narrateur réel refuse tout nouvel envoi Santé, sans réseau ni appel.
        kotlinx.coroutines.runBlocking { assertNull(vm.narrate(FactNarrator.Scene.HEALTH, listOf("Fait"), "Santé")) }
        // Réouverture puis retrait de l'accès Santé de l'Assistant : même effet.
        compose.runOnIdle { vm.cloudPreferences.healthConsent = true }
        compose.onNodeWithTag("health-brief-narrated").assertExists()
        compose.runOnIdle { vm.save("settings", "preferences", Codec.json.encodeToString(vm.state.value.settings.copy(assistantHealthAccess = false))) }
        compose.awaitOrDump("accès Santé retiré", 20_000) { !vm.narrationPolicy.value.health }
        compose.onNodeWithTag("health-brief-narrated").assertDoesNotExist()
        compose.runOnIdle { vm.cloudPreferences.enabled = false; vm.cloudPreferences.healthConsent = false }
    }
}

/** Stockage : rien de personnel sur le disque, la mémoire oublie ce qu'une révocation n'autorise plus. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class NarrationStorageTest {
    @Test fun previousVersionsCleartextNarrativesArePurgedAndCountersKept() {
        val prefs = ApplicationProvider.getApplicationContext<android.app.Application>().getSharedPreferences("assistant-narration-test", 0)
        prefs.edit().clear().putString("k:HEALTH:abc", "Ta nuit de 6 h 40").putString("order", "HEALTH:abc")
            .putString("day", "2026-11-01").putInt("count", 3).putInt("count-HEALTH", 1).commit()
        assertEquals(2, NarrationLegacy.purge(prefs))
        assertTrue(prefs.all.keys.none { it.startsWith("k:") || it == "order" })
        assertEquals(3, prefs.getInt("count", 0)); assertEquals(1, prefs.getInt("count-HEALTH", 0))
        assertFalse("aucune valeur restante ne contient de texte de récit", prefs.all.values.any { it.toString().contains("nuit") })
        assertEquals(0, NarrationLegacy.purge(prefs))
    }

    @Test fun theMemoryIsBoundedAndForgetsRevokedHealthNarratives() {
        val memory = NarrationMemory(capacity = 3)
        val open = NarrationPolicy(online = true, health = true)
        memory.put("h", FactNarrator.Scene.HEALTH, "santé"); memory.put("m", FactNarrator.Scene.MORNING, "matin")
        assertEquals("santé", memory.get("h", open))
        val noHealth = open.copy(health = false)
        assertNull("masqué dès la révocation", memory.get("h", noHealth))
        memory.forgetDisallowed(noHealth)
        assertNull("oublié, pas seulement masqué", memory.get("h", open))
        assertEquals("matin", memory.get("m", noHealth))
        listOf("a", "b", "c").forEach { memory.put(it, FactNarrator.Scene.PERIOD, it) }
        assertEquals(3, memory.size()); assertNull("au-delà de la capacité, le plus ancien part", memory.get("m", open))
        memory.forgetDisallowed(NarrationPolicy.NONE); assertEquals(0, memory.size())
    }

    @Test fun theNarratorSourceWritesNoNarrativeText() {
        // Garde de régression : le narrateur d'AppModel ne doit plus jamais écrire un texte de récit dans des préférences.
        val src = java.io.File("src/main/kotlin/com/programmesport/adaptive/AppModel.kt").readText()
        val body = src.substringAfter("internal suspend fun narrate(").substringBefore("internal fun onlineBackend(")
        assertFalse(body.contains("putString(\"k:"))
        assertTrue(body.contains("narrationMemory.put("))
    }
}
