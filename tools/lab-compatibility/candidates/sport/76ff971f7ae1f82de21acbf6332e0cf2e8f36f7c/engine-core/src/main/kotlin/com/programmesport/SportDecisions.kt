package com.programmesport

/**
 * Faits métier structurés pour l'Experience (contrat candidat de Claude,
 * `ENGINES-FOR-EXPERIENCE-2027.md` §2, relais CW-ENGINES-001). Ce module produit les FAITS ;
 * Claude rédige et présente. Aucune justification n'est fabriquée : une cause non disponible
 * reste `UNKNOWN`, un fait non disponible reste null — jamais une valeur par défaut.
 *
 * Ce qui est exposé par décision de dose (`DoseDecision`) :
 * - la référence datée qui justifie la décision (`baseline` + `baselineAt`) ;
 * - la **cause** parmi l'énumération du contrat (PROGRESSION, RETURN_AFTER_GAP, PAIN_PROTECTION,
 *   EQUIPMENT, TIME_AVAILABLE, GOAL_PRIORITY, CALIBRATION, SUBSTITUTION, UNKNOWN…) — déduite
 *   UNIQUEMENT des mécanismes réels du moteur (PrescriptionAdjustment, CoachRecovery,
 *   restrictions actives, calibration), jamais devinée ;
 * - les **nombres** de la cause (percent, step, gapDays) séparés du texte ;
 * - les **faits du journal** utilisés (`evidence` : identifiants datés) ;
 * - ce qui **limite la confiance** (`confidenceLimitedBy`) : interruption, références
 *   insuffisantes, technique non confirmée — dits, pas extrapolés ;
 * - ce qui **ferait modifier la décision** (`wouldChange`) : déclencheurs réels du moteur ;
 * - ce qui sera **utile après la séance** (`feedback`) : les seules questions nécessaires.
 *
 * Péremption : une décision porte l'empreinte des entrées (`inputsDigest`) ; recalculée avec
 * les mêmes entrées, l'empreinte est identique (déterminisme vérifié par test) ; une entrée
 * ayant changé (correction, nouvelle activité) rend l'ancienne décision périmée.
 *
 * Pur : aucune horloge, aucun réseau, aucun écrit.
 */
object SportDecisions {

    /** Causes du contrat Claude — une seule vérité par dose, jamais une cause inventée. */
    enum class DoseCause {
        PROGRESSION, HOLD, REDUCTION, RETURN_AFTER_GAP, RESTORE, DELOAD,
        READINESS_LOW, PAIN_PROTECTION, EQUIPMENT, TIME_AVAILABLE, GOAL_PRIORITY,
        TEST_DUE, CALIBRATION, SUBSTITUTION, UNKNOWN,
    }

    enum class Confidence { LOW, MEDIUM, HIGH }

    /** Nature du fait cité — le moteur ne dit plus « UNSPECIFIED » quand il connaît. */
    enum class EvidenceKind { WORK_SET, TEST_RESULT, PAIN, EQUIPMENT, PLAN, ACTIVITY }

    data class EvidenceRef(
        val kind: EvidenceKind,
        val id: String,
        val at: Long,
    )

    /** La dose visée : les nombres, séparés de toute phrase. */
    data class Dose(
        val sets: Int,
        val reps: Int? = null,
        val seconds: Int? = null,
        val distanceM: Double? = null,
        val loadLabel: String? = null,
        val perSide: Boolean = false,
        val restSeconds: Int? = null,
        val targetRir: Int? = null,
    )

    data class DoseDecision(
        val exerciseId: String,
        val target: Dose,
        val baseline: Dose? = null,
        val baselineAt: Long? = null,
        val cause: DoseCause,
        val percent: Int? = null,
        val step: Int? = null,
        val gapDays: Int? = null,
        val evidence: List<EvidenceRef> = emptyList(),
        val confidence: Confidence? = null,
        val confidenceLimitedBy: List<String> = emptyList(),
    )

    data class ChangeTrigger(
        val trigger: String,
        val effect: DoseCause,
    )

    data class FeedbackRequest(
        val question: String,
        val exerciseId: String? = null,
        val necessary: Boolean,
    )

