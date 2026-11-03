package com.programmesport

import java.io.OutputStream
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** A valid live Goal can fit its payload limit while JSON escaping makes its archive event unreadable. */
class StreamingBackupEntryLimitTest {
    @Test fun aValidGoalWhoseEscapedArchiveEntryExceedsTheReaderLimitIsNotAcknowledged() {
        val goal=Goal("SYNTHETIC-large-goal","SYNTHETIC notes",null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,1000,1000,notes="\"".repeat(InputLimits.BACKUP_BYTES/3))
        val payload=Codec.json.encodeToString(goal)
        val payloadBytes=payload.toByteArray(Charsets.UTF_8).size
        assertTrue("The Goal payload itself is within the accepted limit",payloadBytes<InputLimits.BACKUP_BYTES)
        val entry=Entry("SYNTHETIC-large-goal-event",goal.id,"goal",1000,1000,"UTC",payload)
        val errors=Journal.validate(listOf(entry))
        assertTrue("This counterexample must remain a valid live journal event: $errors",errors.isEmpty())
        val entryBytes=Codec.json.encodeToString(entry).toByteArray(Charsets.UTF_8).size
        assertTrue("Escaping the valid payload exceeds the event reader limit",entryBytes>InputLimits.BACKUP_BYTES)
        assertTrue(entryBytes<Int.MAX_VALUE)
        val backup=Backup(Versions.DB,1000,listOf(entry))
        val measured=runCatching {StreamingBackup.serializedSize(backup)}
        var written=0L
        val emitted=runCatching {StreamingBackup.write(backup,object:OutputStream() {
            override fun write(value:Int) {written++}
            override fun write(bytes:ByteArray,offset:Int,length:Int) {written+=length}
        })}
        println("STREAMING_ENTRY_LIMIT payloadBytes=$payloadBytes entryBytes=$entryBytes "+
            "journalErrors=${errors.size} sizeAcknowledged=${measured.isSuccess} "+
            "writeAcknowledged=${emitted.isSuccess} emittedBytes=$written")
        assertTrue("Length measurement must refuse an event the archive reader cannot admit",
            measured.exceptionOrNull() is IllegalArgumentException)
        assertTrue("Writing must refuse that same event, rather than publishing an unreadable archive",
            emitted.exceptionOrNull() is IllegalArgumentException)
        assertTrue("The oversized event is refused before its body reaches the output",written<InputLimits.BACKUP_BYTES)
    }
}
