package com.programmesport.adaptive

import android.content.Context
import java.util.concurrent.atomic.AtomicLong

/** Host fixtures reserve an unused short file; existing databases are never reused. */
internal object ShortFixtureDatabaseNames {
    private val sequence = AtomicLong()

    fun next(context: Context): String {
        while (true) {
            val id = sequence.updateAndGet { Math.incrementExact(it) }.toString(36)
            val name = "f$id.db"
            val file = context.getDatabasePath(name)
            val directory = requireNotNull(file.parentFile)
            check(directory.mkdirs() || directory.isDirectory)
            if (file.createNewFile()) return name
        }
    }
}
