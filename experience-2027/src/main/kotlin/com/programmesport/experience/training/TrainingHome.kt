package com.programmesport.experience.training

import com.programmesport.Exercise
import com.programmesport.HumanDuration
import com.programmesport.Session
import com.programmesport.Stage
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.today.PlannedSession
import com.programmesport.experience.today.Trajectory
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Accueil Entraînement 2027 : d'abord ce qui se passe (une séance en cours se reprend), puis ce qui
 * vient (la prochaine séance, entière, et la suite indicative), puis ce qui a été fait (dernières
 * séances guidées, ouvertes sur leur bilan). L'ordre de la trajectoire est **indicatif, pas une
 * date** : aucune séance n'est « en retard », aucune n'est à rattraper.
 */
data class TrainingHomeInputs(
    val trajectory: Trajectory,
    val live: Session?,
    /** Séances guidées du journal (toutes) ; seules les terminées ou arrêtées comptent comme faites. */
    val sessions: List<Session>,
    val exercises: Map<String, Exercise>,
    val now: Instant,
    val zone: ZoneId,
)

data class LiveTeaser(val sessionId: String, val nameFr: String, val momentFr: String, val progressFr: String, val fraction: Float)

sealed interface TrainingHero {
    data class Next(
        val planId: String,
        val nameFr: String,
        val metaFr: String,
        val goalsFr: String?,
        val blocks: List<PreviewBlock>,
        val issuesFr: List<String>,
        val reasonsFr: List<String>,
    ) : TrainingHero
    data class Computing(val messageFr: String) : TrainingHero
    data class Failed(val messageFr: String) : TrainingHero
    /** Aucune séance proposable : on dit pourquoi et ce qui la ferait apparaître. */
    data class Empty(val messageFr: String, val actionFr: String) : TrainingHero
}

data class TrajectoryItem(val rank: Int, val planId: String, val nameFr: String, val metaFr: String,
    /** La justification du Coach, mot pour mot : une proposition garde son identité ET sa raison. */
    val whyFr: List<String> = emptyList())

data class RecentItem(
    val sessionId: String,
    val dayFr: String,
    val nameFr: String,
    val outcomeFr: String,
    val setsFr: String,
    val complete: Boolean,
    val outcome: ActivityOutcome,
)

data class TrainingHomeScene(
    val live: LiveTeaser?,
    val hero: TrainingHero,
    val trajectory: List<TrajectoryItem>,
    val trajectoryNoteFr: String?,
    val recent: List<RecentItem>,
    val weekFr: String,
)