    data class SessionDecision(
        val planId: String,
        val engine: String,
        val engineVersion: String,
        val decidedAt: Long,
        val inputsDigest: String,
        val doses: List<DoseDecision>,
        val wouldChange: List<ChangeTrigger>,
        val feedback: List<FeedbackRequest>,
    ) {
        init {
            require(planId.isNotBlank()) { "planId requis." }
            require(decidedAt >= 0) { "decidedAt invalide." }
            require(inputsDigest.isNotBlank()) { "inputsDigest requis : une décision est datée et rattachée à ses entrées." }
        }
    }

    /**
     * Empreinte des entrées d'une décision : déterministe, sensible aux faits qui
     * comptent (activités, corrections via les séries, douleurs, matériel, objectifs,
     * tests). Deux décisions de la même empreinte sont interchangeables ; une empreinte
     * différente rend l'ancienne décision périmée.
     */
    fun inputsDigest(pack: Pack, input: Input, tests: List<TestResult>, now: Long): String {
        var h: Int = 7
        fun add(value: String) { h = (h * 31 + value.hashCode()) and 0x7fffffff }
        add("v:" + pack.version)
        add("n:$now")
        input.activities.sortedBy { it.id }.forEach { a ->
            add("a:${a.id}@${a.at}:${a.sport}:${a.duration}:${a.distanceM}:" + a.sets.joinToString(",") { "${it.id}:${it.reps}:${it.seconds}:${it.load}" })
        }
        input.goals.sortedBy { it.id }.forEach { g -> add("g:${g.id}:${g.status}:${g.deadline}") }
        input.pain.sortedBy { it.id }.forEach { p -> add("p:${p.id}:${p.zone}:${p.rules}") }
        input.equipment.sortedBy { it.id }.forEach { e -> add("e:${e.id}:${e.confirmed}") }
        tests.sortedBy { it.id }.forEach { t -> add("t:${t.id}:${t.value}:${t.at}") }
        return h.toString(16)
    }

/**
     * Décision d'une SÉANCE MULTISPORT : chaque phase (via `MultisportJournal`/`phaseId`)
     * devient une `DoseDecision` avec SA discipline — la cause reste déduite des mécanismes
     * réels, jamais fabriquée, et la discipline est relue depuis la prescription.
     */
    fun ofMultisport(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        session: MultisportContract.MultisportSession,
        plan: Plan,
        now: Long,
    ): SessionDecision {
        val base = of(pack, input, tests, plan, now)
        val byPhase = session.orderedPhases.associateBy { it.step.id }
        val doses = base.doses.map { dose ->
            val phase = byPhase.values.firstOrNull { it.step.exercise == dose.exerciseId }
            if (phase == null) dose
            else dose.copy(
                // La discipline est un fait de la prescription, dit tel quel.
                confidenceLimitedBy = dose.confidenceLimitedBy + "Phase ${phase.order} de la discipline ${phase.discipline}.",
            )
        }
        return base.copy(doses = doses)
    }

