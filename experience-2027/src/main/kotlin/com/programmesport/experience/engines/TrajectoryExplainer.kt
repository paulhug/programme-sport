package com.programmesport.experience.engines

import com.programmesport.CoachTrajectory
import com.programmesport.GoalDates
import com.programmesport.ProgrammingPriority
import com.programmesport.RunningProgramReport
import com.programmesport.TrajectorySession
import com.programmesport.Versions
import java.time.ZoneId

/** L'en-tête d'une séance de la trajectoire : chaque information à sa place, jamais fusionnée avec une autre. */
data class SessionHeader(
    /** « Priorité haute » : la programmation, pas l'effort. */
    val priorityFr: String?,
    /** « Effort modéré » : l'effort, pas la priorité. */
    val intensityFr: String?,
    /** « Prochaine : à vérifier avant de commencer. » ; jamais un rendez-vous. */
    val stabilityFr: String?,
    /** Une séance de repères ne se présente pas comme une réussite. */
    val calibrationFr: String?,
    /** « Pour « 10 km » · échéance dans 9 jours · phase spécifique » */
    val goalsFr: List<String>,
    val minutesFr: String?,
)

data class SessionCard(val planId: String, val header: SessionHeader, val decision: DecisionScene)

/** Ce que l'hôte ouvre pour lever une attente ; l'Experience ne navigue pas elle-même. */
enum class PendingAction { CHOOSE_GOAL, EDIT_GOAL, SET_EASY_PACE, OPEN_SESSION, OPEN_PREFERENCES, PLAN_TEST }

/** Un objectif en attente, dit comme une étape à franchir, jamais comme une erreur. */
data class PendingGoal(val goalId: String?, val titleFr: String, val stepsFr: List<String>, val action: PendingAction?, val actionFr: String?)

data class TrajectoryScene(
    val sessions: List<SessionCard>,
    val pending: List<PendingGoal>,
    val recoveryFr: List<String>,
    /** Les signalements encore en texte : « Le moteur indique : « … » », la seule citation du moteur (ENGINES §2.5). */
    val engineNotesFr: List<String>,
    val staleFr: String?,
    /** Rien de proposable et rien en attente : dit sans dramatiser. */
    val emptyFr: String?,
)

/**
 * Écrit une [TrajectoryDecision] en français ; mêmes règles que [DecisionExplainer]. L'acteur des phrases est « le Coach »
 * (CV-COMMUN-3) ; le moteur n'apparaît que dans la citation [engineSaysFr] d'une phrase qu'il dit et que l'Experience ne
 * reconnaît pas, et au diagnostic.
 */
object TrajectoryExplainer {
    /** « Le moteur indique : « … » » (ENGINES §2.5, décidé) : la seule phrase d'écran qui nomme le moteur. */
    fun engineSaysFr(text: String): String = "Le moteur indique : « ${text.trim()} »"

    private fun priorityFr(p: SessionPriority) = when (p) {
        SessionPriority.HIGH -> "Priorité haute"; SessionPriority.MEDIUM -> "Priorité moyenne"; SessionPriority.LOW -> "Priorité faible"
    }

    private fun intensityFr(i: SessionIntensity) = when (i) {
        SessionIntensity.HARD -> "Effort difficile"; SessionIntensity.MODERATE -> "Effort modéré"; SessionIntensity.EASY -> "Effort facile"
    }

    private fun stabilityFr(s: SlotStability) = when (s) {
        SlotStability.READY -> "Prochaine : à vérifier avant de commencer."
        SlotStability.PROBABLE -> "Probable : peut changer selon ce qui sera fait d'ici là."
        SlotStability.FORECAST -> "Prévisionnelle : une piste, pas un rendez-vous."
    }

    private fun deadlineFr(days: Int) = when {
        days < 0 -> "échéance passée"
        days == 0 -> "échéance aujourd'hui"
        days == 1 -> "échéance demain"
        else -> "échéance dans $days jours"
    }

