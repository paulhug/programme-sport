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
            require(plaintext.size<=MAX_PLAINTEXT_BYTES) {"Trace trop volumineuse ; aucune sauvegarde partielle créée."}
            return EncryptedBackup.encrypt(plaintext,password)
        } finally {plaintext.fill(0)}
    }

    fun restore(store:OutingStore,encrypted:ByteArray,password:CharArray):Boolean = inspect(encrypted,password).restoreTo(store)

    fun inspect(encrypted:ByteArray,password:CharArray):VerifiedOutdoorTrace {
        require(encrypted.size<=MAX_FILE_BYTES) {"Sauvegarde de trace trop volumineuse."}
        val plaintext=EncryptedBackup.decrypt(encrypted,password)
        try {
            require(plaintext.size<=MAX_PLAINTEXT_BYTES)
            val text=InputLimits.utf8(plaintext)
            InputLimits.json(text,MAX_PLAINTEXT_BYTES)
            val archive=Codec.json.decodeFromString<PortableOutdoorTrace>(text)
            require(archive.type=="programme-sport/outdoor-trace" && archive.version==1) {"Ce fichier n’est pas une sauvegarde de trace compatible."}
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
        } finally {plaintext.fill(0)}
    }
}
