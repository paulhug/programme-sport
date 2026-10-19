package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.HumanDuration
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Pack
import com.programmesport.Plan
import com.programmesport.Step
import com.programmesport.anatomy.AnatomyLayerMode
import com.programmesport.anatomy.AnatomyAtlas2027
import com.programmesport.anatomy.AnatomyDetail
import com.programmesport.anatomy.AnatomyRenderer2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.BodyView
import com.programmesport.editorial.DailySelector
import com.programmesport.editorial.EditorialCorpus
import com.programmesport.editorial.InMemoryEditorialStore
import com.programmesport.editorial.QuoteSheet
import com.programmesport.editorial.WeekTitleSelector
import kotlinx.serialization.json.Json
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Prototype vivant d'Aujourd'hui 2027 : scènes produites par le vrai [TodayComposer] sur des
 * **données de démonstration** (affichées comme telles), injectées dans une page HTML autonome.
 * `tools/v2/today2027/build_today.sh` → `build/today2027/today-2027.html`.
 */
fun main(args: Array<String>) {
    val template = File(args.getOrNull(0) ?: "tools/v2/today2027/today-template.html").readText()
    val out = File(args.getOrNull(1) ?: "build/today2027").apply { mkdirs() }
    val pack = Json { ignoreUnknownKeys = true }.decodeFromString(Pack.serializer(),
        requireNotNull(TodayComposer::class.java.getResourceAsStream("/base-fr.json")).use { it.readBytes().toString(Charsets.UTF_8) })
    val names = pack.exercises.associate { it.id to it.fr }
    val anatomy = AnatomyV2.default
    val composer = TodayComposer(anatomy.exercises)
    val zone = ZoneId.of("Europe/Paris")
    val now = ZonedDateTime.of(2027, 1, 14, 7, 42, 0, 0, zone)
    val today = now.toLocalDate()

    // Bibliothèque éditoriale réelle : trois semaines d'historique simulées, puis le jour courant.
    val corpus = EditorialCorpus.default
    val store = InMemoryEditorialStore()
    val daily = DailySelector(corpus, salt = 7)
    val weeks = WeekTitleSelector(corpus, 7)
    (21 downTo 1).forEach { daily.show(today.minusDays(it.toLong()), store); weeks.show(today.minusDays(it.toLong()), store) }
    val phrase = daily.show(today, store)
    val weekTitle = weeks.show(today, store)
    val past = store.history().filter { it.slot.name == "DAILY" }.associate { java.time.LocalDate.parse(it.day) to corpus[it.entryId]!! }

    fun step(id: String, ex: String, block: Block, sets: Int, reps: Int? = null, seconds: Int? = null, rest: Int = 90, load: Load = Load(LoadKind.BODYWEIGHT)) =
        Step(id, ex, block, sets, reps = reps, seconds = seconds, load = load, rest = rest, instruction = "", purpose = "")
    val upper = Plan("demo-upper", "Haut du corps — tirer et pousser", "strength", listOf(
        step("w1", "scap_pushup", Block.WARMUP, 2, reps = 10, rest = 30),
        step("w2", "thoracic", Block.WARMUP, 1, seconds = 60, rest = 0),
        step("m1", "bench", Block.MAIN, 4, reps = 6, rest = 150, load = Load(LoadKind.BAR_TOTAL, 62.5)),
        step("m2", "pullup", Block.MAIN, 4, reps = 5, rest = 150),
        step("m3", "low_row", Block.MAIN, 3, reps = 10, rest = 90, load = Load(LoadKind.MACHINE, 45.0)),
        step("c1", "side_plank", Block.CORE, 2, seconds = 30, rest = 45),
        step("c2", "dead_bug", Block.CORE, 2, reps = 8, rest = 45),
        step("r1", "breathing", Block.COOLDOWN, 1, seconds = 90, rest = 0),
    ), reasons = listOf(
        "Dernière séance du haut du corps il y a 4 jours : la récupération est suffisante.",
        "Vos jambes ont travaillé hier (course longue) : la séance les épargne.",
        "Objectif « Traction stricte » : 4 séries de tractions au programme.",
    ))
    val legs = Plan("demo-legs", "Jambes et charnière", "strength", listOf(
        step("l1", "squat", Block.MAIN, 4, reps = 8, rest = 120, load = Load(LoadKind.BAR_TOTAL, 70.0)), step("l2", "hip_hinge", Block.MAIN, 3, reps = 10), step("l3", "split_squat", Block.MAIN, 3, reps = 8)))
    val run = Plan("demo-run", "Footing facile", "running", listOf(step("f1", "run", Block.MAIN, 1, seconds = 2400)))
    val mobility = Plan("demo-mob", "Mobilité hanches et dos", "mobility", listOf(step("h1", "hip90", Block.MOBILITY, 2, seconds = 60), step("h2", "ankle", Block.MOBILITY, 2, reps = 10)))
    val sessions = listOf(
        PlannedSession(upper, 55, "modérée", "haute", listOf("Traction stricte", "Force générale")),
        PlannedSession(legs, 45, "soutenue", "normale", listOf("Force générale")),
        PlannedSession(run, 40, "légère", "normale", listOf("10 km en moins d'une heure")),
        PlannedSession(mobility, 20, "légère", "basse", emptyList()),
    )
    val activities = listOf(
        DayActivity("d1", today.minusDays(1), "Course à pied", 4680),
        DayActivity("d2", today.minusDays(3), "Renforcement", 3300),
        DayActivity("d3", today.minusDays(4), "Vélo", null),
        DayActivity("d4", today.minusDays(5), "Course à pied", 2520),
        DayActivity("d5", today.minusDays(6), "Natation", 1800, needsReview = true),
        DayActivity("d6", today.minusDays(8), "Renforcement", 3000),
        DayActivity("d7", today.minusDays(9), "Course à pied", 3900),
        DayActivity("d8", today.minusDays(11), "Marche", 5400),
        DayActivity("d9", today.minusDays(12), "Renforcement", 2700),
    )
    val signals = listOf(
        ObservedSignal("resting_hr", "FC au repos", "51 bpm", now.minusMinutes(70).toInstant(), "Samsung Health"),
        ObservedSignal("sleep", "Sommeil", "7 h 05 min", now.minusHours(1).toInstant(), "Samsung Health"),
        ObservedSignal("steps", "Pas · hier", "11 204", now.minusHours(9).toInstant(), "Samsung Health"),
    )
    val base = TodayInputs(now, Trajectory.Ready(sessions, "Séance proposée d'après vos dernières séances et votre récupération."),
        activities = activities, signals = SignalsInput.Ready(signals), daily = phrase, weekTitle = weekTitle, pastPhrases = past,
        activeGoalsFr = listOf("Traction stricte", "10 km en moins d'une heure"), exerciseNames = names, pastDays = 2)
    val states = linkedMapOf(
        "session" to base,
        "rest" to base.copy(declined = true),
        "start" to base.copy(trajectory = Trajectory.Ready(emptyList()), activities = emptyList(), signals = SignalsInput.Ready(emptyList()), pastPhrases = emptyMap(), activeGoalsFr = emptyList()),
        "computing" to base.copy(trajectory = Trajectory.Computing, signals = SignalsInput.Loading),
    )

    val renderer = AnatomyRenderer2027(anatomy.taxonomy, AnatomyAtlas2027.load(anatomy.taxonomy))
    val sb = StringBuilder("{")
    states.entries.forEachIndexed { i, (key, input) ->
        if (i > 0) sb.append(',')
        val scene = composer.compose(input)
        sb.append(Js.str(key)).append(':').append(Js.scene(scene))
    }
    sb.append("}")
    // Carte musculaire de la séance (vue de face et de dos, deux thèmes), rendue par l'atlas 2027.
    val focus = ((composer.compose(base).pages.first { it is DayPage.Today } as DayPage.Today).hero as Hero.Session).focus!!
    val maps = StringBuilder("{")
    AnatomyTheme.entries.forEachIndexed { i, theme ->
        if (i > 0) maps.append(',')
        val scenes = listOf(BodyView.ANTERIOR, BodyView.POSTERIOR).map { renderer.render(it, AnatomyLayerMode.MUSCLES, theme, focus.highlights, AnatomyDetail.LIGHT) }
        val svg = AnatomySvg2027.group(scenes, listOf(0f to 0f, 420f to 0f), 300, 360, focus.descriptionFr, withBackground = false)
        maps.append(Js.str(theme.name.lowercase())).append(':').append(Js.str(svg))
    }
    maps.append("}")
    // Fiches des phrases visibles (original, source, contexte) : ce que montrerait le toucher.
    val sheets = (past.values + phrase + weekTitle).distinctBy { it.id }.joinToString(",", "{", "}") { e ->
        val s = QuoteSheet.of(e, store)
        Js.str(e.id) + ":" + Js.obj(
            "text" to Js.str(e.textFr), "original" to Js.str(e.original), "attribution" to Js.str(e.attributionFr),
            "kind" to Js.str(s.kindFr), "reliability" to Js.str(s.reliabilityFr), "usage" to Js.str(s.usageFr),
            "source" to Js.str(e.source), "context" to Js.str(e.contextFr), "translation" to Js.str(s.translationFr),
            "share" to Js.str(s.shareText), "shownOn" to s.shownOn.joinToString(",", "[", "]") { Js.str(it) },
        )
    }
    val motion = Js.obj(
        "entrance" to TodayMotion.entrance(false).joinToString(",", "[", "]") { Js.obj("el" to Js.str(it.element.name), "delay" to "${it.delayMs}", "dur" to "${it.durationMs}", "rise" to "${it.riseDp}") },
        "heroOpenMs" to "${TodayMotion.heroOpenMs(false)}", "sheetMs" to "${TodayMotion.sheetMs(false)}",
        "pressScale" to "${TodayMotion.pressScale(false)}", "longPressMs" to "${TodayMotion.LONG_PRESS_MS}",
    )
    val html = template.replace("/*SCENES*/{}", sb.toString()).replace("/*MAPS*/{}", maps.toString())
        .replace("/*SHEETS*/{}", sheets).replace("/*MOTION*/{}", motion)
    File(out, "today-2027.html").writeText(html)
    println("today-2027.html : ${html.length / 1024} Ko, ${states.size} états, phrase « ${phrase.textFr} », titre « ${weekTitle.textFr} »")
}