    private fun phaseFr(p: GoalPhase): String? = when (p) {
        GoalPhase.CONTINUOUS -> null
        GoalPhase.DEVELOPMENT -> "phase de développement"
        GoalPhase.SPECIFIC -> "phase spécifique"
        GoalPhase.TAPER -> "allègement avant l'échéance"
        GoalPhase.FRESHNESS -> "fraîcheur avant l'échéance"
        GoalPhase.EVENT_DAY -> "c'est le jour"
        GoalPhase.REVIEW -> "échéance à réexaminer"
    }

    fun header(d: SessionDecision, goalName: (String) -> String): SessionHeader = SessionHeader(
        d.priority?.let(::priorityFr), d.intensity?.let(::intensityFr), d.stability?.let(::stabilityFr),
        "Séance de repères : elle mesure, elle ne prouve encore rien.".takeIf { d.calibration },
        d.goals.map { g ->
            listOfNotNull("Pour « ${goalName(g.goalId)} »", g.deadlineDays?.let(::deadlineFr) ?: "sans échéance", g.phase?.let(::phaseFr)).joinToString(" · ")
        },
        d.estimatedMinutes?.let { "≈ $it min (estimation)" },
    )

    fun recoveryFr(r: GoalRecoveryState, goalName: (String) -> String): String? {
        val g = goalName(r.goalId)
        val gap = r.gapDays?.let { "après $it jour${if (it > 1) "s" else ""}" } ?: "après une interruption"
        val cap = r.volumePercent?.let { " — au plus $it % de la référence" } ?: ""
        val head = when (r.stage) {
            RecoveryStage.CONTINUITY -> return null
            RecoveryStage.CAUTIOUS -> "$g : reprise prudente $gap$cap."
            RecoveryStage.PROGRESSIVE -> "$g : reprise par paliers $gap" +
                (if (r.confirmedExposures != null && r.exposuresNeeded != null) ", ${r.confirmedExposures} séance${if (r.confirmedExposures > 1) "s" else ""} confirmée${if (r.confirmedExposures > 1) "s" else ""} sur ${r.exposuresNeeded}" else "") + "$cap."
            RecoveryStage.RENEW_REFERENCES -> "$g : ${r.gapDays?.let { "$it jours sans activité liée" } ?: "longue interruption"} — un nouveau repère d'abord."
            RecoveryStage.BUILD_REFERENCE -> "$g : pas encore de repère — on commence prudemment."
            RecoveryStage.UNKNOWN -> r.engineText?.let { "$g — ${engineSaysFr(it)}" } ?: "$g : étape de reprise non fournie par le Coach."
        }
        return head + if (r.blocksHardWork && r.stage != RecoveryStage.UNKNOWN) " Pas d'effort difficile ou spécifique d'ici là. Rien à rattraper." else ""
    }

    private fun blockerFr(b: Blocker): Pair<String, PendingAction?> = when (b.kind) {
        BlockerKind.NO_GOAL -> "Choisir un objectif actif pour recevoir des séances." to PendingAction.CHOOSE_GOAL
        BlockerKind.DEADLINE_PASSED -> "L'échéance est passée : la déplacer, la retirer ou archiver l'objectif." to PendingAction.EDIT_GOAL
        BlockerKind.REST_CHOSEN -> "Repos choisi aujourd'hui. Rien à rattraper." to null
        BlockerKind.SESSION_LIVE -> "Une séance est en cours : la terminer ou l'interrompre d'abord." to PendingAction.OPEN_SESSION
        BlockerKind.SPORT_PAUSED -> "Ce sport est en pause dans vos préférences." to PendingAction.OPEN_PREFERENCES
        BlockerKind.PACE_MISSING -> "Il manque votre allure facile actuelle pour proposer une course." to PendingAction.SET_EASY_PACE
        BlockerKind.RED_FLAG -> "Un signal d'alerte est actif : aucune proposition d'effort." to null
        BlockerKind.RESTRICTION -> "Une restriction active concerne ce sport." to null
        BlockerKind.TEST_TOO_OLD -> "Le dernier test a 28 jours ou plus : le refaire donnera un repère à jour." to PendingAction.PLAN_TEST
        BlockerKind.UNKNOWN -> (b.engineText?.let(::engineSaysFr) ?: "Raison non fournie par le Coach.") to null
    }