object TrainingHome {
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)

    fun scene(input: TrainingHomeInputs): TrainingHomeScene {
        val today = input.now.atZone(input.zone).toLocalDate()
        val live = input.live?.takeIf { it.finished == null }?.let { s ->
            val planned = s.plan.steps.filter { it.id !in s.retired }.sumOf { it.sets } + s.actual.count { it.step in s.retired }
            LiveTeaser(s.id, s.plan.name, momentFr(s), "Séries ${s.actual.size}/$planned",
                if (planned == 0) 0f else (s.actual.size.toFloat() / planned).coerceIn(0f, 1f))
        }
        val hero: TrainingHero
        val items: List<TrajectoryItem>
        when (val t = input.trajectory) {
            Trajectory.Computing -> { hero = TrainingHero.Computing("Calcul de ta prochaine séance…"); items = emptyList() }
            is Trajectory.Failed -> { hero = TrainingHero.Failed(t.messageFr); items = emptyList() }
            is Trajectory.Ready -> {
                val first = t.sessions.firstOrNull()
                hero = first?.let { next(it, input.exercises) }
                    ?: TrainingHero.Empty("Choisis un objectif ou prends des repères : tes premières séances en découlent.", "Choisir mes objectifs")
                // Chantier F — la semaine vivante : chaque proposition garde son identité ET sa
                // justification, et la semaine ne crée aucune dette (SportWeek2027).
                val week = SportWeek2027.scene(SportWeekInputs(t, null, input.sessions, input.now, input.zone))
                items = t.sessions.drop(1).take(4).mapIndexed { i, p ->
                    TrajectoryItem(i + 2, p.plan.id, p.plan.name, meta(p) + stabilityFr(p),
                        week.proposals.firstOrNull { it.planId == p.plan.id }?.whyFr.orEmpty())
                }
            }
        }
        val done = input.sessions.filter { it.finished != null }.sortedByDescending { it.started }
        val recent = done.take(3).map { s ->
            val day = Instant.ofEpochMilli(s.started).atZone(input.zone).toLocalDate()
            val planned = s.plan.steps.filter { it.id !in s.retired }.sumOf { it.sets } + s.actual.count { it.step in s.retired }
            val outcome = outcome(s)
            RecentItem(s.id,
                when (day) { today -> "Aujourd'hui"; today.minusDays(1) -> "Hier"; else -> DAY.format(day).replaceFirstChar { it.uppercase() } },
                s.plan.name, outcome.titleFr,
                if (s.actual.isEmpty()) "aucune série faite sur $planned" else "${s.actual.size} série${if (s.actual.size > 1) "s" else ""} faite${if (s.actual.size > 1) "s" else ""} sur $planned",
                outcome.countsAsSession, outcome)
        }
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val thisWeek = done.filter { val day = Instant.ofEpochMilli(it.started).atZone(input.zone).toLocalDate()
            !day.isBefore(monday) && !day.isAfter(today) }.map(::outcome)
        // Chantier F — la note de la semaine : l'ordre n'est pas un calendrier, et rien n'est à rattraper.
        val noDebt = SportWeek2027.scene(SportWeekInputs(input.trajectory, null, input.sessions, input.now, input.zone)).noDebtFr
        return TrainingHomeScene(live, hero, items,
            if (items.isNotEmpty()) listOfNotNull(
                "L'ordre évolue avec le réalisé et la récupération ; ce n'est pas un calendrier.",
                noDebt,
            ).joinToString(" ") else null,
            recent,
            ActivityOutcome.countFr(thisWeek, "cette semaine", "séance guidée", "séances guidées"))
    }

    /** Ce que le moteur dit du créneau : une suite probable ou une piste, jamais un rendez-vous (rien si non fourni). */
    private fun stabilityFr(p: PlannedSession) = when (p.stability) {
        com.programmesport.experience.engines.SlotStability.PROBABLE -> " · probable"
        com.programmesport.experience.engines.SlotStability.FORECAST -> " · piste, pas un rendez-vous"
        com.programmesport.experience.engines.SlotStability.READY, null -> ""
    }

    /** Même durée que l'aperçu et la partition de la séance (`PlanDurations`), pas une seconde estimation. */
    private fun meta(p: PlannedSession) = "≈ ${HumanDuration.minutes(PlanDurations.minutes(p.plan).toLong())} · ${p.intensityFr.lowercase(Locale.FRANCE)}"

    private fun next(p: PlannedSession, exercises: Map<String, Exercise>): TrainingHero.Next {
        val preview = PlanPreviews.of(p.plan, exercises)
        return TrainingHero.Next(p.plan.id, p.plan.name, meta(p) + " · ${preview.stepsFr}",
            p.goalsFr.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { "Sert : $it" }, preview.blocks, preview.issuesFr, p.plan.reasons)
    }

    /** Séance guidée close : réalisée, partiellement réalisée, ou abandonnée. */
    fun outcome(s: Session): ActivityOutcome = ActivityOutcome.ofGuidedSession(s.stage == Stage.COMPLETE, s.actual.size)

    fun momentFr(s: Session): String = when (s.stage) {
        Stage.WARMUP -> "échauffement"; Stage.WORK -> "série en cours"; Stage.REST -> "en repos"
        Stage.TRANSITION -> "entre deux étapes"; Stage.PAUSED -> "en pause"; Stage.COOLDOWN -> "retour au calme"
        Stage.COMPLETE -> "terminée"; Stage.ABORTED -> "arrêtée"
    }
}
