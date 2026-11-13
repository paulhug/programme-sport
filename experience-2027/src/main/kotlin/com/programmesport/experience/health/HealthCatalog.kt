package com.programmesport.experience.health

import com.programmesport.HumanDuration
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Nature d'une métrique : elle décide le langage visuel, l'agrégation permise et la phrase.
 * Une nature n'invente rien : elle dit seulement ce qu'il est honnête de tracer pour ce genre de donnée.
 */
enum class MetricNature {
    /** Échantillons rapprochés (FC fournie, SpO₂ continue) : courbe coupée aux lacunes, répartition des observations. */
    SAMPLES,
    /** Une valeur par jour ou par nuit fournie par la source (FC au repos, VFC, durée de sommeil) : points, plage habituelle. */
    DAILY_VALUE,
    /** Mesure ponctuelle rare (poids, composition, température, tension) : points datés, jamais de courbe lissée. */
    SPOT,
    /** Quantité par intervalle source (pas, énergie, eau) : la somme d'une journée est un calcul sur les intervalles reçus. */
    INTERVAL_QUANTITY,
    /** Score calculé et nommé par la source (score Samsung) : attribué, jamais réinterprété. */
    SOURCE_SCORE,
    /** Durée calculée par Programme Sport à partir d'horaires reçus (fenêtre de sommeil). */
    CALCULATED_DURATION,
}

/** Une famille de la Santé : un univers avec son intention propre, pas un filtre de liste. */
enum class HealthFamily(val titleFr: String, val intentFr: String) {
    SLEEP("Sommeil", "Les nuits enregistrées, leurs phases et leur régularité"),
    CARDIO("Cardio", "Fréquence cardiaque, oxygène et tension"),
    ACTIVITY("Activité", "Pas, énergie et séances"),
    BODY("Corps", "Poids et composition"),
    RECOVERY("Récupération", "Variabilité cardiaque, températures et respiration"),
    NUTRITION("Nutrition", "Eau et énergie enregistrées"),
    OTHER("Autres mesures", "Mesures enregistrées sans univers dédié");

    companion object {
        /** Les familles du tableau de bord de Work (`HealthDashboardValue.family`) ; une inconnue reste visible. */
        fun of(name: String): HealthFamily = when (name) {
            "Sommeil" -> SLEEP; "Cardio" -> CARDIO; "Activité", "Mouvement" -> ACTIVITY; "Corps" -> BODY
            "Récupération", "Respiration" -> RECOVERY; "Nutrition" -> NUTRITION; else -> OTHER
        }
    }
}

data class MetricSpec(
    val metric: String,
    val nature: MetricNature,
    val family: HealthFamily,
    /** Nom court pour un objet ou un axe ; le libellé complet reste celui de la source/Work. */
    val shortFr: String,
    /** Décimales affichées au plus (jamais plus que la valeur reçue n'en porte). */
    val decimals: Int,
    /** Unité lisible ; null = valeur sans unité affichée (durées, scores). */
    val unitFr: String?,
    /** Plus haut est-il « plus » au sens de la donnée, sans jugement (pour les phrases de comparaison). */
    val higherWordFr: String = "plus haute",
    val lowerWordFr: String = "plus basse",
    /** Une somme journalière a-t-elle un sens (quantités par intervalle) ? */
    val summable: Boolean = false,
)

/**
 * Catalogue des métriques connues de Work (`HealthDashboard`, `HealthMetricExplorer`). Une métrique
 * inconnue reçoit une nature prudente (SPOT : points datés, aucune courbe) au lieu d'être cachée.
 */
