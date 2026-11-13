package com.programmesport.adaptive

import android.content.Context
import com.programmesport.GeoPoint
import kotlinx.serialization.json.*
import org.maplibre.android.annotations.IconFactory

/** Same opaque SDK bitmap as the former legacy annotation; no transparent collision proxy. */
internal fun nativeSearchMarkerBitmap(context:Context)=IconFactory.getInstance(context).defaultMarker().bitmap

/** A visible symbol participates in native text collision placement; an annotation does not. */
internal object NativeSearchMarker {
    const val SOURCE="search-place"
    const val LAYER="search-place-marker"
    const val ICON="search-place-marker-icon"
    const val TOKEN="selection"
    data class Selection(val point:GeoPoint,val label:String)
    fun layer():JsonObject=buildJsonObject {
        put("id",LAYER);put("type","symbol");put("source",SOURCE)
        put("layout",buildJsonObject {
            put("icon-image",ICON);put("icon-anchor","bottom");put("icon-size",1)
            put("icon-allow-overlap",true);put("icon-ignore-placement",false);put("icon-padding",0)
            put("icon-pitch-alignment","viewport");put("icon-rotation-alignment","viewport")
        })
    }
    fun data(selection:Selection?,token:String):String=buildJsonObject {
        put("type","FeatureCollection")
        put("features",buildJsonArray {
            selection?.takeIf {it.point.valid()}?.let {place->add(buildJsonObject {
                put("type","Feature")
                put("properties",buildJsonObject {put(TOKEN,token)})
                put("geometry",buildJsonObject {
                    put("type","Point")
                    put("coordinates",buildJsonArray {add(place.point.lon);add(place.point.lat)})
                })
            })}
        })
    }.toString()
}

/** Referential style plus exact current selection plus a publication receipt. RAM only. */
internal class NativeSearchMarkerPublication {
    private var style:Any?=null
    private var selection:NativeSearchMarker.Selection?=null
    private var sequence=0L
    private var receipt:String?=null
    fun publish(owner:Any,chosen:NativeSearchMarker.Selection?,apply:(String)->Unit) {
        val accepted=chosen?.takeIf {it.point.valid()}
        val next=(++sequence).toString()
        // Clear authority before the SDK operation: a failed publication cannot retain an old hit lease.
        retire()
        apply(NativeSearchMarker.data(accepted,next))
        style=owner;selection=accepted;receipt=next
    }
    fun admits(owner:Any?,current:NativeSearchMarker.Selection?,hitReceipts:List<String>):Boolean =
        style===owner && selection!=null && selection==current && receipt?.let {it in hitReceipts}==true
    fun retire() {style=null;selection=null;receipt=null}
}
