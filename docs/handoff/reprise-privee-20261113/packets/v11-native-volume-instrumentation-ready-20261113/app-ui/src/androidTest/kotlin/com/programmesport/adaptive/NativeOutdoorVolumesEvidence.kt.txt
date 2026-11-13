package com.programmesport.adaptive

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.os.*
import android.view.*
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.VectorSource
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Instrumentation-only evidence. No renderer substitute, fallback, fake tiles or inferred building height. */
internal class NativeOutdoorVolumesEvidence(private val window:Window,val view:MapView,val map:MapLibreMap) : AutoCloseable {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val frames=AtomicLong()
    private val idles=AtomicLong()
    private val moving=java.util.concurrent.atomic.AtomicBoolean(true)
    private val rendering=MapView.OnDidFinishRenderingFrameListener {complete,_,_->if(complete)frames.incrementAndGet()}
    private val started=MapLibreMap.OnCameraMoveStartedListener {moving.set(true)}
    private val idle=MapLibreMap.OnCameraIdleListener {moving.set(false);idles.incrementAndGet()}
    init {main {view.addOnDidFinishRenderingFrameListener(rendering);map.addOnCameraIdleListener(idle);map.addOnCameraMoveStartedListener(started)}}
    data class Image(val bitmap:Bitmap,val receipt:JSONObject)
    fun fullFrames()=frames.get()
    fun idleCount()=idles.get()
    fun settle() {
        await("ACTUAL_CAMERA_IDLE") {!moving.get() && idles.get()>0}
        repeat(2) {val before=main {val prior=frames.get();map.triggerRepaint();prior};await("FULL_GL_FRAME") {frames.get()>before}}
        check(!moving.get()) {"CAMERA_MOVED_DURING_GL_HANDSHAKES"}
    }
    fun camera():String=main {
        val p=map.cameraPosition
        JSONObject().put("lat",p.target!!.latitude).put("lon",p.target!!.longitude).put("zoom",p.zoom)
            .put("bearing",p.bearing).put("pitch",p.tilt).put("padding",JSONArray(p.padding?.toList().orEmpty())).toString()
    }
    fun volumes()=main {map.style!!.layers.filterIsInstance<FillExtrusionLayer>().filter {it.id.startsWith(NativeMapBuildings.PREFIX)}}
    fun visibility(visible:Boolean) {main {volumes().forEach {it.setProperties(PropertyFactory.visibility(if(visible)Property.VISIBLE else Property.NONE))}}}
    fun facts():JSONObject=main {
        check(view.isAttachedToWindow && view.isShown && view.width>0 && view.height>0 && map.style?.isFullyLoaded==true)
        val currentViews=maps(window.decorView).filter {it.isAttachedToWindow}
        check(currentViews.size==1 && currentViews.single()===view && !moving.get()) {"ACTUAL_HOST_OR_IDLE_CHANGED"}
        val style=map.style!!;val raw=checkNotNull(style.json);val doc=JSONObject(raw)
        val layers=doc.getJSONArray("layers");val baseIds=mutableListOf<String>();val labelIds=mutableListOf<String>()
        for(i in 0 until layers.length()) {
            val layer=layers.getJSONObject(i);val id=layer.getString("id")
            if(layer.optString("type")=="fill-extrusion")layer.optJSONObject("layout")?.remove("visibility")
            else baseIds+=id
            if(layer.optJSONObject("layout")?.has("text-field")==true || id=="place-labels")labelIds+=id
        }
        val rect=RectF(0f,0f,view.width.toFloat(),view.height.toFloat())
        val unrelated=map.queryRenderedFeatures(rect,*baseIds.toTypedArray()).map {sha(it.toJson().toByteArray())}.sorted()
        val heights=JSONArray();var valid=0
        val volumeLayers=JSONArray()
        volumes().forEach {layer->
            val document=(0 until layers.length()).map {layers.getJSONObject(it)}.single {it.getString("id")==layer.id}
            val paint=document.getJSONObject("paint")
            check(paint.getJSONArray("fill-extrusion-height").toString()==JSONArray(listOf("get","render_height")).toString() &&
                paint.getJSONArray("fill-extrusion-base").toString()==JSONArray(listOf("get","render_min_height")).toString()) {
                "REAL_SOURCE_HEIGHT_EXPRESSIONS_REQUIRED_NO_DEFAULT"
            }
            volumeLayers.put(JSONObject().put("id",layer.id).put("visibility",layer.visibility.value)
                .put("source",layer.sourceId).put("source_layer",layer.sourceLayer)
                .put("actual_paint",paint).put("actual_filter",document.opt("filter"))
                .put("rendered_features",map.queryRenderedFeatures(rect,layer.id).size))
            val source=style.getSourceAs<VectorSource>(layer.sourceId)
            source?.querySourceFeatures(arrayOf("building"),null)?.forEach {feature->
                val properties=feature.properties()
                val h=properties?.get("render_height");val b=properties?.get("render_min_height")
                if(h?.isJsonPrimitive==true && h.asJsonPrimitive.isNumber && b?.isJsonPrimitive==true && b.asJsonPrimitive.isNumber) {
                    val height=h.asDouble;val base=b.asDouble
                    if(height.isFinite() && base.isFinite() && base>=0 && height>base && height<=10_000) {
                        valid++
                        if(heights.length()<32)heights.put(JSONObject().put("render_height",height).put("render_min_height",base)
                            .put("geometry_sha256",feature.geometry()?.toJson()?.toByteArray()?.let(::sha)))
                    }
                }
            }
        }
        JSONObject().put("camera",JSONObject(camera())).put("full_gl_frames",frames.get()).put("camera_idle_events",idles.get())
            .put("camera_moving",moving.get())
            .put("style_identity",System.identityHashCode(style)).put("style_sha256",sha(raw.toByteArray()))
            .put("style_without_volume_visibility_sha256",sha(doc.toString().toByteArray()))
            .put("non_volume_rendered_features_sha256",sha(unrelated.joinToString("\n").toByteArray()))
            .put("volume_layers",volumeLayers).put("real_height_feature_count",valid).put("real_height_samples",heights)
            .put("native_marker_features",map.queryRenderedFeatures(rect,NativeSearchMarker.LAYER).size)
            .put("rendered_name_features",if(labelIds.isEmpty())0 else map.queryRenderedFeatures(rect,*labelIds.toTypedArray()).size)
            .put("view_identity",System.identityHashCode(view)).put("native_map_identity",System.identityHashCode(map))
    }
    fun capture(directory:File,name:String):Image {
        settle()
        val expectedStyle=main {map.style}
        val before=facts();val bounds=Rect()
        main {
            check(window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE==0) {"SECURE_WINDOW_NO_BYPASS"}
            check(view.getLocalVisibleRect(bounds) && view.hasWindowFocus())
            val offset=IntArray(2);view.getLocationInWindow(offset);bounds.offset(offset[0],offset[1])
        }
        val bitmap=Bitmap.createBitmap(bounds.width(),bounds.height(),Bitmap.Config.ARGB_8888)
        val done=CountDownLatch(1);val status=AtomicReference<Int>()
        val abandoned=java.util.concurrent.atomic.AtomicBoolean(false)
        val submitted=java.util.concurrent.atomic.AtomicBoolean(false)
        fun release() {synchronized(bitmap) {if(!bitmap.isRecycled)bitmap.recycle()}}
        try {
        main {PixelCopy.request(window,bounds,bitmap,{status.set(it);done.countDown();if(abandoned.get())release()},Handler(Looper.getMainLooper()));submitted.set(true)}
        check(done.await(5,TimeUnit.SECONDS) && status.get()==PixelCopy.SUCCESS) {"ACTUAL_PIXELCOPY_REQUIRED"}
        val after=facts()
        check(main {map.style===expectedStyle}) {"CAPTURE_STYLE_REFERENCE_CHANGED"}
        for(key in listOf("camera","style_identity","style_sha256","non_volume_rendered_features_sha256"))
            check(before.get(key).toString()==after.get(key).toString()) {"CAPTURE_OWNER_OR_CONTENT_CHANGED:$key"}
        val mapFile=File(directory,"$name-map.png");mapFile.outputStream().use {check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
        val app=checkNotNull(instrumentation.uiAutomation.takeScreenshot()) {"APP_SCREENSHOT_UNAVAILABLE"}
        val appFile=File(directory,"$name-app.png")
        try {appFile.outputStream().use {check(app.compress(Bitmap.CompressFormat.PNG,100,it))}} finally {app.recycle()}
        before.put("map_png",mapFile.name).put("map_png_sha256",sha(mapFile.readBytes())).put("app_png",appFile.name)
            .put("app_png_sha256",sha(appFile.readBytes())).put("width",bitmap.width).put("height",bitmap.height)
        return Image(bitmap,before)
        } catch(error:Throwable) {
            abandoned.set(true)
            if(!submitted.get() || done.count==0L)release() // A late PixelCopy releases only after its own completion.
            throw error
        }
    }
    override fun close() {main {view.removeOnDidFinishRenderingFrameListener(rendering);map.removeOnCameraIdleListener(idle);map.removeOnCameraMoveStartedListener(started)}}
    companion object {
        fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
        fun <T> main(block:()->T):T {
            if(Looper.myLooper()==Looper.getMainLooper())return block()
            val result=AtomicReference<T>();val error=AtomicReference<Throwable?>()
            InstrumentationRegistry.getInstrumentation().runOnMainSync {try {result.set(block())}catch(t:Throwable){error.set(t)}}
            error.get()?.let {throw it};return result.get()
        }
        fun await(name:String,condition:()->Boolean) {
            val until=SystemClock.elapsedRealtime()+30_000
            while(SystemClock.elapsedRealtime()<until) {if(condition())return;SystemClock.sleep(50)}
            error("NON_QUALIFIED:$name")
        }
        fun maps(view:View):List<MapView>=(if(view is MapView)listOf(view) else emptyList())+
            if(view is ViewGroup)(0 until view.childCount).flatMap {maps(view.getChildAt(it))} else emptyList()
        fun provenance():JSONObject {
            requireNativeD20Fixture(realNetwork=true)
            val i=InstrumentationRegistry.getInstrumentation();val a=InstrumentationRegistry.getArguments();val context=i.targetContext
            check(a.getString("nativeMapVolumeGo")=="public-avd-volume-v1" && a.getString("nativeAvdSerial").orEmpty().matches(Regex("emulator-[0-9]+")))
            check(Build.HARDWARE in setOf("goldfish","ranchu")) {"AVD_ONLY_NO_PHONE"}
            for(permission in listOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
                check(context.checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED) {"NO_GPS_PERMISSION_FOR_PUBLIC_CAPTURE"}
            val result=JSONObject().put("source_sha",a.getString("nativeSourceSha")).put("hardware",Build.HARDWARE)
            for((key,info) in listOf("target" to context.applicationInfo,"test" to i.context.applicationInfo)) {
                check(info.splitSourceDirs.isNullOrEmpty()) {"SPLIT_APK_PROVENANCE_UNSUPPORTED"}
                val digest=MessageDigest.getInstance("SHA-256")
                File(info.sourceDir).inputStream().use {input->val buffer=ByteArray(1024*1024);while(true){val size=input.read(buffer);if(size<0)break;digest.update(buffer,0,size)}}
                val actual=digest.digest().joinToString("") {"%02x".format(it)}
                check(actual==a.getString(if(key=="target")"nativeTargetApkSha256" else "nativeTestApkSha256")) {"APK_SHA_DIVERGENCE:$key"}
                result.put("${key}_apk_sha256",actual)
            }
            val certificates=context.packageManager.getPackageInfo(context.packageName,PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo!!.apkContentsSigners.map {sha(it.toByteArray())}
            check(certificates.size==1 && certificates.single()==a.getString("nativeTargetCertSha256")) {"CERTIFICATE_DIVERGENCE"}
            return result.put("certificate_sha256",certificates.single()).put("gps_permission",false)
        }
    }
}
