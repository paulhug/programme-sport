package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.CloudBudgetLedger
import java.nio.file.Files
import javax.crypto.KeyGenerator
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class EncryptedCloudBudgetStoreTest {
    @Test fun `private budget survives recreation and corruption fails closed`() {
        val dir=Files.createTempDirectory("budget-fixture").toFile()
        val context=object:ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun getNoBackupFilesDir()=dir
        }
        val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        try {
            val ledger=CloudBudgetLedger(EncryptedCloudBudgetStore(context) {key})
            ledger.setCeiling(5_000_000)
            val id=ledger.reserve(4_000_000)
            val reopened=CloudBudgetLedger(EncryptedCloudBudgetStore(context) {key})
            assertTrue(reopened.snapshot().reservations.containsKey(id))
            assertThrows(IllegalArgumentException::class.java) {reopened.reserve(2_000_000)}
            val file=dir.resolve("assistant-cloud-budget-v1")
            assertFalse(file.readBytes().toString(Charsets.UTF_8).contains("ceilingMicros"))
            val bytes=file.readBytes();bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte();file.writeBytes(bytes)
            assertThrows(Exception::class.java) {CloudBudgetLedger(EncryptedCloudBudgetStore(context) {key}).snapshot()}
        } finally {dir.deleteRecursively()}
    }
}
