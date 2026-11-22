package com.programmesport.adaptive

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.AssistantRouting
import java.io.InputStream
import java.io.OutputStream
import java.security.*
import java.security.cert.Certificate
import java.util.Collections
import java.util.Date
import javax.crypto.KeyGenerator
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkInfo

/** Android network facts + actual encrypted preference/budget adapters.
 * Software key fixture only: neither hardware Keystore nor JNI/model loading is qualified. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class D29AndroidRoutingTest {
    class FixtureKeyStore:KeyStoreSpi() {
        override fun engineGetKey(alias:String?,password:CharArray?)=key
        override fun engineGetCertificateChain(alias:String?):Array<Certificate>?=null
        override fun engineGetCertificate(alias:String?):Certificate?=null
        override fun engineGetCreationDate(alias:String?)=Date(0)
        override fun engineSetKeyEntry(alias:String?,key:Key?,password:CharArray?,chain:Array<Certificate>?)=Unit
        override fun engineSetKeyEntry(alias:String?,key:ByteArray?,chain:Array<Certificate>?)=Unit
        override fun engineSetCertificateEntry(alias:String?,cert:Certificate?)=Unit
        override fun engineDeleteEntry(alias:String?)=Unit
        override fun engineAliases()=Collections.enumeration(emptyList<String>())
        override fun engineContainsAlias(alias:String?)=true
        override fun engineSize()=1
        override fun engineIsKeyEntry(alias:String?)=true
        override fun engineIsCertificateEntry(alias:String?)=false
        override fun engineGetCertificateAlias(cert:Certificate?):String?=null
        override fun engineStore(stream:OutputStream?,password:CharArray?)=Unit
        override fun engineLoad(stream:InputStream?,password:CharArray?)=Unit
    }
    class FixtureProvider:Provider("SYNTHETIC-D29",1.0,"Software fixture, never an Android Keystore proof") {
        init {put("KeyStore.AndroidKeyStore",FixtureKeyStore::class.java.name)}
    }
    companion object {val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()}
    private lateinit var vm:AppModel
    private lateinit var cm:ConnectivityManager
    private val models=ViewModelStore()
    private val syntheticKey="SYNTHETIC_NOT_A_REAL_PROVIDER_KEY"
    @Before fun setup() {
        Security.addProvider(FixtureProvider())
        val app=ApplicationProvider.getApplicationContext<Application>()
        vm=AppModel(app);models.put("fixture",vm)
        cm=app.getSystemService(ConnectivityManager::class.java)
        vm.cloudPreferences.enabled=true
        vm.forceResponder("AUTO")
        vm.cloudPreferences.setPaused("mistral",false);vm.cloudPreferences.setPaused("anthropic",false)
        vm.cloudKeys.save(syntheticKey);vm.claudeKeys.clear()
        vm.cloudBudget.setCeiling(10_000);vm.claudeBudget.setCeiling(0)
        network(true)
    }
    @After fun cleanup() {models.clear();Security.removeProvider("SYNTHETIC-D29")}
    @Suppress("DEPRECATION")
    private fun network(validated:Boolean) {
        val shadow=shadowOf(cm)
        shadow.setActiveNetworkInfo(ShadowNetworkInfo.newInstance(NetworkInfo.DetailedState.CONNECTED,
            ConnectivityManager.TYPE_WIFI,0,true,true))
        val caps=NetworkCapabilities()
        shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if(validated)shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadow.setNetworkCapabilities(cm.activeNetwork,caps)
    }
    @Test fun configuredKeyValidatedAndroidNetworkAndOpenLedgerSelectOnlyCloud() {
        assertEquals(syntheticKey,vm.cloudKeys.read())
        assertTrue(vm.networkAvailable())
        // V1.1 lot 2 (owner decision): in Auto, an installed phone model answers first, free and offline.
        val local=vm.assistantRouting(true)
        assertEquals(AssistantRouting.Responder.PHONE,local.responder);assertEquals(AssistantRouting.Why.LOCAL_FIRST,local.why)
        val decision=vm.assistantRouting(false)
        assertEquals(AssistantRouting.Responder.ONLINE,decision.responder)
        assertFalse(decision.prewarmPhone);assertFalse(decision.phoneAsSafetyNet)
        assertFalse(vm.shouldPrewarmAssistant(false))
    }
    @Test fun internetWithoutAndroidValidationSelectsThePhoneWithoutACloudAttempt() {
        network(false)
        assertFalse(vm.networkAvailable())
        val decision=vm.assistantRouting(false) // no phone model: the online gates decide
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY,decision.responder)
        assertEquals(AssistantRouting.Why.NO_NETWORK,decision.why)
    }
    @Test fun pendingReservationsCloseTheCeilingAndNeverCreateHeadroom() {
        vm.cloudBudget.reserve(10_000)
        val decision=vm.assistantRouting(false) // no phone model: the online gates decide
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY,decision.responder)
        assertEquals(AssistantRouting.Why.CEILINGS_REACHED,decision.why)
        assertTrue(vm.claudeBudget.snapshot().reservations.isEmpty())
    }
    @Test fun aProviderPausePreservesItsKeyAndDoesNotPauseTheOtherProvider() {
        vm.pauseCloudProvider("mistral",true)
        assertEquals(syntheticKey,vm.cloudKeys.read());assertFalse(vm.mistralOn())
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY,vm.assistantRouting(false).responder)
        vm.claudeKeys.save(syntheticKey);vm.claudeBudget.setCeiling(10_000)
        assertTrue(vm.claudeOn())
        assertEquals(AssistantRouting.Responder.ONLINE,vm.assistantRouting(false).responder)
        vm.pauseCloudProvider("anthropic",true)
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY,vm.assistantRouting(false).responder)
    }
    @Test fun offSwitchWithNoPhoneChoosesOnlyTheEngine() {
        vm.cloudPreferences.enabled=false
        val decision=vm.assistantRouting(false)
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY,decision.responder)
        assertFalse(decision.prewarmPhone);assertFalse(decision.phoneAsSafetyNet)
    }
    @Test fun anActiveTurnBlocksLatePrewarmEvenIfItsNetworkHasChanged() {
        network(false)
        assertTrue(vm.shouldPrewarmAssistant(true))
        vm.assistantPending.value="SYNTHETIC active cloud turn"
        assertFalse(vm.shouldPrewarmAssistant(true))
        vm.assistantPending.value=null
        assertTrue(vm.shouldPrewarmAssistant(true))
    }

    @Test fun aForcedProviderHonoursAndroidValidationAndNeverUsesTheOtherStoredKey() {
        vm.forceResponder("CLAUDE")
        val missing = vm.assistantRouting(true)
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY, missing.responder)
        assertEquals(AssistantRouting.Why.NO_KEY, missing.why)
        assertTrue(vm.cloudKeys.present())
        vm.claudeKeys.save(syntheticKey); vm.claudeBudget.setCeiling(10_000)
        network(false)
        val unvalidated = vm.assistantRouting(true)
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY, unvalidated.responder)
        assertEquals(AssistantRouting.Why.NO_NETWORK, unvalidated.why)
        network(true)
        val ready = vm.assistantRouting(true)
        assertEquals(AssistantRouting.Responder.ONLINE, ready.responder)
        assertFalse(ready.phoneAsSafetyNet)
        vm.pauseCloudProvider("anthropic", true)
        assertTrue(vm.claudeKeys.present())
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY, vm.assistantRouting(true).responder)
    }

    @Test fun phoneChoiceUsesActualAvailabilityFactAndNeverACloudKeyOrInstalledFileAssumption() {
        vm.forceResponder("PHONE")
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY, vm.assistantRouting(false).responder)
        val nanoAvailable = vm.assistantRouting(true)
        assertEquals(AssistantRouting.Responder.PHONE, nanoAvailable.responder)
        assertFalse(nanoAvailable.prewarmPhone); assertFalse(nanoAvailable.phoneAsSafetyNet)
        vm.forceResponder("ENGINE")
        assertEquals(AssistantRouting.Responder.ENGINE_ONLY, vm.assistantRouting(true).responder)
    }

}
