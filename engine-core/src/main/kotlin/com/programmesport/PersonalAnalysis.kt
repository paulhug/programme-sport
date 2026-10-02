package com.programmesport

import java.time.ZoneId
import kotlin.math.roundToInt

/** Ce sur quoi porte une question d'analyse personnelle. */
enum class AnalysisFocus(val label: String) {
    RUNNING_FORM("foulée et technique de course"),
    PERFORMANCE("évolution des performances"),
    STRENGTH("force et charges"),
    RECOVERY("récupération et sommeil"),
    GENERAL("vue d'ensemble"),
}

/**
 * « Et moi, qu'est-ce que tu vois dans mes données ? » — la recherche que le moteur fait AVANT
 * que le modèle ne parle.
 *
 * ## Le principe
 *
 * La valeur de Programme Sport est de RELIER des données que d'autres applications stockent
 * séparément (loi XI). Le moteur cherche donc, pour la question posée, ce qui a changé entre les
 * deux dernières semaines et les quatre d'avant, les sorties comparables, l'état de chaque domaine,
 * les observations notables — chaque fait daté et sourcé. Et il dit ce qu'il NE trouve PAS : une
 * métrique absente reste absente, le modèle ne doit jamais la deviner.
 *
 * Le modèle interprète. Il sépare l'observé, l'interprétation, l'hypothèse et l'incertitude, et
 * dit « je n'ai pas assez de données pour départager » quand c'est le cas.
 */
object PersonalAnalysis {

    private const val DAY = 86_400_000L

    /** Les métriques de dynamique de course qu'une montre peut fournir ; aucune n'est déduite. */
    val RUNNING_DYNAMICS = linkedMapOf(
        "cadence" to "cadence",
        "stride_length" to "longueur de foulée",
        "ground_contact_time" to "temps de contact au sol",
        "vertical_oscillation" to "oscillation verticale",
        "vertical_ratio" to "ratio vertical",
        "running_power" to "puissance de course",
    )

    fun focus(text: String): AnalysisFocus {
        val flat = AssistantSignals.flatten(text)
        fun has(r: String) = Regex(r).containsMatchIn(flat)
        return when {
            has("\\b(?:foulee|cadence|technique de course|posture|appuis?|attaque|talon|economie de course|oscillation)\\b") -> AnalysisFocus.RUNNING_FORM
            has("\\b(?:force|charges?|muscu|musculation|developpe|squat|souleve|traction|kg)\\b") -> AnalysisFocus.STRENGTH
            has("\\b(?:sommeil|dormi|recuperation|recup|hrv|vfc|repos)\\b") -> AnalysisFocus.RECOVERY
            has("\\b(?:moins bonnes?|moins bien|baisse|stagne|regresse|progresse|progression|evolution|fatigue|plus dur|lourd|performances?|perfs?)\\b") -> AnalysisFocus.PERFORMANCE
            else -> AnalysisFocus.GENERAL
        }
    }

