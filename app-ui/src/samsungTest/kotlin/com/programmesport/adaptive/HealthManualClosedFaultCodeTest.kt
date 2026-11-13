package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The visible failure caption must never turn an SDK exception message into a diagnostic code. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthManualClosedFaultCodeTest {
    @Test fun anUppercaseProviderMessageIsNotPersistedOrDisplayedAsAClosedFailureCode()=runBlocking {
        val db=SyntheticHealthDatabase()
        val marker="SYNTHETIC_PRIVATE_PROVIDER_TOKEN"
        val work=mutableListOf<Pair<String,Int>>()
        val transport=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String):Boolean=error("No provider read is expected")
            override suspend fun reserve(type:String):String=error("No provider read is expected")
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch=error("No provider read is expected")
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges=error("No provider read is expected")
        }
        try {
            val machine=HealthConnectDurableImport(db.data,transport,{throw IllegalStateException(marker)},
                {token,step,_->work+=token to step})
            machine.startManual(HealthConnectImportChoice("2026-11-08","2026-11-09","UTC",listOf("StepsRecord")))
            val (token,step)=work.single();machine.execute(token,step)
            val state=requireNotNull(HealthConnectDurableImport.latestManual(db.data))
            assertEquals(HealthManualImportPhase.FAILED,state.phase)
            assertFalse("A regex-matching provider message is still private",healthManualStatusFr(state).contains(marker))
            assertFalse(db.data.setting(HealthConnectDurableImport.SETTING)!!.contains(marker))
            assertEquals("X:java.lang.IllegalStateException",state.faultCode)
            assertTrue(healthManualStatusFr(state).contains("X:java.lang.IllegalStateException"))
        } finally {db.helper.close()}
    }
}
