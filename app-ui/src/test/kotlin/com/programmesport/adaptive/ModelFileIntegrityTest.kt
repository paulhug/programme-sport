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
}
