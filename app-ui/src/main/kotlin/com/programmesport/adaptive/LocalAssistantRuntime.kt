package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.programmesport.AssistantFallbackReason
import com.programmesport.InferenceBudget
import com.programmesport.InferenceBudgets
import com.programmesport.InferenceMemoryPolicy
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.LocalLanguageBackend
import com.programmesport.LocalModelCard
import com.programmesport.LocalModels
import com.programmesport.MemoryVerdict
import com.programmesport.ModelTrust
import com.programmesport.RawInferenceMetrics
import com.programmesport.SystemMemorySnapshot
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.flow.MutableStateFlow
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

/**
 * Le fournisseur de modèle local : installer, vérifier, exécuter — pour **le modèle choisi**,
 * quel qu'il soit.
 *
 * ## Ce que ce cycle change
 *
 * Jusqu'à la 0.38, ce fichier ne connaissait qu'un modèle. L'extension `.litertlm`, l'hôte de
 * téléchargement, la taille et l'empreinte étaient écrits en dur, et le choix se faisait par
 * `candidates.first()`. « Changer de modèle » n'était donc pas un réglage : c'était une
 * réécriture, et c'est une des raisons pour lesquelles Gemma E4B a occupé plus d'une dizaine de
 * bêtas sans jamais être mis en concurrence.
 *
 * Tout cela vient désormais de la carte du modèle ([LocalModelCard], catalogue
 * [com.programmesport.LocalModels]). Ajouter un candidat est un ajout de donnée. Aucune couche
 * au-dessus — conversation, moteur sportif, persistance, actions, interface — ne sait lequel
 * est installé : elles voient un [LocalLanguageBackend], et rien d'autre.
 *
 * ## Deux façons d'installer, et ce que chacune permet d'affirmer
 *
 * [ModelTrust.PINNED] : l'empreinte est dans le code, l'installation la vérifie, un écart
 * refuse le fichier. Inchangé.
 *
 * [ModelTrust.OBSERVED_AT_INSTALL] : l'empreinte n'est pas connue d'avance — elle n'est
 * calculable nulle part depuis l'environnement de développement, `huggingface.co` y étant hors
 * politique d'égress. Le fichier est alors téléchargé **depuis le dépôt et la révision
 * épinglés**, son empreinte est calculée, et **rien n'est activé tant que vous ne l'avez pas
 * confirmée** en la comparant à celle publiée par le dépôt. Une fois confirmée elle est
 * épinglée localement et revérifiée à chaque démarrage, exactement comme l'autre.
 *
 * La nuance est écrite partout où elle compte : l'application ne prétend pas avoir vérifié une
 * provenance qu'elle a seulement constatée. C'est ce qui distingue une provenance d'une
 * provenance fabriquée — et c'est ce qui permet enfin de comparer deux modèles au lieu d'en
 * défendre un seul.
 */
internal class LocalAssistantRuntime(private val context: Context) : LocalLanguageBackend {
    private val mutex = Mutex()
    val downloadBytes = MutableStateFlow(0L)
    val downloadStage = MutableStateFlow("idle")

    /** Empreinte constatée, en attente de votre confirmation. Null le reste du temps. */
    val pendingDigest = MutableStateFlow<String?>(null)

    /** Le modèle choisi, relu à chaque accès : changer de modèle prend effet immédiatement. */
    val card: LocalModelCard get() = assistantSelectedCard(context)

    override val modelId get() = card.id

    private val directory get() = assistantModelDirectory(context)

    // The native engine itself never runs in this (UI) process: see NativeInferenceEngine
    // and InferenceService. A native OOM or crash can then only take down the isolated
    // ":inference" process, never the application the user is looking at.
    private val remoteClient by lazy { RemoteInferenceClient(context) }

    init {
        refreshStage()
    }

    /**
     * Plafond absolu d'un téléchargement dont la taille n'est pas épinglée. Il ne remplace pas
     * la vérification d'empreinte : il borne seulement ce qu'un serveur peut faire écrire sur
     * le disque avant qu'une empreinte puisse être calculée.
     */
    private val unpinnedCeilingBytes = 8L * 1024 * 1024 * 1024

