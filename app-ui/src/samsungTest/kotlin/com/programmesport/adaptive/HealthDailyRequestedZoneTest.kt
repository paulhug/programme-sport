package com.programmesport.adaptive

import androidx.health.connect.client.HealthConnectClient
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.*
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A historical ticket keeps its zone; a zone-free SDK request cannot masquerade as it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthDailyRequestedZoneTest {
    @Test fun aHistoricalZoneATicketOnDeviceBRefusesDailyBucketsBeforeAnyPermissionOrProviderCall()=runBlocking {
        val calls=AtomicInteger();val observed=mutableListOf<Set<String>>()
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {_,_,_->
            calls.incrementAndGet();error("SYNTHETIC_PRIVATE_SDK_DETAILS_MUST_NOT_BE_READ")
        } as HealthConnectClient
        val original=ZoneId.of("Europe/Paris");val device=ZoneId.of("America/New_York")
        val reader=HealthConnectDailyAggregateReader(client,{Instant.parse("2026-11-01T12:00:00Z")},{observed+=it},{device})
        val failure=runCatching {reader.read("StepsRecord",LocalDate.of(2026,10,24),LocalDate.of(2026,10,26),original)}.exceptionOrNull()
        assertTrue(failure is HealthImportFailure)
        val fault=(failure as HealthImportFailure).fault
        assertEquals(HealthFailureReason.QUERY_TIMEZONE_CHANGED,fault.reason);assertEquals(HealthImportStage.REQUEST,fault.stage)
        assertEquals(0,calls.get());assertTrue(observed.isEmpty())
        assertTrue(HealthManualDailyProgress.faultFr(fault).contains("totaux déjà conservés restent inchangés"))
    }
}
