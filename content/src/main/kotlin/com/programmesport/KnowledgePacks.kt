package com.programmesport

import java.io.File
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.util.Base64
import kotlinx.serialization.decodeFromString

/** Documentary knowledge cannot supply Policy, Plan, executable code or gateway permissions. */
object KnowledgePacks {
    const val MAX_BYTES = 2 * 1024 * 1024
    fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    fun embedded(): KnowledgePack {
        val bytes = checkNotNull(javaClass.getResourceAsStream("/knowledge-fr.json")).use { it.readBytes() }
        val expected = checkNotNull(javaClass.getResourceAsStream("/knowledge-fr.sha256")).bufferedReader().use { it.readText().trim() }
        check(digest(bytes) == expected)
        return parse(bytes)
    }
    fun parse(bytes: ByteArray): KnowledgePack {
        require(bytes.size in 1..MAX_BYTES)
        val pack = Codec.json.decodeFromString<KnowledgePack>(bytes.decodeToString(throwOnInvalidSequence=true))
        require(pack.schema == 1 && pack.family == "documentation") { "Les règles du moteur ne sont pas importables par ce canal." }
        require(pack.id.matches(Regex("[a-z0-9-]{1,80}")) && pack.version.length<=32 && pack.version.matches(Regex("[0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9}")))
        LocalDate.parse(pack.reviewed)
        require(pack.changelog.length in 1..4000 && pack.documents.size in 1..1000 && pack.references.size in 1..1000)
        require(pack.documents.map { it.id }.distinct().size == pack.documents.size)
        require(pack.references.map { it.id }.distinct().size == pack.references.size)
        val references = pack.references.associateBy { it.id }
        pack.references.forEach {
            require(it.id.length in 1..100 && it.title.length in 1..500 && it.source.length in 1..500)
            require(it.evidence.length in 1..500 && it.licence.length in 1..500 && it.limits.length in 1..2000)
            LocalDate.parse(it.reviewed)
            require(it.url == null || java.net.URI(it.url).let { u -> u.scheme == "https" && u.host != null && u.userInfo == null })
        }
        pack.documents.forEach {
            require(it.id.length in 1..100 && it.title.length in 1..300 && it.domain.length in 1..100 && it.text.length in 1..12000)
            require(it.references.isNotEmpty() && it.references.all(references::containsKey))
            require(it.keywords.size <= 30 && it.keywords.all { k -> k.length in 1..100 })
        }
        return pack
    }
    fun search(pack: KnowledgePack, query: String, limit: Int = 20): List<KnowledgeHit> {
        require(query.length <= 1000 && limit in 1..100)
        val terms = MemoryQuery.tokens(query)
        return pack.documents.map { document ->
            val words = MemoryQuery.tokens(document.title + " " + document.keywords.joinToString(" "))
            val score = terms.count { term -> words.any { it.startsWith(term) } }
            document to score
        }.filter { terms.isEmpty() || it.second > 0 }.sortedWith(compareByDescending<Pair<KnowledgeDocument,Int>> { it.second }.thenBy { it.first.id })
            .take(limit).map { (document, _) -> KnowledgeHit(document,pack.references.filter { it.id in document.references },pack.version) }
    }
}

/** Only pretrusted publisher keys may authorize content; an imported file cannot add a key. */
class KnowledgePackStore(private val directory: File, private val trustedKeys: Map<String, ByteArray>) {
    private val pointer get() = File(directory,"active")
    private val previous get() = File(directory,"previous")
    private fun readPointer(file: File): String? = if(file.isFile && file.length() <= 65) file.readText().trim().takeIf { it.matches(Regex("[0-9a-f]{64}")) } else null
    private fun read(hash: String): KnowledgePack? = runCatching {
        val file = File(directory,"$hash.json")
        require(file.length() in 1..KnowledgePacks.MAX_BYTES.toLong())
        val bytes = file.readBytes()
        require(KnowledgePacks.digest(bytes)==hash)
        KnowledgePacks.parse(bytes)
    }.getOrNull()
    @Synchronized fun active(): KnowledgePack = readPointer(pointer)?.let(::read) ?: readPointer(previous)?.let(::read) ?: KnowledgePacks.embedded()
    @Synchronized fun canRollback(): Boolean = readPointer(previous)?.let(::read) != null
    private fun writePointer(file: File, hash: String) {
        val pending = File(directory,file.name+".tmp")
        pending.outputStream().use { it.write(hash.toByteArray());it.fd.sync() }
        check(pending.renameTo(file))
    }
    @Synchronized fun install(bytes: ByteArray, signature: ByteArray, keyId: String, expectedSha256: String): KnowledgePack {
        require(bytes.size <= KnowledgePacks.MAX_BYTES && signature.size == 64)
        require(KnowledgePacks.digest(bytes) == expectedSha256)
        val publicKey = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(requireNotNull(trustedKeys[keyId])))
        require(Signature.getInstance("Ed25519").run { initVerify(publicKey);update(bytes);verify(signature) })
        val pack = KnowledgePacks.parse(bytes)
        require(pack.id == KnowledgePacks.embedded().id)
        if(readPointer(pointer)==expectedSha256 && read(expectedSha256)!=null) return pack
        val currentVersion=active().version.split('.').map {it.toLong()}
        val nextVersion=pack.version.split('.').map {it.toLong()}
        require(nextVersion.zip(currentVersion).firstOrNull {it.first!=it.second}?.let {it.first>it.second}==true) {
            "Une mise à jour doit être plus récente ; utilisez le retour de version explicite."
        }
        directory.mkdirs()
        val temporary = File(directory,"install.tmp")
        try {
            temporary.outputStream().use { it.write(bytes);it.fd.sync() }
            check(temporary.renameTo(File(directory,"$expectedSha256.json")))
            // Keep the embedded version as an explicit rollback target on the first update.
            val old = readPointer(pointer) ?: run {
                val original = checkNotNull(javaClass.getResourceAsStream("/knowledge-fr.json")).use {it.readBytes()}
                KnowledgePacks.digest(original).also { hash -> File(directory,"$hash.json").writeBytes(original) }
            }
            writePointer(previous,old)
            writePointer(pointer,expectedSha256)
        } finally { temporary.delete() }
        return pack
    }
    @Synchronized fun rollback(): KnowledgePack {
        val hash = requireNotNull(readPointer(previous))
        val pack = requireNotNull(read(hash))
        val current = readPointer(pointer)
        writePointer(pointer,hash)
        if(current!=null) writePointer(previous,current)
        return pack
    }
}
