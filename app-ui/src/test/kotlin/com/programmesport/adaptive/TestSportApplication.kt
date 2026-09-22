package com.programmesport.adaptive

import androidx.room.Room
import com.programmesport.LocalDatabase

/**
 * JVM UI tests use Room without Android-native SQLCipher. Production encryption is tested on
 * Android.
 */
open class TestSportApplication : SportApplication() {
    override fun createDatabase(): LocalDatabase =
        Room.inMemoryDatabaseBuilder(this, LocalDatabase::class.java).build()
}
