package com.programmesport.adaptive

import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/** Fixed public D20 fixture diagnostics ONLY after its timed window has closed.
 * No cache warmup, request, purge, settings mutation, camera change or new SDK object. */
internal object NativeMapCacheDiagnostics {
    private fun inventory(app:Context)=JSONObject(MapCacheInventory.snapshot(
        File(app.cacheDir,"maplibre-authorized-raster-v1")))

    private fun mainSnapshot(app:Context,view:MapView,map:MapLibreMap):JSONObject {
        val result=AtomicReference<JSONObject?>();val active=AtomicBoolean(true);val done=CountDownLatch(1)
        val handler=Handler(Looper.getMainLooper())
        val task=Runnable {
            try {
                if(!active.get())return@Runnable
                val value=JSONObject().put("status","OBSERVED")
                    .put("view_attached",view.isAttachedToWindow).put("view_shown",view.isShown)
                    .put("sdk_local_backend_reachable",MapLibre.isConnected() ?: JSONObject.NULL)
                    .put("sdk_connectivity_is_not_os_network",true)
                    .put("registered_view_exists",GuardedMapResources.hasViews())
                    .put("network_enabled_view_count",GuardedMapResources.activeViews)
                    .put("active_bridge_requests",GuardedMapResources.activeRequests)
                val style=map.style
                value.put("fully_loaded_style_available",style!=null)
                    .put("sdk_style_getter_requires_fully_loaded",true)
                    .put("style_absent_vs_pending_not_distinguished",style==null)
                    .put("style_fully_loaded",style?.isFullyLoaded ?: JSONObject.NULL)
                val raw=style?.json
                if(raw!=null && raw.length<=512*1024) {
                    val json=JSONObject(raw);val sources=json.optJSONObject("sources")
                    val counts=JSONObject().put("vector",0).put("raster",0).put("geojson",0).put("other",0)
                    val names=sources?.keys()?.asSequence()?.take(65)?.toList().orEmpty()
                    value.put("source_inventory_bounded",names.size<=64)
                    names.take(64).forEach {name ->
                        val type=sources?.optJSONObject(name)?.optString("type").orEmpty()
                        val category=type.takeIf {it in setOf("vector","raster","geojson")} ?: "other"
                        counts.put(category,counts.getInt(category)+1)
                    }
                    value.put("source_type_counts",counts)
                    val vector=sources?.optJSONObject("experience-vector")
                    value.put("expected_vector_source_present",vector?.optString("type")=="vector")
                    val templates=vector?.optJSONArray("tiles")
                    var ownerTemplates=0;var liveOwners=0;var unownedTemplates=0
                    for(i in 0 until minOf(templates?.length() ?: 0,16)) {
                        val template=templates?.optString(i).orEmpty()
                        val resource=template.takeIf {it.length<=4096}?.let(GuardedMapResources::resource)
                        if(resource==null)unownedTemplates++ else {
                            ownerTemplates++
                            if(GuardedMapResources.ownsView(resource.first))liveOwners++
                        }
                    }
                    val sourceReference=vector?.optString("url")?.takeIf {it.isNotEmpty()}
                    val referenceOwner=sourceReference?.takeIf {it.length<=4096}?.let(GuardedMapResources::resource)
                    value.put("vector_source_reference_present",sourceReference!=null)
                        .put("vector_source_reference_owner_known",referenceOwner!=null)
                        .put("vector_source_reference_owner_live",referenceOwner?.let {GuardedMapResources.ownsView(it.first)} ?: JSONObject.NULL)
                        .put("vector_template_inventory_bounded",(templates?.length() ?: 0)<=16)
                    value.put("vector_tile_template_count",templates?.length() ?: 0)
                        .put("vector_templates_with_owner",ownerTemplates)
                        .put("vector_templates_with_live_owner",liveOwners)
                        .put("vector_templates_without_parseable_owner",unownedTemplates)
                    val layers=json.optJSONArray("layers");var vectorLayers=0
                    for(i in 0 until minOf(layers?.length() ?: 0,512)) {
                        val layer=layers?.optJSONObject(i) ?: continue
                        if(layer.optString("source")=="experience-vector" && layer.optString("type")!="background")vectorLayers++
                    }
                    value.put("expected_vector_layer_count",vectorLayers)
                        .put("layer_inventory_bounded",(layers?.length() ?: 0)<=512)
                } else value.put("style_inventory_status",if(raw==null)"STYLE_UNAVAILABLE" else "STYLE_LIMIT_REACHED")
                if(active.get())result.set(value)
            } catch(_:Exception) {
                if(active.get())result.set(JSONObject().put("status","SDK_READ_UNAVAILABLE"))
            } finally {done.countDown()}
        }
        val posted=handler.post(task)
        val completed=try {posted && done.await(1,TimeUnit.SECONDS)}
            finally {active.set(false);handler.removeCallbacks(task)}
        return if(completed)result.get() ?: JSONObject().put("status","SDK_READ_UNAVAILABLE")
            else JSONObject().put("status",if(posted)"MAIN_READ_TIMEOUT" else "MAIN_POST_REFUSED")
    }

