package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.HealthDataFiles
import java.io.File
import java.lang.reflect.InvocationTargetException
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Negative preflight only, before Android Keystore. No fake key, no encryption/device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthKeyRecoveryTest {
    private fun attempt(context:Context):Throwable {
        val method=HealthDataFiles::class.java.getDeclaredMethod("loadKey",Context::class.java,Boolean::class.javaPrimitiveType)
        method.isAccessible=true
        return assertThrows(InvocationTargetException::class.java) { method.invoke(HealthDataFiles,context,true) }.cause!!
    }
    @Test fun missingEnvelopeOnExistingDatabaseCannotGenerateReplacementKeyOrEraseDatabase() {
        val c=ApplicationProvider.getApplicationContext<Context>();val db=File(c.noBackupFilesDir,"health-data-v1.db")
        val key=File(c.noBackupFilesDir,"health-data-key-v1.bin");val body="SYNTHETIC-ENCRYPTED-DATABASE-STANDIN".toByteArray()
        try {
            db.writeBytes(body);assertFalse(key.exists())
            assertEquals("HEALTH_DATA_KEY_MISSING",attempt(c).message)
            assertArrayEquals(body,db.readBytes());assertFalse(key.exists())
        } finally { db.delete();key.delete() }
    }
    @Test fun malformedEnvelopeIsPreservedAndNeverRegenerated() {
        val c=ApplicationProvider.getApplicationContext<Context>();val db=File(c.noBackupFilesDir,"health-data-v1.db")
        val key=File(c.noBackupFilesDir,"health-data-key-v1.bin");val body=byteArrayOf(9,8,7,6)
        try {
            db.writeText("SYNTHETIC");key.writeBytes(body)
            assertEquals("HEALTH_DATA_KEY_INVALID",attempt(c).message)
            assertArrayEquals(body,key.readBytes());assertEquals("SYNTHETIC",db.readText())
        } finally { db.delete();key.delete() }
    }
}
