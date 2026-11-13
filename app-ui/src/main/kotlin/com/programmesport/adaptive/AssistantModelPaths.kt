package com.programmesport.adaptive

import android.content.Context
import com.programmesport.LocalModelCard
import com.programmesport.LocalModels
import com.programmesport.ModelTrust
import java.io.File
import kotlinx.coroutines.ensureActive

/**
 * Où vivent les modèles locaux, lequel est choisi, et ce qui prouve qu'il est bien celui-là.
 *
 * ## Pourquoi c'est un fichier et pas une variable
 *
 * Le moteur natif tourne dans le processus isolé `:inference` (voir [InferenceService]), qui
 * ne partage aucune mémoire avec le processus d'interface. Le modèle choisi doit donc être
 * lisible **des deux côtés** : les fichiers de `noBackupFilesDir` sont attachés à l'UID, pas au
 * processus, ce qui en fait le canal le plus simple et le plus robuste — il survit aussi à la
 * mort du processus d'inférence, qui est un événement normal ici.
 *
 * ## Deux niveaux de preuve, et la différence entre les deux
 *
 * [ModelTrust.PINNED] : l'empreinte est dans le code. Le reçu est nommé d'après elle, comme
 * depuis l'origine — **le chemin n'a pas changé, donc une installation existante de Gemma E4B
 * reste valide après mise à jour** ; aucune migration, aucun téléchargement de 3,6 Go à refaire.
 *
 * [ModelTrust.OBSERVED_AT_INSTALL] : l'empreinte n'est connue qu'après téléchargement. Elle est
 * calculée, affichée, et le modèle n'est activé qu'une fois que **vous** l'avez confirmée. Le
 * reçu est alors nommé d'après l'identifiant du modèle, puisque l'empreinte n'était pas connue
 * d'avance. Ensuite, la vérification est la même qu'ailleurs : à chaque démarrage, contre
 * l'empreinte confirmée.
 */
internal fun assistantModelDirectory(context: Context): File =
    File(context.noBackupFilesDir, "assistant-models").apply { mkdirs() }

/** Le fichier qui porte le choix, lisible par les deux processus. */
private fun selectionFile(context: Context) = File(assistantModelDirectory(context), "selected")

/**
 * Le modèle choisi. Un identifiant inconnu — réglage écrit par une version antérieure, modèle
 * retiré du catalogue depuis — retombe sur le modèle par défaut plutôt que d'empêcher
 * l'Assistant de démarrer.
 */
internal fun assistantSelectedCard(context: Context): LocalModelCard {
    val chosen = runCatching { selectionFile(context).takeIf { it.isFile }?.readText()?.trim() }.getOrNull()
    LocalModels.all.firstOrNull { it.id == chosen }?.let { return it }
    // Aucun choix (ou un choix retiré du catalogue) : ce qui est déjà sur l'appareil d'abord —
    // une installation antérieure ne doit pas se lire « non installée » —, sinon le modèle
    // recommandé. Jusqu'à la 0.42 c'était toujours le défaut historique (E4B, 3,66 Go) : depuis
    // que l'installation se fait dans Paramètres → Assistant / IA, c'est lui que le bouton
    // « Télécharger » aurait proposé, à rebours de la recommandation affichée.
    return LocalModels.all.firstOrNull { it.installable && assistantModelInstalled(context, it) }
        ?: LocalModels.recommended
}

/** Choisit un modèle. Refuse ce que l'application ne peut pas installer : un choix qui ne
 *  produit rien n'est pas un choix, c'est un écran qui ment. */
internal fun assistantSelectCard(context: Context, card: LocalModelCard) {
    require(card.installable) { "Ce modèle n'est pas installable dans cette version." }
    selectionFile(context).writeText(card.id)
}

/** Le reçu d'installation : empreinte, taille, date du fichier tel qu'il a été posé. */
internal fun assistantReceiptFile(context: Context, card: LocalModelCard): File =
    File(
        assistantModelDirectory(context),
        if (card.trust == ModelTrust.PINNED) "${card.sha256}.receipt" else "${card.id}.receipt",
    )

/** Le fichier déposé après téléchargement, en attente de confirmation d'empreinte. */
internal fun assistantPendingFile(context: Context, card: LocalModelCard): File =
    File(assistantModelDirectory(context), "${card.id}.pending")

/**
 * L'empreinte contre laquelle ce modèle doit être vérifié : celle du code si elle existe,
 * sinon celle que vous avez confirmée. `null` quand rien n'est encore confirmé — le modèle est
 * alors simplement non installé, ce qui est la bonne lecture.
 */
internal fun assistantExpectedDigest(context: Context, card: LocalModelCard): String? =
    card.sha256 ?: runCatching {
        assistantReceiptFile(context, card).takeIf { it.isFile }
            ?.readText()?.substringBefore(':')?.trim()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
    }.getOrNull()