    fun afterWindow(app:Context,view:MapView,map:MapLibreMap,before:Map<String,Long>,phase:String):JSONObject {
        check(Looper.myLooper()!=Looper.getMainLooper()) {"POST_WINDOW_DIAGNOSTIC_MUST_NOT_RUN_ON_MAIN"}
        val began=SystemClock.elapsedRealtime()
        val result=JSONObject().put("schema","d50-post-window-cache-v1").put("phase",phase)
            .put("diagnostic_started_elapsed_ms",began).put("timed_window_already_closed",true)
            .put("admission_or_pixels_changed_by_diagnostic",false)
        result.put("sdk_state",mainSnapshot(app,view,map))
        result.put("private_content_disk",inventory(app))
        val after=MapCacheDiagnostics.snapshot();val delta=JSONObject()
        MapCacheDiagnostics.delta(before,after).forEach {(key,value)->delta.put(key,value ?: JSONObject.NULL)}
        result.put("events_origin_to_diagnostic_end",delta)
            .put("events_include_late_completions_after_window",true)
            .put("events_process_totals",JSONObject(after))
        val os=app.getSystemService(ConnectivityManager::class.java)
        result.put("os_active_network_present",os.activeNetwork!=null)
            .put("os_airplane_mode",Settings.Global.getInt(app.contentResolver,Settings.Global.AIRPLANE_MODE_ON,0)==1)
            .put("diagnostic_finished_elapsed_ms",SystemClock.elapsedRealtime())
        return result
    }

    /** Writer evidence is produced after acknowledged camera publication, before the process may die. */
    fun afterWriter(app:Context):JSONObject {
        check(Looper.myLooper()!=Looper.getMainLooper())
        return JSONObject().put("schema","d50-after-writer-cache-v1")
            .put("observed_elapsed_ms",SystemClock.elapsedRealtime())
            .put("camera_publication_already_acknowledged",true)
            .put("private_content_disk",inventory(app))
            .put("events_process_totals",JSONObject(MapCacheDiagnostics.snapshot()))
    }

    /** Small filename/hash reference keeps the existing16KiB baseline marker bounded. */
    fun save(folder:File,name:String,value:JSONObject):JSONObject {
        require(name.matches(Regex("[a-z0-9-]{1,60}[.]json")))
        return try {
            val file=File(folder,name);check(!file.exists())
            val bytes=value.toString().toByteArray(Charsets.UTF_8)
            check(bytes.size<=64*1024)
            file.writeBytes(bytes)
            JSONObject().put("status","WRITTEN").put("file",name)
                .put("sha256",MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)})
        } catch(_:Exception) {JSONObject().put("status","ARTIFACT_UNAVAILABLE")}
    }
}
