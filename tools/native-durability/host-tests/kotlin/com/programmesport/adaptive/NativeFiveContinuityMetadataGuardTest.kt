package com.programmesport.adaptive

import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.LocalDatabase
import java.lang.reflect.InvocationTargetException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.Result
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** No repository, key or native runner is replaced: these cases call the real metadata listener on Debug. */
class FiveMetadataGuardApplication : SportApplication() {
    override fun onCreate() { /* This guard-only host application schedules no product work. */ }
    override fun getPackageName() = "com.programmesport.adaptive.debug"
    override fun createDatabase(): LocalDatabase = error("METADATA_GUARD_MUST_NOT_OPEN_A_DATABASE")
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=FiveMetadataGuardApplication::class)
class NativeFiveContinuityMetadataGuardTest {
    private val suite = "com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest"
    private val write = "writeNativeFiveStateBeforeActualProcessDeath"
    private val generic = "com.programmesport.adaptive.NativePlatformDurabilityTest"
    private lateinit var originalArgs: Bundle

    @Before fun rememberArguments() { originalArgs = Bundle(InstrumentationRegistry.getArguments()) }
    @After fun restoreArguments() {
        InstrumentationRegistry.registerInstance(InstrumentationRegistry.getInstrumentation(),originalArgs)
    }

    private fun arguments(selection:String, flag:String?=null) {
        val args = Bundle().apply {
            putString("class",selection)
            putString("durabilityPhase","write")
            putString("nativeFiveContinuityRun","SYNTHETIC_metadata_guard")
            flag?.let {putString("nativeD20FiveContinuityFixture",it)}
        }
        InstrumentationRegistry.registerInstance(InstrumentationRegistry.getInstrumentation(),args)
    }
    private fun listener(): Any = Class.forName("com.programmesport.adaptive.NativePlatformEvidence").getConstructor().newInstance()
    private fun started(listener:Any,actualSuite:String) {
        listener.javaClass.getMethod("testStarted",Description::class.java)
            .invoke(listener,Description.createTestDescription(actualSuite,write))
    }
    private fun metadataFiles() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext.filesDir
        .listFiles().orEmpty().filter {it.name.startsWith("native-platform-")}.map {it.name}.toSet()
    private fun assertDebugRefused(selection:String,flag:String?,actualSuite:String) {
        arguments(selection,flag)
        val before = metadataFiles()
        val target = listener()
        val error = runCatching {started(target,actualSuite)}.exceptionOrNull() as? InvocationTargetException
        assertTrue(error?.cause is IllegalStateException)
        assertEquals("D20_FIVE_CONTINUITY_LISTENER_TARGET_REQUIRED",error?.cause?.message)
        assertEquals("A failed Five admission must not create progress or sample metadata",before,metadataFiles())
        // testStarted failed before it could create a sampler; clear the actual listener's active pointer.
        runCatching {target.javaClass.getMethod("testRunFinished",Result::class.java).invoke(target,Result())}
    }

    @Test fun dedicatedFlagCannotWriteFiveMetadataThroughTheHistoricalDebugFallback() {
        assertDebugRefused("$generic#ordinary", "true",generic)
        assertDebugRefused("$generic#ordinary", "false",generic)
    }
    @Test fun exactFiveSelectionIsRefusedOnDebugEvenWhenItsOptInIsMissing() {
        assertDebugRefused("$suite#$write",null,suite)
    }
    @Test fun theActualFiveDescriptionCannotBorrowAnUnrelatedSelectedClass() {
        assertDebugRefused("$generic#ordinary",null,suite)
    }
    @Test fun ordinaryDebugMetadataKeepsItsExistingListenerPath() {
        arguments("$generic#$write")
        val target = listener()
        started(target,generic)
        assertTrue("native-platform-progress.json" in metadataFiles())
        target.javaClass.getMethod("testFinished",Description::class.java)
            .invoke(target,Description.createTestDescription(generic,write))
        target.javaClass.getMethod("testRunFinished",Result::class.java).invoke(target,Result())
        assertTrue("native-platform-results.json" in metadataFiles())
    }
}
