package com.programmesport

import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/** Identity and source-time window only. Values are re-read after consent at Send, never copied from a screen. */
@Serializable
data class AssistantHealthMetricContext(val metric:String,val sourceKey:String,val unit:String,
    val from:Long,val until:Long) {
    init {
        require(metric in LABELS && unit in UNITS) { "ASSISTANT_METRIC_IDENTITY" }
        require(from<until && Duration.between(Instant.ofEpochMilli(from),Instant.ofEpochMilli(until))<=Duration.ofDays(36_600)) {
            "ASSISTANT_METRIC_WINDOW"
        }
        require(sourceKey.length in 1..2048) { "ASSISTANT_METRIC_SOURCE" }
        val source=Json.parseToJsonElement(sourceKey) as? JsonArray
        require(source!=null && source.size==5 && source.first() is JsonPrimitive && source.first()!=JsonNull &&
            source.all { it==JsonNull || it is JsonPrimitive && it.isString && it.content.length<=500 }) {
            "ASSISTANT_METRIC_SOURCE"
        }
    }
    val label:String get()=LABELS.getValue(metric)
    /** Friendly channel name; provider/device/package identities remain inside the typed selector. */
    val sourceLabel:String get() {
        val source=Json.parseToJsonElement(sourceKey).jsonArray
        val provider=source[0].jsonPrimitive.content
        val application=(source[1] as? JsonPrimitive)?.contentOrNull
        return when(provider) {
            "samsung_direct" -> "Samsung Health · lecture directe"
            "health_connect" -> if(application=="com.sec.android.app.shealth") "Samsung Health via Health Connect" else "Health Connect · source choisie"
            else -> "Archive locale · source choisie"
        }
    }
    override fun toString()="AssistantHealthMetricContext(REDACTED)"
    companion object {
        private val UNITS=setOf("bpm","kg","%","ms","degC","degC_delta","breaths/min","m/s","km/h",
            "steps/min","movement/min","rev/min","W","m","s","step","count","L","kcal","mmHg","score Samsung","score Samsung 0..100")
        private val LABELS=mapOf(
            "heart_rate" to "Fréquence cardiaque", "resting_heart_rate" to "Fréquence cardiaque au repos",
            "oxygen" to "Saturation en oxygène", "hrv_rmssd" to "Variabilité cardiaque RMSSD",
            "temperature" to "Température corporelle", "skin_temperature" to "Température cutanée",
            "skin_temperature_delta" to "Écart de température cutanée",
            "skin_temperature_min_source" to "Température cutanée minimale fournie",
            "skin_temperature_max_source" to "Température cutanée maximale fournie",
            "respiration" to "Fréquence respiratoire", "speed" to "Vitesse", "cadence" to "Cadence",
            "power" to "Puissance", "altitude" to "Altitude", "sleep_duration" to "Durée de sommeil fournie",
            "sleep_window" to "Fenêtre de sommeil · calcul",
            "sleep_score" to "Score de sommeil Samsung", "energy_score" to "Score d’énergie Samsung",
            "weight" to "Poids", "body_fat" to "Masse grasse", "muscle" to "Muscle squelettique",
            "steps" to "Pas par intervalle source", "water" to "Eau enregistrée",
            "systolic" to "Pression systolique", "diastolic" to "Pression diastolique",
            "lean_mass" to "Masse maigre", "body_water_mass" to "Eau corporelle en masse",
            "body_water_volume" to "Eau corporelle en volume", "food_energy" to "Énergie alimentaire enregistrée",
            "active_energy" to "Énergie active par intervalle source", "total_energy" to "Énergie totale par intervalle source")
    }
}
