package com.programmesport.experience.health

import com.programmesport.experience.health.HealthDemo.now
import com.programmesport.experience.health.HealthDemo.today
import com.programmesport.experience.health.HealthDemo.zone
import com.programmesport.healtharchive.HealthDashboardValue
import java.io.File
import java.lang.reflect.Modifier
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/**
 * Prototype vivant de Santé 2027 : les scènes produites par le **vrai moteur** sur des **données de
 * démonstration** (synthétiques, marquées DÉMO) sont injectées dans une page HTML autonome.
 *   tools/v2/health2027/build_health.sh [dossier]  →  health-2027.html
 */
fun main(args: Array<String>) {
    val template = File(args.getOrNull(0) ?: "tools/v2/health2027/health-template.html").readText()
    val out = File(args.getOrNull(1) ?: "build/health2027").apply { mkdirs() }
    val datasets = linkedMapOf(
        "complet" to HealthDataset("Données complètes", HealthDemo.everything() + HealthDemo.heartToday(), HealthDemo.nights(), HealthDemo.activities(), heart = true),
        "silences" to HealthDataset("Silences et lecture partielle",
            HealthDemo.resting().filter { it.at.atZone(zone).toLocalDate() < today.minusDays(5) } + HealthDemo.weight() + HealthDemo.steps().filter { it.at.atZone(zone).toLocalDate() < today.minusDays(2) },
            HealthDemo.nights().filter { it.end.atZone(zone).toLocalDate() < today.minusDays(3) }, emptyList(), readStatus = "Lecture partielle"),
        "sources" to HealthDataset("Deux sources pour une métrique", HealthDemo.steps() + HealthDemo.steps(20).map {
            it.copy(sourceKey = HealthDemo.WATCH, source = HealthDemo.WATCH_FR, revision = it.revision + "-w", value = it.value.multiply(BigDecimal("0.92")).setScale(0, java.math.RoundingMode.HALF_UP))
        }.filterIndexed { i, _ -> i % 2 == 0 } + HealthDemo.resting(), HealthDemo.nights(20), HealthDemo.activities()),
        "une-mesure" to HealthDataset("Une seule mesure", listOf(HealthDemo.weight().first()), emptyList(), emptyList()),
        "vide" to HealthDataset("Aucune donnée", emptyList(), emptyList(), emptyList()),
        "dense" to HealthDataset("Période trop dense", HealthDemo.everything(), HealthDemo.nights(), HealthDemo.activities(), limited = true),
    )
    val sb = StringBuilder("{")
    datasets.entries.forEachIndexed { i, (id, d) ->
        if (i > 0) sb.append(',')
        sb.append(Json.str(id)).append(':').append(d.render())
    }
    sb.append('}')
    val html = template.replace("/*DATA*/{}", sb.toString())
    File(out, "health-2027.html").writeText(html)
    println("health-2027.html : ${html.length / 1024} Ko, ${datasets.size} jeux de démonstration")
}

