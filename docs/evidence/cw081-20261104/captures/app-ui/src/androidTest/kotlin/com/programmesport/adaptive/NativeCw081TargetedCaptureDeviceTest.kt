package com.programmesport.adaptive

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** New targeted profile only: eight review frames + two actual product attribution frames, never CW07632. */
@RunWith(AndroidJUnit4::class)
class NativeCw081TargetedCaptureDeviceTest {
    private val pipeline=NativeCw076StyleCaptureDeviceTest()
    @get:Rule val compose=pipeline.compose
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private val args get()=InstrumentationRegistry.getArguments()
    @Before fun requireExactTargetedCollection() {
        requireNativeD20Fixture(realNetwork=true)
        check(args.getString("class")=="com.programmesport.adaptive.NativeCw081TargetedCaptureDeviceTest#collectEightTargetedMapsAndTwoProductAttributionFrames")
        check(args.getString("nativeCw081Capture")=="cw081-v1")
        check(args.getString("nativeCw081Run").orEmpty().matches(Regex("[a-z0-9][a-z0-9-]{7,39}")))
    }

    @Test fun collectEightTargetedMapsAndTwoProductAttributionFrames() {
        val source=requireNotNull(args.getString("nativeSourceSha"));val run=args.getString("nativeCw081Run")!!
        val directory=File(instrumentation.targetContext.noBackupFilesDir,"cw081-v1/$source/$run")
        check(!directory.exists() && directory.mkdirs()) {"CW081_FRESH_OUTPUT_REQUIRED"}
        check(directory.usableSpace>=256L*1024*1024) {"CW081_FREE_SPACE_REQUIRED"}
        val captures=JSONArray();val attributions=JSONArray()
        val manifest=JSONObject().put("contract","cw081-native-targeted-captures-v1")
            .put("profile","lyon-chamonix-z15-z17-attribution-v1").put("source",source).put("run",run)
            .put("started_at_utc",java.time.Instant.now().toString()).put("model",android.os.Build.MODEL)
            .put("sdk",android.os.Build.VERSION.SDK_INT).put("synthetic_overlays",true)
            .put("repository_modified",false).put("network_opt_in",true).put("claude_style_visa",false)
            .put("expected_final_images",8).put("expected_attribution_images",2)
            .put("expected_basemap_witness_images",8).put("collection_complete",false)
            .put("captures",captures).put("attribution_captures",attributions)
        var successes=0
        try {
            for((site,point) in listOf("lyon" to (45.7640 to 4.8357),"chamonix" to (45.9237 to 6.8694)))
                for(zoom in listOf(15,17)) for(dark in listOf(false,true)) {
                    val name="$site-z$zoom-${if(dark)"dark" else "light"}"
                    val row=JSONObject().put("site",site).put("latitude",point.first).put("longitude",point.second)
                        .put("zoom",zoom).put("theme",if(dark)"dark" else "light").put("source",source)
                        .put("started_at_utc",java.time.Instant.now().toString()).put("collected",false)
                    captures.put(row)
                    try {
                        pipeline.collectCw081Target(directory,name,site,zoom,dark,row)
                        if(row.has("cw081_attribution_capture")) attributions.put(row.remove("cw081_attribution_capture"))
                        row.put("collected",true);successes++
                    } catch(failure:Exception) {row.put("failure_class",failure.javaClass.simpleName)}
                      catch(failure:AssertionError) {row.put("failure_class",failure.javaClass.simpleName)}
                    finally {row.put("finished_at_utc",java.time.Instant.now().toString());write(directory,manifest)}
                }
            manifest.put("collection_complete",successes==8 && attributions.length()==2)
            assertEquals("CW081 maps incomplete; preserve partial evidence",8,successes)
            assertEquals("CW081 product attribution incomplete",2,attributions.length())
        } finally {
            manifest.put("collected_final_images",successes).put("collected_attribution_images",attributions.length())
                .put("finished_at_utc",java.time.Instant.now().toString())
            write(directory,manifest)
            instrumentation.sendStatus(0,Bundle().apply {putString("native_cw081_manifest","cw081-v1/$source/$run/manifest.json")})
        }
    }
    private fun write(directory:File,manifest:JSONObject) {
        val pending=File(directory,"manifest.json.tmp");pending.writeText(manifest.toString(2))
        check(pending.renameTo(File(directory,"manifest.json")))
    }
}
