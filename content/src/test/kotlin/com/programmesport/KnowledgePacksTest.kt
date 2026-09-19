package com.programmesport

import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.Signature
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class KnowledgePacksTest {
    @Test fun `embedded knowledge is sourced searchable and cannot become motor rules`() {
        val pack=KnowledgePacks.embedded()
        assertTrue(KnowledgePacks.search(pack,"grip").any { it.document.id=="grip" })
        assertTrue(pack.documents.all { it.references.isNotEmpty() })
        assertThrows(IllegalArgumentException::class.java) {
            KnowledgePacks.parse(Codec.json.encodeToString(pack.copy(family="rules")).toByteArray())
        }
    }
    @Test fun `signed update can roll back and tampering keeps the previous version`() {
        val directory=Files.createTempDirectory("knowledge-test").toFile()
        // Ephemeral fixture key only, unrelated to Android application signing.
        val keys=KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val store=KnowledgePackStore(directory,mapOf("fixture" to keys.public.encoded))
        try {
            val bytes=Codec.json.encodeToString(KnowledgePacks.embedded().copy(version="99.0.0")).toByteArray()
            val signature=Signature.getInstance("Ed25519").run {initSign(keys.private);update(bytes);sign()}
            store.install(bytes,signature,"fixture",KnowledgePacks.digest(bytes))
            assertEquals("99.0.0",store.active().version)
            // Reinstalling the same signed version must preserve the previous rollback target.
            store.install(bytes,signature,"fixture",KnowledgePacks.digest(bytes))
            val old=Codec.json.encodeToString(KnowledgePacks.embedded()).toByteArray()
            val oldSignature=Signature.getInstance("Ed25519").run {initSign(keys.private);update(old);sign()}
            assertThrows(IllegalArgumentException::class.java) {store.install(old,oldSignature,"fixture",KnowledgePacks.digest(old))}
            val changed=bytes.copyOf().also {it[it.lastIndex]=(it.last()+1).toByte()}
            assertThrows(IllegalArgumentException::class.java) {store.install(changed,signature,"fixture",KnowledgePacks.digest(changed))}
            assertEquals("99.0.0",store.active().version)
            assertEquals(KnowledgePacks.embedded().version,store.rollback().version)
            assertEquals("99.0.0",store.rollback().version)
        } finally {directory.deleteRecursively()}
    }
}
