package com.programmesport.adaptive

import com.programmesport.AssistantGateway
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class ModelFileIntegrityTest {
    @Test fun `native loading refuses same length corruption truncation and wrong catalogue digest`() = runBlocking {
        val file=Files.createTempFile("public-model-fixture",".bin").toFile()
        try {
            val bytes="synthetic public weights".toByteArray()
            val digest=AssistantGateway.digest(bytes)
            file.writeBytes(bytes)
            assertTrue(verifyModelFile(file,bytes.size.toLong(),digest))
            file.writeBytes(bytes.copyOf().also {it[3]=(it[3].toInt() xor 1).toByte()})
            assertFalse(verifyModelFile(file,bytes.size.toLong(),digest))
            file.writeBytes(bytes.copyOf(bytes.size-1))
            assertFalse(verifyModelFile(file,bytes.size.toLong(),digest))
            file.writeBytes(bytes)
            assertFalse(verifyModelFile(file,bytes.size.toLong(),"0".repeat(64)))
        } finally {file.delete()}
    }
    @Test fun `publication hashes reused bytes and preserves the old file on a refused replacement`() = runBlocking {
        val dir=Files.createTempDirectory("model-publication").toFile()
        try {
            val payload="real verified synthetic weights".toByteArray()
            val digest=AssistantGateway.digest(payload)
            val target=java.io.File(dir,"$digest.litertlm")
            val receipt=java.io.File(dir,"model.receipt")
            val source=java.io.File(dir,"model.part")
            val corrupt=payload.copyOf().also {it[0]=(it[0].toInt() xor 1).toByte()}
            target.writeBytes(corrupt);source.writeBytes(payload)
            receipt.writeText("$digest:${payload.size}:${target.lastModified()}") // legacy size-only trust cannot be renewed
            assertFalse(verifyModelWithReceipt(target,payload.size.toLong(),digest,receipt))
            assertTrue(target.exists())
            adoptModelPayload(target,source,payload.size.toLong(),digest,receipt)
            assertArrayEquals(payload,target.readBytes())
            assertTrue(verifyModelWithReceipt(target,payload.size.toLong(),digest,receipt))
            receipt.delete() // payload is durable, receipt publication was interrupted
            assertTrue(verifyModelWithReceipt(target,payload.size.toLong(),digest,receipt))
            val token=receipt.readText()
            val nextBytes=payload.copyOf().also {it[0]=(it[0].toInt() xor 2).toByte()}
            val nextDigest=AssistantGateway.digest(nextBytes)
            val next=java.io.File(dir,"$nextDigest.litertlm")
            source.writeBytes(nextBytes)
            adoptModelPayload(next,source,nextBytes.size.toLong(),nextDigest,receipt)
            val publishedNext=receipt.readText()
            assertFalse("an old verifier must not republish a retired identity",
                verifyModelWithReceipt(target,payload.size.toLong(),digest,receipt))
            assertEquals(publishedNext,receipt.readText())
            adoptModelPayload(target,target,payload.size.toLong(),digest,receipt) // explicit verified publication
            assertEquals(token,receipt.readText())
            source.writeBytes(corrupt)
            // A valid existing target is reused; an invalid duplicate cannot replace it.
            adoptModelPayload(target,source,payload.size.toLong(),digest,receipt)
            assertArrayEquals(payload,target.readBytes())
            assertFalse(source.exists())
            assertEquals(token,receipt.readText())
            source.writeBytes(corrupt)
            val otherDigest=AssistantGateway.digest("different payload of same length".toByteArray())
            try {adoptModelPayload(target,source,payload.size.toLong(),otherDigest,receipt);fail("reject unverified source")}
            catch (_:IllegalArgumentException) { }
            assertArrayEquals(payload,target.readBytes())
            assertEquals(token,receipt.readText())
            assertTrue(source.exists())
            // Pending confirmation must perform the same fresh cryptographic check.
            val previousModified = target.lastModified()
            target.writeBytes(corrupt)
            assertTrue(target.setLastModified(previousModified + 5_000))
            assertFalse(verifyModelWithReceipt(target,payload.size.toLong(),digest,receipt))
        } finally {dir.deleteRecursively()}
    }

}
