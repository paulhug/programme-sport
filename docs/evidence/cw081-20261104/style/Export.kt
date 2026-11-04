package com.programmesport.map
import java.io.File
import kotlinx.serialization.json.*
object ExportCw081 {
 @JvmStatic fun main(args:Array<String>) {
  val dir=File(args[0]).apply{mkdirs()}
  for(dark in listOf(false,true)) {
   val f=VectorBasemapStyle.fragments(dark)
   val empty=buildJsonObject{put("type","geojson");put("data",buildJsonObject{put("type","FeatureCollection");put("features",JsonArray(emptyList()))})}
   val sources=JsonObject(f.sources+mapOf("route" to empty,"measured" to empty,"live-position" to empty))
   File(dir,"${if(dark)"dark" else "light"}.json").writeText(buildJsonObject {
    put("version",8);put("sources",sources);put("glyphs",f.glyphs)
    put("layers",JsonArray(f.layers+MapLabelClearance.layers("route","measured","live-position")))
   }.toString())
  }
 }
}
