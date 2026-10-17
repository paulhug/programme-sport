package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Séances hybrides (qualité `hybrid`, sport `hyrox` du catalogue) pour un objectif actif dont la
 * qualité est couverte par ce sport — le format du cross-training hybride : une course courte,
 * puis des stations de force en alternance, puis une course de retour. Modèle calqué sur
 * [RunningPrograms] : mêmes garde-fous, même honnêteté.
 *
 * Règles de vérité (contrats TRAINING-2027 §2, PROGRAMS-2027) :
 * - l'allure de course vient de l'`easyPace` déclaré (aucune extrapolation d'un test d'une
 *   autre distance) ; sans allure, la séance est **refusée** avec la raison, jamais inventée ;
 * - chaque station porte une charge **avec sa convention** (`Load.label()` : « 2 × 12 kg
 *   (12 kg/main) », « poids du corps », « 16 kg affichés sur la machine ») — le moteur ne
 *   présélectionne une charge que depuis un matériel confirmé portant une valeur unique
 *   exploitable, sinon poids du corps ou refus ;
 * - les stations difficiles (`hard`) exigent une référence d'exercice datée (même règle que
 *   `Engine.stepSafetyErrors`) ; à défaut, stations faciles (RIR ≥ 4) ou refus ;
 * - échauffement, mobilité et retour au calme détaillés ; aucune séance à rattraper ; une
 *   reprise après interruption plafonne le volume via [CoachRecovery] ;
 * - les restrictions actives (douleur, red flag, `no_run`/`no_impact`) bloquent, comme partout.
 *
 * Pur : aucune horloge interne (l'instant est reçu), aucun réseau, aucun journal écrit.
 */
object HyroxPrograms {
    private const val DAY = 86_400_000L

    /** Stations candidates : (exercice, charge par défaut si le catalogue la fixe, zones évitées si douleur). */
    data class Station(
        val exercise: String,
        val bodyweight: Boolean,
        val equipmentId: String? = null,
        val load: Load? = null,
        val fixedLoad: Boolean = false,
    )

    /** Stations au poids du corps, toujours prescriptibles (pas de matériel, pas de référence de charge). */
    private val bodyweightStations = listOf(
        Station("burpee", bodyweight = true),
        Station("reverse_lunge", bodyweight = true),
        Station("pushup", bodyweight = true),
        Station("step_up", bodyweight = true, equipmentId = "box"),
    )

    /** Stations chargées : la charge ne vient QUE d'un matériel confirmé à valeur unique. */
    private val loadedStations = listOf(
        Station("wall_ball", bodyweight = false, equipmentId = "wallball"),
        Station("kb_swing", bodyweight = false, equipmentId = "kettlebell"),
        Station("farmer", bodyweight = false, equipmentId = "dumbbells"),
        Station("sled_push", bodyweight = false, equipmentId = "sled"),
    )

    data class Report(
        val goal: Goal?,
        val plan: Plan?,
        val blockers: List<String>,
        val notes: List<String>,
    )

    /**
     * Construit la séance hybride pour l'objectif actif de qualité `hybrid` (ou null pour le
     * premier objectif actif dont la qualité est transférée par le sport `hyrox`).
     */
    fun build(pack: Pack, input: Input, now: Long, goalId: String? = null): Report {
        val sport = pack.sports.firstOrNull { it.id == "hyrox" }
        val goal = when {
            goalId != null -> input.goals.firstOrNull { it.id == goalId && Coach.active(it) }
            else -> input.goals
                .filter { Coach.active(it) && it.quality != null && ((sport?.qualities?.get(it.quality) ?: 0.0) > 0.0) }
                .sortedWith(compareBy<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.id })
                .firstOrNull()
        }
        val blockers = mutableListOf<String>()
        if (sport == null || goal == null) {
            blockers += "Définissez un objectif actif de qualité hybride (course + force alternées)."
            return Report(goal, null, blockers, emptyList())
        }
        if (input.settings.availability["hyrox"]?.let { it != "active" } == true)
            blockers += "Le cross-training hybride est en pause ou indisponible dans vos préférences."
        if (input.settings.availability["run"]?.let { it != "active" } == true)
            blockers += "La course est en pause ou indisponible : le format hybride alterne course et force."
        if (input.live) blockers += "Terminez ou interrompez explicitement la s\u00e9ance en cours avant d\u2019en pr\u00e9parer une autre."
        val easy = input.settings.easyPace
        if (easy == null) blockers += "Renseignez une allure facile actuelle dans Profil \u2192 Pr\u00e9f\u00e9rences : l\u2019alternance course-force part de l\u2019endurance."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Un signal d\u2019alerte actif interdit toute proposition d\u2019effort."
        if (activePain.any { "no_run" in it.rules || "no_impact" in it.rules })
            blockers += "Une restriction active concerne la course ou les impacts : le format hybride alterné n\u2019est pas proposable tel quel."
        if (blockers.isNotEmpty()) return Report(goal, null, blockers.distinct(), emptyList())

        val recovery = CoachRecovery.review(pack, input, goal, now)
        val returnPercent = recovery.volumePercent ?: 100
        if (recovery.blocksHardWork && returnPercent < 100)
            blockers += "${recovery.stage} : s\u00e9ance hybride réduite, sans station difficile ni sprint."
        if (recovery.blocksHardWork && returnPercent < 70)
            return Report(goal, null, blockers.distinct(), listOf(recovery.explanation))

        // Stations : au poids du corps d'abord ; chargées seulement si le matériel est confirmé
        // avec une valeur unique exploitable (une plage non confirmée n'est pas une charge).
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val validator = Validator(pack)
        val stations = mutableListOf<Step>()
        val notes = mutableListOf<String>()
        notes += "Format hybride : course et stations de force alternées, comme l\u2019épreuve ; les distances, charges et standards officiels ne sont PAS extrapolés ici."
        notes += when {
            recovery.blocksHardWork && recovery.volumePercent == null ->
                "${recovery.stage} : s\u00e9ance r\u00e9duite sans station charg\u00e9e ni sprint, aucune s\u00e9ance \u00e0 rattraper ; " + recovery.explanation
            recovery.blocksHardWork ->
                "${recovery.stage} : volume plafonn\u00e9 \u00e0 $returnPercent % de la derni\u00e8re exposition pertinente ; aucune s\u00e9ance \u00e0 rattraper."
            else -> "Volume sans r\u00e9duction : aucune interruption d\u00e9tect\u00e9e sur l\u2019objectif ; aucune s\u00e9ance \u00e0 rattraper."
        }

val chosen = selectStations(pack, input, now, recovery.blocksHardWork)
        chosen.forEach { (station, load) ->
            val exercise = pack.exercises.first { it.id == station.exercise }
            val id = "hyrox-station-${station.exercise}"
            val load2 = load ?: if (station.bodyweight) Load(LoadKind.BODYWEIGHT) else null
            if (load2 == null) return@forEach
            // Dose : reprise de la dernière exposition fiable du même exercice, même charge et
            // convention ; sinon dose facile par défaut — la raison est dite.
            // Exposition complète au sens de WorkReference la plus récente ; les saisies sans
            // prescription d'origine ou incomplètes ne deviennent jamais une dose.
            val exposure = ExerciseProgress.exposures(input.activities, station.exercise, now)
                .filter {
                    it.usual && it.techniqueKnown && it.key == ExerciseLoad(load2, exercise.unilateral) &&
                        WorkReference.issues(it).isEmpty()
                }
                .maxWithOrNull(compareBy<ExerciseExposure> { it.at }.thenBy { it.activity })
            val proven = exposure != null
            // La dose réalisée ne devient une dose prescrite QUE si l'exposition est complète
            // (référence de prescription présente, toutes les séries faites, technique confirmée).
            // Une exposition partielle ou sans prescription d'origine reste une dose facile par défaut.
            val doneReps = if (proven) exposure?.sets?.maxOfOrNull { it.reps ?: 0 }?.takeIf { it > 0 } else null
            val doneSeconds = if (proven) exposure?.sets?.maxOfOrNull { it.seconds ?: 0 }?.takeIf { it > 0 } else null
            val step = Step(
                id = id,
                exercise = station.exercise,
                block = Block.MAIN,
                sets = if (recovery.blocksHardWork) 2 else 3,
                reps = if (exercise.type == "carry") null else (doneReps ?: 10),
                seconds = if (exercise.type == "carry") (doneSeconds ?: 45) else null,
                distanceM = null,
                load = load2,
                rest = 75,
                tempo = "2 / 1 / 2",
                rir = 4,
                perSide = exercise.unilateral,
                paceLow = null,
                paceHigh = null,
                instruction = exercise.technique.execution + " Enchaîner après la course sans pause longue.",
                purpose = "Station de force hybride ${exercise.fr} ; dose facile (RIR au moins 4), pas un test.",
                hard = false,
            )
            var station = step
            val errors = engine.stepSafetyErrors(station, input, false) + validator.stepErrors(station, input.equipment)
            if (errors.isEmpty()) {
                // Progression de charge : UN seul palier, uniquement depuis deux séances comparables
                // réussies (Progression.advise — la même règle que le reste du moteur), jamais depuis
                // une exposition isolée ; au poids du corps, la charge ne change pas (les répétitions
                // se suivent séparément, dit par la règle elle-même).
                if (station.load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BODYWEIGHT_PLUS, LoadKind.BAND)) {
                    val inventory = input.equipment.firstOrNull { it.id == station.load.equipment }
                    val restricted = input.pain.any { pain ->
                        pain.status != "resolved" && (pain.until == null || pain.until!! > now) && (
                            pain.redFlag ||
                                BodyLocation.affects(pain.zone, exercise.zones) ||
                                "no_heavy" in pain.rules ||
                                ("no_overhead" in pain.rules && exercise.overhead)
                            )
                    }
                    val advice = Progression.advise(station, input.activities, inventory, now, restricted, pack.policy)
                    if (advice.changed) {
                        val kind = if (advice.load.kg!! > station.load.kg!!) "increase" else "decrease"
                        station = station.copy(
                            load = advice.load,
                            adjustment = PrescriptionAdjustment(
                                kind,
                                "${station.load.label()} → ${advice.load.label()}. ${advice.reason}",
                                advice.evidence,
                                PrescriptionPlanning.dose(station),
                            ),
                        )
                        notes += "${exercise.fr} : ${station.load.label()} — ${advice.reason}"
                    }
                }
                // Au poids du corps, la charge ne change pas ; les RÉPÉTITIONS suivent la même
                // discipline que Progression : deux expositions complètes comparables où la cible
                // a été atteinte avec la marge prévue ouvrent UN pas borné (+2 répétitions) ;
                // sinon la cible est conservée. Jamais de pas depuis une séance isolée.
                if (station.load.kind == LoadKind.BODYWEIGHT && station.reps != null && !recovery.blocksHardWork) {
                    val comparable = ExerciseProgress.exposures(input.activities, station.exercise, now)
                        .filter {
                            it.usual && it.techniqueKnown && it.key == ExerciseLoad(station.load, station.perSide) &&
                                WorkReference.issues(it).isEmpty()
                        }
                        .sortedBy { it.at }
                    val lastTwo = comparable.takeLast(2)
                    val succeeded = lastTwo.size == 2 &&
                        lastTwo.all { e ->
                            e.sets.all { it.reps != null && it.reps!! >= (doneReps ?: 10) && it.rir != null && it.rir!! >= 4 }
                        }
                    if (succeeded && lastTwo.map { it.activity }.distinct().size == 2) {
                        station = station.copy(
                            reps = station.reps!! + 2,
                            adjustment = PrescriptionAdjustment(
                                "increase",
                                "Deux séances complètes à la cible avec marge : +2 répétitions sur cette station, une seule variable à la fois.",
                                lastTwo.map { it.activity },
                                PrescriptionPlanning.dose(station),
                            ),
                        )
                        notes += "${exercise.fr} : +2 répétitions après deux séances complètes réussies (poids du corps)."
                    }
                }
                stations += station
                notes += if (proven && exposure != null)
                    "${exercise.fr} : dose reprise de la dernière exposition complète du ${dayLabel(exposure.at)} (${station.load.label()})."
                else
                    "${exercise.fr} : dose facile par défaut, aucune référence de travail complète récente à cette charge."
            }
            else notes += "${exercise.fr} : station écartée (${errors.first()})."
        }

        if (stations.isEmpty()) {
            blockers += "Aucune station de force compatible avec vos restrictions et votre matériel ; complétez le mat\u00e9riel confirmé ou choisissez des exercices au poids du corps."
            return Report(goal, null, blockers.distinct(), notes)
        }

        val id = "custom-hyrox-${goal.id}"
        val runSteps = runSegments(id, easy!!, returnPercent, stations.size)
        val steps = warmup(id, easy) + interleave(runSteps, stations) + cooldown(id, easy)
        val plan = Plan(
            id = id,
            name = "Hybride altern\u00e9 \u00b7 ${goal.name}",
            sport = "hyrox",
            steps = steps,
            reasons = notes.distinct(),
            engine = Versions.ENGINE,
            parameters = pack.policy.version,
            pack = pack.version,
        )
        val errors = validator.errors(plan, input.equipment)
        return if (errors.isEmpty()) Report(goal, plan, emptyList(), notes.distinct())
        else Report(goal, null, errors.map { "S\u00e9ance hybride invalide : $it" }, notes.distinct())
    }

    /**
     * Stations retenues, **guidées par l’historique d’exposition** : poids du corps toujours ;
     * chargées si matériel confirmé à valeur unique. Les stations dont une référence de travail
     * fiable existe (exposition complète : toutes les séries faites, technique confirmée, dose
     * atteinte — [WorkReference.issues] vide) passent **en tête** et dans l’ordre du réalisé le
     * plus récent ; les autres suivent à dose facile par défaut, la raison est dite.
     */
    private fun selectStations(pack: Pack, input: Input, now: Long, blocksHard: Boolean): List<Pair<Station, Load?>> {
        val out = mutableListOf<Pair<Station, Load?>>()
        bodyweightStations.forEach { s ->
            if (s.equipmentId == null || input.equipment.any { it.id == s.equipmentId && it.confirmed })
                out += s to null
        }
        if (!blocksHard) loadedStations.forEach { s ->
            val eq = input.equipment.firstOrNull { it.id == s.equipmentId && it.confirmed }
            if (eq != null) {
                val kg = eq.values.singleOrNull() ?: eq.minKg
                if (kg != null && kg > 0) {
                    val load = when (eq.kind) {
                        LoadKind.PAIR -> Load(LoadKind.PAIR, kg, eq.id)
                        LoadKind.OBJECT -> Load(LoadKind.OBJECT, kg, eq.id)
                        LoadKind.ADDED_UNKNOWN_TARE -> Load(LoadKind.ADDED_UNKNOWN_TARE, kg, eq.id)
                        else -> null
                    }
                    if (load != null && load.valid()) out += s to load
                }
            }
        }
        val cap = if (blocksHard) 2 else 4
        // Tri : station avec exposition fiable récente d'abord (réalisé le plus frais), puis ordre stable du catalogue.
        val ranked = out
            .mapIndexed { index, pair ->
                val exposure = ExerciseProgress.exposures(input.activities, pair.first.exercise, now)
                    .filter { it.usual && it.techniqueKnown }
                    .maxWithOrNull(compareBy<ExerciseExposure> { it.at }.thenBy { it.activity })
                val reliable = exposure?.let { WorkReference.issues(it).isEmpty() } == true
                Triple(pair, if (reliable) 0 else 1 + index, exposure?.at ?: 0L)
            }
            .sortedWith(compareBy<Triple<Pair<Station, Load?>, Int, Long>> { it.second }.thenBy { it.third })
            .map { it.first }
            .take(cap)
        return anatomicallyInterleaved(pack, ranked)
    }

    /**
     * Réarrangement stable : à dominante anatomique égale, deux stations voisines sont
     * séparées par une station d'une autre dominante quand le pool le permet (haut du
     * corps vs bas du corps). Le tri prioritaire est préservé : un échange n'a lieu que
     * dans le respect de l'ordre déjà établi.
     */
    private fun anatomicallyInterleaved(pack: Pack, ranked: List<Pair<Station, Load?>>): List<Pair<Station, Load?>> {
        fun dominant(pair: Pair<Station, Load?>): String {
            val ex = pack.exercises.firstOrNull { it.id == pair.first.exercise } ?: return "inconnu"
            val z = ex.zones
            return when {
                z.any { it in setOf("hanche", "genou", "cheville", "cuisse", "ischios", "fessiers", "mollet", "tibia") } -> "bas"
                z.any { it in setOf("epaule", "coude", "poignet", "thorax", "dos", "bras", "avant_bras") } -> "haut"
                else -> "inconnu"
            }
        }
        val result = ranked.toMutableList()
        for (i in 0 until result.size - 1) {
            if (dominant(result[i]) == "inconnu" || dominant(result[i]) != dominant(result[i + 1])) continue
            val swap = result.indices.drop(i + 2).firstOrNull { dominant(result[it]) != dominant(result[i]) }
            if (swap != null) {
                val tmp = result[i + 1]
                result[i + 1] = result[swap]
                result[swap] = tmp
            }
        }
        return result
    }

    /** Segments de course : trois (avant, entre, après), à l'allure facile déclarée. */
    private fun runSegments(id: String, easy: Int, returnPercent: Int, stationCount: Int): List<Step> {
        val base = (240 + (stationCount - 1).coerceAtLeast(0) * 60) * returnPercent / 100
        fun run(stepId: String, seconds: Int, block: Block, purpose: String) = Step(
            id = stepId, exercise = "run", block = block, sets = 1, seconds = seconds.coerceAtLeast(60), rest = 0,
            paceLow = easy, paceHigh = easy + 20,
            instruction = "Foul\u00e9e naturelle, \u00e9paules d\u00e9tendues ; rester dans la plage affich\u00e9e.",
            purpose = purpose,
        )
        val mid = (base / 3).coerceAtLeast(60)
        return listOf(
            run("$id-run-open", 2 * mid, Block.MAIN, "Course d\u2019ouverture de l\u2019alternance hybride."),
            run("$id-run-mid", mid, Block.MAIN, "Course entre les stations de force."),
            run("$id-run-close", mid, Block.MAIN, "Course de fermeture de l\u2019alternance."),
        )
    }

    private fun dayLabel(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

    private fun interleave(runs: List<Step>, stations: List<Step>): List<Step> =
        buildList {
            if (runs.isNotEmpty()) add(runs[0])
            stations.forEachIndexed { i, s ->
                add(s)
                runs.getOrNull(i + 1)?.let(::add)
            }
        }

    private fun warmup(id: String, easy: Int) = listOf(
        Step("$id-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
            instruction = "Marcher progressivement, sans charge ajout\u00e9e.", purpose = "\u00c9lever progressivement l\u2019activit\u00e9."),
        Step("$id-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
            instruction = "Mobiliser chaque cheville sans d\u00e9coller le talon.", purpose = "Pr\u00e9parer chevilles et appuis."),
        Step("$id-jog", "run", Block.WARMUP, 1, seconds = 300, rest = 0, paceLow = easy + 45, paceHigh = easy + 65,
            instruction = "Trottiner en gardant une conversation facile.", purpose = "Pr\u00e9parer la course sans fatigue recherch\u00e9e."),
        Step("$id-wall", "wall_slide", Block.WARMUP, 1, reps = 8, rest = 15,
            instruction = "Mobiliser les \u00e9paules au mur, lentement, sans forcer.", purpose = "Pr\u00e9parer les \u00e9paules des stations."),
    )

    private fun cooldown(id: String, easy: Int) = listOf(
        Step("$id-hip", "hip90", Block.MOBILITY, 1, seconds = 180, rest = 0, perSide = true,
            instruction = "Mobilit\u00e9 douce des hanches et chevilles, sans forcer une amplitude.", purpose = "Conserver la mobilit\u00e9 apr\u00e8s l\u2019effort."),
        Step("$id-core", "dead_bug", Block.CORE, 2, reps = 6, rest = 30, perSide = true, tempo = "3111", rir = 4,
            instruction = "Plaquer doucement le bas du dos et alterner sans pr\u00e9cipitation.", purpose = "Entretenir le contr\u00f4le du tronc."),
        Step("$id-cool", "run", Block.COOLDOWN, 1, seconds = 240, rest = 0, paceLow = easy + 90, paceHigh = easy + 120,
            instruction = "Ralentir progressivement, respiration facile.", purpose = "Faire redescendre l\u2019effort."),
        Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
            instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la s\u00e9ance."),
    )
}
