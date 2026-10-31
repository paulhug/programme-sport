package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Séances ENCHAÎNÉES (brick) : deux disciplines ou plus à la suite dans une même séance —
 * vélo→course (brick classique), duathlon, aquathlon, swimrun (RÉPÉTITIONS natation-course),
 * enchaînement personnalisé libre (composition fournie par l'appelant). Modèle calqué sur
 * [HyroxPrograms] : mêmes garde-fous, même honnêteté.
 *
 * Règles de vérité (contrat multisport `CONTRAT-MULTISPORT-GROK-WORK.md`) :
 * - chaque phase garde SA discipline et SES métriques : allure de course issue de
 *   l'`easyPace` déclaré ; natation en DURÉE (aucune allure min/100 m sans test natation
 *   mesuré — jamais inventée) ; vélo en DURÉE (aucune vitesse/watts sans référence —
 *   jamais inventée) ;
 * - matériel par discipline : piscine (`pool`) confirmée pour nager, vélo confirmé pour
 *   pédaler — sinon blocage ciblé, le reste de l'enchaînement n'est pas prescrit en
 *   silencieux mais la raison est dite ;
 * - transitions : durée uniquement si fondée, sinon inconnues et dites ;
 * - pré-fatigue : une phase qui suit > 60 min de travail cumulé est bornée à l'endurance
 *   et la raison le dit — prudence déclarée, pas un modèle physiologique ;
 * - aucune moyenne multisport, aucune conversion entre disciplines ;
 * - restrictions actives, red flag, séance en cours, discipline en pause : blocages ;
 * - reprise après interruption : volume plafonné par [CoachRecovery] ; aucune dette.
 *
 * Pur : aucune horloge interne, aucun réseau, aucun écrit.
 */
object BrickPrograms {
    private const val DAY = 86_400_000L

    /** Types d'enchaînement prédéfinis ; CUSTOM accepte toute composition libre (répétitions et ordre compris). */
    enum class Kind(val label: String) {
        BIKE_RUN("Vélo → Course (brick)"),
        RUN_BIKE_RUN("Course → Vélo → Course (duathlon)"),
        SWIM_RUN("Natation → Course (aquathlon)"),
        SWIMRUN("Swimrun (répétitions natation-course)"),
        TRIATHLON("Natation → Vélo → Course (triathlon)"),
        CUSTOM("Enchaînement personnalisé"),
    }

    data class Report(
        val goal: Goal?,
        val plan: Plan?,
        val session: MultisportContract.MultisportSession?,
        val blockers: List<String>,
        val notes: List<String>,
    )

    /** Composition par type prédéfini ; les phases peuvent se répéter (swimrun : S,R,S,R). */
    private fun composition(kind: Kind, custom: List<String>?): List<String> = when (kind) {
        Kind.BIKE_RUN -> listOf("bike", "run")
        Kind.RUN_BIKE_RUN -> listOf("run", "bike", "run")
        Kind.SWIM_RUN -> listOf("swim", "run")
        Kind.SWIMRUN -> listOf("swim", "run", "swim", "run")
        Kind.TRIATHLON -> listOf("swim", "bike", "run")
        Kind.CUSTOM -> custom ?: listOf("bike", "run")
    }

    /** Durée de base par discipline (endurance), plafonnée par la reprise. */
    private fun baseSeconds(discipline: String): Int = when (discipline) {
        "swim" -> 20 * 60
        "bike" -> 40 * 60
        "run" -> 20 * 60
        else -> 20 * 60
    }

