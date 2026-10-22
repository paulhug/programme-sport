package com.programmesport.adaptive

import com.programmesport.experience.health.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthOpeningFactsTest {
    @Test fun channelConsentsComeFromTwoIndependentConfirmedSelectionsWithoutInventingAnyData() {
        HealthFactDatabase().use { db ->
            assertTrue(healthOpeningFacts(db.data).channels.isEmpty())
            assertFalse(healthOpeningFacts(db.data).samsungDirectActive)
            db.data.setting("auto_choice", """{"automatic":true,"from":"2026-01-01","until":"2026-10-20","zone":"Europe/Paris","families":["weight"]}""")
            assertEquals(setOf(BackfillChannel.SAMSUNG_DIRECT), healthOpeningFacts(db.data).channels)
            db.data.setting("hc_auto_choice", """{"automatic":true,"from":"2026-01-01","until":"2026-10-20","zone":"Europe/Paris","types":["WeightRecord"]}""")
            assertEquals(BackfillChannel.entries.toSet(), healthOpeningFacts(db.data).channels)
            db.data.setting("auto_choice", null)
            assertEquals(setOf(BackfillChannel.HEALTH_CONNECT), healthOpeningFacts(db.data).channels)
            assertFalse(healthOpeningFacts(db.data).samsungDirectActive)
        }
    }
    @Test fun malformedOrUnconfirmedChoicesDoNotBecomeAnOpeningAuthorization() {
        HealthFactDatabase().use { db ->
            db.data.setting("auto_choice", "not json")
            db.data.setting("hc_auto_choice", """{"automatic":false}""")
            assertTrue(healthOpeningFacts(db.data).channels.isEmpty())
        }
    }
}
