package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.HumanDuration
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.editorial.EditorialEntry
import com.programmesport.experience.journal.ActivityOutcome
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

/**
 * Compose la scène d'Aujourd'hui à partir de ce que l'application sait. Pur et déterministe : mêmes
 * entrées, même scène (testable sans Android). L'écran ne calcule rien de plus.
 *
 * Hiérarchie : la phrase du jour ouvre la page comme une épigraphe ; l'objet principal est la
 * prochaine séance (ou le repos choisi, ou la première étape réelle) ; viennent ensuite le rythme
 * des derniers jours, les signaux réellement reçus, puis le cap et les univers.
 */
class TodayComposer(private val anatomy: ExerciseAnatomyCatalog? = null, private val pedagogy: GestureSource? = null) {

    fun compose(input: TodayInputs): TodayScene {
        val today = input.now.toLocalDate()
        val header = Header(
            dateFr = DAY.format(today).replaceFirstChar { it.uppercase(FR) },
            weekFr = "Semaine ${today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}",
            weekTitle = input.weekTitle?.let { line(it) },
        )
        val hero = hero(input)
        val todayPage = DayPage.Today("Aujourd'hui", input.daily?.let(::epigraph), hero, lines(input.activities.filter { it.date == today }))
        val past = (input.pastDays downTo 1).map { k -> pastPage(input, today.minusDays(k.toLong()), k) }
        val next = (input.trajectory as? Trajectory.Ready)?.sessions?.drop(1)?.take(4)?.mapIndexed { i, s -> teaser(s, i + 2) }
            // Repos choisi, ou séance ouverte : aucune autre séance n'est mise en avant (CV-SEANCE-9).
            ?.takeIf { it.isNotEmpty() && !input.declined && input.live == null }
            ?.let { DayPage.Next("Ensuite", it, "Ordre indicatif, sans date : il évolue avec ce que vous réalisez et votre récupération.") }
        val pages = past + todayPage + listOfNotNull(next)
        val rhythm = if ("week" in input.sections) rhythm(input.activities, today, "recent" in input.sections) else null
        val signals = signals(input)
        val gesture = (hero as? Hero.Session)?.let { gesture(input, today) }
        val scene = TodayScene(header, pages, past.size, rhythm, signals, gesture, cap(input, today), actions(input), "")
        return scene.copy(contentDescriptionFr = describe(scene, todayPage))
    }

    // ------------------------------------------------------------------ Objet principal

    private fun hero(input: TodayInputs): Hero = input.live?.let(::live) ?: when (val t = input.trajectory) {
        Trajectory.Computing -> Hero.Computing("Calcul des propositions…")
        is Trajectory.Failed -> Hero.Failure(t.messageFr, "Réessayer le calcul")
        is Trajectory.Ready -> {
            val first = t.sessions.firstOrNull()
            when {
                input.declined -> Hero.Rest(
                    "Repos choisi",
                    "La proposition du jour reste disponible : revenez-y quand vous voulez. Une activité déjà faite peut toujours être notée.",
                    first?.let { teaser(it, 1) },
                )
                first != null -> session(first, t.engineMessageFr, input)
                input.activities.isEmpty() -> Hero.Start(
                    "Votre historique est vide",
                    "La prise de repères construit des références actuelles. Les charges des anciens programmes ne sont jamais utilisées comme performances.",
                    "Faire un test guidé",
                )
                else -> Hero.Empty(t.engineMessageFr ?: "Aucune séance proposée pour l'instant.")
            }
        }
    }

    /**
     * Une séance ouverte passe avant tout le reste : pendant qu'elle dure, le moteur ne propose rien (« La séance en
     * cours est conservée. »), et le héros ne doit ni dire « Votre historique est vide », ni proposer un test (CV-SEANCE-9).
     */
    private fun live(note: LiveNote) = Hero.Live(
        overlineFr = if (note.leftOpen) "Séance restée ouverte" else "Séance en cours",
        nameFr = note.nameFr,
        nowFr = note.nowFr,
        detailFr = listOfNotNull(note.progressFr, note.startedFr).joinToString(" · ").ifEmpty { null },
        progress = note.progress?.coerceIn(0f, 1f),
    )