    /**
     * Construit la séance enchaînée. `customPhases` n'est lu que pour [Kind.CUSTOM] :
     * une liste libre de disciplines (répétitions permises), ex. listOf("swim","run","swim").
     */
    fun build(pack: Pack, input: Input, now: Long, goalId: String? = null, kind: Kind = Kind.BIKE_RUN, customPhases: List<String>? = null, declaredRides: List<BikeReferences.DeclaredRide> = emptyList()): Report {
        val goal = when {
            goalId != null -> input.goals.firstOrNull { it.id == goalId && Coach.active(it) }
            else -> input.goals
                .filter { g -> Coach.active(g) && g.quality in setOf("aerobic", "run") && RunningGoals.protocol(pack, g) != null }
                .sortedWith(compareBy<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.id })
                .firstOrNull()
        }
        val blockers = mutableListOf<String>()
        if (goal == null) {
            blockers += "Définis un objectif actif de course ou d'endurance pour enchaîner les disciplines."
            return Report(null, null, null, blockers, emptyList())
        }
        if (input.live) blockers += "Termine ou interromps explicitement la séance en cours avant d'en préparer une autre."
        val disciplines = composition(kind, customPhases)
        if (disciplines.distinct().size < 2) {
            blockers += "Un enchaînement exige au moins deux disciplines distinctes ; la composition fournie n'en contient pas."
            return Report(goal, null, null, blockers, emptyList())
        }
        val unknown = disciplines.filter { it !in MultisportContract.DISCIPLINES }
        if (unknown.isNotEmpty()) {
            blockers += "Disciplines inconnues dans la composition : ${unknown.joinToString()}. Aucune prescription fantôme."
            return Report(goal, null, null, blockers, emptyList())
        }
        // Matériel par discipline — blocages ciblés, jamais silencieux.
        if (disciplines.contains("swim")) {
            if (pack.exercises.none { it.id == "swim_freestyle" }) {
                blockers += "Natation : aucune fiche d'exercice de natation dans le catalogue ; la phase natation ne peut pas être prescrite. Aucune métrique n'est extrapolée d'une autre discipline."
                return Report(goal, null, null, blockers, emptyList())
            }
            if (input.equipment.none { it.id == "pool" && it.confirmed })
                blockers += "Natation : confirme l'accès à un bassin de natation dans Exercices → Matériel pour prescrire la phase natation."
        }
        if (disciplines.contains("bike") && input.equipment.none { it.id == "bike" && it.confirmed })
            blockers += "Vélo : confirme un vélo (stationnaire) dans Exercices → Matériel pour prescrire la phase vélo."
        if (input.settings.availability["run"]?.let { it != "active" } == true)
            blockers += "La course est en pause ou indisponible dans tes préférences."
        if (disciplines.contains("bike") && input.settings.availability["bike"]?.let { it != "active" } == true)
            blockers += "Le vélo est en pause ou indisponible dans tes préférences."
        val easy = input.settings.easyPace
        if (disciplines.contains("run") && easy == null)
            blockers += "Renseigne une allure facile actuelle dans Paramètres → Préférences et disponibilités : les phases de course exigent une allure chiffrée."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Un signal d'alerte actif interdit toute proposition d'effort."
        if (disciplines.contains("run") && activePain.any { "no_run" in it.rules || "no_impact" in it.rules })
            blockers += "Une restriction active concerne la course ou les impacts : l'enchaînement n'est pas proposable tel quel."
        if (disciplines.contains("swim") && activePain.any { p -> "zone" in p.rules && BodyLocation.affects(p.zone, setOf("epaule", "dos")) })
            blockers += "Une restriction active concerne l'épaule ou le dos : la phase natation n'est pas proposable."
        if (blockers.isNotEmpty()) return Report(goal, null, null, blockers.distinct(), emptyList())

        val recovery = CoachRecovery.review(pack, input, goal, now)
        val returnPercent = recovery.volumePercent ?: 100
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val validator = Validator(pack)
        val notes = mutableListOf<String>()
        notes += "Enchaînement ${kind.label} : chaque phase garde sa discipline et ses métriques ; aucune moyenne multisport n'est calculée."
        notes += if (returnPercent < 100 || recovery.volumePercent == null)
            "${recovery.stage} : volume plafonné à $returnPercent % ; aucune séance à rattraper."
        else
            "Volume sans réduction ; aucune séance à rattraper."
        notes += "Transitions : durée non prescrite, aucune valeur inventée ; à mesurer au réalisé."

        val swimExercise = pack.exercises.first { it.id == "swim_freestyle" }
        val bikeExercise = pack.exercises.first { it.id == "bike_easy" }

