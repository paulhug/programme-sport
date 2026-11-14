package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.lifecycle.ViewModelProvider
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.programmesport.healtharchive.HealthDataFiles
import com.programmesport.healtharchive.HealthDataStore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Retour de recette 0.37, point 8 : « Chaque entrée doit ouvrir exactement le bon écran. »
 *
 * ## Pourquoi ce fichier
 *
 * « Carte corporelle » a ouvert « Parcours » pendant deux cycles. Le défaut n'était pas
 * subtil : l'entrée appelait `onTab(3)`, c'est-à-dire le planificateur d'itinéraires, alors
 * que son libellé et son sous-titre décrivaient la silhouette. Il a survécu parce que le seul
 * test qui touchait cette feuille vérifiait que les **entrées existent** — leurs testTags —
 * jamais ce qu'elles ouvrent. Un libellé peut donc désigner n'importe quoi sans qu'une suite
 * verte s'en aperçoive.
 *
 * Ces tests ferment cet angle mort : chaque destination est ouverte, puis identifiée par un
 * texte que **seul** l'écran attendu produit. Le titre de page convient, à condition de ne pas
 * être le libellé de l'entrée elle-même : « Programmes » ouvre un écran intitulé
 * « Programmes », donc on vérifie son sous-titre, faute de quoi le test passerait même si
 * l'entrée n'ouvrait rien du tout.
 *
 * ## La règle, pour les cycles suivants
 *
 * Une refonte de navigation ne doit rendre aucune destination inatteignable. Ajouter une
 * entrée sans ajouter sa ligne ici recrée exactement l'angle mort qui a coûté deux cycles.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class NavigationRoutesTest {
    // Queue recomposition on the owner thread; v1's Unconfined dispatcher can resume
    // a flow collection on an IO producer and touch ViewRootImpl from that thread.
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded
        }
        return vm
    }

    private fun awaitText(marker: String) =
        compose.awaitOrDump("« $marker » affiché", 20_000) {
            compose.onAllNodesWithText(marker, substring = true).fetchSemanticsNodes().isNotEmpty()
        }

    private fun assertDestinationOpens(id:String, marker:String) {
        ready()
        compose.openProductDestination(id)
        awaitText(marker)
    }

    @Test fun `the bottom bar opens Today`() {
        ready()
        compose.onNodeWithTag("nav-training").performClick()
        compose.awaitOrDump("Entraînement affiché avant le retour Aujourd’hui") {
            compose.onAllNodesWithTag("training-next-session").fetchSemanticsNodes().isNotEmpty()
        }
        compose.todaySurfaceNodes().assertCountEquals(0)
        compose.onNodeWithTag("nav-today").performClick()
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("la surface Aujourd’hui affichée") {
            compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun `the bottom bar opens the goals trajectory`() {
        ready()
        compose.openProductDestination("coach")
        awaitText("Une trajectoire commune à tes objectifs")
    }

    @Test fun `the bottom bar opens the assistant`() {
        ready()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(20000) {
            compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun `the bottom bar opens progress`() {
        ready()
        compose.openProductDestination("progress")
        awaitText("Lire le chemin parcouru. Choisir la suite.")
    }

    @Test fun `the product hub opens settings`() = assertDestinationOpens("settings", "Ton application, tes repères, tes données.")

    @Test fun `the product hub opens the exercise library`() =
        assertDestinationOpens("exercises", "fiches consultables sans connexion")

    /** The historical programs route opens Ambitions; existing preparations remain reachable. */
    @Test fun `the product hub opens the programmes hub`() {
        assertDestinationOpens("programs", "Tes ambitions")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performClick()
        awaitText("Ce que tu suis, ce que tu peux commencer.")
    }

    @Test fun `the product hub opens guided tests`() = assertDestinationOpens("tests", "Tes résultats dans le temps")

    @Test fun `the product hub opens routes`() {
        ready()
        compose.openProductDestination("routes")
        compose.awaitOrDump("la carte Outdoor affichée") {
            compose.onAllNodesWithTag("outdoor-map-screen").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("outdoor-map-screen").assertExists()
        compose.onNodeWithText("Tracer un parcours").assertExists()
    }

    @Test fun `the product hub opens the local health destination and keeps imports in the source hub`() {
        // Native SQLCipher/Keystore remain a device check. Install only the existing
        // private test cache with synthetic SQLite, then navigate through real SportApp.
        val helper = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(compose.activity)
            .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
            }).build())
        val cache = HealthDataFiles::class.java.getDeclaredField("instance").apply { isAccessible = true }
        val previous = cache.get(HealthDataFiles)
        try {
            cache.set(HealthDataFiles, HealthDataStore(helper.writableDatabase))
            assertDestinationOpens("health", "Sources et imports")
            compose.onAllNodesWithText("Lire toute la période").assertCountEquals(0)
            compose.onNodeWithText("Sources et imports").performScrollTo().performClick()
            awaitText("Ton historique, relié à ses origines.")
        } finally { cache.set(HealthDataFiles, previous); helper.close() }
    }


    /**
     * Le défaut nommé par la recette : cette entrée ouvrait le planificateur de parcours.
     * Le marqueur choisi est propre à la carte corporelle et absent de l'écran Parcours.
     */
    @Test fun `the product hub opens the body map and not the route planner`() {
        ready()
        compose.openProductDestination("body")
        awaitText("Cette carte ne mesure pas la fatigue musculaire")
        compose.onAllNodesWithText("À ciel ouvert · préparez votre prochaine sortie", substring = true).assertCountEquals(0)
    }

    @Test fun `the product hub opens the profile`() = assertDestinationOpens("profile", "Ton application, tes repères, tes données.")

    /** Le sous-titre propre à la destination, comme au-dessus. */
    @Test fun `the product hub opens synchronisation`() =
        assertDestinationOpens("sync", "Ton historique, relié à ses origines.")

    /**
     * Le chercheur de fonctions est la seconde porte vers les mêmes écrans. Une refonte qui
     * renomme un identifiant d'un côté et pas de l'autre y est invisible — c'est précisément ce
     * qui s'était produit pour « running-program ».
     */
    @Test fun `the feature finder opens the body map`() {
        ready()
        compose.onNodeWithTag("find-feature").performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Que cherches-tu ?").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Que cherches-tu ?").performTextReplacement("corps")
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Carte corporelle").fetchSemanticsNodes().isNotEmpty()
        }
        // `onLast`, pas `onFirst` : le chercheur est un dialogue, donc une seconde fenêtre
        // sémantique par-dessus celle de l'activité. « Carte corporelle » est aussi le titre du
        // dialogue qui s'ouvre ensuite et le libellé d'une tuile ailleurs dans l'application ;
        // viser le premier nœud, c'est viser la fenêtre du dessous, dont le dialogue masque
        // les clics. Tout le reste de cette suite utilise déjà `onLast` pour cette raison.
        compose.onAllNodesWithText("Carte corporelle").onLast().performClick()
        awaitText("Cette carte ne mesure pas la fatigue musculaire")
    }

    @Test fun `the quick access shortcut for tests opens the tests screen`() {
        ready()
        compose.openProductDestination("tests")
        awaitText("Tes résultats dans le temps")
    }

    /**
     * Même angle mort que « Carte corporelle », dans sa forme la plus discrète.
     *
     * Le Centre de synchronisation posait `modal = "health-connect"` et
     * `modal = "file-import"`, deux valeurs qu'aucune branche du `when (modal)` ne traitait.
     * Ses deux seules actions refermaient donc le centre sans rien ouvrir, pendant tout le
     * cycle 0.37. Un `when` sans `else` n'échoue pas : il ne fait rien. `check_modal_routes`
     * ferme la porte à la compilation ; ces deux tests la ferment à l'exécution.
     */
    private fun openSyncHub() {
        ready()
        compose.openProductDestination("sync")
        awaitText("Ton historique, relié à ses origines.")
    }

    @Test fun `the sync hub actually opens Health Connect`() {
        openSyncHub()
        compose.openSyncDiagnostics()
        compose.onNodeWithText("Ouvrir Health Connect").performScrollTo().performClick()
        awaitText("Retrouve tes activités, tes nuits et tes mesures")
    }

    @Test fun `the sync hub actually opens Samsung Health`() {
        openSyncHub()
        val advanced = compose.onNodeWithTag("health-sync-advanced").performScrollTo()
        if (advanced.fetchSemanticsNode().config[SemanticsProperties.ToggleableState] == ToggleableState.Off) advanced.performClick()
        advanced.assertIsOn()
        compose.onNodeWithText("Samsung Health").performScrollTo().performClick()
        if (BuildConfig.SAMSUNG_HEALTH_SDK) {
            // The normal entry now owns the import settings. In the JVM the native
            // SQLCipher boundary is unavailable: the proven reader must remain reachable.
            compose.awaitOrDump("import Samsung disponible même sans magasin natif") {
                compose.onAllNodes(hasText("Importer / choisir la période") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Importer / choisir la période").performScrollTo().performClick()
            awaitText("Autoriser cette famille")
            compose.onNodeWithText("Lire une page").performScrollTo().assertIsEnabled()
        } else awaitText("Health Connect reste disponible.")
        compose.todaySurfaceNodes().assertCountEquals(0)
    }

    @Test fun `the sync hub actually opens the file import`() {
        openSyncHub()
        // File imports sit in the « Fichiers » source card, under « Réglages avancés », folded until opened.
        compose.openSyncAdvanced()
        if (compose.onAllNodesWithText("Importer une activité").fetchSemanticsNodes().isEmpty())
            compose.onNodeWithTag("source-files").performScrollTo().performClick()
        compose.onNodeWithText("Importer une activité").performScrollTo().performClick()
        awaitText("Fichiers TCX, dont les exports Strava")
        compose.todaySurfaceNodes().assertCountEquals(0)
    }

    /**
     * L'écran affichait « Synchronisation terminée avec succès » dès la pression du bouton,
     * et « Prêt à synchroniser » une minute après. Tant qu'aucune tentative n'a eu lieu, il
     * doit le dire.
     */
    @Test fun `the sync hub does not claim a synchronisation that never happened`() {
        openSyncHub()
        compose.openSyncDiagnostics()
        compose.assertTagShowsText("sync-last-run", "Jamais synchronisé depuis cet appareil.")
    }
}