    private fun session(s: PlannedSession, engineMessage: String?, input: TodayInputs): Hero.Session {
        val p = s.plan
        return Hero.Session(
            planId = p.id,
            overlineFr = "Prochaine séance",
            nameFr = p.name,
            durationFr = HumanDuration.minutes(com.programmesport.experience.training.PlanDurations.minutes(s.plan).toLong()),
            intensityFr = s.intensityFr,
            priorityFr = "Priorité ${s.priorityFr}",
            goalsFr = s.goalsFr.joinToString().ifBlank { "Entretien général" },
            timeline = timeline(s, input.exerciseNames),
            focus = anatomy?.let { SessionFocus.of(p, it) },
            reasonsFr = p.reasons,
            engineMessageFr = engineMessage,
            withoutEquipment = input.withoutEquipment,
        )
    }

    private fun timeline(s: PlannedSession, names: Map<String, String>): SessionTimeline {
        val steps = s.plan.steps
        val total = steps.sumOf { it.sets.coerceAtLeast(1) }.coerceAtLeast(1)
        var acc = 0
        val segments = steps.mapIndexed { i, step ->
            val sets = step.sets.coerceAtLeast(1)
            val start = acc.toFloat() / total
            acc += sets
            SessionTimeline.Segment(i, step.id, step.exercise, names[step.exercise] ?: step.exercise, step.block, step.sets,
                start, acc.toFloat() / total, step.label())
        }
        // Blocs contigus (une séance peut revenir au gainage après le principal : deux plages).
        val blocks = mutableListOf<SessionTimeline.BlockSpan>()
        segments.forEach { seg ->
            val last = blocks.lastOrNull()
            if (last != null && last.block == seg.block) blocks[blocks.lastIndex] = last.copy(end = seg.end)
            else blocks += SessionTimeline.BlockSpan(seg.block, BLOCKS.getValue(seg.block), seg.start, seg.end)
        }
        return SessionTimeline(segments, blocks, total)
    }

    private fun teaser(s: PlannedSession, rank: Int) =
        SessionTeaser(s.plan.id, s.plan.name, HumanDuration.minutes(com.programmesport.experience.training.PlanDurations.minutes(s.plan).toLong()), s.intensityFr, rank)

    // ------------------------------------------------------------------ Jours passés

    private fun pastPage(input: TodayInputs, date: LocalDate, ago: Int): DayPage.Past {
        val acts = input.activities.filter { it.date == date }
        val title = when (ago) { 1 -> "Hier"; 2 -> "Avant-hier"; else -> SHORT_DAY.format(date).replaceFirstChar { it.uppercase(FR) } }
        val verified = acts.filter { !it.needsReview }.mapNotNull { it.seconds }
        val summary = when {
            acts.isEmpty() -> "Aucune activité enregistrée"
            else -> listOfNotNull(
                plural(acts.size, "activité", "activités"),
                verified.takeIf { it.isNotEmpty() }?.let { "${HumanDuration.seconds(it.sum())} vérifiées" },
                acts.count { it.needsReview }.takeIf { it > 0 }?.let { "$it à relire" },
            ).joinToString(" · ")
        }
        val phrase = input.pastPhrases[date]
        return DayPage.Past("day-$date", date, title, phrase?.let(::epigraph), lines(acts), summary,
            phraseRetired = phrase == null && date in input.retiredPhraseDays)
    }

    private fun lines(acts: List<DayActivity>) = acts.map { a ->
        // Fidélité du journal : une séance partielle le dit (ses séries comptent, elle non) ; une correction se dit.
        val state = if (a.outcome == ActivityOutcome.COMPLETED) null else a.outcome.labelFr
        val facts = when {
            a.needsReview -> "données à relire"
            a.seconds != null -> HumanDuration.seconds(a.seconds)
            else -> "durée non renseignée"
        }
        ActivityLine(a.id, a.sportFr, listOfNotNull(state, facts, ActivityOutcome.CORRECTED_FR.takeIf { a.corrected }).joinToString(" · "), a.needsReview)
    }

