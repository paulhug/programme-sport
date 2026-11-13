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
            assertNull("A genuine first activation has no prior consent decision",db.data.resumeHealthOpeningChoices())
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
    @Test fun repeatedPauseAndResumeKeepExactChoicesAndNeverOverwriteANewerActiveChoice() {
        HealthFactDatabase().use { db ->
            val samsung="""{"automatic":true,"from":"2026-01-01","until":"2026-10-20","zone":"Europe/Paris","families":["RECORD:HEART_RATE"]}"""
            val hc="""{"automatic":true,"from":"2026-01-01","until":"2026-10-20","zone":"Europe/Paris","types":["DistanceRecord","ActiveCaloriesBurnedRecord"]}"""
            val newer=hc.replace(",\"ActiveCaloriesBurnedRecord\"", "")
            db.data.setting("auto_choice",samsung);db.data.setting("hc_auto_choice",hc)
            db.data.pauseHealthOpeningChoices(legacyEnabled=true);db.data.pauseHealthOpeningChoices()
            assertNull(db.data.setting("auto_choice"));assertNull(db.data.setting("hc_auto_choice"))
            assertTrue(healthOpeningFacts(db.data).channels.isEmpty())
            // A different explicit local choice made during pause wins on resume.
            db.data.setting("hc_auto_choice",newer)
            val recreated=com.programmesport.healtharchive.HealthDataStore(db.db)
            assertEquals(true,recreated.resumeHealthOpeningChoices())
            assertEquals("An archive already resumed cannot grant legacy consent again",false,recreated.resumeHealthOpeningChoices())
            assertEquals(samsung,recreated.setting("auto_choice"))
            assertEquals(newer,recreated.setting("hc_auto_choice"))
            assertNull(recreated.setting("auto_choice_paused"));assertNull(recreated.setting("hc_auto_choice_paused"))
            assertNull(recreated.setting("auto_pause_legacy_enabled"))
            assertEquals(BackfillChannel.entries.toSet(),healthOpeningFacts(recreated).channels)
        }
    }

    @Test fun aFailureHalfwayThroughPauseOrResumeRollsBackBothSelections() {
        HealthFactDatabase().use { db ->
            val samsung="SYNTHETIC-exact-Samsung-choice"
            val hc="SYNTHETIC-exact-HC-choice"
            db.data.setting("auto_choice",samsung);db.data.setting("hc_auto_choice",hc)
            fun failsOnDelete(key:String)=com.programmesport.healtharchive.HealthDataStore(
                object:androidx.sqlite.db.SupportSQLiteDatabase by db.db {
                    override fun execSQL(sql:String,bindArgs:Array<out Any?>) {
                        if(sql=="DELETE FROM settings WHERE name=?" && bindArgs.singleOrNull()==key)
                            error("SYNTHETIC-control-write-failure")
                        db.db.execSQL(sql,bindArgs)
                    }
                })
            assertThrows(IllegalStateException::class.java) {
                failsOnDelete("hc_auto_choice").pauseHealthOpeningChoices()
            }
            assertFalse(db.db.inTransaction())
            assertEquals(samsung,db.data.setting("auto_choice"));assertEquals(hc,db.data.setting("hc_auto_choice"))
            assertNull(db.data.setting("auto_choice_paused"));assertNull(db.data.setting("hc_auto_choice_paused"))
            assertNull(db.data.setting("auto_pause_legacy_enabled"))
            db.data.pauseHealthOpeningChoices()
            assertThrows(IllegalStateException::class.java) {
                failsOnDelete("hc_auto_choice_paused").resumeHealthOpeningChoices()
            }
            assertFalse(db.db.inTransaction())
            assertNull(db.data.setting("auto_choice"));assertNull(db.data.setting("hc_auto_choice"))
            assertEquals(samsung,db.data.setting("auto_choice_paused"));assertEquals(hc,db.data.setting("hc_auto_choice_paused"))
            assertEquals("false",db.data.setting("auto_pause_legacy_enabled"))
        }
    }

}