        val notesRef = mutableListOf<String>()
        fun refNote(rides: List<BikeReferences.DeclaredRide>, at: Long): String =
            BikeReferences.applicable(rides, at).first?.basis ?: "sortie mesurée"
        val phases = mutableListOf<MultisportContract.Phase>()
        disciplines.forEachIndexed { index, discipline ->
            val phaseId = "brick-$index-$discipline"
            val seconds = baseSeconds(discipline) * returnPercent / 100
            val step = when (discipline) {
                "swim" -> Step(
                    id = phaseId, exercise = "swim_freestyle", block = Block.MAIN, sets = 1, seconds = seconds, rest = 0,
                    load = Load(LoadKind.BODYWEIGHT),
                    instruction = swimExercise.technique.execution + " Rester à une intensité où la respiration reste contrôlée ; aucune allure n'est prescrite sans repère de natation mesuré.",
                    purpose = "Phase natation de l'enchaînement, en durée ; aucune allure min/100 m inventée.",
                )
                "bike" -> {
                    val (refMetrics, refReason) = BikeReferences.metricsOrReason(declaredRides, now)
                    val paceNote = if (refMetrics?.speedKmh != null)
                        " Rester autour de ${number(refMetrics.speedKmh)} km/h (vitesse de ta ${refNote(declaredRides, now)}) ; ne pas dépasser : c'est une séance d'endurance, pas un test."
                    else
                        " Rester en endurance ; aucune vitesse ou puissance n'est prescrite sans référence vélo mesurée."
                    if (refReason != null && disciplines.contains("bike")) notesRef += refReason
                    Step(
                        id = phaseId, exercise = "bike_easy", block = Block.MAIN, sets = 1, seconds = seconds, rest = 0,
                        load = Load(LoadKind.BODYWEIGHT),
                        instruction = bikeExercise.technique.execution + paceNote,
                        purpose = "Phase vélo de l'enchaînement, en endurance ; métriques vélo " +
                            (if (refMetrics?.speedKmh != null) "issues de la sortie mesurée déclarée." else "non extrapolées."),
                    )
                }
                "run" -> Step(
                    id = phaseId, exercise = "run", block = Block.MAIN, sets = 1, seconds = seconds, rest = 0,
                    load = Load(LoadKind.BODYWEIGHT), paceLow = easy, paceHigh = easy!! + 20,
                    instruction = "Foulée naturelle ; rester dans la plage affichée, aucune accélération imposée.",
                    purpose = "Phase course de l'enchaînement, à l'allure facile déclarée.",
                )
                else -> return Report(goal, null, null, blockers + "Discipline non prescriptible : $discipline", notes)
            }
            val bikeRef = if (discipline == "bike") BikeReferences.applicable(declaredRides, now).first else null
            val metrics = MultisportContract.PhaseMetrics(
                discipline = discipline,
                paceSecondsPerKm = if (discipline == "run") easy else null,
                seconds = seconds,
                speedKmh = if (discipline == "bike") bikeRef?.speedKmh else null,
                watts = if (discipline == "bike") bikeRef?.watts else null,
            )
            phases += MultisportContract.Phase(phaseId, discipline, index + 1, step, metrics)
        }

        val session = MultisportContract.MultisportSession(
            sessionId = "brick-${goal.id}",
            name = "Enchaînement · ${kind.label}",
            phases = phases,
            transitions = phases.zipWithNext().map { (a, b) -> MultisportContract.TransitionSpec(a.phaseId, b.phaseId, null, null) },
            warmup = listOf(
                Step("brick-warm-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
                    instruction = "Marcher tranquillement pour préparer l'enchaînement.", purpose = "Échauffement général."),
                Step("brick-warm-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
                    instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer chevilles et appuis."),
                Step("brick-warm-shoulder", "wall_slide", Block.WARMUP, 1, reps = 8, rest = 15,
                    instruction = "Mobiliser les épaules au mur, lentement, sans forcer.", purpose = "Préparer les épaules (natation et vélo)."),
            ),
            cooldown = listOf(
                Step("brick-cool-hip", "hip90", Block.MOBILITY, 1, seconds = 120, rest = 0, perSide = true,
                    instruction = "Mobilité douce des hanches.", purpose = "Conserver la mobilité."),
                Step("brick-cool-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
                    instruction = "Laisser la respiration ralentir.", purpose = "Terminer calmement la séance."),
            ),
        )
        if (session.cumulativeWorkSeconds > 3600)
            notes += "Pré-fatigue : une phase qui suit plus de 60 minutes cumulées reste prescrite en endurance seule ; aucune intensité extrapolée d'une phase isolée."
        if (kind == Kind.SWIMRUN)
            notes += "Swimrun : les phases natation-course se répètent ; chaque répétition garde ses métriques propres."
        notes += notesRef.distinct()
        notes += session.summaryFr()

        val steps = session.warmup + session.orderedPhases.map { it.step } + session.cooldown
        val plan = Plan(
            id = "custom-brick-${goal.id}",
            name = session.name,
            sport = "hyrox",
            steps = steps,
            reasons = notes.distinct(),
            engine = Versions.ENGINE,
            parameters = pack.policy.version,
            pack = pack.version,
        )
        val errors = buildList {
            plan.steps.forEach { s -> addAll(engine.stepSafetyErrors(s, input, false)) }
            addAll(Validator(pack).errors(plan, input.equipment))
        }
        return if (errors.isEmpty()) Report(goal, plan, session, emptyList(), notes.distinct())
        else Report(goal, null, null, errors.map { "Séance enchaînée invalide : $it" }, notes.distinct())
    }
}
