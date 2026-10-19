package com.programmesport

/**
 * CW-ENGINES-002 (CV-MOTEURS-1 §2, CV-SEANCE-1, CV-SEANCE-5) — PRESCRIPTION TYPÉE PAR ÉTAPE.
 *
 * Chaque étape expose son RÔLE (échauffement, travail, segment de course, station, tronc,
 * mobilité, retour au calme), son EFFORT et son TYPE de travail, la FORME de sa dose (durée
 * d'affilée, séries chronométrées, répétitions, distance), son allure chiffrée avec sa BASE,
 * sa charge avec sa CONVENTION et son unité (ou « poids du corps » explicite), la charge
 * PORTÉE d'une marche chargée (jamais confondue avec le poids du corps), le repos, le tempo et
 * la réserve (RIR) — sans jamais analyser un titre ni une consigne.
 *
 * Le rôle, l'effort et la base de l'allure viennent du moteur qui a construit l'étape
 * ([Intent], émis à la source). Sans intention du moteur, le rôle se déduit du SEUL bloc et
 * l'effort reste [Effort.UNKNOWN] : jamais une intensité devinée.
 *
 * Pur : ne modifie aucun [Step], aucun [Plan] ; les prescriptions sont une lecture.
 */
object StepPrescriptions {

    enum class Role { WARMUP, WORK, RUN_SEGMENT, STATION, CORE, MOBILITY, COOLDOWN }

    /** Effort voulu par le moteur (pas la priorité de programmation). */
    enum class Effort { VERY_EASY, EASY, MODERATE, SUSTAINED, HARD, UNKNOWN }

    enum class WorkType {
        EASY_RUN, TEMPO, THRESHOLD, SHORT_INTERVALS, LONG_INTERVALS, VMA, LONG_RUN,
        ENDURANCE, PERCEIVED_INTERVALS, HILLY,
        STRENGTH, MOBILITY,
        HYBRID_RUN, HYBRID_STATION,
    }

    /** Forme de la dose, lue des champs du Step (jamais du texte). */
    enum class DoseKind {
        /** Une seule série chronométrée : « 30 min d'affilée ». */
        CONTINUOUS_DURATION,
        /** Plusieurs séries chronométrées (fractionné, gainage). */
        TIMED_SETS,
        REPETITIONS,
        DISTANCE,
        UNSPECIFIED,
    }

    enum class PaceBasis { DECLARED_EASY_PACE, DEFAULT_PRUDENT_PACE, LEGER_TEST, COOPER_ESTIMATE }

    data class Pace(
        val lowSecondsPerKm: Int,
        val highSecondsPerKm: Int,
        /** `null` : le moteur n'a pas dit d'où vient l'allure. */
        val basis: PaceBasis?,
        val basisAt: Long? = null,
        val zone: RunTrainingZones.ZoneKind? = null,
    )

    enum class LoadConvention {
        BODYWEIGHT, TOTAL_WITH_BAR, PAIR_PER_HAND, OBJECT, MACHINE_DISPLAYED,
        ADDED_UNKNOWN_TARE, BODYWEIGHT_PLUS, BAND, TO_CHOOSE_ON_EQUIPMENT,
    }

    enum class LoadBasis { REFERENCE_EXPOSURE, CONFIRMED_EQUIPMENT, PROGRESSION, CATALOGUE, UNKNOWN_TO_CHOOSE, NOT_APPLICABLE }

    data class LoadPrescription(
        val load: Load,
        val convention: LoadConvention,
        /** « kg » quand une masse est chiffrée ; `null` pour le poids du corps, un élastique ou une charge inconnue. */
        val unit: String?,
        /** `true` : la valeur est connue ; `false` : à choisir (jamais 0 kg). */
        val known: Boolean,
        /** `null` : le moteur n'a pas dit d'où vient la charge. */
        val basis: LoadBasis?,
    )

    enum class CarriedBasis { FROM_REFERENCE, UNKNOWN }

    /** Charge PORTÉE (sac) d'une marche chargée : distincte de la charge de l'exercice. */
    data class CarriedLoad(
        val kg: Double?,
        val basis: CarriedBasis,
        val referenceId: String? = null,
        val referenceAt: Long? = null,
        /** Plafond prudent donné quand la charge est inconnue (% du poids du corps). */
        val maxBodyweightPercent: Int? = null,
    )

