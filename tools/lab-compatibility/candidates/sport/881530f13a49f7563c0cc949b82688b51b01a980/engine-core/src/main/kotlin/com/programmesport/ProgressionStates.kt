package com.programmesport

/**
 * `ProgressionState` du contrat Claude (ENGINES-FOR-EXPERIENCE-2027 §2.2) : par objectif, la
 * phase du bloc, la position « semaine N sur M » et la stagnation datée avec ses faits.
 * Le moteur fournit les FAITS ; Claude rédige.
 *
 * Règles de vérité :
 * - la phase de bloc est dérivée de la périodisation RÉELLE du moteur ([CoachPeriodization]) :
 *   étalonnage (aucune exposition), accumulation, intensification (spécifique proche),
 *   allégée (taper), test (échéance), reprise, entretien — jamais une phase inventée ;
 * - « semaine N sur M » n'existe QUE si l'objectif a une échéance : M = semaines totales
 *   jusqu'à l'échéance, N = semaines écoulées depuis la CRÉATION de l'objectif ; sans
 *   échéance, null (aucune durée de programme inventée — règle CoachPeriodization) ;
 * - la stagnation est détectée sur des faits comparables uniquement (≥ 3 expositions datées
 *   du même exercice ou de la même discipline, sur ≥ 14 jours) : la valeur la plus récente
 *   n'apportant aucun progrès mesurable ; elle est DATÉE et accompagnée de ses faits
 *   (identifiants d'activités), jamais d'une cause médicale ;
 * - la reprise ([CoachRecovery]) et l'entretien (objectif MAINTAIN) ont leurs propres états.
 *
 * Pur : aucune horloge, aucun réseau, aucun écrit.
 */
object ProgressionStates {

    /** Phase du bloc — alignée sur les noms du contrat Claude, dérivée des mécanismes réels. */
    enum class BlockPhase(val claudeLabel: String) {
        CALIBRATION("étalonnage"),
        ACCUMULATION("accumulation"),
        INTENSIFICATION("intensification"),
        TAPERING("allégée"),
        TEST("test"),
        RETURN("reprise"),
        MAINTENANCE("entretien"),
    }

    data class ProgressionState(
        val goalId: String,
        val phase: BlockPhase,
        /** Semaine N sur M — uniquement si l'objectif a une échéance ; sinon null. */
        val weekN: Int? = null,
        val weekM: Int? = null,
        /** Stagnation datée avec ses faits, ou null si aucune stagnation démontrée. */
        val stagnation: Stagnation? = null,
        val explanation: String,
    ) {
        init {
            require((weekN == null) == (weekM == null)) { "Semaine N sur M : les deux ou aucune." }
            if (weekN != null) {
                require(weekN >= 1 && weekM != null && weekM >= weekN) { "Semaine N sur M invalide." }
            }
        }
    }

    data class Stagnation(
        /** Date du dernier progrès observable (dernier fait qui apportait un progrès). */
        val lastProgressAt: Long,
        /** Nombre d'expositions comparables depuis ce progrès. */
        val exposuresSince: Int,
        /** Les faits qui témoignent de la stagnation (identifiants d'activités). */
        val evidence: List<String>,
    )

    private const val DAY = 86_400_000L

    /**
     * État de progression d'un objectif : phase réelle du moteur, position dans le programme
     * (si échéance), stagnation sur faits comparables. Aucune phase n'est inventée depuis un
     * objectif ambitieux : sans exposition, c'est l'étalonnage.
     */
    fun of(pack: Pack, goal: Goal, input: Input, now: Long): ProgressionState {
        val periodization = CoachPeriodization.review(goal, now)
        val recovery = CoachRecovery.review(pack, input, goal, now)
        val phase = when {
            goal.status == GoalStatus.MAINTAIN -> BlockPhase.MAINTENANCE
            recovery.stage == "Reprise progressive" || recovery.stage == "Reprise prudente" -> BlockPhase.RETURN
            periodization.phase == CoachPhase.TAPER || periodization.phase == CoachPhase.FRESHNESS -> BlockPhase.TAPERING
            periodization.phase == CoachPhase.EVENT_DAY -> BlockPhase.TEST
            periodization.phase == CoachPhase.SPECIFIC -> BlockPhase.INTENSIFICATION
            else -> {
                // Étalonnage si aucune exposition pertinente ; accumulation sinon.
                if (recovery.lastRelevantAt == null) BlockPhase.CALIBRATION else BlockPhase.ACCUMULATION
            }
        }
        // Semaine N sur M : uniquement avec une échéance (aucune durée inventée sinon).
        val weekN: Int?
        val weekM: Int?
        if (goal.deadline != null && goal.deadline!! >= goal.created) {
            val totalDays = ((goal.deadline!! - goal.created) / DAY).toInt().coerceAtLeast(1)
            val elapsedDays = ((now - goal.created) / DAY).toInt().coerceIn(0, totalDays)
            weekM = ((totalDays + 6) / 7).coerceAtLeast(1)
            weekN = ((elapsedDays + 6) / 7).coerceAtLeast(1).coerceAtMost(weekM)
        } else {
            weekN = null
            weekM = null
        }
        // Stagnation : sur les expositions pertinentes de l'objectif, uniquement si comparables.
        val relevant = input.activities
            .filter { it.at <= now && it.state == ActivityState.COMPLETED }
            .filter { activity -> relevantToGoal(pack, activity, goal) }
            .sortedBy { it.at }
        val stagnation = detectStagnation(pack, relevant, goal, now)
        val explanation = buildString {
            append("Phase de bloc : ${phase.claudeLabel}. ")
            if (weekN != null) append("Semaine $weekN sur $weekM (création de l'objectif → échéance, dates civiles). ")
            else append("Sans échéance : aucune durée de programme inventée. ")
            append(periodization.explanation)
            if (stagnation != null) append(" Stagnation observée depuis le ${dateLabel(stagnation.lastProgressAt)} sur ${stagnation.exposuresSince} exposition(s) comparable(s) ; aucune cause médicale déduite.")
        }
        return ProgressionState(goal.id, phase, weekN, weekM, stagnation, explanation)
    }

