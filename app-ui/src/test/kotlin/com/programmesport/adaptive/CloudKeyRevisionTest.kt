package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class CloudKeyRevisionTest {
    @Test fun retiringAKeyInvalidatesOtherOwnersOfThatFileOnly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = EncryptedCloudKeyStore(context, "SYNTHETIC-revision-a")
        val second = EncryptedCloudKeyStore(context, "SYNTHETIC-revision-a")
        val other = EncryptedCloudKeyStore(context, "SYNTHETIC-revision-b")
        val before = first.accessRevision()
        val unrelated = other.accessRevision()
        assertSame(before, second.accessRevision())
        first.clear()
        assertNotSame(before, second.accessRevision())
        assertSame(first.accessRevision(), second.accessRevision())
        assertSame(unrelated, other.accessRevision())
        assertFalse(first.present())
    }
}
