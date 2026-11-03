package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.HeldPathCodec
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** One canonical 416-event fixture shared by the host and native benches. */
internal object LargeSportArchive416 {
    val clock: Clock = Clock.fixed(Instant.ofEpochMilli(1_800_000_000_000L), ZoneOffset.UTC)
    const val archivedAt = 1_450_000_000_000L
    const val revisions = 411
    const val eventCount = 416
    const val legacyJson = """{"id":"SYNTHETIC-legacy-goal","name":"SYNTHETIC ancien objectif","quality":null,"metric":"free","target":null,"unit":"","priority":1.0,"deadline":null,"status":"ACTIVE","created":1450000000000,"modified":1450000000000}"""
    val oldActivity = Activity("SYNTHETIC-old-walk", "walk", archivedAt, "UTC", duration = 90, sources = emptyList())
    data class Seed(val small: Backup, val goalId: String, val original: HeldPathRead)

    suspend fun seed(repo: Repository, pack: Pack): Seed {
        repo.put("goal", "SYNTHETIC-legacy-goal", legacyJson, archivedAt)
        repo.put("activity", oldActivity.id, Codec.json.encodeToString(oldActivity), archivedAt)
        repo.put("activity", oldActivity.id, Codec.json.encodeToString(oldActivity.copy(notes = "SYNTHETIC corrected note")), archivedAt)
        val shown = CheminProjector.project(AmbitionUnderstanding.understand(
            "Je veux tenir un dead hang de 60 secondes en pronation."), repo.ambitionFacts(pack))
        val review = repo.prepareAmbition(shown, 0, pack)
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        val original = repo.readAmbitionPath(receipt.entity, pack)
        val small = repo.backup()
        check(small.entries.size == 5 && small.entries.count { it.kind == "goal" && it.entity == receipt.entity } == 2)
        check(original.goal.heldPath != null)
        // Inspect the actual backup wire, not merely the Goal that remains in memory.
        val persistent = Codec.json.decodeFromString<Backup>(Codec.json.encodeToString(small))
        val saved = persistent.entries.single { it.id == receipt.revision }
        check(saved.kind == "goal" && saved.entity == receipt.entity)
        check(Codec.json.parseToJsonElement(saved.payload).jsonObject["heldPath"] is JsonObject) {
            "ADOPTED_HELD_PATH_MISSING_FROM_REAL_BACKUP"
        }
        check(Codec.json.decodeFromString<Goal>(saved.payload) == original.goal) {
            "ADOPTED_GOAL_CHANGED_IN_REAL_BACKUP"
        }
        return Seed(small, receipt.entity, original)
    }

    private val payload by lazy { Codec.json.encodeToString(RawActivityObservation("SYNTHETIC-heavy-history",
        Activity("SYNTHETIC-heavy-history", "bike", archivedAt, "UTC", duration = 3600,
            sources = emptyList(), notes = "s".repeat(128 * 1024)), receivedAt = archivedAt)) }

    fun heavy(index: Int) = Entry("SYNTHETIC-heavy-$index", "SYNTHETIC-heavy-history", "raw_activity",
        archivedAt, archivedAt + index, "UTC", if (index == revisions - 1) "{}" else payload,
        if (index == 0) null else "SYNTHETIC-heavy-${index - 1}", deleted = index == revisions - 1)

    fun writePlain(small: Backup, plain: File) {
        check(small.entries.size == 5)
        plain.bufferedWriter().use { output ->
            output.write("{\"schema\":${Versions.DB},\"at\":${clock.millis()},\"entries\":[")
            repeat(revisions) { index -> if (index > 0) output.write(","); output.write(Codec.json.encodeToString(heavy(index))) }
            small.entries.forEach { output.write(","); output.write(Codec.json.encodeToString(it)) }
            output.write("]}")
        }
        check(plain.length() > 50L * 1024 * 1024) { "ACTUAL_ARCHIVE_MUST_EXCEED_50_MIB" }
    }