object HealthCatalog {
    private val specs = listOf(
        MetricSpec("sleep_duration", MetricNature.DAILY_VALUE, HealthFamily.SLEEP, "Durée de sommeil", 0, null, "plus longue", "plus courte"),
        MetricSpec("sleep_window", MetricNature.CALCULATED_DURATION, HealthFamily.SLEEP, "Du coucher au réveil", 0, null, "plus longue", "plus courte"),
        MetricSpec("sleep_score", MetricNature.SOURCE_SCORE, HealthFamily.SLEEP, "Score de sommeil Samsung", 0, null),
        MetricSpec("heart_rate", MetricNature.SAMPLES, HealthFamily.CARDIO, "Fréquence cardiaque", 0, "bpm"),
        MetricSpec("resting_heart_rate", MetricNature.DAILY_VALUE, HealthFamily.CARDIO, "Fréquence cardiaque au repos", 0, "bpm"),
        MetricSpec("oxygen", MetricNature.SPOT, HealthFamily.CARDIO, "Oxygène sanguin", 0, "%"),
        MetricSpec("systolic", MetricNature.SPOT, HealthFamily.CARDIO, "Systolique", 0, "mmHg"),
        MetricSpec("diastolic", MetricNature.SPOT, HealthFamily.CARDIO, "Diastolique", 0, "mmHg"),
        MetricSpec("hrv_rmssd", MetricNature.DAILY_VALUE, HealthFamily.RECOVERY, "Variabilité cardiaque", 0, "ms"),
        MetricSpec("energy_score", MetricNature.SOURCE_SCORE, HealthFamily.RECOVERY, "Score d'énergie Samsung", 0, null),
        MetricSpec("skin_temperature", MetricNature.SAMPLES, HealthFamily.RECOVERY, "Température cutanée", 2, "°C"),
        MetricSpec("skin_temperature_min_source", MetricNature.SPOT, HealthFamily.RECOVERY, "Température cutanée minimale fournie", 2, "°C"),
        MetricSpec("skin_temperature_max_source", MetricNature.SPOT, HealthFamily.RECOVERY, "Température cutanée maximale fournie", 2, "°C"),
        MetricSpec("skin_temperature_delta", MetricNature.SAMPLES, HealthFamily.RECOVERY, "Écart de température cutanée", 2, "°C"),
        MetricSpec("temperature", MetricNature.SPOT, HealthFamily.RECOVERY, "Température corporelle", 2, "°C"),
        MetricSpec("respiration", MetricNature.DAILY_VALUE, HealthFamily.RECOVERY, "Fréquence respiratoire", 1, "resp/min"),
        MetricSpec("steps", MetricNature.INTERVAL_QUANTITY, HealthFamily.ACTIVITY, "Pas", 0, "pas", summable = true),
        MetricSpec("active_energy", MetricNature.INTERVAL_QUANTITY, HealthFamily.ACTIVITY, "Énergie active", 0, "kcal", summable = true),
        MetricSpec("total_energy", MetricNature.INTERVAL_QUANTITY, HealthFamily.ACTIVITY, "Énergie totale", 0, "kcal", summable = true),
        MetricSpec("speed", MetricNature.SAMPLES, HealthFamily.ACTIVITY, "Vitesse", 1, null),
        MetricSpec("cadence", MetricNature.SAMPLES, HealthFamily.ACTIVITY, "Cadence", 0, null),
        MetricSpec("power", MetricNature.SAMPLES, HealthFamily.ACTIVITY, "Puissance", 0, "W"),
        MetricSpec("altitude", MetricNature.SAMPLES, HealthFamily.ACTIVITY, "Altitude", 0, "m"),
        MetricSpec("weight", MetricNature.SPOT, HealthFamily.BODY, "Poids", 1, "kg"),
        MetricSpec("body_fat", MetricNature.SPOT, HealthFamily.BODY, "Masse grasse", 1, "%"),
        MetricSpec("muscle", MetricNature.SPOT, HealthFamily.BODY, "Muscle squelettique", 1, "kg"),
        MetricSpec("lean_mass", MetricNature.SPOT, HealthFamily.BODY, "Masse maigre", 1, "kg"),
        MetricSpec("body_water_mass", MetricNature.SPOT, HealthFamily.BODY, "Eau corporelle", 1, "kg"),
        MetricSpec("body_water_volume", MetricNature.SPOT, HealthFamily.BODY, "Eau corporelle", 1, "L"),
        MetricSpec("water", MetricNature.INTERVAL_QUANTITY, HealthFamily.NUTRITION, "Eau enregistrée", 2, "L", summable = true),
        MetricSpec("food_energy", MetricNature.INTERVAL_QUANTITY, HealthFamily.NUTRITION, "Énergie alimentaire", 0, "kcal", summable = true),
    ).associateBy { it.metric }

    fun spec(metric: String, family: String? = null, label: String? = null): MetricSpec =
        specs[metric] ?: MetricSpec(metric, MetricNature.SPOT, family?.let(HealthFamily::of) ?: HealthFamily.OTHER, label ?: metric, 2, null)

    fun known(metric: String) = metric in specs

    /** Unités de Work → unités lisibles ; une unité inconnue est montrée telle quelle, jamais convertie en silence. */
    fun unitFr(unit: String): String? = when (unit) {
        "s" -> null
        "degC" -> "°C"; "degC_delta" -> "°C"
        "breaths/min" -> "resp/min"
        "count", "step" -> "pas"
        "score Samsung", "score Samsung 0..100" -> null
        "m/s" -> "m/s"; "km/h" -> "km/h"
        "steps/min", "movement/min" -> "/min"; "rev/min" -> "tr/min"
        else -> unit
    }

    /**
     * Valeur lisible : jamais plus de décimales que la nature n'en autorise ni que la mesure n'en
     * porte (une mesure « 72 » ne devient pas « 72,0 »). Durées en langage humain.
     */
    fun format(value: BigDecimal, unit: String, spec: MetricSpec, calculated: Boolean = false): String {
        if (unit == "s") return HumanDuration.seconds(value, HumanDuration.Precision.GENERAL, Locale.FRANCE)
        // Un calcul gagne une décimale seulement quand elle dit quelque chose (« 55,3 bpm », pas « 9720,8 pas »).
        val allowed = spec.decimals + if (calculated && value.abs() < BigDecimal(1000)) 1 else 0
        val scale = if (calculated) allowed else minOf(allowed, value.stripTrailingZeros().scale().coerceAtLeast(0))
        val plain = value.setScale(scale, RoundingMode.HALF_UP).let { if (calculated) it.stripTrailingZeros() else it }.toPlainString()
        val sign = if (plain.startsWith("-")) "-" else ""
        val integer = plain.removePrefix("-").substringBefore('.')
        val fraction = plain.substringAfter('.', "").let { if (it.isEmpty()) "" else ",$it" }
        // Milliers groupés à partir de cinq chiffres (usage typographique français), avec ou sans décimales.
        val text = sign + (if (integer.length <= 4) integer else grouped(integer)) + fraction
        return listOfNotNull(text, unitFr(unit)).joinToString(" ")
    }

    private fun grouped(integer: String): String = integer.reversed().chunked(3).joinToString(" ").reversed()
}
