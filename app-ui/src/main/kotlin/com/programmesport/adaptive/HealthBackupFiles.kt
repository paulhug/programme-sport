package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.programmesport.PortableHealthBackup
import java.io.File

/** Private ciphertext staging only; no provider filename is used as a local path. */
internal object HealthBackupFiles {
    private var initialized=false
    @Synchronized private fun directory(context:Context):File {
        val parent=context.applicationContext.noBackupFilesDir.canonicalFile
        val root=File(parent,"health-portable-staging")
        check(root.isDirectory || root.mkdir()) { "HEALTH_BACKUP_SPACE" }
        check(root.canonicalFile.parentFile==parent) { "HEALTH_BACKUP_FILE" }
        if(!initialized) {
            root.listFiles().orEmpty().filter { it.name.matches(Regex("health-portable-[0-9]+\\.enc")) }.forEach {
                check(!it.exists() || it.delete()) { "HEALTH_BACKUP_CLEANUP" }
            }
            initialized=true
        }
        return root
    }
    fun create(context:Context):File {
        val root=directory(context);check(root.usableSpace>=64L*1024*1024) { "HEALTH_BACKUP_SPACE" }
        return File.createTempFile("health-portable-",".enc",root)
    }
    fun remove(file:File?) { if(file!=null)check(!file.exists() || file.delete()) { "HEALTH_BACKUP_CLEANUP" } }
    fun importCiphertext(context:Context,uri:Uri,checkActive:()->Unit):File {
        require(uri.scheme=="content") { "HEALTH_BACKUP_FILE" }
        val file=create(context)
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)) { "HEALTH_BACKUP_FILE" }.use { input->file.outputStream().use { out->
                val buffer=ByteArray(64*1024)
                try {
                    var total=0L
                    while(true) {
                        checkActive();val count=input.read(buffer);if(count<0)break
                        total+=count;check(total<=PortableHealthBackup.MAX_FILE_BYTES) { "HEALTH_BACKUP_SIZE" }
                        check(file.usableSpace>=64L*1024*1024) { "HEALTH_BACKUP_SPACE" };out.write(buffer,0,count)
                    }
                    require(total>0) { "HEALTH_BACKUP_FILE" }
                } finally { buffer.fill(0) }
            } }
            return file
        } catch(t:Throwable) { remove(file);throw t }
    }
}
