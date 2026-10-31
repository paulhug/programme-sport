package com.programmesport.adaptive

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.programmesport.healtharchive.HealthDataFiles
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * D-16 (revue des états vides, GLM) : une archive Santé absente est une **absence honnête**, pas une
 * panne. L'écran dit « Aucune donnée Santé pour l'instant » et propose une seule action réelle,
 * « Connecter une source » ; « indisponible » reste réservé à une vraie erreur de lecture. La visite
 * seule ne crée ni archive ni clé (lecteur passif, comme la bande Santé du Fil).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class HealthEmptyState2027Test {
    @get:Rule val compose=createComposeRule()

    @Test fun absentArchiveSaysNoDataAndOffersToConnectASource() {
        val base=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir=File(base.cacheDir,"synthetic-health-empty-${UUID.randomUUID()}").apply { mkdirs() }
        val context=object:android.content.ContextWrapper(base) {
            override fun getApplicationContext():android.content.Context=this
            override fun getNoBackupFilesDir():File=dir
        }
        var sources=0
        HealthDataFiles.close()
        try {
            compose.setContent {
                CompositionLocalProvider(LocalContext provides context) {
                    MaterialTheme { Health2027({ sources++ }, {}, { _, _ -> }) }
                }
            }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Aucune donnée Santé pour l'instant").fetchSemanticsNodes().isNotEmpty()
            }
            // L'absence n'est jamais dite « indisponible » : ce mot reste réservé à une vraie erreur.
            compose.onNodeWithText("Archive santé indisponible").assertDoesNotExist()
            // Une seule action réelle : ouvrir la synchronisation des sources.
            compose.onNodeWithText("Connecter une source").performClick()
            assertEquals(1, sources)
            // Lecteur passif : la visite seule n'a créé aucune archive ni aucune clé.
            assertTrue("la visite ne doit rien créer: ${dir.listFiles().orEmpty().toList()}", dir.listFiles().orEmpty().isEmpty())
        } finally {
            HealthDataFiles.close()
            dir.delete()
        }
    }
}