    fun facts(text: String, world: AssistantWorld, previous: List<AssistantTurn> = emptyList()): List<String> {
        // « Et moi, tu en penses quoi ? » ne nomme rien : le sujet est celui du message d'avant.
        val focus = focus(text).let { f ->
            if (f != AnalysisFocus.GENERAL) f else previous.asReversed().map { focus(it.userText) }.firstOrNull { it != AnalysisFocus.GENERAL } ?: f
        }
        val now = world.now
        val zone = world.zone
        val sources = world.sources
        val done = world.activities.filter { it.state == ActivityState.COMPLETED && it.at <= now }
        val facts = mutableListOf<String>()
        facts += "Recherche — question : ${focus.label}. Consulté dans le journal local : séances, mesures, douleurs et tests " +
            "(${done.size} séance(s) au total, la plus ancienne ${done.minOfOrNull { it.at }?.let { CapabilityStates.ago(CapabilityStates.days(it, now, zone)) } ?: "—"})."

        // --- Les deux dernières semaines contre les quatre d'avant ------------------------------
        val recent = done.filter { now - it.at < 14 * DAY }
        val before = done.filter { now - it.at in (14 * DAY)..(42 * DAY - 1) }
        if (recent.isNotEmpty() || before.isNotEmpty()) {
            // Rien avant ne veut pas dire « zéro avant » : un journal de cinq jours n'a pas de passé.
            val history = done.minOfOrNull { it.at }?.let { now - it } ?: 0L
            val comparable = before.isNotEmpty() || history >= 42 * DAY
            val parts = mutableListOf(if (comparable) "${recent.size} séance(s) contre ${number(before.size / 2.0)} par quinzaine avant"
                else "${recent.size} séance(s) ; rien avant pour comparer (journal commencé ${CapabilityStates.ago(CapabilityStates.days(now - history, now, zone))})")
            val kmNow = recent.filter { it.sport == "run" }.sumOf { it.distanceM ?: 0.0 } / 1000
            val kmBefore = before.filter { it.sport == "run" }.sumOf { it.distanceM ?: 0.0 } / 2000
            if (kmNow > 0 || kmBefore > 0) parts += "course : ${number(kmNow)} km cumulés sur la période" + if (comparable) " contre ${number(kmBefore)} km" else ""
            val rpeNow = recent.mapNotNull { it.rpe }.takeIf { it.isNotEmpty() }?.average()
            val rpeBefore = before.mapNotNull { it.rpe }.takeIf { it.isNotEmpty() }?.average()
            if (rpeNow != null) parts += "effort ressenti moyen ${one(rpeNow)}/10" + (rpeBefore?.let { " contre ${one(it)}/10" } ?: "")
            val setsNow = recent.sumOf { a -> a.sets.count { it.block != Block.WARMUP } }
            val setsBefore = before.sumOf { a -> a.sets.count { it.block != Block.WARMUP } } / 2.0
            if (setsNow > 0 || setsBefore > 0) parts += "musculation ${setsNow} séries" + if (comparable) " contre ${number(setsBefore)}" else ""
            val cancelled = world.activities.count { it.state == ActivityState.CANCELLED && now - it.at < 14 * DAY }
            if (cancelled > 0) parts += "$cancelled séance(s) annulée(s) récemment"
            facts += "Observé — 14 derniers jours, comparés aux quatre semaines d'avant ramenées à 14 jours : " + parts.joinToString(" ; ") + "."
        } else facts += "Observé — aucune séance sur les six dernières semaines."

        // --- Récupération : sommeil, FC au repos, VFC ----------------------------------------------
        val recovery = listOf("sleep" to "h", "rhr" to "bpm", "hrv" to "ms").mapNotNull { (metric, unit) ->
            val all = world.observations.filter { it.metric == metric || (metric == "rhr" && it.metric == "resting_heart_rate") }
            val a = all.filter { now - it.at < 14 * DAY }.map { it.value }
            val b = all.filter { now - it.at in (14 * DAY)..(42 * DAY - 1) }.map { it.value }
            if (a.isEmpty()) null
            else {
                val source = all.maxBy { it.at }.source.name.take(30)
                "${ContextLabels.metric(metric)} ${one(a.average())} $unit" +
                    (if (b.isNotEmpty()) " contre ${one(b.average())} $unit" else " (rien avant pour comparer)") + " — source $source"
            }
        }
        facts += if (recovery.isNotEmpty()) "Observé — récupération, mêmes périodes : " + recovery.joinToString(" ; ") + "."
        else "Non disponible — aucune mesure de sommeil, de fréquence cardiaque au repos ni de VFC sur les deux dernières semaines."

        // --- Sorties comparables --------------------------------------------------------------------
        comparableRuns(done, now, zone)?.let { facts += it }

        // --- Foulée : ce qui existe, et surtout ce qui n'existe pas -----------------------------
        if (focus == AnalysisFocus.RUNNING_FORM || focus == AnalysisFocus.GENERAL) {
            val present = RUNNING_DYNAMICS.filterKeys { k -> world.observations.any { it.metric == k } }
            val absent = RUNNING_DYNAMICS.filterKeys { it !in present }
            present.forEach { (key, label) ->
                val values = world.observations.filter { it.metric == key }.sortedBy { it.at }
                val last = values.last()
                val trend = values.filter { now - it.at < 42 * DAY }.takeIf { it.size >= 4 }?.let { v ->
                    val half = v.size / 2
                    val first = v.take(half).map { it.value }.average()
                    val second = v.drop(half).map { it.value }.average()
                    " ; sur six semaines, de ${one(first)} à ${one(second)} en moyenne"
                }.orEmpty()
                facts += "Observé — $label : ${one(last.value)} ${last.unit} à la dernière mesure (${CapabilityStates.ago(CapabilityStates.days(last.at, now, zone))}, source ${last.source.name.take(30)})$trend."
            }
            if (focus == AnalysisFocus.RUNNING_FORM && absent.isNotEmpty())
                facts += "Non disponible — ${absent.values.joinToString(", ")} : aucune source ne les a fournis. " +
                    "Ne les estime pas ; dis ce qu'il faudrait pour les obtenir (montre ou capteur qui les mesure, ou vidéo de profil)."
        }

        // --- État par domaine, et observations notables ------------------------------------------
        val domains = when (focus) {
            AnalysisFocus.STRENGTH -> setOf(CapabilityDomain.PUSH, CapabilityDomain.PULL, CapabilityDomain.LEGS)
            AnalysisFocus.RUNNING_FORM, AnalysisFocus.PERFORMANCE -> setOf(CapabilityDomain.ENDURANCE, CapabilityDomain.SPEED) +
                if (focus == AnalysisFocus.PERFORMANCE) setOf(CapabilityDomain.PUSH, CapabilityDomain.PULL, CapabilityDomain.LEGS) else emptySet()
            AnalysisFocus.RECOVERY -> emptySet()
            AnalysisFocus.GENERAL -> CapabilityDomain.entries.toSet()
        }
        runCatching { CapabilityStates.build(sources, now, zone) }.getOrDefault(emptyList())
            .filter { it.domain in domains }.take(3)
            .forEach { facts += "Observé — " + CapabilityStates.line(it, now, zone) + "." }
        val topics = when (focus) {
            AnalysisFocus.RUNNING_FORM -> setOf(ContextTopic.ENDURANCE, ContextTopic.PAIN)
            AnalysisFocus.STRENGTH -> setOf(ContextTopic.STRENGTH)
            AnalysisFocus.RECOVERY -> setOf(ContextTopic.RECOVERY)
            else -> ContextTopic.entries.toSet()
        }
        val notices = AssistantNotices.select(AssistantNotices.detect(world.pack, sources, now, zone), topics, previous, decision = false)
        notices.forEach { facts += AssistantNotices.fact(it) }

        if (recent.size + before.size < 3)
            facts += "Incertitude — trop peu de séances pour dégager une tendance ; dis-le plutôt que d'en inventer une."
        facts += "Consigne — distingue ce qui est observé, ce que tu en déduis et ce qui reste une hypothèse ; ne cite aucune donnée absente, " +
            "et si les données ne permettent pas de départager, dis-le et dis ce qui aiderait."
        return facts
    }