    private val headroomBytes = 256L * 1024 * 1024

    fun refreshStage() {
        val current = card
        pendingDigest.value = readPending(current)
        downloadStage.value = when {
            assistantModelInstalled(context, current) -> "installed"
            pendingDigest.value != null -> "awaiting-confirmation"
            else -> "idle"
        }
        if (downloadStage.value != "downloading") downloadBytes.value = 0L
    }

    /** Choisit un modèle et remet à zéro tout ce qui décrivait le précédent. */
    fun select(chosen: LocalModelCard) {
        assistantSelectCard(context, chosen)
        releaseEngine()
        refreshStage()
    }

    fun installed(): Boolean = assistantModelInstalled(context, card)

    fun availableBytes(): Long = directory.usableSpace

    /** La taille attendue si elle est connue, l'annonce du dépôt sinon. Jamais inventée. */
    fun requiredBytes(): Long =
        assistantExpectedBytes(context, card) ?: card.approximateBytes

    fun onTrimMemory(level: Int) {
        releaseEngine()
    }

    fun releaseEngine() {
        remoteClient.release()
    }

    /** Supprime les poids du modèle choisi, ainsi que tout téléchargement partiel ou en attente. */
    fun deleteModel(): Boolean {
        releaseEngine()
        val current = card
        // Lire le fichier en attente AVANT de supprimer son enregistrement : c'est lui qui
        // nomme les poids reçus mais pas encore confirmés. Dans l'autre ordre, un fichier de
        // deux gigaoctets restait orphelin sur le disque, invisible et jamais réutilisé.
        val orphan = readPending(current)?.let { File(directory, "$it.${extension(current)}") }
        val deleted = assistantModelFile(context, current)?.delete() ?: false
        File(directory, "${current.id}.part").delete()
        assistantPendingFile(context, current).delete()
        orphan?.delete()
        assistantReceiptFile(context, current).delete()
        refreshStage()
        return deleted
    }

    // -----------------------------------------------------------------------------------------
    // Installation
    // -----------------------------------------------------------------------------------------

    private fun extension(model: LocalModelCard) = model.filename.substringAfterLast('.', "bin")

    private fun pendingRecord(model: LocalModelCard) = assistantPendingFile(context, model)

    private fun readPending(model: LocalModelCard): String? = runCatching {
        pendingRecord(model).takeIf { it.isFile }?.readText()?.substringBefore(':')?.trim()
            ?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
    }.getOrNull()

    /**
     * Confirme l'empreinte constatée. C'est **vous** qui l'avez comparée à celle publiée par le
     * dépôt ; l'application se contente de l'épingler et de la revérifier ensuite.
     */
    fun confirmPendingDigest(): Boolean {
        val current = card
        val record = pendingRecord(current).takeIf { it.isFile }?.readText()?.trim() ?: return false
        val digest = record.substringBefore(':')
        val bytes = record.substringAfter(':', "").toLongOrNull() ?: return false
        if (!digest.matches(Regex("[0-9a-f]{64}"))) return false
        val file = File(directory, "$digest.${extension(current)}")
        if (!file.isFile || file.length() != bytes) return false
        assistantReceiptFile(context, current).writeText("$digest:$bytes:${file.lastModified()}")
        pendingRecord(current).delete()
        refreshStage()
        return true
    }

    /** Refuse l'empreinte constatée : le fichier est supprimé, rien n'est activé. */
    fun rejectPendingDigest() {
        val current = card
        readPending(current)?.let { File(directory, "$it.${extension(current)}").delete() }
        pendingRecord(current).delete()
        refreshStage()
    }