    private fun actionFr(a: PendingAction) = when (a) {
        PendingAction.CHOOSE_GOAL -> "Choisir un objectif"; PendingAction.EDIT_GOAL -> "Modifier l'objectif"
        PendingAction.SET_EASY_PACE -> "Renseigner mon allure"; PendingAction.OPEN_SESSION -> "Revenir à la séance"
        PendingAction.OPEN_PREFERENCES -> "Ouvrir les préférences"; PendingAction.PLAN_TEST -> "Préparer un test"
    }

    fun pending(p: GoalPending, goalName: (String) -> String): PendingGoal {
        val said = p.blockers.map(::blockerFr)
        // Un signal d'alerte passe avant toute marche à suivre : aucune action d'effort n'est proposée.
        val action = if (p.blockers.any { it.kind == BlockerKind.RED_FLAG }) null else said.firstNotNullOfOrNull { it.second }
        val title = when {
            p.blockers.all { it.kind == BlockerKind.REST_CHOSEN } -> "Repos choisi"
            p.goalId == null -> "Pas de séance proposée pour l'instant"
            else -> "${goalName(p.goalId)} : en attente"
        }
        return PendingGoal(p.goalId, title, said.map { it.first }.distinct(), action, action?.let(::actionFr))
    }

    fun of(t: TrajectoryDecision, exerciseName: (String) -> String, goalName: (String) -> String, zone: ZoneId, currentDigest: String? = null): TrajectoryScene {
        val stale = if (currentDigest != null && t.inputsDigest != null && currentDigest != t.inputsDigest)
            "Proposées avant vos dernières données : elles seront recalculées." else null
        val cards = t.sessions.map { s -> SessionCard(s.planId, header(s, goalName), DecisionExplainer.of(s, exerciseName, zone, currentDigest)) }
        val pending = t.pending.map { pending(it, goalName) }
        return TrajectoryScene(cards, pending, t.recovery.mapNotNull { recoveryFr(it, goalName) },
            t.engineNotes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map(::engineSaysFr), stale,
            "Aucune séance compatible pour l'instant : rien n'est inventé, rien n'est à rattraper.".takeIf { cards.isEmpty() && pending.isEmpty() })
    }
}

/**
 * Adaptateur **candidat** depuis le moteur actuel (`Coach.build`, `RunningPrograms.build`). Il lit d'abord les
 * structures typées (priorité, objectifs servis, périodisation, reprise) ; les chaînes connues du moteur
 * deviennent des causes, toute autre chaîne reste **ses mots**, jamais une cause devinée.
 */
object CoachDecisions {
    private fun priority(p: ProgrammingPriority) = when (p) {
        ProgrammingPriority.HIGH -> SessionPriority.HIGH; ProgrammingPriority.MEDIUM -> SessionPriority.MEDIUM; ProgrammingPriority.LOW -> SessionPriority.LOW
    }

    fun intensity(s: String): SessionIntensity? = when (s.trim()) {
        "Difficile" -> SessionIntensity.HARD; "Modérée" -> SessionIntensity.MODERATE; "Facile" -> SessionIntensity.EASY; else -> null
    }

    fun stability(s: String): SlotStability? = when {
        s.startsWith("Prête") -> SlotStability.READY
        s.startsWith("Probable") -> SlotStability.PROBABLE
        s.startsWith("Prévisionnelle") -> SlotStability.FORECAST
        else -> null
    }