private class HealthDataset(
    val label: String,
    val values: List<HealthDashboardValue>,
    val nights: List<SleepNightInput>,
    val activities: List<ActivityEventInput>,
    val heart: Boolean = false,
    val limited: Boolean = false,
    val readStatus: String? = null,
) {
    fun render(): String {
        val from = today.minusDays(34)
        val fine = if (heart) listOf(FineMetricInput(SeriesKey("heart_rate", "bpm", HealthDemo.WATCH), "Fréquence cardiaque", "Cardio", HealthDemo.WATCH_FR, now.toInstant())) else emptyList()
        val home = HealthHomeComposer(zone).compose(HealthHomeInputs(now, from, values.filter { it.at.atZone(zone).toLocalDate() >= from }, nights, activities, fine, limited, readStatus))
        val families = HealthFamily.entries.associateWith { f ->
            FamilyComposer(zone).compose(f, values.filter { it.at.atZone(zone).toLocalDate() >= today.minusDays(29) }, today.minusDays(29), today, now.toInstant(),
                nights, activities, fine, previous = values)
        }.filterValues { it.sections.isNotEmpty() }
        val keys = values.filter { it.metric != "heart_rate" }.map(SeriesKey::of).distinct()
        val metrics = keys.associateWith { key ->
            val nature = HealthCatalog.spec(key.metric).nature
            val periods = when (nature) {
                MetricNature.INTERVAL_QUANTITY -> listOf(HealthPeriod.DAY, HealthPeriod.WEEK, HealthPeriod.MONTH, HealthPeriod.QUARTER)
                else -> listOf(HealthPeriod.WEEK, HealthPeriod.MONTH, HealthPeriod.QUARTER, HealthPeriod.YEAR, HealthPeriod.ALL)
            }
            val first = values.filter { SeriesKey.of(it) == key }.minOfOrNull { it.at }?.atZone(zone)?.toLocalDate()
            periods.associateWith { p -> MetricDetailComposer(zone).compose(key, p, today, now.toInstant(), values, previous = values, firstDay = first) }
        }
        val heartDay = if (heart) CardioComposer(zone).heartDay(SeriesKey("heart_rate", "bpm", HealthDemo.WATCH), HealthDemo.heartToday(),
            TimeWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()), now.toInstant(),
            nights, activities, values.filter { it.metric == "resting_heart_rate" }.maxByOrNull { it.at }) else null
        val sleep = SleepComposer(zone).compose(nights, today.minusDays(29), today, now.toInstant())
        return Json.obj(
            "label" to Json.str(label),
            "home" to Json.any(home),
            "families" to Json.obj(*families.map { (f, s) -> f.name to Json.any(s) }.toTypedArray()),
            "metrics" to keys.joinToString(",", "[", "]") { k ->
                Json.obj("key" to Json.any(k), "periods" to Json.obj(*metrics.getValue(k).map { (p, s) -> p.name to Json.any(s) }.toTypedArray()))
            },
            "sleep" to Json.any(sleep),
            "heartDay" to (heartDay?.let { Json.any(it) } ?: "null"),
        )
    }
}

/** Sérialisation JSON générique des scènes (réflexion Java sur les data classes, types temporels explicites). */
private object Json {
    fun str(s: String?): String = if (s == null) "null" else buildString {
        append('"')
        s.forEach { c ->
            when (c) {
                '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> append("\\r"); '\t' -> append("\\t")
                '<' -> append("\\u003c")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }
        append('"')
    }

    fun obj(vararg pairs: Pair<String, String>) = pairs.joinToString(",", "{", "}") { (k, v) -> str(k) + ":" + v }

    fun any(v: Any?): String = when (v) {
        null -> "null"
        is String -> str(v)
        is Boolean -> v.toString()
        is Float -> if (v.isFinite()) "%.4f".format(java.util.Locale.ROOT, v).trimEnd('0').trimEnd('.') else "null"
        is Double -> if (v.isFinite()) "%.4f".format(java.util.Locale.ROOT, v).trimEnd('0').trimEnd('.') else "null"
        is Int, is Long -> v.toString()
        is BigDecimal -> v.stripTrailingZeros().toPlainString()
        is Instant -> str(v.toString())
        is LocalDate -> str(v.toString())
        is Enum<*> -> str(v.name)
        is Pair<*, *> -> "[" + any(v.first) + "," + any(v.second) + "]"
        is Map<*, *> -> v.entries.joinToString(",", "{", "}") { str(it.key.toString()) + ":" + any(it.value) }
        is Iterable<*> -> v.joinToString(",", "[", "]") { any(it) }
        else -> {
            val fields = generateSequence<Class<*>>(v.javaClass) { it.superclass?.takeIf { s -> s != Any::class.java } }
                .flatMap { it.declaredFields.asSequence() }
                .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic && !it.name.contains('$') }
            val body = fields.joinToString(",") { f -> f.isAccessible = true; str(f.name) + ":" + any(f.get(v)) }
            "{\"type\":${str(v.javaClass.simpleName)}" + (if (body.isEmpty()) "" else ",$body") + "}"
        }
    }
}
