package com.programmesport.outing

import com.programmesport.Codec
import com.programmesport.EncryptedBackup
import com.programmesport.InputLimits
import com.programmesport.OutdoorJournal
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
private data class PortableOutdoorTrace(val type:String="programme-sport/outdoor-trace",val version:Int=1,
    val recordingId:String,val frames:List<String>)

/** Authenticated, bounded and structurally validated. Install only after checking any central association. */
class VerifiedOutdoorTrace internal constructor(val recordingId:String,val fingerprint:String,private val frames:List<String>) {
    fun restoreTo(store:OutingStore):Boolean = store.restorePortable(recordingId,frames)
}

/** One explicitly selected terminal trace. Separate from journal/Health backups; never exports a device key. */
object OutdoorTraceBackup {
    const val MAX_SOURCE_BYTES=4*1024*1024
    const val MAX_FRAMES=20_000
    const val MAX_PLAINTEXT_BYTES=8*1024*1024
    const val MAX_FILE_BYTES=MAX_PLAINTEXT_BYTES+128

    fun export(store:OutingStore,id:String,password:CharArray):ByteArray {
        val frames=store.portableFrames(id)
        store.validatePortable(id,frames)
        require(store.loadRecording(id)?.phase==RecorderPhase.STOPPED) {"Terminez la sortie avant sa sauvegarde."}
        val plaintext=Codec.json.encodeToString(PortableOutdoorTrace(recordingId=id,frames=frames)).toByteArray(Charsets.UTF_8)
        try {
            if(plaintext.size>MAX_PLAINTEXT_BYTES) throw OutdoorTraceFailure(OutdoorTraceProblem.TOO_LARGE)
            return EncryptedBackup.encrypt(plaintext,password)
        } finally {plaintext.fill(0)}
    }

    fun restore(store:OutingStore,encrypted:ByteArray,password:CharArray):Boolean = inspect(encrypted,password).restoreTo(store)

    fun inspect(encrypted:ByteArray,password:CharArray):VerifiedOutdoorTrace {
        if(encrypted.size>MAX_FILE_BYTES) throw OutdoorTraceFailure(OutdoorTraceProblem.TOO_LARGE)
        if(!EncryptedBackup.isEncrypted(encrypted)) throw OutdoorTraceFailure(OutdoorTraceProblem.FORMAT)
        val plaintext=try {EncryptedBackup.decrypt(encrypted,password)}
            catch(_:IllegalArgumentException) {throw OutdoorTraceFailure(OutdoorTraceProblem.AUTHENTICATION_OR_DAMAGE)}
        try {
            if(plaintext.size>MAX_PLAINTEXT_BYTES) throw OutdoorTraceFailure(OutdoorTraceProblem.TOO_LARGE)
            val text=InputLimits.utf8(plaintext)
            InputLimits.json(text,MAX_PLAINTEXT_BYTES)
            val archive=try {Codec.json.decodeFromString<PortableOutdoorTrace>(text)}
                catch(_:kotlinx.serialization.SerializationException) {throw OutdoorTraceFailure(OutdoorTraceProblem.FORMAT)}
            if(archive.type!="programme-sport/outdoor-trace" || archive.version!=1)
                throw OutdoorTraceFailure(OutdoorTraceProblem.FORMAT)
            val source=OutingStore(object:OutingPersistence {
                override fun append(id:String,line:String):Unit=error("Source de validation en lecture seule.")
                override fun lines(id:String)=if(id==archive.recordingId) archive.frames else emptyList()
                override fun ids()=listOf(archive.recordingId)
                override fun delete(id:String)=false
            })
            source.validatePortable(archive.recordingId,archive.frames)
            val fingerprint=OutdoorJournal.sourceFingerprint(requireNotNull(source.metadata(archive.recordingId)),
                source.readJournal(archive.recordingId),source.readMarks(archive.recordingId))
            return VerifiedOutdoorTrace(archive.recordingId,fingerprint,archive.frames)
        } catch(error:OutdoorTraceFailure) {throw error}
        catch(_:IllegalArgumentException) {throw OutdoorTraceFailure(OutdoorTraceProblem.FORMAT)}
        finally {plaintext.fill(0)}
    }
}
