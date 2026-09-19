package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.google.ai.edge.litertlm.*
import com.programmesport.LocalLanguageBackend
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
    private val directory get() = File(context.noBackupFilesDir, "assistant-models").apply { mkdirs() }
    private val selected get() = LocalModelCatalogue.candidates.first()
    private val receiptFile get() = File(directory, selected.sha256 + ".receipt")
    override val modelId get() = selected.id

    private var cachedEngine: Engine? = null

    fun installed(): Boolean = File(directory, selected.sha256 + ".litertlm").let { it.isFile && it.length() == selected.bytes }
    fun availableBytes(): Long = directory.usableSpace
    fun requiredBytes(): Long = selected.bytes

    fun onTrimMemory(level: Int) {
        releaseEngine()
    }

    fun releaseEngine() {
        try {
            cachedEngine?.close()
        } catch (_: Throwable) {}
        cachedEngine = null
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

    private fun isLowMemory(): Boolean {
        return try {
            val rt = Runtime.getRuntime()
            val availableHeap = rt.maxMemory() - rt.totalMemory() + rt.freeMemory()
            availableHeap < 96 * 1024 * 1024L
        } catch (_: Throwable) {
            false
        }
    }

    private fun getOrInitEngine(modelFile: File): Engine {
        cachedEngine?.let { return it }
        Engine.setNativeMinLogSeverity(LogSeverity.INFINITY)
        val config = EngineConfig(
            modelPath = modelFile.absolutePath,
            backend = Backend.CPU(),
            maxNumTokens = 2048,
            cacheDir = ":nocache"
        )
        val engine = Engine(config)
        engine.initialize()
        cachedEngine = engine
        return engine
    }

    override suspend fun interpret(system: String, request: String): String = mutex.withLock {
        withContext(Dispatchers.Default) {
            require(!isLowMemory()) { "Mémoire vive insuffisante pour exécuter l'inférence locale en toute sécurité." }
            kotlinx.coroutines.withTimeout(25_000L) {
                require(installed()) { "Modèle local absent." }
                val modelFile = File(directory, selected.sha256 + ".litertlm")
                if (!verifyModelWithReceipt(modelFile, selected.bytes, selected.sha256, receiptFile)) {
                    releaseEngine()
                    modelFile.delete()
                    receiptFile.delete()
                    error("Modèle altéré : réinstallation nécessaire.")
                }
                require(system.length <= 12000 && request.length <= 24000)
                try {
                    val engine = getOrInitEngine(modelFile)
                    coroutineContext.ensureActive()
                    val convConfig = ConversationConfig(
                        systemInstruction = Contents.of(system),
                        automaticToolCalling = false,
                        maxOutputToken = 1024,
                        samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                        thinkingConfig = ThinkingConfig(enableThinking = false)
                    )
                    engine.createConversation(convConfig).use { conversation ->
                        conversation.sendMessage(request).toString().also { require(it.length <= 32000) }
                    }
                } catch (t: Throwable) {
                    if (t is OutOfMemoryError || t is Error) {
                        releaseEngine()
                    }
                    throw t
                }
            }
        }
    }
}