    fun encrypt(plain: File, target: File, password: CharArray) {
        val salt = ByteArray(16) { it.toByte() }; val nonce = ByteArray(12) { (it + 20).toByte() }
        val header = ByteBuffer.allocate(45).put("PSBACKUP".toByteArray()).put(1.toByte())
            .putInt(600_000).putInt(plain.length().toInt()).put(salt).put(nonce).array()
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); updateAAD(header)
            }
            target.outputStream().use { output ->
                output.write(header)
                CipherOutputStream(output, cipher).use { encrypted -> plain.inputStream().use { it.copyTo(encrypted, 8192) } }
            }
        } finally { key.fill(0); spec.clearPassword() }
        check(target.length() == plain.length() + 61)
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun projection(value: HeldPathRead): List<String> {
        val held = checkNotNull(value.goal.heldPath) { "ADOPTED_HELD_PATH_MISSING" }
        val before = checkNotNull(value.before) { "HELD_REFERENCE_FACTS_MISSING" }
        // PathProject and SelfJournal are read models. The product persists the Goal's
        // explicit HeldPathCodec wire plus immutable reference events, not those models.
        check(HeldPathCodec.readProject(held) == value.current) { "HELD_PROJECT_CHANGED" }
        check(HeldPathCodec.readBefore(held, before.entries) == before) { "HELD_REFERENCE_FACTS_CHANGED" }
        return listOf(
            Codec.json.encodeToString(value.goal), held.project.toString(), Codec.json.encodeToString(before.entries)
        ) + value.history.map { "${it.eventId}\u0000${it.recordedAt}\u0000${Codec.json.encodeToString(it.decision)}" }
    }

    /** Stream actual rows, compare every field/payload and compute the complete journal digest. */
    fun verifyJournal(db: LocalDatabase, small: Backup): String {
        val sorted = small.entries.sortedWith(compareBy<Entry> { it.recorded }.thenBy { it.id })
        val expectedDigest = MessageDigest.getInstance("SHA-256")
        val actualDigest = MessageDigest.getInstance("SHA-256")
        val readable = db.openHelper.readableDatabase
        readable.query("SELECT id,entity,kind,at,recorded,zone,payload,supersedes,deleted,source,sourceId,schema FROM journal ORDER BY recorded,id").use { cursor ->
            var count = 0
            while (cursor.moveToNext()) {
                check(count < eventCount) { "UNEXPECTED_EXTRA_JOURNAL_ROW" }
                val actual = Entry(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3),
                    cursor.getLong(4), cursor.getString(5), cursor.getString(6), cursor.getString(7), cursor.getInt(8) != 0,
                    cursor.getString(9), cursor.getString(10), cursor.getInt(11))
                val expected = if (count < revisions) heavy(count) else sorted[count - revisions]
                check(actual == expected) { "EXACT_JOURNAL_ROW_MISMATCH:$count" }
                expectedDigest.update(Codec.json.encodeToString(expected).toByteArray(Charsets.UTF_8)); expectedDigest.update(10.toByte())
                actualDigest.update(Codec.json.encodeToString(actual).toByteArray(Charsets.UTF_8)); actualDigest.update(10.toByte())
                count++
            }
            check(count == eventCount) { "EXACT_JOURNAL_COUNT_MISMATCH" }
        }
        val actualHash = actualDigest.digest()
        check(expectedDigest.digest().contentEquals(actualHash)) { "EXACT_JOURNAL_DIGEST_MISMATCH" }
        readable.query("SELECT event FROM heads WHERE `key`='raw_activity:SYNTHETIC-heavy-history'").use {
            check(it.moveToFirst() && it.getString(0) == "SYNTHETIC-heavy-${revisions - 1}") { "TOMBSTONE_HEAD_MISMATCH" }
        }
        readable.query("SELECT COUNT(*) FROM heads").use { check(it.moveToFirst() && it.getInt(0) == 4) }
        return actualHash.joinToString("") { "%02x".format(it) }
    }
}
