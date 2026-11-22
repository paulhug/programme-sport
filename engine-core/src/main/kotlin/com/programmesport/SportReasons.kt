package com.programmesport

/**
 * CW-ENGINES-002 (CV-MOTEURS-1 §1) — CAUSES ET DÉCISIONS TYPÉES DES MOTEURS SPORT À LA DEMANDE.
 *
 * Problème : l'Experience reconnaissait des PHRASES françaises des moteurs pour savoir pourquoi
 * une séance est refusée, raccourcie ou modifiée ; une retouche de phrase cassait l'écran sans
 * changer la décision. Ce module donne à chaque refus et à chaque avis un CODE stable, une
 * NATURE (refus, voie de sortie, ajustement, information), les FAITS réellement disponibles et,
 * quand le moteur la connaît, l'ALTERNATIVE. La phrase historique est conservée telle quelle
 * dans [Reason.legacyText] : les anciens chemins (`blockers`, `notices` en chaînes) restent
 * strictement identiques et chaque chaîne historique a exactement UNE raison typée, dans le
 * même ordre.
 *
 * Règles :
 * - émis À LA SOURCE, au point exact où le moteur décide (jamais déduit d'une phrase) ;
 * - inconnu reste inconnu : un fait absent est `null` (ou liste vide), jamais 0 ni un défaut ;
 * - les unités sont dans le NOM du champ (`…Minutes`, `…Seconds`, `…Kg`, `…SecondsPerKm`) ;
 *   une charge reste un [Load] typé (convention comprise : barre, paire, machine, poids du corps…) ;
 * - aucune formulation produit ici : Claude écrit les mots, Codex raccorde.
 *
 * Pur : aucune horloge, aucun réseau, aucune écriture.
 */
object SportReasons {

    /** Moteur qui a pris la décision. */
    enum class Engine { SESSION_ON_DEMAND, MULTISPORT_ON_DEMAND, RUN_SESSIONS_ON_DEMAND, HYROX_PROGRAMS }

    /** Nature d'une raison. */
    enum class Kind {
        /** Aucune séance n'est produite pour cette raison. */
        REFUSAL,
        /** Ligne de refus qui décrit la voie de sortie réellement disponible (porte une [Alternative]). */
        GUIDANCE,
        /** La séance existe mais diffère de la demande (plus courte, étape retirée ou remplacée, volume borné). */
        ADJUSTMENT,
        /** Base ou convention de la prescription (référence utilisée, règle du pack, charge inconnue dite). */
        INFORMATION,
    }

