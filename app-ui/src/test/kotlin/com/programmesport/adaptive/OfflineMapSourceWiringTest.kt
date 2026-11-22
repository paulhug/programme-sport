package com.programmesport.adaptive

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.map.VectorBasemapSource
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowConnectivityManager
import org.robolectric.shadows.ShadowNetworkInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class)
class OfflineMapSourceWiringTest {
    @After fun cleanup() {GuardedMapResources.revokeAll()}
    @Test fun theRealOfflineStyleKeepsVectorGeometryAndItsOwnResourceOwnerWithoutNetworkConsent() {
        val view=GuardedMapResources.openView()
        val owner=GuardedMapResources.resource(view.tileUrl(VectorBasemapSource.TILES))!!.first
        val style=Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.OSM),null,emptyList(),null,null,
            emptyList(),null,false,tileResource=view::tileUrl)).jsonObject
        val source=style.getValue("sources").jsonObject.getValue("experience-vector").jsonObject
        assertEquals("vector",source.getValue("type").jsonPrimitive.content)
        val template=source.getValue("tiles").jsonArray.single().jsonPrimitive.content
        assertEquals(owner to VectorBasemapSource.TILES,GuardedMapResources.resource(template))
        assertTrue(GuardedMapResources.ownsView(owner))
        assertNull(GuardedMapResources.register(GuardedTileRequest(),owner))
        assertTrue(style.getValue("layers").jsonArray.any {it.jsonObject["source"]?.jsonPrimitive?.content=="experience-vector"})
    }
    @Test fun closingOneOfflineOwnerDoesNotRetireASiblingButPurgeRetiresBoth() {
        val first=GuardedMapResources.openView()
        val second=GuardedMapResources.openView()
        val firstOwner=GuardedMapResources.resource(first.tileUrl(VectorBasemapSource.TILES))!!.first
        val secondOwner=GuardedMapResources.resource(second.tileUrl(VectorBasemapSource.TILES))!!.first
        first.close()
        assertFalse(GuardedMapResources.ownsView(firstOwner))
        assertTrue(GuardedMapResources.ownsView(secondOwner))
        val hold=GuardedMapResources.beginCachePurge()
        try {assertFalse(GuardedMapResources.ownsView(secondOwner))} finally {hold.close();second.close()}
        assertFalse(GuardedMapResources.hasViews())
    }
    @Suppress("DEPRECATION")
    @Test fun networkAvailabilityUsesAndroidCapabilitiesAndNeverTheSdkResourceOverride() {
        val cm=ApplicationProvider.getApplicationContext<Application>().getSystemService(ConnectivityManager::class.java)
        assertFalse(nativeMapOsNetworkAvailable(null))
        assertEquals(NativeMapOsConnectivity.UNKNOWN,nativeMapOsConnectivity(null))
        shadowOf(cm).setActiveNetworkInfo(null)
        assertEquals(NativeMapOsConnectivity.DISCONNECTED,nativeMapOsConnectivity(cm))
        assertFalse(nativeMapOsNetworkAvailable(cm))
        shadowOf(cm).setActiveNetworkInfo(ShadowNetworkInfo.newInstance(NetworkInfo.DetailedState.CONNECTED,
            ConnectivityManager.TYPE_WIFI,0,true,true))
        val caps=NetworkCapabilities()
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork,caps)
        assertEquals(NativeMapOsConnectivity.DISCONNECTED,nativeMapOsConnectivity(cm))
        assertFalse(nativeMapOsNetworkAvailable(cm))
        shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork,caps)
        assertTrue(nativeMapOsNetworkAvailable(cm))
        assertEquals(NativeMapOsConnectivity.ONLINE,nativeMapOsConnectivity(cm))
        shadowOf(cm).setActiveNetworkInfo(null)
        assertFalse(nativeMapOsNetworkAvailable(cm))
    }
    @Suppress("DEPRECATION")
    @Test fun missingCapabilitiesAreUnknownAndDoNotAuthorizeStaleReuse() {
        val cm=ApplicationProvider.getApplicationContext<Application>().getSystemService(ConnectivityManager::class.java)
        shadowOf(cm).setActiveNetworkInfo(ShadowNetworkInfo.newInstance(NetworkInfo.DetailedState.CONNECTED,
            ConnectivityManager.TYPE_WIFI,0,true,true))
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork,null)
        assertEquals(NativeMapOsConnectivity.UNKNOWN,nativeMapOsConnectivity(cm))
        assertFalse(nativeMapOsNetworkAvailable(cm))
        assertFalse(nativeMapOsConnectivity(cm)==NativeMapOsConnectivity.DISCONNECTED)
    }
    @Test
    @Config(shadows=[UnreadableMapNetworkShadow::class])
    fun securityExceptionIsUnknownRatherThanProvenDisconnection() {
        val cm=ApplicationProvider.getApplicationContext<Application>().getSystemService(ConnectivityManager::class.java)
        assertEquals(NativeMapOsConnectivity.UNKNOWN,nativeMapOsConnectivity(cm))
        assertFalse(nativeMapOsNetworkAvailable(cm))
        assertFalse(nativeMapOsConnectivity(cm)==NativeMapOsConnectivity.DISCONNECTED)
    }

}


@Implements(ConnectivityManager::class)
class UnreadableMapNetworkShadow : ShadowConnectivityManager() {
    @Implementation
    public override fun getActiveNetwork():Network? = throw SecurityException("Network observation denied")
}
