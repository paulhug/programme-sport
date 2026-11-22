package com.programmesport.adaptive

import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry

/** Admit the installed isolated runner's provider only after the complete app/test/marker guard. */
internal fun requireNativeD20DocumentsFixture(): String {
    requireNativeD20Fixture()
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val pm = instrumentation.targetContext.packageManager
    val authority = NativeDocumentProvider.D20_AUTHORITY
    val provider = checkNotNull(pm.resolveContentProvider(authority, PackageManager.GET_META_DATA)) {
        "D20_DOCUMENT_PROVIDER_MISSING"
    }
    val runner = pm.getApplicationInfo(D20FixturePolicy.TEST_APP, 0)
    check(provider.authority == authority && provider.packageName == D20FixturePolicy.TEST_APP &&
        provider.name == NativeDocumentProvider::class.java.name && provider.enabled &&
        provider.applicationInfo.enabled && provider.exported &&
        provider.applicationInfo.uid == runner.uid && runner.uid >= 10_000 &&
        runner.uid != instrumentation.targetContext.applicationInfo.uid &&
        provider.metaData?.getString("com.programmesport.d20.documents") == "isolated-documents-v1" &&
        pm.checkSignatures(provider.packageName, D20FixturePolicy.APP) == PackageManager.SIGNATURE_MATCH) {
        "D20_DOCUMENT_PROVIDER_IDENTITY"
    }
    return "content://$authority/"
}