    // ------------------------------------------------------------------ Rythme

    private fun rhythm(activities: List<DayActivity>, today: LocalDate, recent: Boolean): Rhythm {
        val days = (WINDOW - 1 downTo 0).map { today.minusDays(it.toLong()) }
        val byDay = activities.groupBy { it.date }
        val verifiedByDay = days.associateWith { d -> byDay[d].orEmpty().filter { !it.needsReview }.mapNotNull { it.seconds }.sum() }
        val scale = maxOf(MIN_SCALE_S, verifiedByDay.values.maxOrNull() ?: 0L)
        val rows = days.map { d ->
            val acts = byDay[d].orEmpty()
            val verified = verifiedByDay.getValue(d)
            val unknown = acts.count { !it.needsReview && it.seconds == null }
            val review = acts.count { it.needsReview }
            val byFamily = acts.filter { !it.needsReview && it.seconds != null }.groupBy { SportFamily.of(it.sportKey) }
                .map { (f, list) -> f to list.sumOf { it.seconds!! } }.sortedBy { it.first.ordinal }
            RhythmDay(
                date = d, labelFr = SHORT_DAY.format(d), initialFr = INITIAL.format(d).take(1).uppercase(FR), isToday = d == today,
                count = acts.size, verifiedSeconds = verified, unknownDuration = unknown, toReview = review,
                height = (verified.toFloat() / scale).coerceIn(0f, 1f),
                segments = byFamily.map { (f, sec) -> RhythmSegment(f, sec, (sec.toFloat() / scale).coerceIn(0f, 1f)) },
                unknownFamilies = acts.filter { !it.needsReview && it.seconds == null }.map { SportFamily.of(it.sportKey) },
                detailFr = buildString {
                    append(LONG_DAY.format(d).replaceFirstChar { it.uppercase(FR) }).append(" : ")
                    if (acts.isEmpty()) append("aucune activité enregistrée")
                    else {
                        append(plural(acts.size, "activité", "activités"))
                        if (verified > 0) append(" · ").append(HumanDuration.seconds(verified)).append(" vérifiées")
                        if (unknown > 0) append(" · ").append(unknown).append(" sans durée")
                        if (review > 0) append(" · ").append(review).append(" à relire, exclues du volume")
                    }
                },
            )
        }
        val last7 = rows.takeLast(7)
        val active = last7.count { it.count > 0 }
        val verified7 = last7.sumOf { it.verifiedSeconds }
        val review7 = last7.sumOf { it.toReview }
        val headline = if (active == 0) "Chaque mouvement compte" else "${plural(active, "jour actif", "jours actifs")} sur les 7 derniers"
        val description = buildString {
            append("Rythme des 14 derniers jours. ")
            append(if (active == 0) "Aucune activité enregistrée sur les 7 derniers jours." else "$headline.")
            if (verified7 > 0) append(" ${HumanDuration.seconds(verified7)} de durée vérifiée sur 7 jours.")
            if (review7 > 0) append(" $review7 activités à relire, exclues du volume.")
            append(" Ce n'est pas un objectif.")
        }
        val previous = rows.take(7).count { it.count > 0 }
        val families = activities.filter { it.date in days.first()..today }.map { SportFamily.of(it.sportKey) }.distinct().sortedBy { it.ordinal }
        val last = if (!recent) null else activities.filter { it.date <= today }.maxByOrNull { it.date }?.let { a ->
            val detail = when { a.needsReview -> "données à relire"; a.seconds != null -> HumanDuration.seconds(a.seconds); else -> "durée non renseignée" }
            LastActivity(a.id, "${a.sportFr} · ${relative(a.date, today)} · $detail")
        }
        return Rhythm(rows, active, verified7.takeIf { it > 0 }?.let { HumanDuration.seconds(it) }, review7, scale, headline, description,
            previous, families, last)
    }

