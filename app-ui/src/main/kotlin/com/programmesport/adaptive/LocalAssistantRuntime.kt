package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.programmesport.AssistantFallbackReason
import com.programmesport.InferenceBudget
import com.programmesport.InferenceBudgets
import com.programmesport.InferenceMemoryPolicy
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.LocalLanguageBackend
import com.programmesport.MemoryVerdict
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

/** Model files are public weights, never user data; only catalogue digests can be loaded. */
internal data class LocalModelDescriptor(val id: String, val title: String, val bytes: Long,
    val sha256: String, val repository: String, val revision: String, val filename: String)

internal object LocalModelCatalogue {
    // Comparison candidate, not a claim of phone performance or medical competence.
    val candidates = listOf(LocalModelDescriptor("gemma4-e4b", "Gemma 4 E4B", 3659530240L,
        "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0",
        "litert-community/gemma-4-E4B-it-litert-lm", "2eee7ac325f20eb8c9ac1d0e972f7c84663062da", "gemma-4-E4B-it.litertlm"))
}

/** No credentials, cloud API, repository or tool callbacks enter the inference runtime. */
/** No credentials, cloud API, repository or tool callbacks enter the inference runtime. */
internal class LocalAssistantRuntime(private val context: Context) : LocalLanguageBackend {
    private val mutex = Mutex()
    val downloadBytes = MutableStateFlow(0L)
    val downloadStage = MutableStateFlow(if (installed()) "installed" else "idle")
    private val directory get() = assistantModelDirectory(context)
    private val selected get() = assistantSelectedModel()
    private val receiptFile get() = assistantReceiptFile(context)
    override val modelId get() = selected.id

    // The native engine itself never runs in this (UI) process: see NativeInferenceEngine
    // and InferenceService. A native OOM or crash can then only take down the isolated
    // ":inference" process, never the application the user is looking at.
    private val remoteClient by lazy { RemoteInferenceClient(context) }

    fun installed(): Boolean = File(directory, selected.sha256 + ".litertlm").let { it.isFile && it.length() == selected.bytes }
    fun availableBytes(): Long = directory.usableSpace
    fun requiredBytes(): Long = selected.bytes

    fun onTrimMemory(level: Int) {
        releaseEngine()
    }

    fun releaseEngine() {
        remoteClient.release()
    }

    fun deleteModel(): Boolean {
        releaseEngine()
        val target = File(directory, selected.sha256 + ".litertlm")
        val partial = File(directory, selected.sha256 + ".part")
        val receipt = receiptFile
        val deleted = target.delete()
        partial.delete()
        receipt.delete()
        downloadBytes.value = 0L
        downloadStage.value = "idle"
        return deleted
    }

    /** SAF grants read access only to the explicitly selected file. Atomic install after full hash. */
    suspend fun importModel(uri: Uri) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val model = selected
            require(directory.usableSpace > model.bytes + 256L * 1024 * 1024) { "Espace libre insuffisant pour installer le modèle." }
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
                            require(size <= model.bytes) { "Ce fichier ne correspond pas au modèle attendu." }
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                        }
                        output.fd.sync()
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                require(size == model.bytes && hash == model.sha256) { "Empreinte du modèle incorrecte : installation refusée." }
                val target = File(directory, model.sha256 + ".litertlm")
                check(temporary.renameTo(target)) { "Installation du modèle interrompue." }
                receiptFile.writeText("${model.sha256}:${model.bytes}:${target.lastModified()}")
                downloadStage.value = "installed"
            } catch (e: Exception) {
                downloadStage.value = "error"
                throw e
            } finally { temporary.delete() }
        }
    }

    /** Explicit user download of pinned public weights; no user text or journal is transmitted. */
    suspend fun downloadModel() = mutex.withLock {
        withContext(Dispatchers.IO) {
            val model = selected
            val partial = File(directory, model.sha256 + ".part")
            require(partial.length() <= model.bytes)
            require(directory.usableSpace > model.bytes - partial.length() + 256L * 1024 * 1024) { "Espace libre insuffisant." }
            downloadStage.value = "downloading"
            var url = URL("https://huggingface.co/${model.repository}/resolve/${model.revision}/${model.filename}")
            var connection: HttpURLConnection? = null
            try {
                var redirects = 0
                while (partial.length() < model.bytes) {
                    require(url.protocol == "https" && (url.host == "huggingface.co" || url.host.endsWith(".huggingface.co") || url.host.endsWith(".hf.co")))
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
                            size += n; require(size <= model.bytes)
                            output.write(buffer, 0, n); downloadBytes.value = size
                        }
                        output.fd.sync()
                    } }
                    break
                }
                require(partial.length() == model.bytes)
                downloadStage.value = "verifying"
                val digest = MessageDigest.getInstance("SHA-256")
                partial.inputStream().use { input ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) { coroutineContext.ensureActive(); val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
                }
                if (digest.digest().joinToString("") { "%02x".format(it) } != model.sha256) {
                    partial.delete(); error("Empreinte incorrecte.")
                }
                val target = File(directory, model.sha256 + ".litertlm")
                check(partial.renameTo(target))
                receiptFile.writeText("${model.sha256}:${model.bytes}:${target.lastModified()}")
                downloadStage.value = "installed"
            } catch (e: Exception) {
                downloadStage.value = "error"
                throw e
            } finally { connection?.disconnect() }
        }
    }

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

    override suspend fun interpret(system: String, request: String): String = mutex.withLock {
        withContext(Dispatchers.Default) {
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
     * Gemma itself works at all. Deliberately bypasses [memoryVerdict] and the 28 s production
     * timeout — both are part of *our* pipeline, not the model, and applying them here would
     * just reproduce the same "Repli déterministe · délai dépassé" the recette already reported
     * instead of answering the question it actually asked. `timeoutMs` defaults far above the
     * production budget so a slow-but-working model is distinguishable from a stuck one.
     */
    suspend fun rawSmokeTest(
        prompt: String,
        timeoutMs: Long = 90_000L,
        budget: InferenceBudget = this.budget,
    ): RawInferenceMetrics = remoteClient.rawInfer(prompt, timeoutMs, budget)
}
