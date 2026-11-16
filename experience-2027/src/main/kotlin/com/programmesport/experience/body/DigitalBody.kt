package com.programmesport.experience.body

import com.programmesport.GoalStatus
import com.programmesport.LoadKind
import com.programmesport.Pain
import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.SetResult
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.StructureId
import com.programmesport.anatomy.StructureKind
import com.programmesport.experience.copilot.AskComposer
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineRef
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * P7 — LE CORPS NUMÉRIQUE. Le Corps vivant devient un instrument qui traverse le temps, couche par couche.
 *
 * Cinq couches, jamais confondues, chacune avec sa nature dite :
 * - **Sollicitation** — séries du journal × rôle anatomique : une *estimation*, pas une fatigue ni une récupération ;
 * - **Charges** — les charges *déclarées* par exercice, leur évolution : pas une force mesurée ;
 * - **Mobilité** — la *pratique* déclarée d'exercices de mobilité : cette couche ne mesure pas une amplitude ;
 * - **Douleurs** — ce que la personne a *déclaré*, avec ses restrictions.
 *
 * Le temps est une dimension : une fenêtre (7 jours, 30 jours, 3 mois, 12 mois, tout) qu'on fait glisser vers le passé,
 * comparée à la fenêtre d'avant. Pur : rien n'est lu ni écrit ailleurs ; tout vient de l'instantané et du moteur
 * anatomique réel.
 */
enum class BodyLayer(val labelFr: String, val natureFr: String, val honestyFr: String) {
    LOAD("Sollicitation", "Estimation", "Estimé d'après tes séries : principal 1, secondaire ½, stabilisateur ¼. Pas une fatigue, pas une récupération."),
    LOADS("Charges", "Déclaré", "Les charges que tu as déclarées, exercice par exercice. Pas une force mesurée."),
    MOBILITY("Mobilité", "Pratique", "Tes exercices de mobilité. Ça montre ta pratique, pas ta souplesse mesurée."),
    PAIN("Douleurs", "Déclaré", "Ce que tu as déclaré, avec tes restrictions. Pas un diagnostic."),
    DEMANDS("Exigences", "Ambitions", "Ce que tes ambitions demandent ; ce n'est pas une mesure de ton corps."),
}

enum class BodySpan(val days: Long?, val labelFr: String) {
    WEEK(7, "7 jours"), MONTH(30, "30 jours"), QUARTER(91, "3 mois"), YEAR(365, "12 mois"), ALL(null, "Tout");
}

/** Une fenêtre de temps : [from] inclus, [until] exclu. `ALL` couvre tout le journal. */
data class BodyWindow(val span: BodySpan, val until: LocalDate, val from: LocalDate) {
    val labelFr: String get() = if (span == BodySpan.ALL) "Depuis le début" else "Du ${SHORT.format(from)} au ${SHORT.format(until.minusDays(1))} ${until.minusDays(1).year}"
    fun previous(): BodyWindow? = span.days?.let { d -> BodyWindow(span, from, from.minusDays(d)) }
    fun next(today: LocalDate): BodyWindow? = span.days?.let { d -> if (!until.isBefore(today.plusDays(1))) null else BodyWindow(span, until.plusDays(d), until) }
    fun contains(d: LocalDate) = !d.isBefore(from) && d.isBefore(until)

    companion object {
        private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
        fun ending(span: BodySpan, today: LocalDate, firstDay: LocalDate?): BodyWindow {
            val until = today.plusDays(1)
            return BodyWindow(span, until, span.days?.let { until.minusDays(it) } ?: (firstDay ?: today))
        }
    }
}

enum class Change(val symbolFr: String, val labelFr: String) { UP("↑", "en hausse"), DOWN("↓", "en baisse"), SAME("=", "stable"), NEW("+", "nouveau"), GONE("−", "absent") }

data class RegionReading(
    val id: String,
    val nameFr: String,
    /** Valeur de rangement (séries pondérées, exercices chargés, douleurs). */
    val value: Double,
    val valueFr: String,
    val detailFr: String,
    /** Comparaison avec la fenêtre précédente, si demandée et si la couche le permet. */
    val change: Change? = null,
    val previousFr: String? = null,
)

data class BodyLayerScene(
    val layer: BodyLayer,
    val window: BodyWindow,
    val readings: List<RegionReading>,
    /** Muscles allumés et leur intensité (0..1) pour le moteur de rendu. */
    val highlights: Map<String, Float>,
    val emptyFr: String?,
    val compared: Boolean,
    /** Ce que la fenêtre contient, en une phrase (TalkBack, en-tête). */
    val summaryFr: String,
)

