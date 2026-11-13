package com.programmesport.adaptive

import android.database.Cursor
import android.database.sqlite.SQLiteException
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import com.programmesport.healtharchive.*
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import org.robolectric.shadows.ShadowLog

/** Real local source screen and SQL failure; provider-owned Throwable metadata is hostile.
 * All data are synthetic. These SDK regressions are written for CI, not run locally. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthImportUiFailureJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val secret="SYNTHETIC_PRIVATE_NOTE_TOKEN_CURSOR_PASSWORD_82537"
    private class SYNTHETIC_PRIVATE_NOTE_TOKEN:RuntimeException("SYNTHETIC_PRIVATE_PAYLOAD")
    private fun contaminated(error:Throwable)=error.apply {
        stackTrace=arrayOf(StackTraceElement("com.programmesport.$secret",secret,"/$secret/private.kt",82537))
        addSuppressed(IllegalStateException("$secret-suppressed"))
    }
    private fun assertClosed(text:String) {
        assertFalse(text.contains(secret));assertFalse(text.contains("82537"))
        assertFalse(text.contains("SYNTHETIC_PRIVATE"));assertFalse(text.contains("private.kt"))
    }
    private fun screen(error:Throwable,expected:String) {
        val db=SyntheticHealthDatabase()
        try {
            val base=db.helper.writableDatabase;val failures=AtomicInteger()
            val storage=object:SupportSQLiteDatabase by base {
                override fun query(query:SupportSQLiteQuery):Cursor {
                    if(query.sql=="SELECT MIN(r.startSecond),MAX(r.endSecond) FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0") {
                        failures.incrementAndGet();throw error
                    }
                    return base.query(query)
                }
            }
            val data=HealthDataStore(storage);val before=data.runs()
            ShadowLog.clear()
            compose.setContent {MaterialTheme {HealthConnectDataEntry(dataOverride=data,browseOnly=true) {}}}
            compose.awaitOrDump("Local SQL failure is visible without leaking provider metadata") {
                failures.get()>0 && compose.onAllNodesWithText("Tes données sont indisponibles. Réessaie ou ouvre Sources et imports.")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val logs=ShadowLog.getLogsForTag("HealthConnectImport")
            assertTrue(logs.isNotEmpty());assertTrue(logs.all {it.msg==expected && it.throwable==null})
            ShadowLog.getLogs().forEach {assertClosed(it.msg);assertClosed(it.throwable?.toString().orEmpty())}
            compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
            assertEquals(before,data.runs());assertNull(data.setting("hc_auto_choice"))
        } finally {db.helper.close()}
    }

    @Test fun actualEntrySqlFailureNeverLogsAnAppLookingPrivateStackFrame() {
        screen(contaminated(SQLiteException(secret)),
            "stage=PREPARATION code=HEALTH_IMPORT_UI_ERROR reason=UNKNOWN exception=android.database.sqlite.SQLiteException site=UI_ACTION")
    }
    @Test fun actualEntryRetainsTheClosedSourceFaultWithoutItsInjectedStackOrSdkCode() {
        val error=contaminated(HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
            HealthImportStage.SDK_READ,HealthFailureReason.SDK_DATABASE,sdkCode=82537,exceptionClass=HealthExceptionClass.HEALTH_CONNECT)))
        screen(error,"stage=SDK_READ code=HEALTH_CONNECT_SOURCE_ERROR reason=SDK_DATABASE exception=android.health.connect.HealthConnectException site=UI_ACTION")
    }
    @Test fun unknownExceptionClassNamesAreNotCopiedToTheLog() {
        val text=healthImportUiFailureLog(contaminated(SYNTHETIC_PRIVATE_NOTE_TOKEN()))
        assertClosed(text);assertTrue(text.contains("exception=OTHER"))
    }
    @Test fun allClosedExceptionClassesKeepTheirUsefulNamesWithoutPayloads() {
        for((error,expected) in listOf(SecurityException(secret) to HealthExceptionClass.SECURITY,
            java.io.IOException(secret) to HealthExceptionClass.IO,IllegalArgumentException(secret) to HealthExceptionClass.ILLEGAL_ARGUMENT)) {
            val text=healthImportUiFailureLog(contaminated(error));assertClosed(text)
            assertTrue(text.contains("exception=${expected.className}"))
        }
    }
    @Test fun permissionFaultRetainsItsStageReasonAndCode() {
        val text=healthImportUiFailureLog(contaminated(HealthImportFailure(HealthImportFault(
            HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,
            HealthFailureReason.PERMISSION_ABSENT,HealthTaskResult.MISSING_PERMISSION,exceptionClass=HealthExceptionClass.SECURITY))))
        assertClosed(text)
        assertEquals("stage=PERMISSION code=HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED reason=PERMISSION_ABSENT exception=java.lang.SecurityException site=UI_ACTION",text)
    }
    @Test fun causesAndSuppressedFailuresNeverBecomeLogFields() {
        val error=contaminated(IllegalStateException(secret,java.io.IOException("$secret-cause")))
        assertClosed(healthImportUiFailureLog(error))
        assertEquals(secret,error.message);assertEquals("$secret-cause",error.cause!!.message)
        assertEquals("$secret-suppressed",error.suppressed.single().message)
    }
    @Test fun aClosedFaultWithoutOriginalExceptionUsesTheClosedWrapperClass() {
        val text=healthImportUiFailureLog(HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
            HealthImportStage.MAPPING,HealthFailureReason.INVALID_ARGUMENT)))
        assertTrue(text.contains("stage=MAPPING"));assertTrue(text.contains("reason=INVALID_ARGUMENT"))
        assertTrue(text.contains("exception=com.programmesport.healtharchive.HealthImportFailure"))
    }
    @Test fun evenKnownAppFramesCannotExpandTheClosedOutputVocabulary() {
        val error=IllegalArgumentException(secret).apply {
            stackTrace=arrayOf(StackTraceElement("com.programmesport.adaptive.HealthConnectDataEntryKt",secret,"HealthConnectDataEntry.kt",82537))
        }
        val text=healthImportUiFailureLog(error);assertClosed(text)
        assertEquals("stage=PREPARATION code=HEALTH_IMPORT_UI_ERROR reason=UNKNOWN exception=java.lang.IllegalArgumentException site=UI_ACTION",text)
    }
}