    // ------------------------------------------------------------------ Signaux

    private fun signals(input: TodayInputs): SignalsView = when (val s = input.signals) {
        SignalsInput.Loading -> SignalsView.Loading
        SignalsInput.Failed -> SignalsView.Failed("Réessayer la lecture de mes signaux")
        is SignalsInput.Ready -> if (s.signals.isEmpty()) SignalsView.Hidden else SignalsView.Ready(s.signals.map { sig ->
            val at = sig.at.atZone(input.now.zone)
            val day = at.toLocalDate()
            val today = input.now.toLocalDate()
            val time = TIME.format(at)
            val whenFr = when (day) { today -> "aujourd'hui $time"; today.minusDays(1) -> "hier $time"; else -> "${DATE_SHORT.format(day)} $time" }
            val age = Duration.between(sig.at, input.now.toInstant())
            val freshness = when { !age.isNegative && age <= Duration.ofHours(3) -> Freshness.FRESH; day == today -> Freshness.TODAY; else -> Freshness.OLDER }
            SignalCard(sig.key, sig.labelFr, sig.valueFr, whenFr, sig.sourceFr, freshness)
        }, secureWindow = true)
    }

    // ------------------------------------------------------------------ Cap, univers, actions

    /**
     * Geste du jour : parmi les exercices principaux (puis de gainage) de la prochaine séance qui ont
     * une fiche, un par jour, et un repère de sa fiche qui change aussi d'un jour à l'autre.
     * CV-GUIDES-8 : on choisit d'abord parmi les exercices à guide, puis à démonstration rédigée, puis à ancienne
     * planche, puis le reste ; la rotation du jour se fait dans le premier groupe non vide.
     */
    private fun gesture(input: TodayInputs, today: LocalDate): GestureFocus? {
        val source = pedagogy ?: return null
        val plan = (input.trajectory as? Trajectory.Ready)?.sessions?.firstOrNull()?.plan ?: return null
        val steps = (plan.steps.filter { it.block == Block.MAIN } + plan.steps.filter { it.block == Block.CORE }).distinctBy { it.exercise }
        val all = steps.mapNotNull { st -> source.facts(st.exercise)?.takeIf { it.keyPointsFr.isNotEmpty() }?.let { st to it } }
        if (all.isEmpty()) return null
        val best = all.minOf { it.second.figure.ordinal }
        val candidates = all.filter { it.second.figure.ordinal == best }
        val day = today.dayOfYear
        val (step, facts) = candidates[day % candidates.size]
        val error = facts.errors.takeIf { it.isNotEmpty() }?.let { it[(day / candidates.size) % it.size] }
        return GestureFocus(step.exercise, input.exerciseNames[step.exercise] ?: step.exercise,
            facts.keyPointsFr[(day / candidates.size) % facts.keyPointsFr.size], error?.first, error?.second, facts.tierFr,
            "Au programme de votre prochaine séance : ${step.label()}", illustrated = facts.figure != GestureFigure.NONE)
    }

    private fun cap(input: TodayInputs, today: LocalDate): Cap? {
        if ("trajectory" !in input.sections) return null
        val goals = input.goals.ifEmpty { input.activeGoalsFr.mapIndexed { i, n -> TodayGoal("goal-$i", n) } }
        if (goals.isEmpty()) return Cap(emptyList(), "Aucun objectif suivi : construisez une trajectoire adaptée à votre point de départ.", null)
        val sorted = goals.sortedWith(compareBy<TodayGoal> { it.deadline == null }.thenBy { it.deadline })
        val lines = sorted.take(3).map { g ->
            val days = g.deadline?.let { java.time.temporal.ChronoUnit.DAYS.between(today, it) }
            GoalLine(g.id, g.nameFr, when {
                days == null -> "sans échéance"
                days > 1 -> "échéance dans ${days} jours"
                days == 1L -> "échéance demain"
                days == 0L -> "échéance aujourd'hui"
                else -> "échéance passée de ${-days} jour${if (days < -1) "s" else ""}"
            }, days != null && days <= 14)
        }
        return Cap(lines, null, (goals.size - lines.size).takeIf { it > 0 }?.let { "et ${plural(it, "autre objectif", "autres objectifs")}" })
    }

