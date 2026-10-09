package com.programmesport.experience.programs

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.AdaptiveRoadmap
import com.programmesport.BenchmarkMode
import com.programmesport.Goal
import com.programmesport.GoalAnalysis
import com.programmesport.GoalDates
import com.programmesport.GoalProgram
import com.programmesport.GoalProgramStatus
import com.programmesport.GoalStatus
import com.programmesport.HumanDuration
import com.programmesport.ShuttleBenchmark
import com.programmesport.TestProtocol
import com.programmesport.TestResult
import com.programmesport.number
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Programmes 2027 : tout ce qu'on suit, ce qu'on peut commencer, et ce qu'on a mis de côté.
 *
 * Vérité : une jauge ne relie que des **mesures réelles** (point de départ, dernière mesure) à une
 * cible que la personne a fixée ; sans mesure, elle n'existe pas. Aucune prévision n'est inventée,
 * aucune séance n'est « en retard ». Les programmes de référence (Luc Léger, Cooper, 5 à 42 km,
 * tractions, pompes, dips, suspension, gainage) restent toujours visibles dans le catalogue,
 * qu'on les suive ou non : rien ne disparaît silencieusement.
 */
data class ProgramsInputs(
    val goals: List<Goal>,
    val programs: List<GoalProgram>,
    val protocols: List<TestProtocol>,
    val results: List<TestResult>,
    /** Analyse de progression par objectif (`GoalProgress`), calculée par l'hôte hors du fil principal. */
    val analyses: Map<String, GoalAnalysis> = emptyMap(),
    /** Feuille de route par objectif, quand elle est calculée. */
    val roadmaps: Map<String, AdaptiveRoadmap> = emptyMap(),
    val activities: List<Activity> = emptyList(),
    val activitiesRecorded: Int = 0,
    val now: Instant,
    val zone: ZoneId,
)

enum class PlanKind(val labelFr: String) {
    ADAPTIVE("Plan adaptatif"), RUNNING("Course adaptative"), GOAL("Objectif"), PROGRAM("Programme multi-objectifs")
}

/** Départ, dernière mesure et cible, toutes réelles ; [fraction] seulement si les trois existent. */
data class Gauge(
    val startFr: String,
    val latestFr: String?,
    val targetFr: String?,
    val fraction: Float?,
    val latestWhenFr: String?,
    val descriptionFr: String,
)

data class PlanCard(
    val id: String,
    val kind: PlanKind,
    val titleFr: String,
    val objectiveFr: String,
    val deadlineFr: String?,
    val statusFr: String,
    val gauge: Gauge?,
    val nextMilestoneFr: String?,
    val appreciationFr: String?,
    val missingFr: List<String>,
    /** Destination de navigation existante (`coach`, `roadmap`, `running-program`, `goal-projects`). */
    val destination: String,
    val destinationId: String?,
)

data class CatalogItem(
    val protocolId: String,
    val nameFr: String,
    val measuresFr: String,
    val lastFr: String?,
    val lastWhenFr: String?,
    /** Un objectif actif suit déjà ce protocole. */
    val followed: Boolean,
    val running: Boolean,
)

data class CatalogGroup(val titleFr: String, val introFr: String, val items: List<CatalogItem>)

data class FreeEntry(val id: String, val titleFr: String, val subtitleFr: String, val destination: String, val destinationId: String? = null)

data class ProgramsScene(
    val active: List<PlanCard>,
    val resting: List<PlanCard>,
    val catalog: List<CatalogGroup>,
    val free: List<FreeEntry>,
)