    /**
     * Ce qu'il faut faire d'un fichier complet : le vérifier contre l'empreinte épinglée, ou
     * le mettre en attente de confirmation. Un seul endroit pour les deux chemins, parce que
     * c'est la décision de sécurité du fichier et qu'elle ne doit pas être écrite deux fois.
     */
    private fun placeCompletedFile(model: LocalModelCard, source: File, digest: String, size: Long) {
        if (model.sha256 != null) {
            require(size == model.approximateBytes && digest == model.sha256) {
                "Empreinte du modèle incorrecte : installation refusée."
            }
        }
        val target = File(directory, "$digest.${extension(model)}")
        check(source.renameTo(target)) { "Installation du modèle interrompue." }
        if (model.sha256 != null) {
            assistantReceiptFile(context, model).writeText("$digest:$size:${target.lastModified()}")
            downloadStage.value = "installed"
        } else {
            // Rien n'est activé ici. Le modèle attend que la personne compare l'empreinte.
            pendingRecord(model).writeText("$digest:$size")
            pendingDigest.value = digest
            downloadStage.value = "awaiting-confirmation"
        }
    }

    /** SAF grants read access only to the explicitly selected file. Atomic install after full hash. */
    suspend fun importModel(uri: Uri) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val model = card
            val ceiling = model.sha256?.let { model.approximateBytes } ?: unpinnedCeilingBytes
            require(directory.usableSpace > ceiling.coerceAtMost(model.approximateBytes) + headroomBytes) {
                "Espace libre insuffisant pour installer le modèle."
            }
            val temporary = File(directory, "install.tmp")
            downloadStage.value = "verifying"
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var size = 0L
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            size += n
                            require(size <= ceiling) { "Ce fichier ne correspond pas au modèle attendu." }
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                        }
                        output.fd.sync()
                    }
                }
                placeCompletedFile(
                    model,
                    temporary,
                    digest.digest().joinToString("") { "%02x".format(it) },
                    size,
                )
            } catch (e: Exception) {
                downloadStage.value = "error"
                throw e
            } finally { temporary.delete() }
        }
    }

    /** Explicit user download of pinned public weights; no user text or journal is transmitted. */
    suspend fun downloadModel() = mutex.withLock {
        withContext(Dispatchers.IO) {
            val model = card
            require(model.installable) { "Ce modèle n'est pas installable dans cette version." }
            val address = requireNotNull(model.downloadUrl()) { "Ce modèle n'a rien à télécharger." }
            // La taille n'est un plafond exact que lorsque l'empreinte est épinglée. Sinon,
            // elle est indicative et seul le plafond absolu borne l'écriture sur disque.
            val ceiling = model.sha256?.let { model.approximateBytes } ?: unpinnedCeilingBytes
            val partial = File(directory, "${model.id}.part")
            require(partial.length() <= ceiling)
            require(directory.usableSpace > model.approximateBytes - partial.length() + headroomBytes) {
                "Espace libre insuffisant."
            }
            downloadStage.value = "downloading"
            var url = URL(address)
            var connection: HttpURLConnection? = null
            try {
                var redirects = 0
                var complete = false
                while (!complete) {
                    // L'hôte autorisé vient de la carte, pas d'une constante : une entrée de
                    // catalogue ne peut pas faire sortir le téléchargement de son propre domaine.
                    require(
                        url.protocol == "https" &&
                            (url.host == model.host ||
                                url.host.endsWith(".${model.host}") ||
                                url.host.endsWith(".hf.co"))
                    )
                    val c = url.openConnection() as HttpURLConnection
                    connection = c; c.instanceFollowRedirects = false; c.connectTimeout = 30000; c.readTimeout = 120000
                    if (partial.length() > 0) c.setRequestProperty("Range", "bytes=${partial.length()}-")
                    val code = c.responseCode
                    if (code in setOf(301, 302, 303, 307, 308)) {
                        require(++redirects <= 6)
                        url = URL(url, requireNotNull(c.getHeaderField("Location"))); c.disconnect(); continue
                    }
                    require(code == 200 || code == 206)
                    val append = code == 206
                    if (append) require(c.getHeaderField("Content-Range")?.startsWith("bytes ${partial.length()}-") == true)
                    var size = if (append) partial.length() else 0L
                    downloadBytes.value = size
                    c.inputStream.use { input -> FileOutputStream(partial, append).use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer); if (n < 0) break
                            size += n; require(size <= ceiling)
                            output.write(buffer, 0, n); downloadBytes.value = size
                        }
                        output.fd.sync()
                    } }
                    complete = true
                }
                if (model.sha256 != null) require(partial.length() == model.approximateBytes)
                require(partial.length() > 0) { "Téléchargement vide." }
                downloadStage.value = "verifying"
                val digest = MessageDigest.getInstance("SHA-256")
                partial.inputStream().use { input ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) { coroutineContext.ensureActive(); val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
                }
                placeCompletedFile(
                    model,
                    partial,
                    digest.digest().joinToString("") { "%02x".format(it) },
                    partial.length(),
                )
            } catch (e: Exception) {
                downloadStage.value = "error"
                throw e
            } finally { connection?.disconnect() }
        }
    }

    // -----------------------------------------------------------------------------------------
    // Exécution
    // -----------------------------------------------------------------------------------------

    /**
     * Reads what the OS says about memory. The decision itself is [InferenceMemoryPolicy], a
     * pure function in engine-core, so it is unit-tested with realistic device figures instead
     * of being trusted inside an Android class.
     *
     * The 0.33 rule required `availMem >= model file size + 512 MB` (~4 GiB) and therefore
     * refused the local model on a perfectly healthy phone — the cause of the "compréhension
     * déterministe" reported during the recette. See docs/DIAGNOSTIC-RECETTE-0.33.md, defect B.
     */
    private fun memoryVerdict(): MemoryVerdict {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            ?: return MemoryVerdict.Allow
        return try {
            val info = android.app.ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(info)
            InferenceMemoryPolicy.decide(
                SystemMemorySnapshot(
                    availableBytes = info.availMem,
                    totalBytes = info.totalMem,
                    lowMemoryThresholdBytes = info.threshold,
                    systemLowMemory = info.lowMemory,
                )
            )
        } catch (_: Throwable) {
            MemoryVerdict.Allow
        }
    }

    /**
     * Which memory profile the local model runs under. Read at each turn rather than captured,
     * so changing it in Settings takes effect on the next reply instead of at the next launch.
     */
    var budget: InferenceBudget = InferenceBudgets.default

    /** Ce que le pipeline doit connaitre pour dimensionner la requete (AssistantPromptBudget). */
    override val contextBudget: InferenceBudget get() = budget

    override suspend fun interpret(system: String, request: String): String = mutex.withLock {
        withContext(Dispatchers.Default) {
            val model = card
            if (!model.runtime.compiledIn) throw LocalInferenceUnavailable(
                AssistantFallbackReason.MODEL_NOT_INSTALLED,
                "Le moteur « ${model.runtime.label} » n'est pas embarqué dans cette version.",
            )
            if (!installed()) throw LocalInferenceUnavailable(
                AssistantFallbackReason.MODEL_NOT_INSTALLED, "Modèle local absent.",
            )
            (memoryVerdict() as? MemoryVerdict.Refuse)?.let {
                throw LocalInferenceUnavailable(it.reason, it.message)
            }
            // The budget owns the deadline: a profile that asks for more context is allowed to
            // take longer, instead of being failed by a timeout fixed for another profile.
            kotlinx.coroutines.withTimeout(budget.turnTimeoutMs + 10_000L) {
                remoteClient.interpret(system, request, budget)
            }
        }
    }

    /**
     * Galaxy recette, point 1: before touching the Assistant pipeline again, find out whether
     * the model itself works at all. Deliberately bypasses [memoryVerdict] and the production
     * timeout — both are part of *our* pipeline, not the model, and applying them here would
     * just reproduce the same "Repli déterministe · délai dépassé" the recette already reported
     * instead of answering the question it actually asked. `timeoutMs` defaults far above the
     * production budget so a slow-but-working model is distinguishable from a stuck one.
     */
    suspend fun rawSmokeTest(
        prompt: String,
        timeoutMs: Long = 90_000L,
        budget: InferenceBudget = this.budget,
        system: String? = null,
    ): RawInferenceMetrics = remoteClient.rawInfer(prompt, timeoutMs, budget, system)

    /** Le catalogue, tel que l'interface doit le présenter. Une donnée, pas une décision. */
    fun catalogue(): List<LocalModelCard> = LocalModels.all
}