    /** Ce que le moteur sait de l'étape qu'il a construite. */
    data class Intent(
        val role: Role,
        val effort: Effort,
        val workType: WorkType? = null,
        val paceBasis: PaceBasis? = null,
        val paceBasisAt: Long? = null,
        val zone: RunTrainingZones.ZoneKind? = null,
        val loadBasis: LoadBasis? = null,
        val carried: CarriedLoad? = null,
    )

    data class Prescription(
        val stepId: String,
        val exerciseId: String,
        val block: Block,
        val role: Role,
        val effort: Effort,
        val workType: WorkType?,
        /** `true` si rôle et effort viennent du moteur, `false` s'ils sont déduits du seul bloc. */
        val fromEngine: Boolean,
        val dose: DoseKind,
        val sets: Int,
        val reps: Int?,
        val seconds: Int?,
        val distanceM: Double?,
        val perSide: Boolean,
        val restSeconds: Int,
        val tempo: String?,
        val rir: Int?,
        val pace: Pace?,
        val load: LoadPrescription,
        val carried: CarriedLoad?,
        val hard: Boolean,
    )

    fun convention(load: Load): LoadConvention = when (load.kind) {
        LoadKind.BODYWEIGHT -> LoadConvention.BODYWEIGHT
        LoadKind.BAR_TOTAL -> LoadConvention.TOTAL_WITH_BAR
        LoadKind.PAIR -> LoadConvention.PAIR_PER_HAND
        LoadKind.OBJECT -> LoadConvention.OBJECT
        LoadKind.MACHINE -> LoadConvention.MACHINE_DISPLAYED
        LoadKind.ADDED_UNKNOWN_TARE -> LoadConvention.ADDED_UNKNOWN_TARE
        LoadKind.BODYWEIGHT_PLUS -> LoadConvention.BODYWEIGHT_PLUS
        LoadKind.BAND -> LoadConvention.BAND
        LoadKind.EQUIPMENT_UNKNOWN -> LoadConvention.TO_CHOOSE_ON_EQUIPMENT
    }

    fun dose(step: Step): DoseKind = when {
        step.reps != null -> DoseKind.REPETITIONS
        step.seconds != null && step.sets <= 1 -> DoseKind.CONTINUOUS_DURATION
        step.seconds != null -> DoseKind.TIMED_SETS
        step.distanceM != null -> DoseKind.DISTANCE
        else -> DoseKind.UNSPECIFIED
    }

    /** Rôle déduit du SEUL bloc quand le moteur ne dit rien (effort : inconnu). */
    fun roleOfBlock(block: Block): Role = when (block) {
        Block.WARMUP -> Role.WARMUP
        Block.MAIN -> Role.WORK
        Block.CORE -> Role.CORE
        Block.MOBILITY -> Role.MOBILITY
        Block.COOLDOWN -> Role.COOLDOWN
    }

    fun of(step: Step, intent: Intent?): Prescription {
        val known = when (step.load.kind) {
            LoadKind.BODYWEIGHT, LoadKind.BAND -> true
            LoadKind.EQUIPMENT_UNKNOWN -> false
            else -> step.load.kg != null
        }
        val unit = if (step.load.kg != null && step.load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND)) "kg" else null
        val pace = step.paceLow?.let { low ->
            Pace(low, step.paceHigh ?: low, intent?.paceBasis, intent?.paceBasisAt, intent?.zone)
        }
        return Prescription(
            stepId = step.id,
            exerciseId = step.exercise,
            block = step.block,
            role = intent?.role ?: roleOfBlock(step.block),
            effort = intent?.effort ?: Effort.UNKNOWN,
            workType = intent?.workType,
            fromEngine = intent != null,
            dose = dose(step),
            sets = step.sets,
            reps = step.reps,
            seconds = step.seconds,
            distanceM = step.distanceM,
            perSide = step.perSide,
            restSeconds = step.rest,
            tempo = step.tempo,
            rir = step.rir,
            pace = pace,
            load = LoadPrescription(step.load, convention(step.load), unit, known, intent?.loadBasis),
            carried = intent?.carried,
            hard = step.hard,
        )
    }

    /** Toutes les étapes du plan, dans l'ordre du plan ; une étape sans intention est dite déduite. */
    fun of(plan: Plan, intents: Map<String, Intent> = emptyMap()): List<Prescription> =
        plan.steps.map { of(it, intents[it.id]) }
}
