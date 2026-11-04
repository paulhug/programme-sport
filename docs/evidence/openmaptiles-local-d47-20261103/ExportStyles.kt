import com.programmesport.regional.*
import kotlinx.serialization.json.*
fun main() {
 val card=RegionalAtlas.Card("omt-style","Style synthétique",0.0,-85.0,180.0,0.0,"ODbL-1.0","© OpenMapTiles · © OpenStreetMap contributors","unknown","Fixture")
 val metadata=RegionalAtlas.metadata(card,RegionalStyleProfile.Schema.OPENMAPTILES)
 for(dark in listOf(false,true)) {
  val f=RegionalMapStyle.fragments("/tmp/valid/omt.pmtiles",metadata,card.attribution,dark)
  val style=buildJsonObject {put("version",8);put("sources",f.sources);put("layers",f.layers)}
  java.io.File("/tmp/d47-openmaptiles-proof/"+if(dark) "dark.json" else "light.json").writeText(style.toString())
 }
}
