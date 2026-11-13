package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class D20FixturePolicyTest {
    private val sha="a".repeat(40)
    private val valid=D20FixturePolicy.Identity(D20FixturePolicy.APP,"d20",true,sha,sha,D20FixturePolicy.KIND,
        D20FixturePolicy.TEST_APP,sha,true,D20FixturePolicy.APP,true,10_123,10_123)
    private val request=D20FixturePolicy.Request(true,true,sha)
    private fun denied(identity:D20FixturePolicy.Identity=valid, input:D20FixturePolicy.Request=request, marker:String?=D20FixturePolicy.marker(sha)) =
        assertNotNull(D20FixturePolicy.refusal(identity,input,marker))
    @Test fun onlyQualifiedIsolatedPairAdmitsItsOwnUser0Uid() {
        assertNull(D20FixturePolicy.refusal(valid,request,D20FixturePolicy.marker(sha)))
    }
    @Test fun personalDebugReleaseAndUnknownPackagesNeverGainTheD20Exception() {
        for (pkg in listOf("com.programmesport.adaptive.debug","com.programmesport.adaptive","com.programmesport.adaptive.d20.fake"))
            denied(valid.copy(appPackage=pkg))
        denied(valid.copy(appBuildType="debug"));denied(valid.copy(appIsolated=false));denied(valid.copy(installedKind=""))
    }
    @Test fun anotherActorSignatureTargetOrProcessUidIsRefused() {
        denied(valid.copy(testPackage="com.programmesport.adaptive.debug.test"))
        denied(valid.copy(testIsolated=false));denied(valid.copy(instrumentationTarget="com.programmesport.adaptive.debug"))
        denied(valid.copy(signaturesMatch=false));denied(valid.copy(runningUid=10_124));denied(valid.copy(targetUid=1000,runningUid=1000))
    }
    @Test fun optInsAreNecessaryAndNeverActAsBinaryIdentity() {
        denied(input=request.copy(fixture=false));denied(input=request.copy(isolatedOptIn=false))
        denied(valid.copy(appIsolated=false),request.copy(fixture=true,isolatedOptIn=true))
    }
    @Test fun appAndTestApksFromDifferentSourcesCannotBeQualifiedTogether() {
        denied(valid.copy(appSource="b".repeat(40)))
        denied(valid.copy(installedSource="b".repeat(40)))
        denied(valid.copy(testSource="b".repeat(40)))
        for (bad in listOf("HEAD","main","a".repeat(39),"A".repeat(40),"0".repeat(40),sha+";command")) denied(input=request.copy(source=bad))
    }
    @Test fun missingLegacyWrongSourceOrExtraMarkerBytesAreRefused() {
        for (bad in listOf(null,"fixture-only","",D20FixturePolicy.marker("b".repeat(40)),D20FixturePolicy.marker(sha)+"\n")) denied(marker=bad)
    }
    @Test fun realOsmKeepsItsIndependentNetworkOptIn() {
        denied(input=request.copy(realNetwork=true))
        assertNull(D20FixturePolicy.refusal(valid,request.copy(realNetwork=true,networkOptIn=true),D20FixturePolicy.marker(sha)))
    }
}
