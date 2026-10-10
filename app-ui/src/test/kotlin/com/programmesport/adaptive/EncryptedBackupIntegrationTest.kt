package com.programmesport.adaptive

import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EncryptedBackupIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** Voir UiJourneyTest.openFromMore : « Profil » n'est plus un onglet depuis la 0.34. */
    private fun openSurface(id: String) { compose.openProductDestination(id) }


    private fun idle(model: AppModel) {
        compose.waitUntil(20000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !model.busy.value
        }
    }

    @Test
    fun encryptedExportWrongPasswordAndExplicitRestore() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val resolver = shadowOf(compose.activity.application.contentResolver)
        // Today commits daily/week references asynchronously. Finish that entry, then
        // leave it before resetting the fixture: backup equality needs a stable journal,
        // not a race between its two real automatic editorial writes and the export.
        compose.awaitOrDump("la phrase et le titre Today engagés avant la fixture de sauvegarde") {
            compose.onAllNodesWithTag("today-epigraph").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
        }
        openSurface("settings")
        compose.repositoryFixture { model.repo.reset() }
        compose.repositoryFixture {
            val activity =
                Activity(
                    "protected",
                    "walk",
                    System.currentTimeMillis(),
                    "UTC",
                    duration = 90,
                    sources =
                        listOf(
                            Source(Origin.MANUAL, "Essai chiffré", at = System.currentTimeMillis())
                        ),
                )
            model.repo.put("activity", activity.id, Codec.json.encodeToString(activity))
        }
        val before = compose.repositoryFixture { model.repo.backup() }
        val uri = Uri.parse("content://backup-test/portable.psbackup")
        val output = ByteArrayOutputStream()
        resolver.registerOutputStream(uri, output)
        compose.runOnIdle {
            model.prepareBackupExport("Une longue phrase de test".toCharArray())
            model.exportBackup(uri)
        }
        idle(model)
        assertTrue(model.message.value, EncryptedBackup.isEncrypted(output.toByteArray()))
        resolver.registerInputStream(uri, ByteArrayInputStream(output.toByteArray()))
        compose.runOnIdle { model.inspect(uri) }
        idle(model)
        assertTrue(model.backupNeedsPassword.value)
        assertNull(model.prepared.value)
        val wrong = "Un mot de passe incorrect".toCharArray()
        compose.runOnIdle { model.unlockBackup(wrong) }
        idle(model)
        assertTrue(wrong.all { it == '\u0000' })
        assertNull(model.prepared.value)
        assertTrue(model.backupNeedsPassword.value)
        assertEquals(before.entries, compose.repositoryFixture { model.repo.backup() }.entries)
        compose.runOnIdle { model.unlockBackup("Une longue phrase de test".toCharArray()) }
        idle(model)
        assertFalse(model.backupNeedsPassword.value)
        assertEquals(before.entries, model.prepared.value?.entries)
        // Decryption only prepares a preview; replacing the journal is a separate action.
        assertEquals(0L, model.dataEpoch.value)
        compose.runOnIdle { model.restore() }
        idle(model)
        assertEquals(1L, model.dataEpoch.value)
    }

    @Test
    fun cancellationDiscardsPendingSecretAndImport() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val uri = Uri.parse("content://backup-test/cancelled.psbackup")
        val data = Codec.json.encodeToString(compose.repositoryFixture { model.repo.backup() }).toByteArray()
        shadowOf(compose.activity.application.contentResolver)
            .registerInputStream(
                uri,
                ByteArrayInputStream(
                    EncryptedBackup.encrypt(data, "Une phrase pour annuler".toCharArray())
                ),
            )
        compose.runOnIdle { model.inspect(uri) }
        idle(model)
        compose.runOnIdle { model.cancelBackupImport() }
        assertFalse(model.backupNeedsPassword.value)
        assertNull(model.prepared.value)
        compose.runOnIdle {
            model.prepareBackupExport("Une phrase pour annuler".toCharArray())
            model.exportBackup(null)
            model.exportBackup(uri)
        }
        assertFalse(model.busy.value)
        assertTrue(model.message.value.orEmpty().contains("Recommencez"))
    }

    @Test
    fun csvNeedsAnExplicitPlaintextConfirmationAndPasswordDialogExplainsRecovery() {
        openSurface("settings")
        compose.onNodeWithText("Ouvrir la gestion des données").performScrollTo()
            .assertIsDisplayed().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Exporter un CSV non chiffré").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Exporter un CSV non chiffré").performScrollTo().performClick()
        compose.onNodeWithText("Exporter un CSV non chiffré ?").assertExists()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Créer une sauvegarde chiffrée").performScrollTo().performClick()
        compose.onNodeWithText("Choisir le fichier").assertIsNotEnabled()
        compose.onNodeWithText("Mot de passe").performTextReplacement("Une phrase longue de test")
        compose
            .onNodeWithText("Confirmer le mot de passe")
            .performTextReplacement("Différente phrase ici")
        compose.onNodeWithText("Choisir le fichier").assertIsNotEnabled()
        compose
            .onNodeWithText("Confirmer le mot de passe")
            .performTextReplacement("Une phrase longue de test")
        compose.onNodeWithText("Choisir le fichier").assertIsEnabled()
    }
}
