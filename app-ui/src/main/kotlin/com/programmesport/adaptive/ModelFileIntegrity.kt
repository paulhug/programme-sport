package com.programmesport.adaptive

import java.io.File
import java.security.MessageDigest
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** Recheck private weights before native loading; file length alone is not integrity. */
internal suspend fun verifyModelFile(file:File,expectedBytes:Long,expectedSha256:String):Boolean = withContext(Dispatchers.IO) {
    require(expectedBytes>0 && expectedSha256.matches(Regex("[0-9a-f]{64}")))
    if(!file.isFile || file.length()!=expectedBytes) return@withContext false
    val modified = file.lastModified()
    val digest=MessageDigest.getInstance("SHA-256")
    var count=0L
    file.inputStream().use {input ->
        val buffer=ByteArray(1024*1024)
        while(true) {
            coroutineContext.ensureActive()
            val n=input.read(buffer)
            if(n<0) break
            count+=n
            if(count>expectedBytes) return@withContext false
            digest.update(buffer,0,n)
        }
    }
    count==expectedBytes && file.isFile && file.length()==expectedBytes && file.lastModified()==modified &&
        digest.digest().joinToString("") {"%02x".format(it)}==expectedSha256
}

// The JVM mutex also avoids overlapping FileLocks in one process. The file lock
// serializes publication and receipt renewal with the separate inference process.
private val modelPublicationMutex = Mutex()
internal suspend fun <T> withModelPublicationLock(file: File, block: suspend () -> T): T =
    withContext(Dispatchers.IO) {
        modelPublicationMutex.withLock {
            FileChannel.open(File(file.parentFile, ".integrity.lock").toPath(),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
                channel.lock().use { coroutineContext.ensureActive(); block() }
            }
        }
    }

// Legacy receipts remain readable for identity/recovery, but are hashed once before
// becoming a fast-path receipt. Neither size nor manual confirmation creates this proof.
internal fun verifiedModelReceipt(digest: String, bytes: Long, file: File) =
    "$digest:$bytes:${file.lastModified()}:sha256-v2"

internal fun writeModelRecordAtomically(file: File, text: String) {
    val temporary = File(file.parentFile, "${file.name}.tmp")
    try {
        temporary.outputStream().use { output -> output.write(text.toByteArray()); output.fd.sync() }
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally { temporary.delete() }
}

/** Persistent receipt prevents stream-hashing 3.66 GB on every conversational turn while guaranteeing integrity. */
internal suspend fun verifyModelWithReceipt(
    file: File,
    expectedBytes: Long,
    expectedSha256: String,
    receiptFile: File
): Boolean = withModelPublicationLock(file) {
    if (!file.isFile || file.length() != expectedBytes) return@withModelPublicationLock false
    val expectedReceipt = verifiedModelReceipt(expectedSha256, expectedBytes, file)
    val currentReceipt = runCatching { receiptFile.takeIf { it.isFile }?.readText()?.trim() }.getOrNull()
    val currentDigest = currentReceipt?.substringBefore(':')?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
    // A concurrent install may have changed this model's published identity while the
    // inference request was resolving its old file. A verifier must not switch it back.
    if (currentDigest != null && currentDigest != expectedSha256) return@withModelPublicationLock false
    if (currentReceipt == expectedReceipt) {
        return@withModelPublicationLock true
    }
    val valid = verifyModelFile(file, expectedBytes, expectedSha256)
    if (valid) {
        withContext(NonCancellable) { writeModelRecordAtomically(receiptFile, expectedReceipt) }
    }
    valid
}
