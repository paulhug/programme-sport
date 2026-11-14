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
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createAndroidComposeRule<MainActivity>()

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
        // Today commits real daily/week observations before this export journey.
        // Preserve those exact facts: dataEpoch recreates Today after restore, and
        // deleting its observations here would legitimately record them again.
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("la phrase et le titre Today engagés avant la fixture de sauvegarde") {
            compose.onAllNodesWithTag("today-epigraph").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
        }
        openSurface("settings")
        val startup = compose.repositoryFixture { model.repo.backup() }
        assertEquals(2,startup.entries.size)
        assertTrue(startup.entries.all {it.kind=="editorial_shown" && !it.deleted})
        assertEquals(setOf(EditorialSlot.DAILY,EditorialSlot.WEEK_TITLE),startup.entries.map {
            Codec.json.decodeFromString<EditorialShown>(it.payload).slot
        }.toSet())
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
        // No ignored kinds: export/restore must keep both original observations and
        // this one activity, with every original event ID/payload/timestamp intact.
        assertEquals(startup.entries + before.entries.single {
            it.kind=="activity" && it.entity=="protected"
        },before.entries)
        val uri = Uri.parse("content://backup-test/portable.psbackup")
        val output = ByteArrayOutputStream()
        resolver.registerOutputStream(uri, output)
        // The export now proves what it announces: the provider's own bytes are read back,
        // so the stream it serves for verification must reflect what it actually kept.
        resolver.registerInputStreamSupplier(uri) { ByteArrayInputStream(output.toByteArray()) }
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
        // Exercise the real dialog callback as well as the VM's secret cleanup.
        // A failed decryption must explain the refusal inside the active dialog;
        // a snackbar behind its separate window cannot guide a safe retry.
        compose.onNodeWithText("Mot de passe").performTextReplacement("Un mot de passe incorrect")
        compose.onNodeWithText("Déchiffrer et vérifier").performClick()
        idle(model)
        try {
            compose.onNode(hasText(EncryptedBackup.FAILURE) and hasAnyAncestor(isDialog()))
                .assertIsDisplayed()
        } catch (failure: AssertionError) {
            throw AssertionError("Restore refusal visibility: busy=${model.busy.value}, error=${model.backupImportError.value}\n" +
                compose.onAllNodes(isRoot(), useUnmergedTree = true).printToString(maxDepth = 30), failure)
        }
        compose.onNodeWithText("Mot de passe").assertTextContains("Un mot de passe incorrect")
        compose.onAllNodesWithText("Saisis au moins 12 caractères.").assertCountEquals(0)
        assertNull(model.prepared.value)
        assertTrue(model.backupNeedsPassword.value)
        assertEquals(before.entries, compose.repositoryFixture { model.repo.backup() }.entries)
        compose.onNodeWithText("Mot de passe").performTextReplacement("Une longue phrase de test")
        compose.onNodeWithText("Déchiffrer et vérifier").performClick()
        idle(model)
        assertFalse(model.backupNeedsPassword.value)
        assertEquals(before.entries, model.prepared.value?.entries)
        // Decryption only prepares a preview; replacing the journal is a separate action.
        assertEquals(0L, model.dataEpoch.value)
        // This Room fixture intentionally proves the production fail-closed boundary
        // before assembling the same authenticated archive owner as LocalDatabase.open.
        compose.repositoryFixture {
            try {model.repo.restore(before);fail("A bare Room database must not restore without its encrypted return owner")}
            catch(refused:IllegalArgumentException) {assertEquals("AUTOMATIC_BACKUP_OWNER_UNAVAILABLE",refused.message)}
            assertEquals(before.entries,model.repo.backup().entries)
        }
        restoreOwner.attach((compose.activity.application as TestSportApplication).fixtureJournalDatabase)
        compose.runOnIdle { model.restore() }
        idle(model)
        assertEquals(model.message.value,1L, model.dataEpoch.value)
        compose.repositoryFixture {
            assertEquals(before.entries,model.repo.backup().entries)
            val points=model.repo.automaticJournalBackups()
            assertEquals(1,points.size)
            val previous=model.repo.prepareAutomaticJournalBackup(points.single().id)
            try {assertEquals(before.entries,previous.entries.toList())}
            finally {(previous.entries as? java.io.Closeable)?.close()}
        }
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
        assertTrue(model.message.value.orEmpty().contains("Recommence l"))
    }

    @Test
    fun truncatedProviderReadbackFailsHonestlyInsteadOfAnnouncingASuccessfulExport() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val resolver = shadowOf(compose.activity.application.contentResolver)
        // Today's automatic editorial writes must be settled before the journal is captured:
        // the assertion compares the journal across the failed export, not across those writes.
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("la phrase et le titre Today engagés avant la fixture tronquée") {
            compose.onAllNodesWithTag("today-epigraph").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
        }
        val uri = Uri.parse("content://backup-test/truncated.psbackup")
        // A provider that silently keeps only part of what was written: the write call
        // succeeds, the file on the other side is unusable. Before the verified
        // read-back, this journey ended with the success message.
        val kept = ByteArrayOutputStream()
        val truncating =
            object : java.io.OutputStream() {
                override fun write(b: Int) {}
                override fun write(b: ByteArray, off: Int, len: Int) {
                    kept.write(b, off, len / 2)
                }
            }
        resolver.registerOutputStream(uri, truncating)
        resolver.registerInputStreamSupplier(uri) { ByteArrayInputStream(kept.toByteArray()) }
        val before = compose.repositoryFixture { model.repo.backup() }
        compose.runOnIdle {
            model.prepareBackupExport("Une longue phrase de test".toCharArray())
            model.exportBackup(uri)
        }
        idle(model)
        assertTrue(
            model.message.value.orEmpty(),
            model.message.value.orEmpty().contains("Export incomplet"),
        )
        assertFalse(model.message.value.orEmpty().contains("exportée"))
        // The journal itself is untouched by the failed export.
        assertEquals(before.entries, compose.repositoryFixture { model.repo.backup() }.entries)
    }

    @Test
    fun truncatedCsvReadbackFailsHonestlyToo() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val resolver = shadowOf(compose.activity.application.contentResolver)
        val uri = Uri.parse("content://backup-test/truncated.csv")
        val kept = ByteArrayOutputStream()
        val truncating =
            object : java.io.OutputStream() {
                override fun write(b: Int) {}
                override fun write(b: ByteArray, off: Int, len: Int) {
                    kept.write(b, off, len / 2)
                }
            }
        resolver.registerOutputStream(uri, truncating)
        resolver.registerInputStreamSupplier(uri) { ByteArrayInputStream(kept.toByteArray()) }
        compose.runOnIdle { model.exportCsv(uri) }
        idle(model)
        assertTrue(
            model.message.value.orEmpty(),
            model.message.value.orEmpty().contains("Export CSV incomplet"),
        )
        assertFalse(model.message.value.orEmpty().contains("exporté à ta demande"))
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
        compose.onAllNodesWithText("Sauvegarde et restauration").onLast().performScrollTo().performClick()  // the page title repeats the entry
        compose.onNodeWithText("Créer une sauvegarde").performScrollTo().performClick()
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
