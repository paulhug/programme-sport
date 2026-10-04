package com.programmesport

import java.io.*
import java.security.MessageDigest

/** Container of existing PSBACKUP v1 encrypted files. No new cipher, nonce scheme or KDF.
 * An encrypted manifest authenticates the length, order and SHA-256 of EVERY encrypted part.
 * Only ciphertext is spooled. Each plaintext buffer is bounded and cleared after use.
 * Callers must complete read() INSIDE their destination transaction before committing. */
object PortableHealthBackup {
    private val magic="PSHPARTS".toByteArray(Charsets.US_ASCII)
    private const val VERSION=1
    const val PART_BYTES=8*1024*1024
    const val MAX_PLAINTEXT=1_200_000_000L
    private const val MAX_PARTS=((MAX_PLAINTEXT+PART_BYTES-1)/PART_BYTES).toInt()
    private const val MAX_MANIFEST=64*1024
    private const val MAX_PART_CIPHER=PART_BYTES+1024
    const val MAX_FILE_BYTES=MAX_PLAINTEXT+MAX_PARTS*1024L+MAX_MANIFEST+13
    private const val FORMAT="HEALTH_BACKUP_FORMAT"
    private data class Part(val length:Int,val digest:ByteArray)
    private data class Manifest(val plainBytes:Long,val parts:List<Part>)
    data class Info(val plainBytes:Long,val parts:Int)
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)

    /** partsFile must be a fresh app-private no-backup file, never a caller-selected public file.
     * It contains ciphertext only and is removed on every exit, including failed source reads. */
    fun write(destination:OutputStream,partsFile:File,password:CharArray,checkActive:()->Unit={},source:(OutputStream)->Unit):Info {
        require(EncryptedBackup.passwordValid(password)) { "HEALTH_BACKUP_PASSWORD" }
        try {
            val chunker=ChunkWriter(FileOutputStream(partsFile),password)
            val manifest=try { source(chunker);chunker.finish() } finally { chunker.destroy() }
            val encoded=encodeManifest(manifest)
            val encrypted=try { EncryptedBackup.encrypt(encoded,password) } finally { encoded.fill(0) }
            try {
                val out=DataOutputStream(destination)
                out.write(magic);out.writeByte(VERSION);out.writeInt(encrypted.size);out.write(encrypted)
                FileInputStream(partsFile).use { input->
                    val buffer=ByteArray(64*1024)
                    try {
                        var copied=0L
                        while(true) { checkActive();val n=input.read(buffer);if(n<0)break;out.write(buffer,0,n);copied+=n }
                        check(copied==manifest.parts.sumOf { it.length.toLong() }) { "HEALTH_BACKUP_SPOOL" }
                    } finally { buffer.fill(0) }
                }
                out.flush()
            } finally { encrypted.fill(0) }
            return Info(manifest.plainBytes,manifest.parts.size)
        } finally {
            check(!partsFile.exists() || partsFile.delete()) { "HEALTH_BACKUP_CLEANUP" }
        }
    }

    /** Reads all authenticated parts and rejects trailing data. The consumer must consume the
     * entire plaintext. A failure anywhere, including the final part, must roll back its changes. */
    fun <T> read(source:InputStream,password:CharArray,consume:(InputStream,Info)->T):T {
        val input=DataInputStream(source)
        val prefix=ByteArray(magic.size);input.readFully(prefix)
        require(prefix.contentEquals(magic) && input.readUnsignedByte()==VERSION) { "HEALTH_BACKUP_VERSION" }
        val size=input.readInt();require(size in 1..MAX_MANIFEST) { FORMAT }
        val encrypted=ByteArray(size);input.readFully(encrypted)
        val encoded=try { EncryptedBackup.decrypt(encrypted,password) } finally { encrypted.fill(0) }
        val manifest=try { decodeManifest(encoded) } finally { encoded.fill(0) }
        val stream=ChunkReader(input,password,manifest)
        try {
            val result=consume(stream,Info(manifest.plainBytes,manifest.parts.size))
            require(stream.read()==-1 && input.read()==-1) { FORMAT }
            return result
        } finally { stream.destroy() }
    }

    private fun encodeManifest(m:Manifest):ByteArray=ByteArrayOutputStream().also { buffer->
        DataOutputStream(buffer).use { out->
            out.write(magic);out.writeByte(VERSION);out.writeLong(m.plainBytes);out.writeInt(m.parts.size)
            m.parts.forEach { out.writeInt(it.length);out.write(it.digest) }
        }
    }.toByteArray()
    private fun decodeManifest(bytes:ByteArray):Manifest {
        require(bytes.size<=MAX_MANIFEST) { FORMAT }
        val input=DataInputStream(ByteArrayInputStream(bytes));val prefix=ByteArray(magic.size);input.readFully(prefix)
        require(prefix.contentEquals(magic) && input.readUnsignedByte()==VERSION) { FORMAT }
        val total=input.readLong();require(total in 0..MAX_PLAINTEXT) { "HEALTH_BACKUP_SIZE" }
        val count=input.readInt();require(count in 1..MAX_PARTS && count==maxOf(1,((total+PART_BYTES-1)/PART_BYTES).toInt())) { FORMAT }
        val parts=List(count) {
            val size=input.readInt();require(size in 61..MAX_PART_CIPHER) { FORMAT }
            Part(size,ByteArray(32).also(input::readFully))
        }
        require(input.read()==-1 && parts.sumOf { it.length.toLong() }<=MAX_FILE_BYTES) { FORMAT }
        return Manifest(total,parts)
    }

    private class ChunkWriter(val output:OutputStream,val password:CharArray):OutputStream() {
        private val buffer=ByteArray(PART_BYTES)
        private var used=0
        private var count=0L
        private var finished=false
        private val parts=ArrayList<Part>()
        override fun write(value:Int) { check(!finished);check(count<MAX_PLAINTEXT) { "HEALTH_BACKUP_SIZE" };buffer[used++]=value.toByte();count++;if(used==PART_BYTES)part() }
        override fun write(bytes:ByteArray,offset:Int,length:Int) {
            check(!finished);require(offset>=0 && length>=0 && offset<=bytes.size-length)
            check(count+length<=MAX_PLAINTEXT) { "HEALTH_BACKUP_SIZE" }
            var from=offset;var remaining=length
            while(remaining>0) {
                val n=minOf(remaining,PART_BYTES-used);bytes.copyInto(buffer,used,from,from+n)
                used+=n;count+=n;from+=n;remaining-=n
                if(used==PART_BYTES)part()
            }
        }
        private fun part() {
            check(parts.size<MAX_PARTS) { "HEALTH_BACKUP_SIZE" }
            val plain=if(used==buffer.size)buffer else buffer.copyOf(used)
            val encrypted=try { EncryptedBackup.encrypt(plain,password) } finally { plain.fill(0);buffer.fill(0) }
            try { output.write(encrypted);parts.add(Part(encrypted.size,digest(encrypted)));used=0 }
            finally { encrypted.fill(0) }
        }
        fun finish():Manifest {
            check(!finished);if(used>0 || parts.isEmpty())part();output.flush();finished=true
            return Manifest(count,parts.toList())
        }
        // Ownership stays with write(); a serializer closing its view must not close the spool early.
        override fun close()=flush()
        fun destroy() { buffer.fill(0);output.close() }
    }
    private class ChunkReader(val input:DataInputStream,val password:CharArray,val manifest:Manifest):InputStream() {
        private var buffer=ByteArray(0)
        private var offset=0
        private var index=0
        private var total=0L
        private fun availablePart():Boolean {
            if(offset<buffer.size)return true
            buffer.fill(0);buffer=ByteArray(0);offset=0
            if(index==manifest.parts.size) { require(total==manifest.plainBytes) { FORMAT };return false }
            val part=manifest.parts[index];val encrypted=ByteArray(part.length);input.readFully(encrypted)
            val plain=try {
                require(MessageDigest.isEqual(digest(encrypted),part.digest)) { "HEALTH_BACKUP_INTEGRITY" }
                EncryptedBackup.decrypt(encrypted,password)
            } finally { encrypted.fill(0) }
            buffer=plain;index++;total+=plain.size
            val expected=if(index<manifest.parts.size)PART_BYTES else (manifest.plainBytes-(index-1L)*PART_BYTES).toInt()
            require(plain.size==expected && total<=manifest.plainBytes) { FORMAT }
            return if(plain.isEmpty())availablePart() else true
        }
        override fun read():Int=if(availablePart())buffer[offset++].toInt() and 255 else -1
        override fun read(bytes:ByteArray,from:Int,length:Int):Int {
            require(from>=0 && length>=0 && from<=bytes.size-length)
            if(length==0)return 0
            if(!availablePart())return -1
            val n=minOf(length,buffer.size-offset);buffer.copyInto(bytes,from,offset,offset+n);offset+=n;return n
        }
        override fun close()=Unit
        fun destroy() { buffer.fill(0);buffer=ByteArray(0) }
    }
}
