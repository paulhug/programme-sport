package com.programmesport

import java.io.*
import java.security.MessageDigest

/** A bundle contains the two EXISTING encrypted formats. Only its small manifest is new.
 * The authenticated manifest binds role, order, exact length and digest of both ciphertexts. */
object BackupBundle {
    enum class Part { JOURNAL, HEALTH }
    private val magic="PSBUNDLE".toByteArray(Charsets.US_ASCII)
    private const val VERSION=1
    private const val MANIFEST_LIMIT=4096
    const val JOURNAL_LIMIT=Int.MAX_VALUE.toLong()+61
    val MAX_FILE_BYTES=JOURNAL_LIMIT+PortableHealthBackup.MAX_FILE_BYTES+MANIFEST_LIMIT+13
    private data class Member(val part:Part,val length:Long,val digest:ByteArray)
    fun isBundle(prefix:ByteArray)=prefix.size>=8 && prefix.take(8).toByteArray().contentEquals(magic)
    private fun limit(part:Part)=if(part==Part.JOURNAL)JOURNAL_LIMIT else PortableHealthBackup.MAX_FILE_BYTES
    private fun hash(file:File,checkActive:()->Unit):ByteArray {
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input->val buffer=ByteArray(64*1024)
            try { while(true) { checkActive();val n=input.read(buffer);if(n<0)break;require(n>0);digest.update(buffer,0,n) } }
            finally {buffer.fill(0)}
        }
        return digest.digest()
    }
    fun write(output:OutputStream,members:Map<Part,File>,password:CharArray,checkActive:()->Unit={}) {
        require(members.keys==Part.entries.toSet()) {"UNIFIED_BACKUP_FORMAT"}
        val plan=Part.entries.map { part->val file=members.getValue(part)
            require(file.isFile && file.length() in 61..limit(part)) {"UNIFIED_BACKUP_SIZE"}
            Member(part,file.length(),hash(file,checkActive))
        }
        val plain=ByteArrayOutputStream().also { buffer->DataOutputStream(buffer).use { out->
            out.write(magic);out.writeByte(VERSION);out.writeByte(plan.size)
            plan.forEach { out.writeByte(it.part.ordinal);out.writeLong(it.length);out.write(it.digest) }
        } }.toByteArray()
        val encrypted=try {EncryptedBackup.encrypt(plain,password)}finally {plain.fill(0)}
        try {
            val out=DataOutputStream(output);out.write(magic);out.writeByte(VERSION);out.writeInt(encrypted.size);out.write(encrypted)
            plan.forEach { member->
                val digest=MessageDigest.getInstance("SHA-256");var count=0L
                members.getValue(member.part).inputStream().use { input->val buffer=ByteArray(64*1024)
                    try {while(true) {checkActive();val n=input.read(buffer);if(n<0)break;require(n>0)
                        count+=n;require(count<=member.length) {"UNIFIED_BACKUP_CHANGED"};digest.update(buffer,0,n);out.write(buffer,0,n)
                    }}finally {buffer.fill(0)}
                }
                require(count==member.length && MessageDigest.isEqual(digest.digest(),member.digest)) {"UNIFIED_BACKUP_CHANGED"}
            }
            checkActive();out.flush()
        } finally {encrypted.fill(0)}
    }
    /** Returned files are private ciphertext and belong to the caller. No public file is modified. */
    fun read(input:InputStream,password:CharArray,directory:File,checkActive:()->Unit={}):Map<Part,File> {
        val result=linkedMapOf<Part,File>()
        try {
            val source=DataInputStream(input);val prefix=ByteArray(8).also(source::readFully)
            require(prefix.contentEquals(magic) && source.readUnsignedByte()==VERSION) {"UNIFIED_BACKUP_VERSION"}
            val n=source.readInt();require(n in 61..MANIFEST_LIMIT) {"UNIFIED_BACKUP_FORMAT"}
            val encrypted=ByteArray(n).also(source::readFully)
            val plain=try {EncryptedBackup.decrypt(encrypted,password)}finally {encrypted.fill(0)}
            val plan=try {DataInputStream(ByteArrayInputStream(plain)).let { manifest->
                val tag=ByteArray(8).also(manifest::readFully)
                require(tag.contentEquals(magic) && manifest.readUnsignedByte()==VERSION && manifest.readUnsignedByte()==2) {"UNIFIED_BACKUP_FORMAT"}
                Part.entries.map { part->
                    require(manifest.readUnsignedByte()==part.ordinal) {"UNIFIED_BACKUP_FORMAT"}
                    val length=manifest.readLong();require(length in 61..limit(part)) {"UNIFIED_BACKUP_SIZE"}
                    Member(part,length,ByteArray(32).also(manifest::readFully))
                }.also {require(manifest.read()==-1) {"UNIFIED_BACKUP_FORMAT"}}
            }}finally {plain.fill(0)}
            plan.forEach { member->
                val file=EncryptedBackup.privateTemporary(directory);result[member.part]=file
                val digest=MessageDigest.getInstance("SHA-256");var remaining=member.length
                file.outputStream().use { out->val buffer=ByteArray(64*1024)
                    try {while(remaining>0) {checkActive();val count=source.read(buffer,0,minOf(buffer.size.toLong(),remaining).toInt())
                        if(count<0)throw EOFException("UNIFIED_BACKUP_INCOMPLETE")
                        require(count>0);digest.update(buffer,0,count);out.write(buffer,0,count);remaining-=count
                    }}finally {buffer.fill(0)}
                }
                require(MessageDigest.isEqual(digest.digest(),member.digest)) {"UNIFIED_BACKUP_INTEGRITY"}
                val inner=file.inputStream().use {stream->ByteArray(8).also {DataInputStream(stream).readFully(it)}}
                require(if(member.part==Part.JOURNAL)EncryptedBackup.isEncrypted(inner) else inner.contentEquals("PSHPARTS".toByteArray())) {"UNIFIED_BACKUP_FORMAT"}
            }
            require(source.read()==-1) {"UNIFIED_BACKUP_FORMAT"};checkActive();return result
        } catch(t:Throwable) {result.values.forEach {it.delete()};throw t}
    }
}