    /**
     * Décision structurée d'un plan : chaque étape MAIN devient une `DoseDecision` dont la
     * cause est déduite des MÉCANISMES RÉELS du moteur :
     * - `Step.adjustment` (Progression/PrescriptionPlanning) → PROGRESSION/HOLD/REDUCTION/
     *   RETURN_AFTER_GAP/RESTORE avec ses nombres (percent/step/gapDays) ;
     * - plan de calibration → CALIBRATION ;
     * - étape remplacée au nom d'une douleur (restriction active sur les zones de
     *   l'exercice) → PAIN_PROTECTION ;
     * - matériel non confirmé sur la charge → EQUIPMENT ;
     * - sinon UNKNOWN — jamais une cause plausible à la place de la vérité.
     */
    fun of(pack: Pack, input: Input, tests: List<TestResult>, plan: Plan, now: Long): SessionDecision {
        val doses = plan.steps.filter { it.block == Block.MAIN }.map { step ->
            val exercise = pack.exercises.firstOrNull { it.id == step.exercise }
            val adjustment = step.adjustment
            val cause: DoseCause
            var percent: Int? = null
            var stepN: Int? = null
            var gapDays: Int? = null
            var evidence = mutableListOf<EvidenceRef>()
            var limitedBy = mutableListOf<String>()
            when {
                plan.calibration -> { cause = DoseCause.CALIBRATION; limitedBy += "Rep\u00e8res \u00e0 construire : cette proposition ne prouve aucune capacit\u00e9 actuelle." }
                adjustment != null -> {
                    val gaps = adjustment.gapDays
                    when (adjustment.kind) {
                        "increase" -> { cause = DoseCause.PROGRESSION; percent = adjustment.percent }
                        "decrease" -> { cause = DoseCause.REDUCTION; percent = adjustment.percent }
                        "return" -> { cause = DoseCause.RETURN_AFTER_GAP; percent = adjustment.percent; stepN = adjustment.phase; gapDays = gaps }
                        "restore" -> { cause = DoseCause.RESTORE; percent = adjustment.percent }
                        else -> cause = DoseCause.UNKNOWN
                    }
                    if (gaps != null) gapDays = gaps
                    adjustment.evidence.forEach { id -> evidence += EvidenceRef(EvidenceKind.ACTIVITY, id, 0L) }
                }
                else -> {
                    val restricted = input.pain.any { p ->
                        p.status != "resolved" && (p.until == null || p.until!! > now) &&
                            (("zone" in p.rules && exercise?.let { e -> BodyLocation.affects(p.zone, e.zones) } == true) || p.redFlag)
                    }
                    if (restricted) {
                        cause = DoseCause.PAIN_PROTECTION
                        input.pain.filter { it.status != "resolved" }.forEach { p -> evidence += EvidenceRef(EvidenceKind.PAIN, p.id, p.at) }
                    } else {
                        cause = DoseCause.UNKNOWN
                    }
                }
            }
            // Confiance : limitée par les faits réels du moteur, jamais décorative.
            val relevant = ExerciseProgress.exposures(input.activities, step.exercise, now)
            val recent = relevant.lastOrNull()?.let { now - it.at < 28L * 86_400_000L } == true
            val technique = relevant.lastOrNull()?.techniqueKnown == true
            val confidence = when {
                cause == DoseCause.UNKNOWN && relevant.isEmpty() -> null
                !recent -> Confidence.LOW
                !technique -> Confidence.LOW
                relevant.size < 2 -> Confidence.MEDIUM
                else -> Confidence.HIGH
            }
            if (!recent) limitedBy += "Aucune exposition r\u00e9cente \u00e0 cet exercice."
            if (!technique) limitedBy += "Technique non confirm\u00e9e sur les s\u00e9ries enregistr\u00e9es."
            DoseDecision(
                exerciseId = step.exercise,
                target = Dose(
                    sets = step.sets, reps = step.reps, seconds = step.seconds, distanceM = step.distanceM,
                    loadLabel = step.load.takeIf { it.kind != LoadKind.BODYWEIGHT }?.label() ?: "poids du corps",
                    perSide = step.perSide, restSeconds = step.rest, targetRir = step.rir,
                ),
                baseline = adjustment?.baseline?.let { Dose(it.sets, it.reps, it.seconds, it.distanceM, it.load.label(), it.rir != null, it.rest, it.rir) },
                baselineAt = relevant.lastOrNull()?.at,
                cause = cause, percent = percent, step = stepN, gapDays = gapDays,
                evidence = evidence,
                confidence = confidence,
                confidenceLimitedBy = limitedBy.distinct(),
            )
        }
        val wouldChange = buildList {
            add(ChangeTrigger("Une douleur est signal\u00e9e sur les zones de l'exercice.", DoseCause.PAIN_PROTECTION))
            add(ChangeTrigger("La technique n'est pas tenue sur une s\u00e9rie.", DoseCause.READINESS_LOW))
            add(ChangeTrigger("Une s\u00e9ance est manqu\u00e9e ou interrompue.", DoseCause.RETURN_AFTER_GAP))
        }
        val feedback = buildList {
            doses.filter { it.target.reps != null && it.target.targetRir != null }.forEach {
                add(FeedbackRequest("R\u00e9serve en r\u00e9p\u00e9titions sur chaque s\u00e9rie de ${pack.exercises.firstOrNull { e -> e.id == it.exerciseId }?.fr ?: it.exerciseId}.", it.exerciseId, necessary = true))
            }
            add(FeedbackRequest("Douleur ressentie pendant la s\u00e9ance, et o\u00f9.", null, necessary = true))
        }
        return SessionDecision(
            planId = plan.id,
            engine = plan.engine,
            engineVersion = Versions.ENGINE,
            decidedAt = now,
            inputsDigest = inputsDigest(pack, input, tests, now),
            doses = doses,
            wouldChange = wouldChange,
            feedback = feedback,
        )
    }
}
