package com.programmesport.visual

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.math.roundToInt

/**
 * Écrit la spec RÉSOLUE d'une posture rédigée avec des angles libres (atelier L-CL-24) : chaque angle libre reçoit sa
 * valeur résolue (au demi-degré), `free` disparaît. C'est elle qui est livrée : l'app ne résout rien, et l'image
 * admise correspond à des angles écrits. Le reste du texte (familles, notes, consignes, appuis) est conservé.
 */
object AuthoredSolved {
    private val json = Json { prettyPrint = true; prettyPrintIndent = "  " }

    fun write(text: String, figure: AuthoredFigure): String {
        val src = Json.parseToJsonElement(text).jsonObject
        val frames = (src["frames"] as? JsonArray) ?: error("${figure.spec.id} : « frames » doit être une liste pour être résolue (pas un correctif d'héritage)")
        val out = frames.mapIndexed { i, fe ->
            val f = fe.jsonObject; val spec = figure.spec.frames[i]
            if (spec.free.isEmpty()) return@mapIndexed f
            val solved = figure.solved[i]
            var o: Map<String, JsonElement> = f - "free"
            spec.free.map { it.substringBefore(':') }.forEach { name ->
                val v = ((AuthoredWorld2027.specAngle(name, solved)!! * 2).roundToInt() / 2f).let { if (it == it.toInt().toFloat()) JsonPrimitive(it.toInt()) else JsonPrimitive(it) }
                o = when (name) {
                    "trunk", "neck" -> o + (name to v)
                    else -> {
                        val side = name.substringBefore('.'); val joint = name.substringAfter('.')
                        val limb = (o[side] as? JsonObject) ?: (if (side == "far") (o["near"] as? JsonObject) else null) ?: JsonObject(emptyMap())
                        o + (side to JsonObject(limb + (joint to v)))
                    }
                }
            }
            // Le tronc résolu est écrit, et plus rien n'est résolu à l'exécution.
            if (spec.solveTrunk) o = o - "solveTrunk" + ("trunk" to ((solved.trunk * 2).roundToInt() / 2f).let { if (it == it.toInt().toFloat()) JsonPrimitive(it.toInt()) else JsonPrimitive(it) })
            JsonObject(o)
        }
        return json.encodeToString(JsonElement.serializer(), JsonObject(src + ("frames" to JsonArray(out)))) + "\n"
    }
}
