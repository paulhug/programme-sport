package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.AssistantFallbackReason
import com.programmesport.LocalModels
import com.programmesport.ModelTrust
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import com.programmesport.AssistantGateway
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Le modèle local est-il réellement interchangeable ?
 *
 * Ces tests portent sur la résolution des chemins et sur le modèle de confiance, pas sur le
 * réseau : rien ici ne télécharge quoi que ce soit. Ils fixent les trois propriétés qui
 * rendaient l'ancienne implémentation impossible à faire évoluer.
 *
 *  1. Le choix est persistant et lisible par le processus d'inférence, qui ne partage aucune
 *     mémoire avec l'interface.
 *  2. Une installation Gemma E4B existante reste valide après la mise à jour : le chemin de son
 *     reçu n'a pas bougé. Redemander 3,66 Go à quelqu'un qui les a déjà serait une régression
 *     bien plus visible que le défaut corrigé.
 *  3. Une empreinte constatée n'est jamais présentée comme vérifiée, et rien n'est activé tant
 *     qu'elle n'est pas confirmée.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class LocalModelProviderTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val directory: File get() = assistantModelDirectory(context)

    @Before @After fun clean() {
        directory.listFiles()?.forEach { it.delete() }
    }

    @Test fun `no choice means the recommended model, not a crash`() {
        assertEquals(LocalModels.recommended.id, assistantSelectedCard(context).id)
        // D-26 : le recommandé est Gemma 4 E4B, plus juste que E2B au banc du 31/10.
        assertEquals(LocalModels.GEMMA_E4B.id, assistantSelectedCard(context).id)
    }

    @Test fun `the choice survives, because the inference process must read it too`() {
        assistantSelectCard(context, LocalModels.GEMMA_E2B)
        assertEquals(LocalModels.GEMMA_E2B.id, assistantSelectedCard(context).id)
        // Écrit dans noBackupFilesDir, attaché à l'UID : les deux processus le voient.
        assertTrue(File(directory, "selected").isFile)
    }

    @Test fun `a stale identifier falls back instead of blocking the Assistant`() {
        File(directory, "selected").writeText("modele-retire-du-catalogue")
        assertEquals(LocalModels.recommended.id, assistantSelectedCard(context).id)
    }

    @Test fun `a model this build cannot install is not selectable`() {
        // Un choix qui ne produit rien n'est pas un choix, c'est un écran qui ment.
        assertFalse(LocalModels.AICORE.installable)
        var refused = false
        try {
            assistantSelectCard(context, LocalModels.AICORE)
        } catch (_: IllegalArgumentException) {
            refused = true
        }
        assertTrue("sélectionner un moteur non embarqué doit être refusé", refused)
    }

    @Test fun `an existing pinned installation stays valid after this refactor`() {
        // Le reçu d'un modèle épinglé porte toujours le nom de son empreinte, comme avant ce
        // cycle. Ce test échoue si une version future change ce chemin sans migration.
        val pinned = LocalModels.GEMMA_E4B
        val digest = requireNotNull(pinned.sha256)
        assertEquals("$digest.receipt", assistantReceiptFile(context, pinned).name)
        assertEquals("$digest.litertlm", assistantModelFile(context, pinned)?.name)
        assertEquals(pinned.approximateBytes, assistantExpectedBytes(context, pinned))
    }

    @Test fun `an unpinned model has no place on disk before its digest is known`() {
        val candidate = LocalModels.GEMMA_E2B
        assertEquals(ModelTrust.OBSERVED_AT_INSTALL, candidate.trust)
        assertNull(assistantExpectedDigest(context, candidate))
        assertNull(assistantModelFile(context, candidate))
        assertFalse(assistantModelInstalled(context, candidate))
    }

    @Test fun `a confirmed digest becomes the one verified at every start`() {
        val candidate = LocalModels.GEMMA_E2B
        val runtime = LocalAssistantRuntime(context)
        runtime.select(candidate)
        val digest = AssistantGateway.digest(ByteArray(2048))
        val weights = File(directory, "$digest.litertlm").apply { writeBytes(ByteArray(2048)) }
        File(directory, "${candidate.id}.pending").writeText("$digest:${weights.length()}")
        runtime.refreshStage()

        assertEquals("awaiting-confirmation", runtime.downloadStage.value)
        assertEquals(digest, runtime.pendingDigest.value)
        assertFalse("rien n'est activé avant la confirmation", runtime.installed())

        assertTrue(runBlocking { runtime.confirmPendingDigest() })
        assertEquals(digest, assistantExpectedDigest(context, candidate))
        assertEquals(weights.length(), assistantExpectedBytes(context, candidate))
        assertTrue(runtime.installed())
        assertEquals("installed", runtime.downloadStage.value)
        assertNull(runtime.pendingDigest.value)
    }

    @Test fun `refusing the digest deletes the file and activates nothing`() {
        val candidate = LocalModels.GEMMA_E2B
        val runtime = LocalAssistantRuntime(context)
        runtime.select(candidate)
        val digest = "d".repeat(64)
        val weights = File(directory, "$digest.litertlm").apply { writeBytes(ByteArray(1024)) }
        File(directory, "${candidate.id}.pending").writeText("$digest:${weights.length()}")
        runtime.refreshStage()

        runtime.rejectPendingDigest()
        assertFalse("le fichier refusé ne doit pas rester sur le disque", weights.exists())
        assertFalse(runtime.installed())
        assertNull(runtime.pendingDigest.value)
        assertEquals("idle", runtime.downloadStage.value)
    }

    @Test fun `a pending record whose file is gone cannot be confirmed`() {
        val candidate = LocalModels.GEMMA_E2B
        val runtime = LocalAssistantRuntime(context)
        runtime.select(candidate)
        File(directory, "${candidate.id}.pending").writeText("${"e".repeat(64)}:4096")
        assertFalse(runBlocking { runtime.confirmPendingDigest() })
        assertFalse(runtime.installed())
    }

    @Test fun `a forged pending record is refused rather than trusted`() {
        val candidate = LocalModels.GEMMA_E2B
        val runtime = LocalAssistantRuntime(context)
        runtime.select(candidate)
        File(directory, "${candidate.id}.pending").writeText("pas-une-empreinte:10")
        runtime.refreshStage()
        assertNull(runtime.pendingDigest.value)
        assertFalse(runBlocking { runtime.confirmPendingDigest() })
    }

    @Test fun `the model identifier the pipeline sees follows the selection`() {
        // C'est la propriété demandée : rien au-dessus ne connaît le modèle, et changer de
        // modèle n'exige de réécrire ni la conversation, ni le moteur, ni la persistance.
        val runtime = LocalAssistantRuntime(context)
        assertEquals(LocalModels.recommended.id, runtime.modelId)
        runtime.select(LocalModels.GEMMA_E4B)
        assertEquals(LocalModels.GEMMA_E4B.id, runtime.modelId)
    }

    /**
     * Le défaut qui explique le symptôme physique, pris par le bas.
     *
     * Un téléchargement partiel laissé par une session précédente était invisible au
     * redémarrage : `downloadBytes` repartait à zéro et le bouton annonçait « Démarrer », ce
     * qui donnait à croire qu'on repartait de rien. La reprise fonctionnait pourtant ; c'est
     * l'écran qui ne la disait pas.
     */
    @Test fun `un telechargement partiel est retrouve au demarrage suivant`() {
        // Ministral, et non plus Gemma 3 1B : ce dernier est `gated` et rend 401 (mesuré le
        // 2 octobre 2026), donc non installable, et `assistantSelectCard` le refuse. Ce test
        // porte sur la reprise d'un partiel, pas sur le choix du modèle — il lui faut un
        // candidat réellement installable.
        val candidate = LocalModels.MINISTRAL_3B
        assistantSelectCard(context, candidate)
        File(directory, "${candidate.id}.part").writeBytes(ByteArray(4096))

        val runtime = LocalAssistantRuntime(context)

        assertEquals("paused", runtime.downloadStage.value)
        assertEquals(4096L, runtime.downloadBytes.value)
        assertEquals(4096L, runtime.partialBytes(candidate))
    }

    /**
     * Le piège ouvert par le sélecteur de la 0.39 : choisir un autre modèle éteignait
     * l'Assistant conversationnel en silence, alors que le précédent était toujours sur
     * l'appareil et qu'aucun écran ne le disait.
     */
    @Test fun `le selecteur sait quels candidats sont sur l'appareil`() {
        val runtime = LocalAssistantRuntime(context)
        val installedOne = LocalModels.MINISTRAL_3B
        val digest = "a".repeat(64)
        File(directory, "$digest.litertlm").writeBytes(ByteArray(2048))
        File(directory, "${installedOne.id}.receipt").writeText("$digest:2048:0")

        assertTrue("le modèle posé sur le disque doit être vu", runtime.installed(installedOne))
        assertFalse("un autre candidat ne doit pas hériter de cet état", runtime.installed(LocalModels.GEMMA_E2B))
        // Et le modèle choisi, lui, n'est toujours pas installé : les deux notions sont
        // distinctes, et les confondre est exactement ce qui rendait le choix muet.
        assertFalse(runtime.installed())
    }

    @Test fun `changer de modele oublie ce qui decrivait le precedent`() {
        val runtime = LocalAssistantRuntime(context)
        runtime.select(LocalModels.MINISTRAL_3B)
        File(directory, "${LocalModels.MINISTRAL_3B.id}.part").writeBytes(ByteArray(1024))
        runtime.refreshStage()
        assertEquals(1024L, runtime.downloadBytes.value)

        runtime.select(LocalModels.GEMMA_E2B)

        assertEquals(LocalModels.GEMMA_E2B.id, runtime.modelId)
        assertEquals("idle", runtime.downloadStage.value)
        assertEquals(0L, runtime.downloadBytes.value)
        // Le partiel de l'autre modèle n'est pas effacé pour autant : revenir dessus doit
        // reprendre, pas recommencer.
        assertEquals(1024L, runtime.partialBytes(LocalModels.MINISTRAL_3B))
    }

    /**
     * Demander une fenêtre plus large que celle du fichier empêche le moteur de s'ouvrir, et
     * l'écran affiche alors « moteur non démarré » — indiscernable d'une mort pour pression
     * mémoire. C'est une des confusions que ce projet paie depuis plusieurs cycles.
     */
    @Test fun `le budget envoye au moteur est ramene a ce que le fichier accepte`() {
        val runtime = LocalAssistantRuntime(context)
        runtime.budget = com.programmesport.InferenceBudgets.FULL

        runtime.select(LocalModels.QWEN3_0_6B)
        assertEquals(1280, runtime.contextBudget.maxNumTokens)

        runtime.select(LocalModels.GEMMA_E4B)
        assertEquals(
            "un modèle dont la fenêtre suffit garde le profil demandé",
            com.programmesport.InferenceBudgets.FULL.maxNumTokens,
            runtime.contextBudget.maxNumTokens,
        )
    }

    @Test fun `deleting removes the weights, the partial download and the pending record`() {
        val candidate = LocalModels.GEMMA_E2B
        val runtime = LocalAssistantRuntime(context)
        runtime.select(candidate)
        val digest = "f".repeat(64)
        File(directory, "$digest.litertlm").writeBytes(ByteArray(512))
        File(directory, "${candidate.id}.part").writeBytes(ByteArray(64))
        File(directory, "${candidate.id}.pending").writeText("$digest:512")
        runtime.refreshStage()

        runtime.deleteModel()
        assertFalse(File(directory, "$digest.litertlm").exists())
        assertFalse(File(directory, "${candidate.id}.part").exists())
        assertFalse(File(directory, "${candidate.id}.pending").exists())
        assertFalse(runtime.installed())
    }

    /**
     * Le défaut rapporté sur l'appareil : « la sélection ne correspond pas au bouton
     * d'installation ».
     *
     * Il y avait deux sources de vérité pour une seule décision — `chosenId`, tenue par l'écran,
     * et `card`, relue du disque sans rien signaler. Dès que la sélection changeait ailleurs (la
     * bannière « essayer ce modèle » appelle aussi `select`), le point « ● » marquait une ligne et
     * le bouton installait l'autre. `selected` est désormais la source unique et observable.
     */
    @Test fun `la selection est une source unique et observable`() {
        val runtime = LocalAssistantRuntime(context)
        assertEquals(runtime.card.id, runtime.selected.value.id)

        runtime.select(LocalModels.MINISTRAL_3B)
        assertEquals(LocalModels.MINISTRAL_3B.id, runtime.selected.value.id)
        assertEquals("l'état observable et le modèle lu doivent coïncider",
            runtime.selected.value.id, runtime.card.id)

        runtime.select(LocalModels.GEMMA_E2B)
        assertEquals(LocalModels.GEMMA_E2B.id, runtime.selected.value.id)
        assertEquals(runtime.selected.value.id, runtime.card.id)
    }

    /**
     * Mesuré le 2 octobre 2026 : `litert-community/Gemma3-1B-IT` est `gated` et ses poids rendent
     * HTTP 401 pour une requête anonyme. C'est l'entrée que le catalogue recommandait en premier
     * essai, et c'est le refus que l'utilisateur a eu sur son Galaxy. Un modèle que l'application
     * ne peut pas installer ne doit pas pouvoir être choisi : un choix qui ne produit rien n'est
     * pas un choix, c'est un écran qui ment.
     */
    @Test fun `un depot sous autorisation ne peut pas etre choisi`() {
        val runtime = LocalAssistantRuntime(context)
        val avant = runtime.selected.value.id
        assertThrows(IllegalArgumentException::class.java) {
            runtime.select(LocalModels.GEMMA_3_1B)
        }
        assertEquals("un refus ne doit pas déplacer la sélection", avant, runtime.selected.value.id)
    }

    @Test fun `un fichier deja valable n est pas retelecharge et un doublon ne le remplace pas`() = runBlocking {
        val candidate = LocalModels.GEMMA_E2B
        val runtime = LocalAssistantRuntime(context)
        runtime.select(candidate)
        val payload = ByteArray(32) { 7 }
        val digest = AssistantGateway.digest(payload)
        val weights = File(directory, "$digest.litertlm").apply { writeBytes(payload) }
        File(directory, "${candidate.id}.pending").writeText("$digest:${weights.length()}")
        assertTrue(runtime.confirmPendingDigest())
        File(directory, "${candidate.id}.part").writeBytes(ByteArray(8))
        runtime.downloadModel()
        assertEquals("installed", runtime.downloadStage.value)
        assertFalse(File(directory, "${candidate.id}.part").exists())
        val duplicate = File(directory, "again.part").apply { writeBytes(ByteArray(32) { 9 }) }
        val kept = adoptModelPayload(weights, duplicate, payload.size.toLong(), digest,
            receipt = assistantReceiptFile(context, candidate))
        assertEquals(weights.absolutePath, kept.absolutePath)
        assertFalse(duplicate.exists())
        assertTrue(kept.readBytes().contentEquals(payload))
        assertTrue(assistantReceiptCurrent(context, candidate))
        assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED, modelPresenceRefusal(false, 0, 32))
        assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED, modelPresenceRefusal(true, 31, 32))
        assertNull(modelPresenceRefusal(true, 32, 32))
        weights.writeBytes(payload.copyOf(31))
        runtime.refreshStage()
        assertTrue(runtime.filePresent())
        assertFalse(runtime.installed())
        assertTrue(runtime.runtimeEvidence.value.filePresent)
        try {
            runtime.chat(com.programmesport.ChatConversation("SYNTHETIC", "", emptyList(), 0), "SYNTHETIC") { }
            org.junit.Assert.fail("a truncated file must not reach JNI")
        } catch (failure: com.programmesport.LocalInferenceUnavailable) {
            assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED, failure.reason)
        }
    }

    @Test fun `a model document belongs to its original selection and a cancelled import cannot publish over the next one`() = runBlocking {
        val runtime=LocalAssistantRuntime(context)
        runtime.select(LocalModels.GEMMA_E2B)
        val entered=java.util.concurrent.CountDownLatch(1)
        val release=java.util.concurrent.CountDownLatch(1)
        val oldUri=android.net.Uri.parse("content://synthetic-model/old")
        val nextUri=android.net.Uri.parse("content://synthetic-model/next")
        val oldBytes=ByteArray(2048) { 3 };val nextBytes=ByteArray(2048) { 5 }
        org.robolectric.Shadows.shadowOf(context.contentResolver).registerInputStream(oldUri,object:java.io.ByteArrayInputStream(oldBytes) {
            override fun read(bytes:ByteArray,offset:Int,length:Int):Int {
                entered.countDown();check(release.await(10,java.util.concurrent.TimeUnit.SECONDS))
                return super.read(bytes,offset,length)
            }
        })
        org.robolectric.Shadows.shadowOf(context.contentResolver).registerInputStream(nextUri,java.io.ByteArrayInputStream(nextBytes))
        try {
            val availableBefore=runtime.availableBytes()
            val requiredBytes=runtime.card.approximateBytes+256L*1024*1024
            val modelDirectory=assistantModelDirectory(context).canonicalPath
            assertTrue("SAF fixture needs space before reading: model=${runtime.modelId}, availableBytes=$availableBefore, requiredBytes=$requiredBytes, installError=${runtime.installError.value}, directory=$modelDirectory",
                availableBefore>requiredBytes)
            runtime.startImport(oldUri)
            val readEntered=entered.await(10,java.util.concurrent.TimeUnit.SECONDS)
            assertTrue("SAF read was not entered: model=${runtime.modelId}, availableBytes=${runtime.availableBytes()}, installError=${runtime.installError.value}, directory=$modelDirectory",readEntered)
            runtime.select(LocalModels.MINISTRAL_3B)
            runtime.startImport(nextUri)
            release.countDown()
            kotlinx.coroutines.withTimeout(15_000) {
                runtime.pendingDigest.first { it == AssistantGateway.digest(nextBytes) }
            }
            assertEquals(LocalModels.MINISTRAL_3B.id,runtime.modelId)
            assertFalse(assistantPendingFile(context,LocalModels.GEMMA_E2B).exists())
            assertEquals(AssistantGateway.digest(nextBytes),runtime.pendingDigest.value)
            assertFalse(runtime.installed())
            assertNull(runtime.installError.value)
        } finally {release.countDown();runtime.pauseInstall()}
    }
}
