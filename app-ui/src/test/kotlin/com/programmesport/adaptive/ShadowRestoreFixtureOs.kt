package com.programmesport.adaptive

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.File
import java.io.FileDescriptor
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.READ
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicInteger
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.util.ReflectionHelpers.ClassParameter.from

/** Robolectric's ShadowLinux.open uses RandomAccessFile, which cannot open a directory.
 * Only registered private owner-fixture directories use a real host directory channel.
 * Android production Os.open/fsync/close and every unregistered call remain unchanged. */
internal object RestoreFixtureDirectorySync {
    private val gate=Any()
    private val roots=mutableSetOf<Registration>()
    private data class Handle(val owner:Registration,val channel:FileChannel)
    private val handles=IdentityHashMap<FileDescriptor,Handle>()

    class Registration internal constructor(internal val root:Path):Closeable {
        val forcedDirectories=AtomicInteger()
        val openHandles:Int get()=synchronized(gate) {handles.values.count {it.owner===this}}
        override fun close() {
            val leaked=synchronized(gate) {
                roots.remove(this)
                handles.entries.filter {it.value.owner===this}.map {it.key to it.value}.also {rows->
                    rows.forEach {handles.remove(it.first)}
                }
            }
            var failure:Throwable?=null
            for((_,handle) in leaked)try {handle.channel.close()}
                catch(error:Throwable) {if(failure==null)failure=error else failure.addSuppressed(error)}
            if(leaked.isNotEmpty())throw IllegalStateException("Directory descriptor leaked by fixture operation").also {
                failure?.let(it::addSuppressed)
            }
            failure?.let {throw it}
        }
    }

    fun register(root:File):Registration {
        val path=root.toPath().toAbsolutePath().normalize()
        require(root.name.startsWith("SYNTHETIC-restore-owner-") && Files.isDirectory(path,NOFOLLOW_LINKS))
        require(!Files.isSymbolicLink(path) && path.toRealPath()==path)
        return synchronized(gate) {
            check(roots.none {it.root==path})
            Registration(path).also {roots+=it}
        }
    }

    fun open(path:String,flags:Int):FileDescriptor?=synchronized(gate) {
        val requested=File(path).toPath().toAbsolutePath().normalize()
        val owner=roots.firstOrNull {requested.startsWith(it.root)} ?: return@synchronized null
        var cursor:Path?=requested
        while(cursor!=null && cursor.startsWith(owner.root)) {
            if(Files.isSymbolicLink(cursor))throw ErrnoException("open",OsConstants.ELOOP)
            cursor=cursor.parent
        }
        if(!Files.isDirectory(requested,NOFOLLOW_LINKS))return@synchronized null
        if(flags!=OsConstants.O_RDONLY)throw ErrnoException("open",OsConstants.EACCES)
        try {
            val channel=FileChannel.open(requested,READ)
            FileDescriptor().also {handles[it]=Handle(owner,channel)}
        } catch(failure:IOException) {throw ErrnoException("open",OsConstants.EIO,failure)}
    }

    fun fsync(fd:FileDescriptor):Boolean=synchronized(gate) {
        val handle=handles[fd] ?: return@synchronized false
        try {
            handle.channel.force(true)
            handle.owner.forcedDirectories.incrementAndGet()
            true
        } catch(failure:IOException) {throw ErrnoException("fsync",OsConstants.EIO,failure)}
    }

    fun close(fd:FileDescriptor):Boolean {
        val handle=synchronized(gate) {handles.remove(fd)} ?: return false
        try {handle.channel.close();return true}
        catch(failure:IOException) {throw ErrnoException("close",OsConstants.EIO,failure)}
    }

    internal fun channelForTest(fd:FileDescriptor):FileChannel =
        synchronized(gate) {requireNotNull(handles[fd]).channel}
}

@Implements(Os::class)
class ShadowRestoreFixtureOs {
    companion object {
        // Robolectric's reflection bridge wraps checked exceptions. Preserve only
        // the declared Os errno exception; unrelated runtime failures stay intact.
        private inline fun <T> originalErrno(block:()->T):T = try {block()}
        catch(wrapped:RuntimeException) {
            val errno=wrapped.cause as? ErrnoException
            if(errno!=null)throw errno
            throw wrapped
        }

        @JvmStatic @Implementation
        fun open(path:String?,flags:Int,mode:Int):FileDescriptor =
            path?.let {RestoreFixtureDirectorySync.open(it,flags)} ?: originalErrno {
                Shadow.directlyOn<FileDescriptor,Os>(Os::class.java,"open",
                    from(String::class.java,path),from(Int::class.javaPrimitiveType!!,flags),from(Int::class.javaPrimitiveType!!,mode))
            }

        @JvmStatic @Implementation
        fun fsync(fd:FileDescriptor?) {
            if(fd==null || !RestoreFixtureDirectorySync.fsync(fd)) originalErrno {
                Shadow.directlyOn<Any?,Os>(Os::class.java,"fsync",from(FileDescriptor::class.java,fd))
            }
        }

        @JvmStatic @Implementation
        fun close(fd:FileDescriptor?) {
            if(fd==null || !RestoreFixtureDirectorySync.close(fd)) originalErrno {
                Shadow.directlyOn<Any?,Os>(Os::class.java,"close",from(FileDescriptor::class.java,fd))
            }
        }
    }
}