    /**
     * Détection honnête (revue Work J) : stagnation uniquement sur des MESURES COMPARABLES,
     * avec la direction de progrès de l'objectif, en conservant identité et date des faits
     * filtrés. Une durée absente n'est pas une valeur ; des distances différentes ne sont pas
     * comparables ; un 10 km de plus en plus rapide n'est JAMAIS stagnant.
     */
    private fun detectStagnation(pack: Pack, activities: List<Activity>, goal: Goal, now: Long): Stagnation? {
        if (activities.size < 3) return null
        if (now - activities.first().at < 14L * DAY) return null
        // Mesure comparable : même distance à 5 % (règle PROGRESS-2027), durée présente, contexte normal.
        val runGoal = RunningGoals.protocol(pack, goal)
        val comparable = if (runGoal != null) {
            // La distance dominante se calcule sur les occurrences RÉELLES (fréquences),
            // pas sur une liste distincte : un outlier unique (20 km) ne doit pas masquer
            // un plateau comparable récurrent (3 × 10 km) — revue Work O.
            val distances = activities.mapNotNull { it.distanceM }
            val dominant = distances.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return null
            activities.filter { a ->
                a.distanceM != null && kotlin.math.abs(a.distanceM!! - dominant) / dominant <= 0.05 &&
                    a.duration != null && a.duration!! > 0 && a.context == "normal"
            }
        } else {
            activities.filter { it.duration != null && it.duration!! > 0 && it.context == "normal" }
        }
        if (comparable.size < 3) return null
        // Direction de progrès : pour un objectif course chronométré (lowerIsBetter),
        // progresser = durée PLUS COURTE ; sinon progresser = durée plus longue.
        val lowerIsBetter = goal.lowerIsBetter == true
        val durations = comparable.mapNotNull { it.duration }
        var best = durations.first()
        var lastProgressIndex = 0
        durations.forEachIndexed { i, d ->
            val improves = if (lowerIsBetter) d < best else d > best
            if (improves) {
                best = d
                lastProgressIndex = i
            }
        }
        val exposuresSince = comparable.size - 1 - lastProgressIndex
        if (exposuresSince < 2) return null
        // La date identifie le PREMIER FAIT DU PLATEAU (première exposition sans progrès),
        // pas le dernier progrès lui-même (revue Work O — filtered_date_identity).
        val plateauStartAt = comparable.getOrNull(lastProgressIndex + 1)?.at ?: comparable[lastProgressIndex].at
        if (comparable.last().at - plateauStartAt < 14L * DAY) return null
        return Stagnation(
            lastProgressAt = plateauStartAt,
            exposuresSince = exposuresSince,
            evidence = comparable.drop(lastProgressIndex + 1).map { it.id },
        )
    }


    private fun relevantToGoal(pack: Pack, activity: Activity, goal: Goal): Boolean {
        goal.exerciseTarget?.let { target ->
            return activity.sets.any { it.exercise == target.exercise } || activity.targets.any { it.exercise == target.exercise }
        }
        if (RunningGoals.protocol(pack, goal) != null) {
            return activity.sport == "run" ||
                (activity.sets.any { it.exercise == "run" && it.block == Block.MAIN && it.context == "normal" })
        }
        val quality = goal.quality ?: return false
        return pack.sports.find { it.id == activity.sport }?.qualities?.get(quality)?.let { it > 0 } == true ||
            activity.sets.any { row -> pack.exercises.find { it.id == row.exercise }?.transfers?.get(quality)?.let { it > 0 } == true }
    }

    private fun dateLabel(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
}