    /** Code stable : l'Experience associe un code à ses mots et à son action, jamais une phrase. */
    enum class Code(val kind: Kind) {
        // — refus communs —
        INVALID_DURATION(Kind.REFUSAL),
        /** Type de séance multisport non applicable à la discipline (ex. HILLY_WALK hors marche/ruck, validation Android). */
        SESSION_TYPE_NOT_APPLICABLE(Kind.REFUSAL),
        CONTRADICTORY_EQUIPMENT_REQUEST(Kind.REFUSAL),
        DISCIPLINE_EXCLUDED_TODAY(Kind.REFUSAL),
        SESSION_ALREADY_ACTIVE(Kind.REFUSAL),
        PROPOSAL_DECLINED_TODAY(Kind.REFUSAL),
        RED_FLAG_PAIN(Kind.REFUSAL),
        RESTRICTION_NO_RUN_OR_IMPACT(Kind.REFUSAL),
        PAIN_ZONE_BLOCKS_DISCIPLINE(Kind.REFUSAL),
        DISCIPLINE_PAUSED(Kind.REFUSAL),
        EQUIPMENT_NOT_CONFIRMED(Kind.REFUSAL),
        POOL_NOT_CONFIRMED(Kind.REFUSAL),
        BUDGET_TOO_SHORT(Kind.REFUSAL),
        NO_MAIN_EXERCISE_LEFT(Kind.REFUSAL),
        BLOCK_FULLY_RESTRICTED(Kind.REFUSAL),
        FOCUS_NOT_COVERED(Kind.REFUSAL),
        NO_TEMPLATE(Kind.REFUSAL),
        SAFETY_REFUSAL(Kind.REFUSAL),
        ANATOMICAL_LOAD_HIGH(Kind.REFUSAL),
        BODYWEIGHT_ONLY_CONFLICT(Kind.REFUSAL),
        PLAN_INVALID(Kind.REFUSAL),
        CLIMBING_NOT_PRESCRIBABLE(Kind.REFUSAL),
        SWIM_INTERVALS_UNSUPPORTED(Kind.REFUSAL),
        // — course —
        RUN_REFERENCE_MISSING(Kind.REFUSAL),
        RUN_KIND_NOT_PRESCRIBABLE(Kind.REFUSAL),
        LONG_RUN_NO_BASE(Kind.REFUSAL),
        LONG_RUN_BASE_TOO_SHORT(Kind.REFUSAL),
        // — HYROX —
        HYROX_GOAL_REQUIRED(Kind.REFUSAL),
        EASY_PACE_MISSING(Kind.REFUSAL),
        RECOVERY_REDUCES_HYBRID(Kind.REFUSAL),
        NO_STATION_COMPATIBLE(Kind.REFUSAL),
        // — voies de sortie —
        GUIDANCE_TAKE_RUN_TEST(Kind.GUIDANCE),
        GUIDANCE_EASY_RUN_AVAILABLE(Kind.GUIDANCE),
        GUIDANCE_SWIM_REFERENCES_MISSING(Kind.GUIDANCE),
        // — ajustements —
        SESSION_EQUIPMENT_NONE_IN_CATALOG(Kind.ADJUSTMENT),
        PAIN_SUBSTITUTION(Kind.ADJUSTMENT),
        PAIN_STEP_REMOVED(Kind.ADJUSTMENT),
        PAIN_STEP_REMOVED_REPLACEMENT_LOAD_UNKNOWN(Kind.ADJUSTMENT),
        EQUIPMENT_STEP_REMOVED(Kind.ADJUSTMENT),
        BODYWEIGHT_ONLY_STEP_REMOVED(Kind.ADJUSTMENT),
        HARD_STEP_REMOVED_FOR_RECOVERY(Kind.ADJUSTMENT),
        DURATION_BELOW_BUDGET(Kind.ADJUSTMENT),
        /**
         * Écart de durée EXPLIQUÉ : les deux nombres (demandé, proposé), la cause PRÉCISE du
         * plafonnement et ce qu'il faut mesurer ou confirmer pour obtenir une séance plus
         * complète. Une prise de repères courte n'est jamais présentée comme une séance de la
         * durée demandée.
         */
        CALIBRATION_DURATION_SHORT(Kind.ADJUSTMENT),
        LONG_RUN_CAPPED(Kind.ADJUSTMENT),
        HYBRID_RECOVERY_NO_LOADED_STATION(Kind.ADJUSTMENT),
        HYBRID_VOLUME_CAPPED(Kind.ADJUSTMENT),
        STATION_LOAD_PROGRESSION(Kind.ADJUSTMENT),
        STATION_REPS_PROGRESSION(Kind.ADJUSTMENT),
        STATION_EXCLUDED(Kind.ADJUSTMENT),
        // — informations —
        BUDGET_ABOVE_SETTINGS(Kind.INFORMATION),
        BUDGET_FROM_SETTINGS(Kind.INFORMATION),
        SPORTS_EXCLUDED_TODAY(Kind.INFORMATION),
        EQUIPMENT_UNKNOWN_TO_CATALOG(Kind.INFORMATION),
        SESSION_EQUIPMENT_CONFIRMED(Kind.INFORMATION),
        SESSION_EQUIPMENT_NOT_PERMANENT(Kind.INFORMATION),
        VOLUME_FROM_DEMONSTRATED_CAPACITY(Kind.INFORMATION),
        /**
         * Des mouvements RÉELS du catalogue ont été ajoutés pour servir le budget demandé :
         * la séance est plus complète sans qu'aucune série n'ait été gonflée.
         */
        CATALOGUE_MOVEMENTS_ADDED(Kind.INFORMATION),
        /**
         * DISCLOSURE du squelette de référence (ex. « aucune allure enregistrée ») : la
         * précision du moteur remonte telle quelle, jamais effacée par la composition.
         */
        SKELETON_DISCLOSURE(Kind.INFORMATION),
        LOAD_UNKNOWN_EQUIPMENT(Kind.INFORMATION),
        LOAD_BODYWEIGHT_NO_REFERENCE(Kind.INFORMATION),
        LOAD_FROM_REFERENCE(Kind.INFORMATION),
        /** Charge d'une exposition antérieure dont la masse n'est pas confirmée dans le matériel du jour (LoadKind.EQUIPMENT_UNKNOWN, Android) : à choisir et saisir. */
        LOAD_REFERENCE_NOT_CONFIRMED(Kind.INFORMATION),
        COVERAGE_PULL_MISSING(Kind.INFORMATION),
        COVERAGE_COMPLETE(Kind.INFORMATION),
        GOAL_HARD_WORK_SUSPENDED(Kind.INFORMATION),
        RUN_ZONES_FROM_LEGER(Kind.INFORMATION),
        RUN_ZONES_FROM_COOPER_ESTIMATE(Kind.INFORMATION),
        EASY_PACE_DEFAULT(Kind.INFORMATION),
        LONG_RUN_EASY_PACE_BASIS(Kind.INFORMATION),
        VOLUME_PRUDENT_NO_REFERENCE(Kind.INFORMATION),
        VOLUME_FROM_REFERENCE(Kind.INFORMATION),
        CARRIED_LOAD_FROM_REFERENCE(Kind.INFORMATION),
        CARRIED_LOAD_UNKNOWN(Kind.INFORMATION),
        INTERVALS_BY_PERCEPTION(Kind.INFORMATION),
        TERRAIN_UNKNOWN(Kind.INFORMATION),
        BIKE_NO_POWER_ZONES(Kind.INFORMATION),
        SUPERVISED_POOL_RULE(Kind.INFORMATION),
        HYBRID_FORMAT(Kind.INFORMATION),
        HYBRID_NO_REDUCTION(Kind.INFORMATION),
        RECOVERY_EXPLANATION(Kind.INFORMATION),
        STATION_DOSE_FROM_REFERENCE(Kind.INFORMATION),
        STATION_DOSE_DEFAULT(Kind.INFORMATION),
    }

