package com.programmesport.experience.progress

import com.programmesport.Observation
import com.programmesport.Origin
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Évolution corporelle (PROGRESS-2027 §8) : les mesures déclarées du journal et les mesures de
 * poids/composition reçues de l'archive Santé, lues ensemble sans jamais être fusionnées. Chaque
 * point garde sa valeur, sa date, sa source et sa nature (mesure d'appareil, saisie personnelle,
 * import, calcul, estimation) ; une grandeur d'une autre unité reste visible, hors série, avec sa
 * raison. Le graphe-instrument (ProgressCharts) relie une même grandeur et unité, jamais au travers
 * d'une lacune ; aucune moyenne entre producteurs, aucune interpolation d'une journée sans mesure.
 */

/** Une mesure corporelle, du journal ou de l'archive Santé, ramenée à une clé de grandeur commune. */
data class BodyMeasure(
    val id: String, val at: Long,
    /** Clé unifiée de grandeur (voir [BodyProgressFacts.journalKey] et [healthKey]). */
    val key: String, val unit: String, val value: Double,
    val sourceFr: String, val natureFr: String,
    val estimated: Boolean = false, val calculated: Boolean = false,
) {
    override fun toString() = "BodyMeasure(REDACTED)"
}

data class BodyMetric(val key: String, val labelFr: String, val units: List<String>)

object BodyProgressFacts {
    /** Libellés des grandeurs proposées ; une grandeur absente des données n'est pas proposée. */
    private val LABELS = linkedMapOf(
        "weight" to "Poids", "fat_pct" to "Masse grasse · taux", "fat" to "Masse grasse · masse",
        "muscle" to "Masse musculaire", "muscle_pct" to "Masse musculaire · taux",
        "water" to "Eau corporelle · masse", "water_pct" to "Eau corporelle · taux",
        "lean_mass" to "Masse maigre", "body_water_volume" to "Eau corporelle · volume",
        "waist" to "Tour de taille",
    )

    /**
     * Rapprochement Santé → journal, uniquement pour une même grandeur ET une même unité :
     * le poids (kg), le taux de masse grasse (%), la masse musculaire (kg) et l'eau corporelle en
     * masse (kg). Tout le reste reste une grandeur propre, jamais convertie en silence.
     */
    fun healthKey(metric: String, unit: String): String? = when (metric) {
        "weight" -> if (unit == "kg") "weight" else null
        "body_fat" -> if (unit == "%") "fat_pct" else null
        "muscle" -> if (unit == "kg") "muscle" else null
        "body_water_mass" -> if (unit == "kg") "water" else null
        "lean_mass" -> if (unit == "kg") "lean_mass" else null
        "body_water_volume" -> if (unit == "L") "body_water_volume" else null
        else -> null
    }

    /** Les métriques du journal Santé concernées par l'évolution corporelle. */
    val JOURNAL_METRICS = setOf("weight", "fat", "fat_pct", "muscle", "muscle_pct", "water", "water_pct", "waist")
    val HEALTH_METRICS = setOf("weight", "body_fat", "muscle", "body_water_mass", "lean_mass", "body_water_volume")

    private fun originFr(origin: Origin): String = when (origin) {
        Origin.MANUAL -> "saisie personnelle"
        Origin.MEASURED -> "mesure d’appareil"
        Origin.IMPORTED -> "import"
        Origin.ASSISTANT -> "déclaré via l’Assistant"
        Origin.ESTIMATED -> "estimation"
        Origin.CALCULATED -> "calcul"
    }

    fun fromJournal(o: Observation): BodyMeasure? =
        if (o.metric !in JOURNAL_METRICS) null
        else BodyMeasure(o.id, o.at, o.metric, o.unit, o.value,
            o.source.name.ifBlank { "journal" }, originFr(o.source.origin),
            estimated = o.source.origin == Origin.ESTIMATED, calculated = o.source.origin == Origin.CALCULATED)

    /**
     * Une mesure Santé : nature « import Santé » (mesure reçue d'une source connectée) ou la
     * révision du producteur, dite ; jamais dupliquée dans le journal.
     */
    fun fromHealth(id: String, at: Long, metric: String, unit: String, value: Double,
                   sourceFr: String, providerRevised: Boolean?): BodyMeasure? =
        healthKey(metric, unit)?.let { key ->
            BodyMeasure(id, at, key, unit, value, sourceFr,
                if (providerRevised == true) "import Santé · révisé par la source" else "import Santé")
        }

    /** Grandeurs réellement présentes (journal + Santé), chacune avec ses unités réelles. */
    fun available(all: List<BodyMeasure>): List<BodyMetric> =
        all.groupBy { it.key }.toSortedMap().map { (key, rows) ->
            BodyMetric(key, LABELS[key] ?: key, rows.map { it.unit }.distinct().sorted())
        }

    private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE)

    fun dateFr(at: Long, zone: ZoneId) = DAY.format(Instant.ofEpochMilli(at).atZone(zone))
}