/** Le fichier de poids, ou `null` tant qu'aucune empreinte n'est connue pour ce modèle. */
internal fun assistantModelFile(context: Context, card: LocalModelCard): File? =
    assistantExpectedDigest(context, card)
        ?.let { card.storageName(it) }
        ?.let { File(assistantModelDirectory(context), it) }

/** La taille attendue : celle du code quand elle est épinglée, celle du reçu sinon. */
internal fun assistantExpectedBytes(context: Context, card: LocalModelCard): Long? =
    if (card.trust == ModelTrust.PINNED) card.approximateBytes
    else runCatching {
        assistantReceiptFile(context, card).takeIf { it.isFile }
            ?.readText()?.split(':')?.getOrNull(1)?.trim()?.toLongOrNull()
    }.getOrNull()

/** Le modèle choisi est-il réellement installé, au sens « un fichier de la bonne taille » ? */
internal fun assistantModelInstalled(context: Context, card: LocalModelCard): Boolean {
    if (!card.runtime.requiresModelFile) return false
    val file = assistantModelFile(context, card) ?: return false
    val expected = assistantExpectedBytes(context, card) ?: return false
    return file.isFile && file.length() == expected
}

/** Evidence of a completed verification, not a new hash of gigabytes on the UI thread.
 * The inference process still verifies/renews this receipt before opening the model. */
internal fun assistantFileToken(context: Context, card: LocalModelCard): String? {
    if (!assistantModelInstalled(context, card)) return null
    val file = assistantModelFile(context, card) ?: return null
    val digest = assistantExpectedDigest(context, card) ?: return null
    return "$digest:${file.length()}:${file.lastModified()}"
}

internal fun assistantReceiptCurrent(context: Context, card: LocalModelCard): Boolean {
    val token = assistantFileToken(context, card) ?: return false
    return runCatching { assistantReceiptFile(context, card).readText().trim() == "$token:sha256-v2" }.getOrDefault(false)
}

/**
 * Tout ce dont le processus d'inférence a besoin, résolu en une fois : la carte choisie, le
 * fichier, sa taille attendue, l'empreinte à vérifier et le reçu.
 *
 * `null` veut dire « aucun modèle installé », et c'est la seule lecture correcte de l'absence :
 * les trois sites qui résolvaient ces chemins séparément pouvaient chacun en manquer un.
 */
internal data class InstalledModel(
    val card: LocalModelCard,
    val file: File,
    val expectedBytes: Long,
    val digest: String,
    val receipt: File,
)

internal fun assistantInstalledModel(context: Context): InstalledModel? {
    val card = assistantSelectedCard(context)
    if (!card.runtime.requiresModelFile) return null
    val digest = assistantExpectedDigest(context, card) ?: return null
    val file = File(assistantModelDirectory(context), card.storageName(digest) ?: return null)
    val bytes = assistantExpectedBytes(context, card) ?: return null
    return InstalledModel(card, file, bytes, digest, assistantReceiptFile(context, card))
}

/** Publish only verified bytes, preserving an existing payload until atomic replacement.
 * A target is rehashed before reuse: its name and size never authorize a new receipt. */
internal suspend fun adoptModelPayload(target: File, source: File, size: Long, digest: String,
    receipt: File? = null, pending: File? = null,checkActive:()->Unit={},
    publish:((()->Unit)->Unit)={action->action()}): File = withModelPublicationLock(target) {
    checkActive()
    require(size > 0L) { "Le dépôt n'a envoyé aucun octet." }
    val keep = verifyModelFile(target, size, digest)
    if (!keep) require(source.absolutePath != target.absolutePath && verifyModelFile(source, size, digest)) {
        "Empreinte du modèle incorrecte : le fichier existant est conservé. Reprenez l'installation."
    }
    kotlinx.coroutines.currentCoroutineContext().ensureActive()
    checkActive()
    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
      publish {
        if (!keep) java.nio.file.Files.move(source.toPath(), target.toPath(),
            java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        if (receipt != null) writeModelRecordAtomically(receipt, verifiedModelReceipt(digest, size, target))
        else if (pending != null) writeModelRecordAtomically(pending, "$digest:$size")
        if (source.absolutePath != target.absolutePath) source.delete()
      }
    }
    target
}

/** Present-but-wrong is not the same fact as absent. Callers still verify the receipt before load. */
internal fun modelPresenceRefusal(present: Boolean, length: Long, expectedBytes: Long): com.programmesport.AssistantFallbackReason? = when {
    !present -> com.programmesport.AssistantFallbackReason.MODEL_NOT_INSTALLED
    length != expectedBytes -> com.programmesport.AssistantFallbackReason.MODEL_FILE_ALTERED
    else -> null
}