    /** Action que l'Experience peut proposer : le moteur dit laquelle existe, Claude dit les mots. */
    enum class Action {
        RECORD_FREE_PRACTICE,
        CREATE_HYROX_GOAL,
        SET_EASY_PACE,
        TAKE_RUN_TEST,
        SWITCH_TO_EASY_RUN,
        BUILD_EASY_RUN_BASE,
        REQUEST_AT_LEAST_MINUTES,
        RESUME_OR_STOP_SESSION,
        CONFIRM_EQUIPMENT_FOR_SESSION,
        CONFIRM_SUPERVISED_POOL,
        WIDEN_EQUIPMENT,
        REQUEST_MOBILITY,
        CHOOSE_OTHER_DISCIPLINE,
        REACTIVATE_DISCIPLINE,
        CONSULT_PROFESSIONAL,
        ENTER_CARRIED_LOAD_AT_END,
        ENTER_LOAD_USED,
    }

    data class Alternative(
        val action: Action,
        val minutes: Int? = null,
        val sport: String? = null,
        val runKind: RunSessionsOnDemand.Kind? = null,
    )

    /** Nature d'une référence citée. */
    enum class ReferenceKind { ACTIVITY, EXERCISE_EXPOSURE, LEGER_TEST, COOPER_ESTIMATE, DECLARED_SETTING, CATALOGUE_DEFAULT, TEN_KM_TEST }