object ProgramsHub {
    private val LIVE = setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN)
    private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)
    private val RUNNING = listOf("leger_20m", "cooper_720", "run_5k", "run_10k", "run_15k", "run_21k", "run_30k", "run_42k")
    private val STRENGTH = listOf("pullup_max", "pushup_max", "pushup_120", "dips_max", "hang_max", "plank_120", "pushup_submax")

    fun scene(input: ProgramsInputs): ProgramsScene {
        val now = input.now.toEpochMilli()
        val protocols = input.protocols.associateBy { it.id }
        val active = ArrayList<PlanCard>()
        active += PlanCard("adaptive", PlanKind.ADAPTIVE, "Ma progression générale",
            if (input.activitiesRecorded == 0) "Se construit dès vos premières séances ou vos premiers repères."
            else "Séances proposées au jour le jour selon vos objectifs, votre forme et vos contraintes.",
            null, if (input.activitiesRecorded == 0) "À construire" else "Actif",
            null, null, null, emptyList(), "coach", null)
        if (input.goals.any { it.status in LIVE && it.metric.startsWith("run_") })
            active += PlanCard("running", PlanKind.RUNNING, "Prochaines séances de course",
                "Endurance, spécifique, appuis et mobilité, dérivés de votre objectif de course", null, "Actif",
                null, null, null, emptyList(), "running-program", null)
        val livePrograms = input.programs.filter { it.status == GoalProgramStatus.ACTIVE }.sortedBy { it.title }
        val grouped = livePrograms.map { it.id }.toSet()
        livePrograms.forEach { p ->
            val children = input.goals.filter { it.programId == p.id && it.status in LIVE }
            active += PlanCard(p.id, PlanKind.PROGRAM, p.title,
                when (children.size) { 0 -> "Aucun objectif actif"; 1 -> "1 objectif : ${children.first().name}"; else -> "${children.size} objectifs : ${children.take(3).joinToString(", ") { it.name }}" },
                deadline(p.defaultDeadline, now), "Actif", null, null, null, emptyList(), "goal-projects", p.id)
        }
        input.goals.filter { it.status in LIVE && it.programId !in grouped }
            .sortedWith(compareByDescending<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.name })
            .forEach { active += goalCard(it, input, protocols, now) }

        val resting = input.programs.filter { it.status != GoalProgramStatus.ACTIVE }.sortedByDescending { it.modified }.map { p ->
            PlanCard(p.id, PlanKind.PROGRAM, p.title, p.description ?: "Programme multi-objectifs", null,
                when (p.status) { GoalProgramStatus.PAUSED -> "En pause"; GoalProgramStatus.COMPLETE -> "Terminé"; else -> "Archivé" },
                null, null, null, emptyList(), "goal-projects", p.id)
        } + input.goals.filter { it.status !in LIVE }.sortedByDescending { it.modified }.take(20).map { g ->
            goalCard(g, input, protocols, now)
        }

        fun item(id: String): CatalogItem? {
            val p = protocols[id] ?: return null
            val last = input.results.filter { it.protocol == id }.maxByOrNull { it.at }
            return CatalogItem(id, catalogName(p), measures(p), last?.let { value(p, it.value) }, last?.let { when_(it.at, input.zone) },
                input.goals.any { it.status in LIVE && it.metric == p.metric }, p.guided?.mode?.let { it in setOf(BenchmarkMode.RUN_TIME, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.SHUTTLE) } == true)
        }
        val catalog = listOf(
            CatalogGroup("Course et tests de terrain", "Du Luc Léger au marathon : un test mesure, un objectif oriente vos séances de course.",
                RUNNING.mapNotNull(::item)),
            CatalogGroup("Force, tractions et préhension", "Tests maximaux ou chronométrés, toujours dans les mêmes conditions décrites.",
                STRENGTH.mapNotNull(::item)),
        ) + input.protocols.filter { it.id !in RUNNING + STRENGTH }.mapNotNull { item(it.id) }.takeIf { it.isNotEmpty() }
            ?.let { listOf(CatalogGroup("Autres tests", "Protocoles du catalogue.", it)) }.orEmpty()

        val planned = input.activities.filter { it.state == ActivityState.PLANNED }.sortedBy { it.at }
        val free = planned.take(10).map { a ->
            FreeEntry("planned:${a.id}", "Séance prévue · " + when (a.sport) { "run" -> "course"; "bike" -> "vélo"; "walk" -> "marche"; "strength" -> "musculation"; else -> a.sport },
                when_(a.at, runCatching { ZoneId.of(a.zone) }.getOrDefault(input.zone)), "activity", a.id)
        } + listOf(
            FreeEntry("builder", "Composer une séance", "Choisir les exercices, les séries et les charges vous-même", "builder"),
            FreeEntry("ask", "Demander une séance", "Décrire ce que vous voulez faire aujourd'hui, ou ce qui vous en empêche", "assistant"),
        )
        return ProgramsScene(active, resting, catalog, free)
    }

    private fun goalCard(g: Goal, input: ProgramsInputs, protocols: Map<String, TestProtocol>, now: Long): PlanCard {
        val protocol = protocols.values.firstOrNull { it.metric == g.metric }
        fun fmt(v: Double) = protocol?.let { value(it, v) } ?: unitValue(v, g.unit)
        val a = input.analyses[g.id]
        val road = input.roadmaps[g.id]
        val target = g.target?.let(::fmt)
        val gauge = a?.baseline?.let { base ->
            val fraction = if (g.target != null && a.latest != null && g.target != base.value)
                ((a.latest!!.value - base.value) / (g.target!! - base.value)).toFloat().coerceIn(0f, 1f) else null
            Gauge(fmt(base.value), a.latest?.let { fmt(it.value) }, target, fraction,
                a.latest?.let { when_(it.at, input.zone) },
                listOfNotNull("Départ ${fmt(base.value)}", a.latest?.let { "dernière mesure ${fmt(it.value)}" }, target?.let { "cible $it" }).joinToString(", "))
        }
        val objective = when {
            g.metric.startsWith("general_") -> "Direction sans cible chiffrée"
            target != null -> "Cible : $target"
            else -> "Objectif suivi sans cible chiffrée"
        }
        return PlanCard(g.id, PlanKind.GOAL, g.name, objective, deadline(g.deadline, now), statusFr(g.status), gauge,
            road?.nextMilestone?.let { m -> "Prochain jalon : ${m.title}" + (m.targetValue?.let { v -> " (${fmt(v)})" } ?: "") },
            road?.let { "${it.trajectoryAppreciation.label} : ${it.trajectoryExplanation}" },
            road?.missingOrUnreliableData.orEmpty().take(2), "roadmap", g.id)
    }

    fun statusFr(s: GoalStatus): String = when (s) {
        GoalStatus.ACTIVE -> "Actif"; GoalStatus.MAINTAIN -> "Entretien"; GoalStatus.PAUSED -> "En pause"
        GoalStatus.COMPLETE -> "Atteint"; GoalStatus.ABANDONED -> "Abandonné"; GoalStatus.ARCHIVED -> "Archivé"
    }

    /** Valeur d'un test dans son unité naturelle : temps, distance, navettes (palier), répétitions, secondes. */
    fun value(p: TestProtocol, v: Double): String = when (p.guided?.mode) {
        BenchmarkMode.RUN_TIME -> HumanDuration.seconds(v, HumanDuration.Precision.SECONDS)
        BenchmarkMode.RUN_DISTANCE -> "${number(v)} m"
        BenchmarkMode.SHUTTLE -> if (v % 1.0 == 0.0 && v in 0.0..ShuttleBenchmark.legs.size.toDouble())
            ShuttleBenchmark.result(v.toInt()).let { "palier ${it.stage}, navette ${it.shuttle} (${it.total} navettes)" } else "${number(v)} navettes"
        BenchmarkMode.HOLD -> HumanDuration.seconds(v, HumanDuration.Precision.SECONDS)
        BenchmarkMode.MAX_REPS, BenchmarkMode.FIXED_REPS -> "${number(v)} répétition${if (v > 1) "s" else ""}"
        null -> unitValue(v, p.unit)
    }

    private fun unitValue(v: Double, unit: String) = when (unit) {
        "s", "secondes" -> HumanDuration.seconds(v, HumanDuration.Precision.SECONDS)
        "m", "mètres" -> "${number(v)} m"
        else -> "${number(v)} $unit".trim()
    }

    fun catalogName(p: TestProtocol): String = p.name

    fun measures(p: TestProtocol): String = when (p.id) {
        "run_21k" -> "Temps sur 21 km mesurés (un semi-marathon fait 21,1 km)"
        "run_42k" -> "Temps sur 42 km mesurés (un marathon fait 42,195 km)"
        else -> when (p.guided?.mode) {
            BenchmarkMode.RUN_TIME -> "Temps sur ${number((p.guided!!.distanceM ?: 0.0) / 1000)} km mesurés"
            BenchmarkMode.RUN_DISTANCE -> "Distance parcourue en ${HumanDuration.seconds((p.guided!!.capSeconds ?: 0).toLong())}"
            BenchmarkMode.SHUTTLE -> "Navettes de 20 m au signal sonore, palier par palier"
            BenchmarkMode.MAX_REPS -> "Répétitions strictes, sans limite de temps"
            BenchmarkMode.FIXED_REPS -> "Répétitions en ${HumanDuration.seconds((p.guided!!.capSeconds ?: 0).toLong())}"
            BenchmarkMode.HOLD -> "Durée tenue" + (p.guided!!.capSeconds?.let { " (plafond ${HumanDuration.seconds(it.toLong())})" } ?: "")
            null -> "Repère déclaré en ${p.unit}"
        }
    }

    private fun when_(at: Long, zone: ZoneId) = DAY.format(Instant.ofEpochMilli(at).atZone(zone))

    /** Seulement la distance à une date que la personne a fixée : jamais une prévision. */
    fun deadline(deadline: Long?, now: Long): String? {
        if (deadline == null) return null
        val days = GoalDates.days(deadline, now)
        return when {
            days < 0 -> "échéance dépassée"
            days == 0L -> "échéance aujourd'hui"
            days == 1L -> "échéance demain"
            days < 21 -> "échéance dans $days jours"
            else -> "échéance dans ${days / 7} semaines"
        }
    }
}