/** JSON minimal pour la scène (les types de la scène ne sont pas sérialisables : ils ne sortent pas du module). */
private object Js {
    fun str(s: String?): String = if (s == null) "null" else buildString {
        append('"')
        s.forEach { c -> when (c) { '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> {}; '<' -> append("\\u003c"); else -> append(c) } }
        append('"')
    }
    fun obj(vararg kv: Pair<String, String>) = kv.joinToString(",", "{", "}") { (k, v) -> str(k) + ":" + v }
    fun arr(items: List<String>) = items.joinToString(",", "[", "]")
    fun f(v: Float) = "%.4f".format(java.util.Locale.ROOT, v)

    fun line(l: Line?) = l?.let { obj("id" to str(it.entryId), "text" to str(it.textFr), "attribution" to str(it.attributionFr)) } ?: "null"
    fun epigraph(e: Epigraph?) = e?.let { obj("line" to line(it.line), "size" to str(it.size.name), "kind" to str(it.kindFr)) } ?: "null"
    fun activity(a: ActivityLine) = obj("id" to str(a.id), "sport" to str(a.sportFr), "detail" to str(a.detailFr), "review" to "${a.needsReview}")
    fun teaser(t: SessionTeaser) = obj("planId" to str(t.planId), "name" to str(t.nameFr), "duration" to str(t.durationFr), "intensity" to str(t.intensityFr), "rank" to "${t.rank}")

    fun hero(h: Hero): String = when (h) {
        is Hero.Session -> obj("type" to str("session"), "planId" to str(h.planId), "overline" to str(h.overlineFr), "name" to str(h.nameFr),
            "duration" to str(h.durationFr), "intensity" to str(h.intensityFr), "priority" to str(h.priorityFr), "goals" to str(h.goalsFr),
            "segments" to arr(h.timeline.segments.map { s -> obj("name" to str(s.nameFr), "block" to str(s.block.name), "sets" to "${s.sets}",
                "start" to f(s.start), "end" to f(s.end), "prescription" to str(s.prescriptionFr)) }),
            "blocks" to arr(h.timeline.blocks.map { b -> obj("block" to str(b.block.name), "label" to str(b.labelFr), "start" to f(b.start), "end" to f(b.end)) }),
            "totalSets" to "${h.timeline.totalSets}",
            "focus" to (h.focus?.let { obj("primary" to arr(it.primaryFr.map(::str)), "secondary" to arr(it.secondaryFr.map(::str)),
                "coverage" to "${it.coverage}", "total" to "${it.total}", "description" to str(it.descriptionFr)) } ?: "null"),
            "reasons" to arr(h.reasonsFr.map(::str)), "engine" to str(h.engineMessageFr), "withoutEquipment" to "${h.withoutEquipment}")
        is Hero.Live -> obj("type" to str("live"), "overline" to str(h.overlineFr), "name" to str(h.nameFr), "now" to str(h.nowFr),
            "detail" to str(h.detailFr), "resume" to str(h.resumeFr))
        is Hero.Rest -> obj("type" to str("rest"), "title" to str(h.titleFr), "body" to str(h.bodyFr), "next" to (h.next?.let(::teaser) ?: "null"))
        is Hero.Start -> obj("type" to str("start"), "title" to str(h.titleFr), "body" to str(h.bodyFr), "action" to str(h.actionFr))
        is Hero.Empty -> obj("type" to str("empty"), "message" to str(h.messageFr))
        is Hero.Computing -> obj("type" to str("computing"), "message" to str(h.messageFr))
        is Hero.Failure -> obj("type" to str("failure"), "message" to str(h.messageFr), "retry" to str(h.retryFr))
    }

    fun page(p: DayPage): String = when (p) {
        is DayPage.Past -> obj("type" to str("past"), "key" to str(p.key), "title" to str(p.titleFr), "epigraph" to epigraph(p.epigraph),
            "activities" to arr(p.activities.map(::activity)), "summary" to str(p.summaryFr))
        is DayPage.Today -> obj("type" to str("today"), "key" to str(p.key), "title" to str(p.titleFr), "epigraph" to epigraph(p.epigraph),
            "hero" to hero(p.hero), "done" to arr(p.doneToday.map(::activity)))
        is DayPage.Next -> obj("type" to str("next"), "key" to str(p.key), "title" to str(p.titleFr), "epigraph" to "null",
            "sessions" to arr(p.sessions.map(::teaser)), "note" to str(p.noteFr))
    }

    fun scene(s: TodayScene): String = obj(
        "header" to obj("date" to str(s.header.dateFr), "week" to str(s.header.weekFr), "weekTitle" to line(s.header.weekTitle)),
        "pages" to arr(s.pages.map(::page)), "todayPage" to "${s.todayPage}",
        "rhythm" to (s.rhythm?.let { r -> obj("headline" to str(r.headlineFr), "scale" to str(HumanDuration.seconds(r.scaleSeconds)), "verified7" to str(r.verified7Fr), "toReview7" to "${r.toReview7}",
            "description" to str(r.descriptionFr), "days" to arr(r.days.map { d -> obj("label" to str(d.labelFr), "initial" to str(d.initialFr),
                "today" to "${d.isToday}", "count" to "${d.count}", "unknown" to "${d.unknownDuration}", "review" to "${d.toReview}",
                "height" to f(d.height), "detail" to str(d.detailFr)) })) } ?: "null"),
        "signals" to when (val v = s.signals) {
            SignalsView.Hidden -> obj("state" to str("hidden"))
            SignalsView.Loading -> obj("state" to str("loading"))
            is SignalsView.Failed -> obj("state" to str("failed"), "retry" to str(v.retryFr))
            is SignalsView.Ready -> obj("state" to str("ready"), "secure" to "${v.secureWindow}", "cards" to arr(v.cards.map { c ->
                obj("key" to str(c.key), "label" to str(c.labelFr), "value" to str(c.valueFr), "when" to str(c.whenFr), "source" to str(c.sourceFr), "fresh" to str(c.freshness.name)) }))
        },
        "cap" to arr(s.cap?.goals.orEmpty().map { g -> obj("id" to str(g.id), "name" to str(g.nameFr), "deadline" to str(g.deadlineFr), "soon" to "${g.soon}") }),
        "actions" to arr(s.actions.map { a -> obj("id" to str(a.id.name), "label" to str(a.labelFr), "active" to "${a.active}") }),
        "description" to str(s.contentDescriptionFr),
    )
}
