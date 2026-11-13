package org.maplibre.android.maps

import java.lang.reflect.Proxy
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng

/** Real SDK MapLibreMap/Transform/CameraUpdates. Only the JNI NativeMap boundary is synthetic.
 * Its animation remains pending until explicitly completed, so a real SDK cancel loses it. */
class SdkCameraHarness(initial:CameraPosition) {
    var actual=initial
        private set
    var pending:CameraPosition?=null
        private set
    var cancelledAnimations=0
        private set
    var nativeCommands=0
        private set
    val map:MapLibreMap
    private val transform:Transform
    private val changes=MapChangeReceiver()
    private val dispatcher=CameraChangeDispatcher()
    init {
        val native=Proxy.newProxyInstance(NativeMap::class.java.classLoader,arrayOf(NativeMap::class.java)) {_,method,args->
            when(method.name) {
                "getCameraPosition"->actual
                "getLatLng"->actual.target
                "getZoom"->actual.zoom
                "getBearing"->actual.bearing
                "getPitch"->actual.tilt
                "getContentPadding"->actual.padding
                "cancelTransitions"->{if(pending!=null)cancelledAnimations++;pending=null;null}
                "easeTo","flyTo","jumpTo"->{
                    nativeCommands++
                    val a=requireNotNull(args)
                    val bearing=if(method.name=="jumpTo")a[3] as Double else a[2] as Double
                    val tilt=if(method.name=="jumpTo")a[2] as Double else a[3] as Double
                    val zoom=a[1] as Double
                    val position=CameraPosition.Builder(actual).target(a[0] as LatLng).apply {
                        // SDK paddingTo forwards -1 for unspecified camera components to JNI.
                        // Native CameraOptions retains those components; Builder.zoom(-1),
                        // bearing(-1) and tilt(-1) would instead overwrite/normalise them here.
                        if(zoom != -1.0)this.zoom(zoom)
                        if(bearing != -1.0)this.bearing(bearing)
                        if(tilt != -1.0)this.tilt(tilt)
                        (a[4] as? DoubleArray)?.let {padding(it)}
                    }.build()
                    if(method.name=="jumpTo")actual=position else pending=position
                    null
                }
                "isDestroyed"->false
                else->when(method.returnType) {
                    Boolean::class.javaPrimitiveType->false
                    Double::class.javaPrimitiveType->0.0
                    Int::class.javaPrimitiveType->0
                    else->null
                }
            }
        } as NativeMap
        val unsafe=sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply {isAccessible=true}.get(null) as sun.misc.Unsafe
        val view=unsafe.allocateInstance(MapView::class.java) as MapView
        // Native camera listener registration/delivery stays real; only the GL constructor is bypassed.
        MapView::class.java.getDeclaredField("mapChangeReceiver").apply {isAccessible=true}.set(view,changes)
        transform=Transform::class.java.declaredConstructors.single().apply {isAccessible=true}
            .newInstance(view,native,dispatcher) as Transform
        map=MapLibreMap::class.java.declaredConstructors.single().apply {isAccessible=true}
            .newInstance(native,transform,null,null,null,dispatcher,mutableListOf<MapLibreMap.OnDeveloperAnimationListener>()) as MapLibreMap
    }
    fun finishAnimation() {
        pending?.let {actual=it};pending=null
        changes.onCameraDidChange(true)
    }
    fun manualViewport(position:CameraPosition) {actual=position;pending=null;transform.onCameraDidChange(true)}
    fun dispatchCameraStarted(reason: Int) { dispatcher.onCameraMoveStarted(reason) }
    fun dispatchCameraIdle() { dispatcher.onCameraIdle() }
}
