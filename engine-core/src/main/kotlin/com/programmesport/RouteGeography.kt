package com.programmesport

import kotlinx.serialization.json.*

object RouteGeography {
    fun completion(text:String):List<PlaceResult> {
        InputLimits.json(text,2_000_000)
        val root=Codec.json.parseToJsonElement(text).jsonObject
        require(root["status"]?.jsonPrimitive?.contentOrNull=="OK") { "La recherche géographique n’a pas abouti" }
        return root["results"]?.jsonArray.orEmpty().take(15).mapNotNull { value->
            runCatching {
                val obj=value.jsonObject
                fun str(key:String)=(obj[key] as? JsonPrimitive)?.contentOrNull?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
                val p=GeoPoint(obj["y"]!!.jsonPrimitive.double,obj["x"]!!.jsonPrimitive.double);require(p.valid())
                val name=(obj["names"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull?.take(240) ?: str("street") ?: str("fulltext") ?: error("name")
                val city=str("city");val postal=str("zipcode")
                val context=listOfNotNull(city,postal,"France").distinct().joinToString(", ")
                PlaceResult("$name — $context",p,city,str("kind"),
                    categories=when(val categories=obj["poiType"]) {
                        is JsonArray -> categories.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.take(80)?.takeIf { name -> name.isNotEmpty() } }.take(12)
                        is JsonPrimitive -> listOfNotNull(categories.contentOrNull?.trim()?.take(80)?.takeIf { it.isNotEmpty() })
                        else -> emptyList()
                    },
                    ignType=str("type"),
                )
            }.getOrNull()
        }.distinctBy { it.label to it.point }
    }
    fun disambiguate(places:List<PlaceResult>)=places.map { place->
        val city=place.city?.takeUnless { place.label.contains(it,ignoreCase=true) }
        place.copy(label=(listOfNotNull(place.label,city).joinToString(" — ")+", France").take(480))
    }
}