    /** La dernière sortie comparée aux sorties de distance voisine (± 20 %), allure et effort. */
    private fun comparableRuns(done: List<Activity>, now: Long, zone: ZoneId): String? {
        val runs = done.filter { it.sport == "run" && (it.distanceM ?: 0.0) >= 3000 && (it.duration ?: 0L) > 0 }.sortedBy { it.at }
        val last = runs.lastOrNull() ?: return null
        val d = last.distanceM!!
        val similar = runs.dropLast(1).filter { kotlin.math.abs(it.distanceM!! - d) <= d * 0.2 && now - it.at < 120 * DAY }
        if (similar.size < 2) return null
        fun pace(a: Activity) = (a.duration!! / (a.distanceM!! / 1000)).roundToInt()
        val avgPace = similar.map { pace(it) }.average().roundToInt()
        val rpe = similar.mapNotNull { it.rpe }.takeIf { it.isNotEmpty() }?.average()
        return "Observé — dernière sortie (${number(d / 1000)} km, ${CapabilityStates.ago(CapabilityStates.days(last.at, now, zone))}) à ${pace(pace(last))}" +
            (last.rpe?.let { ", effort ${number(it)}/10" }.orEmpty()) +
            " ; ${similar.size} sorties comparables des quatre derniers mois : ${pace(avgPace)} en moyenne" +
            (rpe?.let { ", effort ${one(it)}/10" }.orEmpty()) + "."
    }

    private fun one(value: Double): String = number((value * 10).roundToInt() / 10.0)
}
