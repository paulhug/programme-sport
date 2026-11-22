package com.programmesport.adaptive

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A rejected restore must not migrate legacy metadata or change synchronization preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class BackupApplicationBoundaryTest {
    @Test fun invalidRestoreDoesNotWriteBeforeTheCanonicalTransaction() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val legacy = EditorialInterimMigration.preferences(app)
        legacy.edit().clear().putString("favorites", "[]").commit()
        val model = AppModel(app)
        val owner = ViewModelStore().apply { put("synthetic", model) }
        try {
            val before = model.repo.backup()
            val prefsBefore = legacy.all.toMap()
            model.prepared.value = Backup(Versions.DB + 1, before.at, emptyList())
            model.restore()
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            while (model.busy.value && System.nanoTime() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.yield()
            }
            assertFalse("restore completed with a validation failure", model.busy.value)
            assertNotNull(model.message.value)
            assertEquals(before.entries, model.repo.backup().entries)
            assertEquals(prefsBefore, legacy.all)
            assertNotNull(model.prepared.value)
        } finally { owner.clear(); legacy.edit().clear().commit() }
    }
}
