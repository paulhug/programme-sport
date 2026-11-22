package com.programmesport

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.HealthImportStatus
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HealthDiagnosticMetadataTest {
    private val secret="SYNTHETIC_PRIVATE_NOTE_PASSWORD_TOKEN_FILE_PATH_73451"
    private val allowed=setOf("StepsRecord","DistanceRecord","WeightRecord",secret)
    private val fault=HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_READ,
        HealthFailureReason.SDK_DATABASE,HealthTaskResult.SOURCE_ERROR,sdkCode=73451,exceptionClass=HealthExceptionClass.HEALTH_CONNECT)
    private fun task(type:String="DistanceRecord",result:HealthTaskResult=HealthTaskResult.SOURCE_ERROR)=
        HealthImportTask(secret,buildJsonObject {
            put("channel","health_connect");put("type",type);put("mode","snapshot")
            put("token",secret);put("cursor",secret);put("from","2026-01-01T01:23:45Z");put("private",secret)
        },records=73451,requests=73451,responses=73450,result=result,
            diagnostic=HealthTaskDiagnostic(secret,73451,HealthImportStage.SDK_READ,fault=fault))
    private fun run(tasks:List<HealthImportTask> = listOf(task()),id:String=secret)=HealthImportRun(id,
        buildJsonObject {put("hcChoice",buildJsonObject {put("private",secret)})},tasks,"2026-01-01T01:23:45Z",
        status=HealthImportStatus.CONFIRMED,records=73451,source=HealthImportSource.HEALTH_CONNECT,errorCodes=listOf(secret))
    @Test fun whitelistProjectionRetainsUsefulCodesButNoRequestValueIdentifierOrSdkNumber() {
        val rows=HealthDiagnosticMetadata.rows(run(),allowed)
        assertEquals(1,rows.size);val row=rows.single()
        assertEquals("DistanceRecord",row.family);assertEquals(HealthImportStage.SDK_READ,row.stage)
        assertEquals(fault.code,row.code);assertEquals(fault.reason,row.reason);assertEquals(fault.exceptionClass,row.exception)
        val text=rows.toString()
        for(forbidden in listOf(secret,"73451","73450","2026-01-01","cursor","password","token"))assertFalse(text,text.contains(forbidden,ignoreCase=true))
    }
    @Test fun anArbitraryFamilyCannotBeWhitelistedByAnUntrustedCallerOrBecomeDiagnosticText() {
        val row=HealthDiagnosticMetadata.rows(run(listOf(task(secret))),allowed).single()
        assertNull(row.family);assertFalse(row.toString().contains(secret));assertEquals(fault.code,row.code)
    }
    @Test fun dailyOnlyFaultsOfAConfirmedZeroPageRunRemainAvailableButOnlyForTheirOwningRun() {
        val original=run(emptyList(),"SYNTHETIC-owner")
        val daily=mapOf("StepsRecord" to fault,secret to fault,"WeightRecord" to fault)
        val rows=HealthDiagnosticMetadata.rows(original,allowed,original.id,daily)
        assertEquals(1,rows.size);assertEquals("StepsRecord",rows.single().family)
        assertEquals(HealthDiagnosticMetadata.Reading.DAILY_TOTALS,rows.single().reading)
        assertTrue(HealthDiagnosticMetadata.rows(original,allowed,"SYNTHETIC-new-run",daily).isEmpty())
        assertTrue(HealthDiagnosticMetadata.rows(original.copy(id="SYNTHETIC-new-run"),allowed,original.id,daily).isEmpty())
    }
    @Test fun rawAndDailyFaultsRemainSeparateWithoutDuplicatingRepeatedTaskMetadata() {
        val original=run(listOf(task("StepsRecord"),task("StepsRecord")))
        val rows=HealthDiagnosticMetadata.rows(original,allowed,original.id,mapOf("StepsRecord" to fault))
        assertEquals(2,rows.size)
        assertEquals(HealthDiagnosticMetadata.Reading.entries.toSet(),rows.map {it.reading}.toSet())
    }
    @Test fun resumedTaskMarksItsRetainedCauseAsPreviousAndACompletedRetryDoesNotInventAFault() {
        val failed=task();val retry=failed.copy(result=HealthTaskResult.PENDING)
        assertEquals(HealthDiagnosticMetadata.Attempt.CURRENT,HealthDiagnosticMetadata.rows(run(listOf(failed)),allowed).single().attempt)
        assertEquals(HealthDiagnosticMetadata.Attempt.PREVIOUS,HealthDiagnosticMetadata.rows(run(listOf(retry)),allowed).single().attempt)
        val complete=retry.copy(result=HealthTaskResult.SUCCESS,diagnostic=retry.diagnostic!!.copy(fault=null))
        assertTrue(HealthDiagnosticMetadata.rows(run(listOf(complete)),allowed).isEmpty())
    }
    @Test fun samsungUsesTheSameClosedCodesWithNoHcDailyFaultMisattribution() {
        val samsungTask=task().copy(spec=buildJsonObject {put("kind","RECORD:SLEEP");put("private",secret)})
        val samsung=run(listOf(samsungTask)).copy(source=HealthImportSource.SAMSUNG_DIRECT,request=buildJsonObject {})
        val rows=HealthDiagnosticMetadata.rows(samsung,allowed,samsung.id,mapOf("StepsRecord" to fault))
        assertEquals(1,rows.size);assertEquals("SLEEP",rows.single().family)
        val unknown=samsung.copy(tasks=listOf(samsungTask.copy(spec=buildJsonObject {put("kind","RECORD:$secret")})))
        assertNull(HealthDiagnosticMetadata.rows(unknown,allowed).single().family)
    }
    @Test fun aCancelledRunWithCompactedTasksKeepsOnlyItsClosedCauseWithoutInventingAFamily() {
        val original=run(emptyList()).copy(status=HealthImportStatus.CANCELLED,
            diagnostic=HealthTaskDiagnostic(secret,73451,HealthImportStage.SDK_READ,fault=fault))
        val rows=HealthDiagnosticMetadata.rows(original,allowed)
        assertEquals(1,rows.size)
        assertNull(rows.single().family)
        assertEquals(fault.code,rows.single().code)
        assertEquals(fault.reason,rows.single().reason)
        assertEquals(HealthDiagnosticMetadata.Reading.RECORDS,rows.single().reading)
        for(forbidden in listOf(secret,"73451","2026-01-01"))assertFalse(rows.toString().contains(forbidden))
        assertTrue(HealthDiagnosticMetadata.rows(original.copy(diagnostic=original.diagnostic!!.copy(fault=null)),allowed).isEmpty())
    }
    @Test fun anOldRunCauseCannotReappearWhenTaskReceiptsAreStillPresent() {
        val complete=task().copy(result=HealthTaskResult.SUCCESS,diagnostic=null)
        val original=run(listOf(complete)).copy(diagnostic=task().diagnostic)
        assertTrue(HealthDiagnosticMetadata.rows(original,allowed).isEmpty())
        val failed=original.copy(tasks=listOf(task()))
        assertEquals(listOf("DistanceRecord"),HealthDiagnosticMetadata.rows(failed,allowed).map {it.family})
    }
    @Test fun unknownOrConflictingImportSourceNeverProvidesDiagnosticRows() {
        val unknown=run(emptyList()).copy(source=HealthImportSource.UNKNOWN,request=buildJsonObject {})
        assertTrue(HealthDiagnosticMetadata.rows(unknown,allowed,unknown.id,mapOf("StepsRecord" to fault)).isEmpty())
        assertTrue(HealthDiagnosticMetadata.rows(run().copy(source=HealthImportSource.SAMSUNG_DIRECT),allowed).isEmpty())
    }
}