    /** Référence datée : identifiant, date, provenance, admissibilité — chaque champ inconnu reste `null`. */
    data class Reference(
        val kind: ReferenceKind,
        val id: String? = null,
        val at: Long? = null,
        val provenance: Origin? = null,
        val admissibility: ActiveDuration.Admissibility? = null,
        val continuityDemonstrated: Boolean? = null,
    )

    /** Faits d'une raison. Unité dans le nom ; inconnu = `null` / liste vide. */
    data class Facts(
        val sport: String? = null,
        val sports: List<String> = emptyList(),
        val exerciseId: String? = null,
        val replacementExerciseId: String? = null,
        val stepId: String? = null,
        val block: Block? = null,
        val equipmentIds: List<String> = emptyList(),
        val painIds: List<String> = emptyList(),
        val bodyZones: List<String> = emptyList(),
        val goalIds: List<String> = emptyList(),
        val requestedMinutes: Int? = null,
        val budgetMinutes: Int? = null,
        val settingsMinutes: Int? = null,
        val estimatedMinutes: Int? = null,
        val requiredMinutes: Int? = null,
        val minMinutes: Int? = null,
        val maxMinutes: Int? = null,
        val referenceSeconds: Long? = null,
        val requiredSeconds: Long? = null,
        val plannedSeconds: Long? = null,
        val capSeconds: Long? = null,
        val factor: Double? = null,
        val percent: Int? = null,
        val gapDays: Int? = null,
        val maxAgeDays: Int? = null,
        val reference: Reference? = null,
        val load: Load? = null,
        val previousLoad: Load? = null,
        val carriedKg: Double? = null,
        val maxCarriedBodyweightPercent: Int? = null,
        val sets: Int? = null,
        val reps: Int? = null,
        val workSeconds: Int? = null,
        val restSeconds: Int? = null,
        val rounds: Int? = null,
        val rir: Int? = null,
        val paceSecondsPerKm: Int? = null,
        val vmaMetersPerSecond: Double? = null,
        val runKind: RunSessionsOnDemand.Kind? = null,
        val multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
        val focus: SessionFocus? = null,
        /** Étape de reprise, dans les mots du moteur (`CoachRecovery`) : diagnostic, pas un texte produit. */
        val recoveryStage: String? = null,
        val evidenceIds: List<String> = emptyList(),
        /** Détail technique du moteur (erreur de sécurité, du validateur) : diagnostic seulement. */
        val detail: String? = null,
    )

    /** Une raison typée. [legacyText] est la phrase historique exacte, inchangée. */
    data class Reason(
        val engine: Engine,
        val code: Code,
        val legacyText: String,
        val facts: Facts = Facts(),
        val alternative: Alternative? = null,
    ) {
        val kind: Kind get() = code.kind
    }

    /**
     * Journal à double écriture utilisé à l'intérieur des moteurs : chaque ajout écrit la
     * phrase historique ET sa raison typée, dans le même ordre — l'égalité
     * `reasons.map { it.legacyText } == texts` est vraie par construction.
     */
    internal class Trace {
        val reasons = mutableListOf<Reason>()
        val texts: List<String> get() = reasons.map { it.legacyText }
        fun isEmpty() = reasons.isEmpty()
        fun isNotEmpty() = reasons.isNotEmpty()
        val size get() = reasons.size
        fun add(reason: Reason) { reasons += reason }
        fun addAll(other: List<Reason>) { reasons += other }
        /** Même sémantique que `List<String>.distinct()` sur les phrases historiques. */
        fun distinct(): List<Reason> = reasons.distinctBy { it.legacyText }
    }

    internal fun List<Reason>.texts(): List<String> = map { it.legacyText }
}