    /**
     * Réglages d'aujourd'hui (CV-SEANCE-10 : un nom par action). Pendant une séance ouverte, aucun : « Reprendre la
     * séance » reste seule (CV-SEANCE-9) ; ils reviennent quand elle est terminée.
     */
    private fun actions(input: TodayInputs) = if (input.live != null) emptyList() else listOf(
        QuickAction(QuickAction.Id.OTHER_SPORT, DayActions.NOTE_ACTIVITY_FR),
        QuickAction(QuickAction.Id.PAIN, "Signaler une douleur ou une restriction"),
        QuickAction(QuickAction.Id.EQUIPMENT, if (input.withoutEquipment) "Rétablir mon matériel" else "Sans matériel aujourd'hui", input.withoutEquipment),
        QuickAction(QuickAction.Id.REST, if (input.declined) DayActions.REST_UNDO_FR else DayActions.REST_FR, input.declined),
        QuickAction(QuickAction.Id.ASK_WHY, "Comprendre ma prochaine séance"),
        QuickAction(QuickAction.Id.PERSONALIZE, "Personnaliser Aujourd'hui"),
    )

    // ------------------------------------------------------------------ Texte

    private fun describe(scene: TodayScene, today: DayPage.Today): String = buildString {
        append("Aujourd'hui, ").append(scene.header.dateFr).append(". ")
        scene.header.weekTitle?.let { append(scene.header.weekFr).append(" : ").append(it.textFr).append(". ") }
        when (val h = today.hero) {
            is Hero.Session -> append("${h.overlineFr} : ${h.nameFr}, ${h.durationFr}, intensité ${h.intensityFr}. ")
            is Hero.Live -> append("${h.overlineFr} : ${h.nameFr}, ${h.nowFr}. ")
            is Hero.Rest -> append("${h.titleFr}. ")
            is Hero.Start -> append("${h.titleFr}. ")
            is Hero.Empty -> append("${h.messageFr} ")
            is Hero.Computing -> append("${h.messageFr} ")
            is Hero.Failure -> append("${h.messageFr} ")
        }
        today.epigraph?.let { append("Phrase du jour : « ${it.line.textFr} » — ${it.line.attributionFr}.") }
    }.trim()

    companion object {
        const val WINDOW = 14
        const val MIN_SCALE_S = 45L * 60
        private val FR = Locale.FRENCH
        private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", FR)
        private val LONG_DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", FR)
        private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d", FR)
        private val INITIAL = DateTimeFormatter.ofPattern("EEEEE", FR)
        private val DATE_SHORT = DateTimeFormatter.ofPattern("d MMM", FR)
        private val TIME = DateTimeFormatter.ofPattern("HH:mm", FR)
        private val BLOCKS = mapOf(
            Block.WARMUP to "Échauffement", Block.MAIN to "Principal", Block.CORE to "Gainage",
            Block.MOBILITY to "Mobilité", Block.COOLDOWN to "Retour au calme",
        )

        fun line(e: EditorialEntry) = Line(e.id, e.textFr, e.attributionFr)

        fun epigraph(e: EditorialEntry) = Epigraph(line(e), when {
            e.textFr.length <= 70 -> EpigraphSize.LARGE
            e.textFr.length <= 160 -> EpigraphSize.MEDIUM
            else -> EpigraphSize.SMALL
        }, e.kind.labelFr)

        private fun plural(n: Int, one: String, many: String) = "$n ${if (n > 1) many else one}"

        private fun relative(d: LocalDate, today: LocalDate) = when (d) {
            today -> "aujourd'hui"
            today.minusDays(1) -> "hier"
            else -> DATE_SHORT.format(d)
        }
    }
}
