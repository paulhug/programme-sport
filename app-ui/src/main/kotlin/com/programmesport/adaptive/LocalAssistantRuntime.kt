package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.google.ai.edge.litertlm.*
import com.programmesport.LocalLanguageBackend
import java.io.File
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
internal class LocalAssistantRuntime(private val context: Context) : LocalLanguageBackend {
    private val mutex = Mutex()
    private val directory get() = File(context.noBackupFilesDir, "assistant-models").apply { mkdirs() }
    private val selected get() = LocalModelCatalogue.candidates.first()
    override val modelId get() = selected.id
    fun installed(): Boolean = File(directory, selected.sha256 + ".litertlm").let { it.isFile && it.length() == selected.bytes }

    /** SAF grants read access only to the explicitly selected file. Atomic install after full hash. */
    suspend fun importModel(uri: Uri) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val model = selected
            require(directory.usableSpace > model.bytes + 256L * 1024 * 1024) { "Espace libre insuffisant pour installer le modèle." }
            val temporary = File(directory, "install.tmp")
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
            } finally { temporary.delete() }
        }
    }

    override suspend fun interpret(system: String, request: String): String = mutex.withLock {
        withContext(Dispatchers.Default) {
            require(installed()) { "Modèle local absent." }
            require(system.length <= 12000 && request.length <= 24000)
            // Disable native logs, including error details that could contain a prompt fragment.
            Engine.setNativeMinLogSeverity(LogSeverity.INFINITY)
            Engine(EngineConfig(File(directory, selected.sha256 + ".litertlm").absolutePath,
                backend = Backend.CPU(), maxNumTokens = 8192, cacheDir = ":nocache")).use { engine ->
                engine.initialize()
                coroutineContext.ensureActive()
                engine.createConversation(ConversationConfig(systemInstruction = Contents.of(system),
                    automaticToolCalling = false, maxOutputToken = 1024,
                    thinkingConfig = ThinkingConfig(enableThinking = false))).use { conversation ->
                    conversation.sendMessage(request).toString().also { require(it.length <= 32000) }
                }
            }
        }
    }
}
