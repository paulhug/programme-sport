package com.programmesport.adaptive

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import com.programmesport.HealthAccess
import com.programmesport.HealthAvailability
import com.programmesport.HealthCategory
import com.programmesport.HealthGateway
import com.programmesport.HealthReadResult
import com.programmesport.HealthWindow
import com.programmesport.SyncRunOutcome
import com.programmesport.SyncRuns
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * `Centre de synchronisation → Vérifier maintenant` fermait l'application. Le test qui
 * manquait.
 *
 * ## Le défaut, et pourquoi une suite verte ne l'a pas vu
 *
 * Le cycle 0.38 a livré les comptes rendus de synchronisation : `AppModel.recordSyncRun`
 * écrit `repo.put("sync_run", …)`, `DataInventory` protège « sync_run » de l'effacement par
 * catégorie, `Snapshot.syncRuns` le relit. Personne n'a ajouté « sync_run » à
 * [com.programmesport.Journal.kinds], et `Repository.append` termine par
 * `require(Journal.validate(…).isEmpty())`. Chaque appui jetait donc une
 * `IllegalArgumentException`, dans un `scope.launch` de composition que rien ne protégeait :
 * elle atteignait le fil principal, et Android fermait l'application.
 *
 * Trois raisons, toutes structurelles, pour qu'aucun test ne l'attrape :
 *
 *  1. `data-local` n'a aucune suite : le trajet `put` → `append` → `Journal.validate` n'est
 *     exercé que par les parcours `app-ui`.
 *  2. Aucun parcours n'appuyait sur ce bouton. `NavigationRoutesTest` ouvrait le centre et
 *     vérifiait la phrase « Jamais synchronisé » — l'écran avant l'action, jamais l'action.
 *  3. Le fournisseur de santé n'était pas remplaçable : toute la suite tournait sur un
 *     fournisseur absent, donc sur un seul des chemins possibles.
 *
 * Les trois sont fermées ici : le fournisseur est scripté ([ScriptedHealthGateway]), chaque
 * état d'une source est joué, et l'assertion porte sur ce qui manquait — **l'application est
 * toujours là, et elle dit ce qui s'est réellement passé**.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class SyncCrashRegressionTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    /**
     * La source scriptée est posée **avant** la règle Compose, donc avant que l'activité ne
     * construise le modèle de vue. Voir [InstalledHealthGateway] : c'est le seul moment où
     * elle arrive à temps, et s'en remettre à une sous-classe d'application nommée dans
     * `@Config` n'a pas fonctionné — toute la suite a tourné sur le fournisseur réel.
     */
    @get:Rule val rules: RuleChain =
        RuleChain.outerRule(InstalledHealthGateway(ScriptedHealthGateway)).around(compose)

    @Before fun resetGateway() {
        ScriptedHealthGateway.reset()
    }

    /**
     * Et aussi après. Le fournisseur est statique, et la règle apprise à ses dépens au cycle
     * 0.38 vaut ici : un test qui modifie un réglage partagé le remet comme il l'a trouvé —
     * l'activité de la classe suivante démarre avant son `@Before`.
     */
    @After fun clearGateway() {
        ScriptedHealthGateway.reset()
    }

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        compose.awaitOrDump("la barre de navigation dessinée") {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() &&
                vm.state.value.loaded
        }
        return vm
    }

    private fun openSyncHub(): AppModel {
        val vm = ready()
        compose.onNodeWithTag("nav-more").performClick()
        compose.awaitOrDump("la feuille « Plus » ouverte") {
            compose.onAllNodesWithTag("more-Synchronisation").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("more-Synchronisation").performScrollTo().performClick()
        compose.awaitOrDump("le Centre de synchronisation ouvert") {
            compose.onAllNodesWithText("Vos sources locales", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        return vm
    }

    /**
     * Appuie sur le bouton et attend qu'un compte rendu soit consigné — pas qu'il soit beau.
     *
     * Deux précautions, apprises du premier passage en CI.
     *
     *  · Attendre que le bouton porte son libellé au repos avant de cliquer : pendant une
     *    vérification il affiche « Vérification en cours… », et viser l'ancien libellé échoue
     *    sur « aucun nœud » quinze secondes plus tard.
     *  · Réessayer si rien n'a été consigné : le verrou de lecture est partagé avec la
     *    synchronisation automatique, et une lecture déjà en cours fait — délibérément —
     *    renoncer à écrire un compte rendu plutôt qu'en inventer un.
     */
    private fun check(vm: AppModel) {
        // Trois tentatives de cinq secondes, pas cinq de quinze. Les bornes comptent : ce
        // parcours appuie jusqu'à quatre fois par test et douze tests l'emploient ; des
        // attentes généreuses y transforment un défaut en vingt minutes de CI sans résultat,
        // c'est-à-dire en un échec qui cache ce qu'il a trouvé.
        repeat(3) {
            compose.awaitOrDump("le bouton de vérification au repos", 5_000) {
                compose.onAllNodesWithText("Vérifier maintenant").fetchSemanticsNodes().isNotEmpty()
            }
            val before = ScriptedHealthGateway.calls.get()
            compose.onNodeWithText("Vérifier maintenant").performScrollTo().performClick()
            try {
                // Deux conditions, et dans cet ordre : la source a réellement été consultée,
                // puis un compte rendu existe. La première seule distingue « la source a
                // répondu qu'elle est indisponible » de « on n'a pas regardé », qui est
                // exactement la confusion que ce cycle corrige dans le produit.
                compose.awaitOrDump("la source consultée après l'appui", 5_000) {
                    ScriptedHealthGateway.calls.get() > before
                }
                compose.awaitOrDump("un compte rendu consigné pour Health Connect", 5_000) {
                    SyncRuns.latest(vm.state.value.syncRuns, "health_connect") != null
                }
                return
            } catch (_: AssertionError) {
                // Lecture concurrente : le produit renonce à écrire plutôt que d'inventer un
                // compte rendu. On retente, c'est le comportement attendu.
            }
        }
        throw AssertionError("aucune vérification aboutie après trois tentatives.\n" + compose.screen())
    }

    private fun outcome(vm: AppModel) =
        SyncRuns.latest(vm.state.value.syncRuns, "health_connect")?.outcome

    /**
     * L'assertion qui manquait. Sous Robolectric un crash du fil principal fait échouer le
     * test ; on vérifie en plus que l'écran répond encore, pour qu'un échec silencieux de la
     * composition ne passe pas pour une réussite.
     */
    private fun assertStillAlive() {
        compose.awaitOrDump("l'écran toujours vivant après la vérification") {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Vos sources locales", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
    }

    // ---------------------------------------------------------------------------------------
    // D'abord : le câblage. Sans lui, tout le reste mesure autre chose.
    // ---------------------------------------------------------------------------------------

    /**
     * L'importeur de l'application voit-il bien la source scriptée ?
     *
     * Sans ce test, une erreur de câblage rend exactement le même symptôme qu'une source
     * absente — c'est ce qui a rendu le premier passage de cette suite illisible. Il tourne
     * sans interface : s'il échoue, le problème n'est pas dans l'écran.
     */
    @Test fun `the application importer really reads the scripted source`() {
        ScriptedHealthGateway.respond = {
            HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.STEPS))
        }
        // Quatre constats, dans cet ordre, parce que chacun disculpe le suivant. Le run 140 a
        // échoué sur le dernier seul : « la source n'a pas été interrogée » décrit aussi bien
        // un câblage manquant qu'un verrou déjà pris, et les deux se réparent ailleurs.
        val app = compose.activity.application
        assertEquals(
            "l'application de test doit être celle du @Config",
            TestSportApplication::class.java.name,
            app.javaClass.name,
        )
        // Sonde sans verrou : `inspectAccess` interroge la source directement, sans passer par
        // le verrou de lecture partagé. Si elle répond, le câblage est bon.
        assertEquals(
            "la source de l'application doit être la source scriptée",
            HealthAvailability.AVAILABLE,
            runBlocking { (app as SportApplication).healthAuto.inspectAccess() }.availability,
        )
        val vm = ready()
        runBlocking { vm.health.refresh() }
        val state = vm.health.state.value
        assertFalse("aucune lecture concurrente ne doit bloquer ce test", state.skipped)
        assertTrue("la source scriptée doit avoir été interrogée", ScriptedHealthGateway.calls.get() > 0)
        assertEquals(HealthAvailability.AVAILABLE, state.access?.availability)
        assertEquals(setOf(HealthCategory.STEPS), state.access?.granted)
    }

    // ---------------------------------------------------------------------------------------
    // Les états d'une source, l'un après l'autre. Aucun ne doit fermer l'application.
    // ---------------------------------------------------------------------------------------

    /** Un état scripté de la source, l'issue attendue, et un mot que la phrase doit contenir. */
    private data class SourceState(
        val name: String,
        val respond: suspend () -> HealthAccess,
        val outcome: SyncRunOutcome,
        val sentenceContains: String,
    )

    /**
     * Les sept états d'une source, dans une seule activité.
     *
     * Sept tests distincts seraient plus jolis à lire dans un rapport, et sept fois plus
     * chers : chacun lance `MainActivity` sous Robolectric, ce qui domine largement le coût
     * de la suite. Un test qui allonge le gate au point qu'on doute de son résultat ne vaut
     * pas sa lisibilité dans un rapport.
     *
     * Rien n'est perdu au diagnostic : chaque assertion nomme l'état concerné, et enchaîner
     * les états dans une même session vérifie en prime ce qu'aucun test isolé ne pouvait
     * voir — qu'un état n'en contamine pas le suivant.
     */
    @Test fun `no state of the source closes the application`() {
        val states = listOf(
            SourceState("source absente", { HealthAccess(HealthAvailability.UNAVAILABLE) },
                SyncRunOutcome.UNAVAILABLE, "pas disponible"),
            SourceState("fournisseur à mettre à jour", { HealthAccess(HealthAvailability.UPDATE_REQUIRED) },
                SyncRunOutcome.UNAVAILABLE, "pas disponible"),
            // Un refus n'est pas une panne : la phrase doit envoyer accorder une autorisation,
            // pas faire croire que la source est cassée.
            SourceState("aucune catégorie autorisée", { HealthAccess(HealthAvailability.AVAILABLE, emptySet()) },
                SyncRunOutcome.REFUSED, "autorisation"),
            // Le défaut de la 0.37 : « terminée avec succès » sans qu'un élément soit entré au
            // journal. « Terminée » reste réservé à l'import confirmé.
            SourceState("rien de nouveau",
                { HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.STEPS)) },
                SyncRunOutcome.NOTHING_NEW, "rien de nouveau"),
            SourceState("exception du fournisseur", { throw IllegalStateException("fournisseur en panne") },
                SyncRunOutcome.FAILED, "le journal local n'est pas affecté"),
            // `NoClassDefFoundError` est une `Error`, pas une `Exception` : c'est ce qu'un
            // fournisseur Health Connect absent du système produit au premier appel, et le
            // `catch (_: Exception)` de l'écran la laissait passer jusqu'au fil principal.
            SourceState("Error du fournisseur", { throw NoClassDefFoundError("HealthConnectClient") },
                SyncRunOutcome.FAILED, "le journal local n'est pas affecté"),
            SourceState("autorisation retirée en cours de route", { throw SecurityException("retirée") },
                SyncRunOutcome.FAILED, "le journal local n'est pas affecté"),
        )
        ScriptedHealthGateway.respond = states.first().respond
        val vm = openSyncHub()
        states.forEach { state ->
            ScriptedHealthGateway.respond = state.respond
            check(vm)
            assertStillAlive()
            // Attendre l'issue plutôt que l'affirmer : `check` rend la main dès qu'un compte
            // rendu existe, et il en existe déjà un depuis l'état précédent. C'est la
            // recomposition qui porte la nouvelle valeur jusqu'à l'écran.
            compose.awaitOrDump("l'issue attendue pour « ${state.name} »", 8_000) {
                outcome(vm) == state.outcome
            }
            compose.awaitOrDump("la phrase attendue pour « ${state.name} »", 8_000) {
                compose.onAllNodesWithText(state.sentenceContains, substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    // ---------------------------------------------------------------------------------------
    // Ce que la répétition et la fermeture doivent donner
    // ---------------------------------------------------------------------------------------

    @Test fun `checking repeatedly keeps one report per source, not one per tap`() {
        // Chaque vérification remplace le compte rendu de la source : la clé du journal est
        // l'identifiant du connecteur. Quatre appuis, une entrée.
        ScriptedHealthGateway.respond = { HealthAccess(HealthAvailability.UNAVAILABLE) }
        val vm = openSyncHub()
        repeat(4) { check(vm) }
        assertStillAlive()
        assertEquals("un compte rendu par source, pas par appui",
            1, vm.state.value.syncRuns.count { it.connectorId == "health_connect" })
    }

    @Test fun `a state that changes between two checks is reflected, not remembered`() {
        ScriptedHealthGateway.respond = { HealthAccess(HealthAvailability.UNAVAILABLE) }
        val vm = openSyncHub()
        check(vm)
        assertEquals(SyncRunOutcome.UNAVAILABLE, outcome(vm))
        ScriptedHealthGateway.respond = {
            HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.STEPS))
        }
        compose.onNodeWithText("Vérifier maintenant").performScrollTo().performClick()
        compose.awaitOrDump("le compte rendu mis à jour") {
            outcome(vm) == SyncRunOutcome.NOTHING_NEW
        }
        assertStillAlive()
    }

    @Test fun `the report survives closing and reopening the screen`() {
        // Le second défaut de la 0.37 : l'information vivait dans une variable locale de
        // l'écran et disparaissait à sa fermeture.
        ScriptedHealthGateway.respond = { HealthAccess(HealthAvailability.UNAVAILABLE) }
        val vm = openSyncHub()
        check(vm)
        // `nav-today` plutôt que « Retour » : `goToTab` remet `syncHubOpen` à faux, donc la
        // fermeture est celle du code de production, et le repère ne dépend pas d'un libellé
        // partagé par une dizaine d'écrans.
        compose.onNodeWithTag("nav-today").performClick()
        compose.awaitOrDump("le centre refermé") {
            compose.onAllNodesWithText("Vos sources locales", substring = true)
                .fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("nav-more").performClick()
        compose.awaitOrDump("la feuille « Plus » rouverte") {
            compose.onAllNodesWithTag("more-Synchronisation").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("more-Synchronisation").performScrollTo().performClick()
        compose.awaitOrDump("le centre rouvert") {
            compose.onAllNodesWithText("Vos sources locales", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertNotNull("le compte rendu doit survivre à la fermeture de l'écran",
            SyncRuns.latest(vm.state.value.syncRuns, "health_connect"))
        compose.onNodeWithTag("sync-last-run").assertTextContains("Dernière tentative", substring = true)
    }

    // ---------------------------------------------------------------------------------------
    // La frontière elle-même
    // ---------------------------------------------------------------------------------------

    @Test fun `a failing write is reported instead of closing the application`() {
        // La cause racine est corrigée ; la frontière doit tenir même si une autre écriture
        // venait à échouer un jour. Un `kind` inconnu reproduit exactement l'échec d'origine.
        val vm = openSyncHub()
        runBlocking {
            runGuarded(vm, "l'écriture du compte rendu") {
                vm.repo.put("kind_inexistant", "x", "{}")
            }
        }
        assertStillAlive()
        assertTrue("la personne doit lire ce qui a échoué",
            vm.message.value.orEmpty().contains("Échec de l'écriture du compte rendu"))
        assertNotNull("le mode développeur doit avoir sa trace", vm.lastScreenFailure.value)
    }
}

/**
 * Un fournisseur Health Connect dont le test décide la réponse.
 *
 * Statique par nécessité : Robolectric construit l'application avant que le test puisse la
 * joindre, et la source de santé de l'application est résolue au lancement de l'activité.
 * [InstalledHealthGateway] la pose juste avant, [resetGateway] la remet à l'état par défaut
 * avant chaque test — un réglage laissé derrière soi est ce qui a coûté six tours de CI au
 * cycle 0.38.
 */
object ScriptedHealthGateway : HealthGateway {
    private val absent: suspend () -> HealthAccess = { HealthAccess(HealthAvailability.UNAVAILABLE) }

    /**
     * Combien de fois la source a réellement été interrogée. C'est ce compteur qui distingue
     * « la source a répondu » de « personne n'a regardé » — sans lui, un verrou de lecture déjà
     * pris et une source absente produisent le même symptôme, et c'est ce qui a rendu le
     * premier passage de cette suite illisible.
     */
    val calls = java.util.concurrent.atomic.AtomicInteger(0)

    /** Ce que la source répond. Nommé autrement que [access] : une propriété et une fonction
     *  de même nom compilent, et rendent illisible lequel des deux est lu. */
    var respond: suspend () -> HealthAccess = absent

    fun reset() {
        respond = absent
        calls.set(0)
    }

    override suspend fun access(): HealthAccess {
        // Incrémenté AVANT l'appel : un scénario qui lève une exception a tout de même été
        // consulté, et le test doit pouvoir le constater.
        calls.incrementAndGet()
        return respond.invoke()
    }

    override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow) =
        HealthReadResult(emptyList())

    override suspend fun disconnect() = Unit
}