    fun stage(s: String): RecoveryStage = when (s) {
        "Continuité récente" -> RecoveryStage.CONTINUITY
        "Reprise prudente" -> RecoveryStage.CAUTIOUS
        "Reprise progressive" -> RecoveryStage.PROGRESSIVE
        "Repères à renouveler" -> RecoveryStage.RENEW_REFERENCES
        "Référence à construire" -> RecoveryStage.BUILD_REFERENCE
        else -> RecoveryStage.UNKNOWN
    }

    /** Les blocages connus du moteur de course (texte du moteur actuel) ; tout autre texte reste ses mots. */
    fun blocker(text: String): Blocker {
        val t = text.replace('’', '\'')
        val kind = when {
            t.startsWith("Définissez au moins un objectif") -> BlockerKind.NO_GOAL
            t.startsWith("Échéance dépassée") -> BlockerKind.DEADLINE_PASSED
            t.startsWith("Repos choisi") -> BlockerKind.REST_CHOSEN
            t.startsWith("Terminez ou interrompez") -> BlockerKind.SESSION_LIVE
            t.contains("en pause ou indisponible") -> BlockerKind.SPORT_PAUSED
            t.startsWith("Renseignez une allure") -> BlockerKind.PACE_MISSING
            t.startsWith("Un signal d'alerte") -> BlockerKind.RED_FLAG
            t.startsWith("Une restriction active") -> BlockerKind.RESTRICTION
            t.startsWith("Le dernier test est trop ancien") -> BlockerKind.TEST_TOO_OLD
            else -> BlockerKind.UNKNOWN
        }
        return Blocker(kind, text)
    }

    fun session(s: TrajectorySession, t: CoachTrajectory, now: Long, zone: ZoneId): SessionDecision {
        val phases = t.periodization.associate { it.goal.id to it.phase }
        return LegacyDecisions.of(s.plan, now).copy(
            priority = priority(s.priority), intensity = intensity(s.intensity), stability = stability(s.stability),
            calibration = s.plan.calibration, estimatedMinutes = s.estimatedMinutes.takeIf { it > 0 },
            goals = s.goals.map { g ->
                GoalLink(g.id, priority(ProgrammingPriority.from(g.priority)), g.deadline?.let { GoalDates.days(it, now, zone).toInt() },
                    phases[g.id]?.let { p -> GoalPhase.entries.firstOrNull { it.name == p.name } })
            },
        )
    }

    fun of(t: CoachTrajectory, now: Long, zone: ZoneId, inputsDigest: String? = null, running: RunningProgramReport? = null): TrajectoryDecision =
        TrajectoryDecision(
            engine = t.sessions.firstOrNull()?.plan?.engine ?: Versions.ENGINE,
            engineVersion = t.sessions.firstOrNull()?.plan?.parameters ?: Versions.PARAMS,
            decidedAt = now, inputsDigest = inputsDigest,
            sessions = t.sessions.map { session(it, t, now, zone) },
            pending = listOfNotNull(running?.let(::pending)),
            recovery = t.recovery.map { r ->
                val stage = stage(r.stage)
                GoalRecoveryState(r.goal.id, stage, r.gapDays, r.volumePercent, r.confirmedExposures.takeIf { stage == RecoveryStage.PROGRESSIVE },
                    3.takeIf { stage == RecoveryStage.PROGRESSIVE && r.volumePercent != null }, r.blocksHardWork,
                    r.explanation.takeIf { stage == RecoveryStage.UNKNOWN })
            },
            engineNotes = t.notices,
            excludedCount = t.excluded.size,
        )

    /** Un rapport de famille sans séance et avec des blocages : l'état normal d'un objectif en attente. */
    fun pending(r: RunningProgramReport): GoalPending? =
        if (r.plans.isEmpty() && r.blockers.isNotEmpty()) GoalPending(r.goal?.id, r.blockers.map(::blocker)) else null
}

