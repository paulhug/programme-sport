import com.programmesport.map.VectorBasemapStyle
import com.programmesport.regional.RegionalMapStyle
import java.io.File
import kotlinx.serialization.json.*
fun main(args:Array<String>) {
    val out=File(args.single()).apply {mkdirs()}
    val metadata="""{"vector_layers":[{"id":"transportation","fields":{"class":"String"}},{"id":"water","fields":{"class":"String"}},{"id":"place","fields":{"class":"String"}}]}"""
    for(dark in listOf(false,true)) {
        val theme=if(dark)"dark" else "light"
        File(out,"online-$theme.json").writeText(VectorBasemapStyle.json(dark))
        val f=RegionalMapStyle.fragments("/synthetic/local.pmtiles",metadata,"Synthetic ODbL",dark)
        File(out,"regional-$theme.json").writeText(buildJsonObject {
            put("version",8);put("sources",f.sources);put("layers",f.layers)
        }.toString())
    }
}