data class StoryExercise(val id: String, val nameFr: String, val roleFr: String, val lastFr: String?, val bestFr: String?, val change: Change?)
data class StorySession(val id: String, val day: LocalDate, val titleFr: String, val setsFr: String)
data class StoryUpcoming(val day: LocalDate, val titleFr: String, val planId: String?, val whyFr: String)

/** L'histoire d'une région : du muscle vers la vie sportive, chaque ligne menant à son objet. */
data class RegionStory(
    val id: String,
    val nameFr: String,
    val exposureFr: String,
    val exercises: List<StoryExercise>,
    val catalogExercises: List<Pair<String, String>>,
    val sessions: List<StorySession>,
    val restrictions: List<String>,
    val goals: List<Pair<String, String>>,
    val upcoming: List<StoryUpcoming>,
    val unknown: List<String>,
)

object DigitalBody {
    private val FR = Locale.FRENCH
    private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)
    private fun weight(r: MuscleRole) = when (r) { MuscleRole.PRIMARY -> 1.0; MuscleRole.SECONDARY -> .5; MuscleRole.STABILIZER -> .25 }

    /** Les régions larges de la taxonomie réelle. */
    fun regions(catalog: ExerciseAnatomyCatalog): List<Pair<String, String>> =
        catalog.taxonomy.broadRegions.map { it.id.value to (it.commonFr ?: it.labelFr) }

    private fun regionOf(catalog: ExerciseAnatomyCatalog, muscle: StructureId): StructureId? =
        runCatching { catalog.taxonomy.broadRegionOf(muscle) }.getOrNull()

    private fun regionName(catalog: ExerciseAnatomyCatalog, id: String) =
        catalog.taxonomy.find(StructureId(id))?.let { it.commonFr ?: it.labelFr } ?: id

    private fun musclesIn(catalog: ExerciseAnatomyCatalog, region: String): List<StructureId> =
        runCatching { catalog.taxonomy.structuresIn(StructureId(region)).filter { it.id.value.startsWith(StructureKind.MUSCLE.prefix + ":") }.map { it.id } }.getOrDefault(emptyList())

    private fun sets(w: SelfWorld, window: BodyWindow, checkActive: () -> Unit): List<Pair<Session, SetResult>> = buildList {
        w.sessions.forEach { s ->
            checkActive()
            s.actual.forEach { row ->
                checkActive()
                if(window.contains(w.day(row.at)))add(s to row)
            }
        }
    }

    fun firstDay(w: SelfWorld): LocalDate? = (w.sessions.map { w.day(it.started) } + w.facts.map { w.day(it.at) } + w.pains.map { w.day(it.at) }).minOrNull()

    /** Legacy synchronous callers retain the same API and result. */
    fun scene(w: SelfWorld, layer: BodyLayer, window: BodyWindow, compareAsked: Boolean): BodyLayerScene =
        scene(w,layer,window,compareAsked) {}

    /** Long journal scans cooperate with their caller's owner; no coroutine dependency here.
     * A retired caller throws from checkActive, before the next source row is processed. */
    fun scene(w: SelfWorld, layer: BodyLayer, window: BodyWindow, compareAsked: Boolean,
        checkActive: () -> Unit): BodyLayerScene {
        checkActive()
        // Sans période d'avant (« Tout »), il n'y a rien à comparer : aucune flèche n'est inventée.
        val compare = compareAsked && window.previous() != null
        val catalog = w.anatomy ?: return BodyLayerScene(layer, window, emptyList(), emptyMap(), "Le catalogue anatomique n'est pas chargé.", false, "Corps indisponible.")
        return when (layer) {
            BodyLayer.LOAD -> load(w, catalog, window, compare, mobilityOnly = false, checkActive=checkActive)
            BodyLayer.MOBILITY -> load(w, catalog, window, compare, mobilityOnly = true, checkActive=checkActive)
            BodyLayer.LOADS -> loads(w, catalog, window, compare, checkActive)
            BodyLayer.PAIN -> pain(w, catalog, window, checkActive)
            BodyLayer.DEMANDS -> error("Ambition requirements use their canonical C3 scene, never journal load scores")
        }.also {checkActive()}
    }

    private fun isMobility(w: SelfWorld, exercise: String): Boolean = w.pack?.exercises?.firstOrNull { it.id == exercise }?.let { e ->
        e.type.lowercase().contains("mobil") || e.families.any { it.lowercase().contains("mobil") }
    } == true

    private fun regionScores(w: SelfWorld, catalog: ExerciseAnatomyCatalog, window: BodyWindow, mobilityOnly: Boolean, checkActive: () -> Unit): Pair<Map<String, Double>, Map<StructureId, Double>> {
        val regions = HashMap<String, Double>(); val muscles = HashMap<StructureId, Double>()
        // Cache only immutable anatomy contributions for this calculation. Keep each set's
        // additions in the original order: no multiplied scores or cross-world retained data.
        data class Contribution(val muscle: StructureId, val region: String?, val score: Double)
        val byExercise = HashMap<String, List<Contribution>>()
        w.sessions.forEach { session -> checkActive();session.actual.forEach set@ { r ->
            checkActive()
            if (!window.contains(w.day(r.at))) return@set
            val contributions = byExercise.getOrPut(r.exercise) {
                if (mobilityOnly != isMobility(w, r.exercise)) emptyList()
                else catalog[r.exercise]?.muscles?.map { (muscle, role) ->
                    Contribution(muscle, regionOf(catalog, muscle)?.value, weight(role))
                }.orEmpty()
            }
            contributions.forEach { c ->
                muscles[c.muscle] = (muscles[c.muscle] ?: 0.0) + c.score
                c.region?.let { regions[it] = (regions[it] ?: 0.0) + c.score }
            }
        } }
        return regions to muscles
    }

    private fun load(w: SelfWorld, catalog: ExerciseAnatomyCatalog, window: BodyWindow, compare: Boolean, mobilityOnly: Boolean, checkActive: () -> Unit): BodyLayerScene {
        val (regions, muscles) = regionScores(w, catalog, window, mobilityOnly, checkActive)
        val before = if (compare) window.previous()?.let { regionScores(w, catalog, it, mobilityOnly, checkActive).first } else null
        val top = muscles.values.maxOrNull() ?: 0.0
        val readings = (regions.keys + before?.keys.orEmpty()).distinct().map { id ->
            val v = regions[id] ?: 0.0; val b = before?.get(id)
            RegionReading(id, regionName(catalog, id), v, AskComposer.num(Math.round(v * 10) / 10.0),
                if (mobilityOnly) "séries de mobilité pondérées" else "séries pondérées", change(v, b, compare), b?.let { AskComposer.num(Math.round(it * 10) / 10.0) })
        }.sortedByDescending { it.value }
        val layer = if (mobilityOnly) BodyLayer.MOBILITY else BodyLayer.LOAD
        val empty = when {
            readings.isEmpty() && mobilityOnly -> "Aucun exercice de mobilité enregistré sur cette période. Cette couche montre la pratique de mobilité, pas les résultats des tests d'amplitude."
            readings.isEmpty() -> "Ton corps s'allumera après ta première séance."
            else -> null
        }
        val highlights = muscles.mapKeys { it.key.value }.mapValues { (_, v) -> (.55 * (v / top) + .45 * (v / 12.0).coerceAtMost(1.0)).coerceIn(.2, 1.0).toFloat() }
        val summary = if (readings.isEmpty()) empty!! else "${window.labelFr} : ${readings.count { it.value > 0 }} région${if (readings.count { it.value > 0 } > 1) "s" else ""} ${if (mobilityOnly) "travaillée(s) en mobilité" else "sollicitée(s)"}, la plus ${if (mobilityOnly) "travaillée" else "sollicitée"} : ${readings.first().nameFr.lowercase()}."
        return BodyLayerScene(layer, window, readings, highlights, empty, compare && window.previous() != null, summary)
    }

    private data class LoadStat(val exercise: String, val best: Double, val bestSet: SetResult)

    private fun bestLoads(w: SelfWorld, catalog: ExerciseAnatomyCatalog, window: BodyWindow, checkActive: () -> Unit): Map<String, List<LoadStat>> {
        val byRegion = HashMap<String, MutableList<LoadStat>>()
        sets(w, window, checkActive).map { checkActive();it.second }.filter { checkActive();it.load.kind != LoadKind.BODYWEIGHT && (it.load.kg ?: 0.0) > 0 }
            .groupBy { checkActive();it.exercise }.forEach { (ex, rows) ->
                checkActive()
                val best = rows.maxBy { checkActive();it.load.kg!! }
                val primary = catalog[ex]?.muscles?.filterValues { it == MuscleRole.PRIMARY }?.keys.orEmpty()
                primary.mapNotNull { regionOf(catalog, it)?.value }.distinct().forEach { r -> byRegion.getOrPut(r) { mutableListOf() } += LoadStat(ex, best.load.kg!!, best) }
            }
        return byRegion
    }

    private fun loads(w: SelfWorld, catalog: ExerciseAnatomyCatalog, window: BodyWindow, compare: Boolean, checkActive: () -> Unit): BodyLayerScene {
        val now = bestLoads(w, catalog, window, checkActive)
        val before = if (compare) window.previous()?.let { bestLoads(w, catalog, it, checkActive) } else null
        val readings = now.map { (id, stats) ->
            val ups = before?.get(id)?.let { prev -> stats.count { s -> prev.firstOrNull { it.exercise == s.exercise }?.let { s.best > it.best } == true } }
            val downs = before?.get(id)?.let { prev -> stats.count { s -> prev.firstOrNull { it.exercise == s.exercise }?.let { s.best < it.best } == true } }
            RegionReading(id, regionName(catalog, id), stats.size.toDouble(), "${stats.size}",
                "exercice${if (stats.size > 1) "s" else ""} chargé${if (stats.size > 1) "s" else ""}" + (ups?.let { u -> " · $u en hausse, ${downs ?: 0} en baisse" } ?: ""),
                when { before == null -> null; ups != null && ups > (downs ?: 0) -> Change.UP; downs != null && downs > (ups ?: 0) -> Change.DOWN; before[id] == null -> Change.NEW; else -> Change.SAME })
        }.sortedByDescending { it.value }
        val highlights = now.keys.flatMap { r -> musclesIn(catalog, r) }.associate { it.value to .7f }
        val empty = if (readings.isEmpty()) "Aucune charge déclarée sur cette période (séries au poids du corps ou sans charge). Rien n'est estimé à la place." else null
        return BodyLayerScene(BodyLayer.LOADS, window, readings, highlights, empty, compare && window.previous() != null,
            empty ?: "${window.labelFr} : charges déclarées sur ${readings.size} région${if (readings.size > 1) "s" else ""}.")
    }

    private fun painRegion(catalog: ExerciseAnatomyCatalog, p: Pain): String? =
        catalog.taxonomy.resolveStored(p.zone)?.let { id -> runCatching { catalog.taxonomy.broadRegionOf(id).value }.getOrNull() }

    private fun pain(w: SelfWorld, catalog: ExerciseAnatomyCatalog, window: BodyWindow, checkActive: () -> Unit): BodyLayerScene {
        val pains = w.pains.filter { p -> checkActive();window.contains(w.day(p.at)) || (p.status == "active" && (p.until == null || p.until!! > w.now)) }
        val unmapped = pains.filter { checkActive();painRegion(catalog, it) == null }
        val readings = pains.mapNotNull { p -> checkActive();painRegion(catalog, p)?.let { it to p } }.groupBy({ checkActive();it.first }, { it.second }).map { (id, list) ->
            checkActive()
            val active = list.filter { checkActive();it.status == "active" }
            RegionReading(id, regionName(catalog, id), list.maxOf { checkActive();(it.intensity ?: 0).toDouble() } + if (active.isNotEmpty()) 10 else 0,
                if (active.isNotEmpty()) "active" else "passée",
                list.joinToString(" · ") { p -> checkActive();listOfNotNull(p.intensity?.let { "$it/10" }, p.rules.map(AskComposer::ruleFr).joinToString(", ").ifEmpty { null },
                    "le ${DAY.format(w.day(p.at))}").joinToString(", ") })
        }.sortedByDescending { it.value }
        val highlights = readings.flatMap { r -> musclesIn(catalog, r.id).map { it.value to if (r.valueFr == "active") 1f else .35f } }.toMap()
        val empty = if (readings.isEmpty() && unmapped.isEmpty()) "Aucune douleur déclarée sur cette période." else null
        val note = unmapped.takeIf { it.isNotEmpty() }?.let { " ${it.size} douleur${if (it.size > 1) "s" else ""} sans zone reconnue n'apparai${if (it.size > 1) "ssent" else "t"} pas sur la figure." }.orEmpty()
        return BodyLayerScene(BodyLayer.PAIN, window, readings, highlights, empty, false,
            (empty ?: "${readings.size} région${if (readings.size > 1) "s" else ""} avec une douleur déclarée.") + note)
    }

    private fun change(now: Double, before: Double?, compare: Boolean): Change? = when {
        !compare -> null
        before == null || before == 0.0 -> if (now > 0) Change.NEW else null
        now == 0.0 -> Change.GONE
        now > before * 1.1 -> Change.UP
        now < before * .9 -> Change.DOWN
        else -> Change.SAME
    }

    /** Du muscle vers l'histoire : exercices, séances, charges, dernières expositions, restrictions, objectifs, prochaines séances. */
    fun story(w: SelfWorld, regionId: String): RegionStory? {
        val catalog = w.anatomy ?: return null
        val name = regionName(catalog, regionId)
        val muscles = musclesIn(catalog, regionId).toSet()
        fun hits(exercise: String) = catalog[exercise]?.muscles?.filterKeys { it in muscles }?.values?.minOrNull()
        val rows = w.sessions.flatMap { s -> s.actual.map { s to it } }.filter { hits(it.second.exercise) != null }
        val byExercise = rows.groupBy { it.second.exercise }
        val exercises = byExercise.map { (ex, list) ->
            val sorted = list.sortedBy { it.second.at }
            val last = sorted.last().second
            val loaded = sorted.filter { (it.second.load.kg ?: 0.0) > 0 && it.second.load.kind != LoadKind.BODYWEIGHT }
            val best = loaded.maxByOrNull { it.second.load.kg!! }?.second
            val bySession = loaded.groupBy { it.first.id }.values.map { v -> v.maxOf { it.second.load.kg!! } }
            val ch = if (bySession.size >= 2) bySession.last().let { l -> val p = bySession[bySession.size - 2]; if (l > p) Change.UP else if (l < p) Change.DOWN else Change.SAME } else null
            StoryExercise(ex, w.exerciseFr(ex), hits(ex)!!.labelFr.lowercase(), "${AskComposer.setFr(last)} le ${DAY.format(w.day(last.at))}",
                best?.let { "meilleure charge déclarée : ${AskComposer.num(it.load.kg!!)} kg" }, ch)
        }.sortedByDescending { e -> byExercise.getValue(e.id).maxOf { it.second.at } }
        val sessions = rows.groupBy { it.first.id }.map { (id, list) ->
            val s = list.first().first
            StorySession(id, w.day(s.started), s.plan.name, "${list.size} série${if (list.size > 1) "s" else ""} sur la région")
        }.sortedByDescending { it.day }
        val lastExposure = rows.maxByOrNull { it.second.at }?.second
        val exposure = lastExposure?.let {
            val days = java.time.temporal.ChronoUnit.DAYS.between(w.day(it.at), w.today)
            "Dernière exposition : " + (if (days == 0L) "aujourd'hui" else if (days == 1L) "hier" else "il y a $days jours") + " · ${sessions.size} séance${if (sessions.size > 1) "s" else ""} au total"
        } ?: "Jamais sollicitée dans le journal."
        val restrictions = w.pains.filter { painRegion(catalog, it) == regionId }.map { p ->
            "${if (p.status == "active") "Active" else "Passée"} · ${p.zone}" + (p.intensity?.let { " · $it/10" } ?: "") +
                p.rules.takeIf { it.isNotEmpty() }?.let { " · " + it.joinToString(", ", transform = AskComposer::ruleFr) }.orEmpty()
        }
        val goals = w.goals.filter { g -> g.status == GoalStatus.ACTIVE && g.exerciseTarget?.exercise?.let { hits(it) } != null }.map { it.id to it.name }
        val upcoming = w.future.filter { it.nature == Nature.PROPOSED || it.nature == Nature.PLANNED }.mapNotNull { e ->
            val plan: Plan? = (e.ref as? TimelineRef.ProposalRef)?.planId?.let { w.plans[it] }
            val touched = plan?.steps?.map { it.exercise }?.filter { hits(it) != null }?.distinct().orEmpty()
            if (touched.isEmpty()) null else StoryUpcoming(e.day, e.titleFr, plan?.id, touched.take(3).joinToString(", ") { w.exerciseFr(it) })
        }.take(4)
        val catalogEx = catalog.exercisesInvolving(muscles.firstOrNull() ?: StructureId(regionId), setOf(MuscleRole.PRIMARY))
            .map { it.first }.filter { it !in byExercise }.distinct().take(5).map { it to w.exerciseFr(it) }
        val unknown = buildList {
            add("La sollicitation est une estimation d'après tes séries, pas une mesure de fatigue ni de récupération.")
            if (exercises.none { it.bestFr != null }) add("Aucune charge déclarée sur cette région : sa progression de charge est inconnue.")
            add("La pratique de mobilité ne permet pas de connaître l'amplitude de cette région.")
            if (w.future.none { it.nature == Nature.PLANNED } && upcoming.isEmpty()) add("Aucune séance à venir connue ne la sollicite.")
        }
        // Cerveau de coaching : la récupération estimée de la région, seulement si le journal réalisé la porte.
        val recovery = RegionCoaching.state(w, regionId)?.let { " · " + RegionCoaching.lineFr(it) }.orEmpty()
        return RegionStory(regionId, name, exposure + recovery, exercises, catalogEx, sessions.take(8), restrictions, goals, upcoming, unknown)
    }
}
