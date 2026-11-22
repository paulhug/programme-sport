package com.programmesport.adaptive

import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.adaptive.test.BuildConfig as TestBuildConfig
import java.io.File

/** Reads the installed target's identity, not constants inlined from app into test code. No writes. */
internal fun requireNativeD20Fixture(realNetwork: Boolean = false) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val app = instrumentation.targetContext
    check(app.packageName == D20FixturePolicy.APP) { "D20_APP_IDENTITY" }
    val pm = app.packageManager
    val installed = pm.getApplicationInfo(app.packageName, PackageManager.GET_META_DATA)
    val actor = pm.getInstrumentationInfo(instrumentation.componentName, 0)
    val appConfig = app.classLoader.loadClass("com.programmesport.adaptive.BuildConfig")
    fun field(name: String) = appConfig.getField(name).get(null)
    val identity = D20FixturePolicy.Identity(
        appPackage=app.packageName,
        appBuildType=field("BUILD_TYPE") as String,
        appIsolated=field("D20_ISOLATED_FIXTURE") == true,
        appSource=field("SOURCE_REVISION") as String,
        installedSource=installed.metaData?.getString("com.programmesport.d20.source").orEmpty(),
        installedKind=installed.metaData?.getString("com.programmesport.d20.kind").orEmpty(),
        testPackage=instrumentation.context.packageName,
        testSource=TestBuildConfig.D20_SOURCE_REVISION,
        testIsolated=TestBuildConfig.D20_ISOLATED_FIXTURE,
        instrumentationTarget=actor.targetPackage,
        signaturesMatch=pm.checkSignatures(app.packageName,instrumentation.context.packageName) == PackageManager.SIGNATURE_MATCH,
        runningUid=android.os.Process.myUid(), targetUid=installed.uid,
    )
    val args=InstrumentationRegistry.getArguments()
    val request=D20FixturePolicy.Request(
        fixture=args.getString("nativePlatformFixture") == "true",
        isolatedOptIn=args.getString("nativeD20IsolatedFixture") == "true",
        source=args.getString("nativeSourceSha").orEmpty(),
        realNetwork=realNetwork, networkOptIn=args.getString("nativeMapRealOsmNetwork") == "true",
    )
    val file=File(app.noBackupFilesDir,D20FixturePolicy.MARKER_FILE)
    val marker=if (file.isFile && file.length() <= 128) file.readText() else null
    check(D20FixturePolicy.refusal(identity,request,marker) == null) {
        "D20_FIXTURE_REFUSED:${D20FixturePolicy.refusal(identity,request,marker)}"
    }
}
