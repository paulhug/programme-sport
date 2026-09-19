package com.programmesport.adaptive

import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** Recheck private weights before native loading; file length alone is not integrity. */
internal suspend fun verifyModelFile(file:File,expectedBytes:Long,expectedSha256:String):Boolean = withContext(Dispatchers.IO) {
    require(expectedBytes>0 && expectedSha256.matches(Regex("[0-9a-f]{64}")))
    if(!file.isFile || file.length()!=expectedBytes) return@withContext false
    val digest=MessageDigest.getInstance("SHA-256")
    var count=0L
    file.inputStream().use {input ->
        val buffer=ByteArray(1024*1024)
        while(true) {
            coroutineContext.ensureActive()
            val n=input.read(buffer)
            if(n<0) break
            count+=n
            if(count>expectedBytes) return@withContext false
            digest.update(buffer,0,n)
        }
    }
    count==expectedBytes && digest.digest().joinToString("") {"%02x".format(it)}==expectedSha256
}
