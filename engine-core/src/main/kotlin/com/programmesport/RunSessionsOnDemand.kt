package com.programmesport

import com.programmesport.StepPrescriptions.Effort
import com.programmesport.StepPrescriptions.Intent
import com.programmesport.StepPrescriptions.LoadBasis
import com.programmesport.StepPrescriptions.PaceBasis
import com.programmesport.StepPrescriptions.Role
import com.programmesport.StepPrescriptions.WorkType

/**
 * SÉANCES DE COURSE À LA DEMANDE, TYPES RÉELS (mission 48).
 *
 * Le moteur possédait déjà de vrais types de séances ([RunSessions]) mais
 * `SessionOnDemand.propose` ne produisait qu'une course facile pour la demande
 * libre. Ce module réutilise les zones et références existantes —
 * [RunTrainingZones] (Luc Léger mesuré vs Cooper estimatif, jamais de VMA
 * inventée) — pour offrir les types réels SANS second moteur et SANS imposer un
 * objectif : une séance libre n'écrit rien, ne crée aucun objectif, ne marque
 * aucune performance.
 *
 * Types : EASY (défaut = comportement cp46/47B exact), TEMPO, THRESHOLD,
 * SHORT_INTERVALS, LONG_INTERVALS, VMA, LONG_RUN. HILLS reste refusé sans
 * relief réel (aucune pente fictive) — contrat futur Outdoor documenté au
 * checkpoint.
 *
 * Règles de vérité :
 * - types VMA-dépendants (tempo, seuil, fractionnés, VMA) : refus honnête sans
 *   référence admissible, avec la voie de calibration réellement disponible
 *   (Luc Léger ou Cooper) — aucune boucle de confirmations imposée ;
 * - EASY et LONG_RUN ne dépendent PAS d'une VMA : l'allure facile RÉELLEMENT
 *   déclarée (réglages) suffit ; sans elle, plage prudente dite comme telle
 *   (comportement cp46) ;
 * - LONG_RUN (correctif de la rigidité) : durée bornée par la dernière sortie
 *   continue DÉMONTRÉE (facteur prudent × 1,25, plafonnée par la demande et la
 *   récupération) — une demande de 35 min ne reçoit JAMAIS 70 min artificielles ;
 *   sans historique suffisant, format prudent ou limitation expliquée ;
 * - toute portion courue porte une allure chiffrée (échauffement, efforts,
 *   récupérations en courant, retour au calme) ;
 * - douleurs no_run/no_impact/red flag : refus nommé, identique au moteur.
 */
object RunSessionsOnDemand {

    /** D37 only transforms the explicitly supplied outing; no builder or automatic adoption is invoked. */
    fun technicalDescent(existing: com.programmesport.chemin.c5.D37ExistingEasyOuting, journal: SelfJournal, now: Long,
        request: com.programmesport.chemin.c5.TechnicalDescent.Request): com.programmesport.chemin.c5.D37PracticeReport =
        com.programmesport.chemin.c5.TechnicalDescent.apply(existing, journal, now, request)

    fun nightRehearsal(existing: com.programmesport.chemin.c5.D37ExistingEasyOuting, journal: SelfJournal, now: Long,
        request: com.programmesport.chemin.c5.NightRehearsal.Request): com.programmesport.chemin.c5.D37PracticeReport =
        com.programmesport.chemin.c5.NightRehearsal.apply(existing, journal, now, request)

    /** D35 bounded segment inside the existing EASY outing; no additional volume. */
    fun downhillExposure(pack: Pack, journal: SelfJournal, now: Long,
        request: com.programmesport.chemin.c5.D35Downhill.Request): com.programmesport.chemin.c5.D35Downhill.Report =
        com.programmesport.chemin.c5.D35Downhill.build(pack, journal, now, request)

    /** Fenêtre de validité de la référence VMA — celle de RunTrainingZones (28 j). */
    private const val DAY = 86_400_000L

    /** Progression prudente de la sortie longue : dernière sortie continue × 1,25. */
    private const val LONG_RUN_DEMONSTRATED_FACTOR = 1.25

    /** Sans historique, une sortie longue ne peut pas être prescrite : elle est une séance d'endurance qui se CONSTRUIT. */
    private const val LONG_RUN_MIN_DEMONSTRATED_SECONDS = 40 * 60

    enum class Kind(val label: String) {
        EASY("Course facile"),
        TEMPO("Tempo"),
        THRESHOLD("Seuil"),
        SHORT_INTERVALS("Fractionné court"),
        LONG_INTERVALS("Fractionné long"),
        VMA("VMA"),
        LONG_RUN("Sortie longue"),
        ;
    }

    data class Report(
        val plan: Plan?,
        /** Impossibilité justifiée : chaque bloqueur est nommé, aucun n'est inventé. */
        val blockers: List<String>,
        /** Notices honnêtes : base de la référence, bornage du volume, écarts. */
        val notices: List<String>,
    )

    /**
     * CW-ENGINES-002 — le même rapport, avec ses causes typées (une raison par chaîne
     * historique, même ordre) et l'intention du moteur pour chaque étape du plan.
     */
    data class Explained(
        val report: Report,
        val refusals: List<SportReasons.Reason>,
        val notices: List<SportReasons.Reason>,
        val intents: Map<String, StepPrescriptions.Intent>,
    ) {
        /** Prescription typée de chaque étape (vide sans plan). */
        val prescriptions: List<StepPrescriptions.Prescription>
            get() = report.plan?.let { StepPrescriptions.of(it, intents) }.orEmpty()
    }

    /**
     * CW-ENGINES-002 (CV-MOTEURS-1 §7) — porte de la sortie longue, en données : la référence
     * réellement retenue (identifiant, date, provenance, admissibilité, continuité démontrée ou
     * non), sa durée admissible et le seuil. C'est EXACTEMENT la règle appliquée par [build].
     */
    data class LongRunGate(
        val open: Boolean,
        val reference: SportReasons.Reference?,
        val admissibleSeconds: Long?,
        val requiredSeconds: Long,
    )

    /** Dernière course ADMISSIBLE (verdict Sport 50) et sa durée admissible — la référence de volume. */
    private fun lastAdmissibleRun(input: Input, now: Long): Pair<Activity, Long>? =
        input.activities
            .filter { it.at <= now && it.sport == "run" }
            .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
            .maxByOrNull { it.first.at }

    internal fun reference(activity: Activity): SportReasons.Reference {
        val verdict = ActiveDuration.verdict(activity)
        return SportReasons.Reference(
            SportReasons.ReferenceKind.ACTIVITY, activity.id, activity.at,
            activity.sources.firstOrNull()?.origin, verdict.admissibility, verdict.continuousEffortDemonstrated,
        )
    }

    /**
     * Dernier Luc Léger ou Cooper enregistré, quand [RunTrainingZones.applicable] n'en retient aucun.
     * Null = aucun de ces protocoles : la référence est absente. Sinon elle est inutilisable
     * (hors fenêtre, incomplète ou non standardisée). Aucune vitesse n'est inventée.
     */
    private fun relatedButNotApplicable(pack: Pack, tests: List<TestResult>): SportReasons.Reference? {
        val leger = pack.tests.firstOrNull { it.id == "leger_20m" }?.id
        val cooper = pack.tests.firstOrNull { it.id == "cooper_720" }?.id
        val tenKm = pack.tests.firstOrNull { it.id == "run_10k" }?.id
        val newest = tests
            .filter { it.protocol == leger || it.protocol == cooper || it.protocol == tenKm }
            .maxWithOrNull(compareBy<TestResult> { it.at }.thenBy { it.id })
            ?: return null
        val kind = when (newest.protocol) {
            leger -> SportReasons.ReferenceKind.LEGER_TEST
            tenKm -> SportReasons.ReferenceKind.TEN_KM_TEST
            else -> SportReasons.ReferenceKind.COOPER_ESTIMATE
        }
        return SportReasons.Reference(kind, id = newest.id, at = newest.at)
    }

    fun longRunGate(input: Input, now: Long): LongRunGate {
        // Portage Android (#106, règle conservée telle quelle) : une durée totale d'activité
        // peut contenir des repos ou des fractions et ne démontre pas une course continue.
        // Seul un effort principal de course confirmé et récent (28 j) est applicable ; des
        // répétitions séparées ne sont jamais additionnées en une sortie plus longue.
        val last = input.activities
            .filter { ActivityFacts.isCompleted(it) && ActivityFacts.isTrainingInput(it) && it.conflicts.isEmpty() &&
                it.effortContinuity !in setOf(EffortContinuity.PAUSES_DECLARED, EffortContinuity.DATA_GAPS) && it.sport == "run" && it.context == "normal" &&
                it.at in (now - 28 * DAY)..now && it.reviewState == ReviewState.VERIFIED }
            .sortedByDescending { it.at }
            .firstNotNullOfOrNull { activity ->
                val seconds = if (ActiveDuration.demonstratesContinuousRun(activity)) ActiveDuration.admissibleSeconds(activity)
                else activity.sets.filter { effort ->
                    effort.exercise == "run" && effort.block == Block.MAIN && effort.context == "normal" &&
                        effort.at in (now - 28 * DAY)..now && effort.techniqueOk == true && (effort.seconds ?: 0) > 0
                }.maxOfOrNull { it.seconds!!.toLong() }
                seconds?.let { activity to it }
            }
        val seconds = last?.second
        return LongRunGate(
            open = seconds != null && seconds >= LONG_RUN_MIN_DEMONSTRATED_SECONDS,
            reference = last?.first?.let(::reference),
            admissibleSeconds = seconds,
            requiredSeconds = LONG_RUN_MIN_DEMONSTRATED_SECONDS.toLong(),
        )
    }

    /**
     * Construit la séance de course du type demandé. Pur : rien n'est écrit, aucun
     * objectif n'est requis ni créé — le goalId éventuel n'oriente que l'étiquette.
     */
    fun build(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        now: Long,
        kind: Kind,
        budgetMinutes: Int,
    ): Report = explain(pack, input, tests, now, kind, budgetMinutes).report

    /** [build] avec ses causes typées et les intentions par étape : mêmes décisions, mêmes chaînes. */
    fun explain(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        now: Long,
        kind: Kind,
        budgetMinutes: Int,
    ): Explained {
        val E = SportReasons.Engine.RUN_SESSIONS_ON_DEMAND
        val blockers = SportReasons.Trace()
        val notices = SportReasons.Trace()
        fun reason(code: SportReasons.Code, text: String, facts: SportReasons.Facts = SportReasons.Facts(), alt: SportReasons.Alternative? = null) =
            SportReasons.Reason(E, code, text, facts, alt)
        fun done(plan: Plan?, b: List<SportReasons.Reason>, n: List<SportReasons.Reason>, intents: Map<String, StepPrescriptions.Intent> = emptyMap()) =
            Explained(Report(plan, b.map { it.legacyText }, n.map { it.legacyText }), b, n, if (plan == null) emptyMap() else intents)

        if (input.live) blockers.add(reason(SportReasons.Code.SESSION_ALREADY_ACTIVE, "Termine ou interromps explicitement la séance en cours avant d'en préparer une autre.",
            alt = SportReasons.Alternative(SportReasons.Action.RESUME_OR_STOP_SESSION)))
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers.add(reason(SportReasons.Code.RED_FLAG_PAIN, "Un signal d'alerte actif interdit toute proposition d'effort.",
            SportReasons.Facts(painIds = activePain.filter { it.redFlag }.map { it.id }), SportReasons.Alternative(SportReasons.Action.CONSULT_PROFESSIONAL)))
        if (activePain.any { "no_run" in it.rules || "no_impact" in it.rules })
            blockers.add(reason(SportReasons.Code.RESTRICTION_NO_RUN_OR_IMPACT, "Une restriction active concerne la course ou les impacts : aucune séance de course n'est proposée.",
                SportReasons.Facts(sport = "run", painIds = activePain.filter { "no_run" in it.rules || "no_impact" in it.rules }.map { it.id })))
        if (input.settings.availability["run"]?.let { it != "active" } == true)
            blockers.add(reason(SportReasons.Code.DISCIPLINE_PAUSED, "La course est en pause ou indisponible dans tes préférences.",
                SportReasons.Facts(sport = "run"), SportReasons.Alternative(SportReasons.Action.REACTIVATE_DISCIPLINE, sport = "run")))
        if (blockers.isNotEmpty()) return done(null, blockers.distinct(), emptyList())

        val easy = input.settings.easyPace
        val easyDefault = easy == null
        val easyPace = easy ?: 480
        val easyBasis = if (easyDefault) StepPrescriptions.PaceBasis.DEFAULT_PRUDENT_PACE else StepPrescriptions.PaceBasis.DECLARED_EASY_PACE

        // Référence VMA : uniquement pour les types VMA-dépendants. Jamais inventée :
        // Léger measured stage and D-44 Cooper approximation keep their own fractions.
        // The more recent admissible source wins; an exact timed 10 km is not relabelled.
        val vmaDependent = kind in setOf(Kind.TEMPO, Kind.THRESHOLD, Kind.SHORT_INTERVALS, Kind.LONG_INTERVALS, Kind.VMA)
        var vmaRef: RunTrainingZones.VmaReference? = null
        if (vmaDependent) {
            val selection = RunTrainingZones.select(pack, tests, now)
            val ref = selection.reference
            val why = selection.reason
            vmaRef = ref
            if (ref?.estimated == true && activePain.isNotEmpty())
                return done(null, listOf(reason(SportReasons.Code.PAIN_ZONE_BLOCKS_DISCIPLINE,
                    "Une douleur est active : aucune allure estimée depuis le Cooper n'est proposée.",
                    SportReasons.Facts(sport = "run", runKind = kind, painIds = activePain.map { it.id },
                        reference = SportReasons.Reference(SportReasons.ReferenceKind.COOPER_ESTIMATE,
                            id = selection.test?.id, at = ref.at)))), emptyList())
            if (ref == null) {
                // Un test Léger/Cooper peut exister sans être applicable (périmé, incomplet,
                // non standardisé). La phrase historique est la même ; le fait `reference`
                // distingue « aucun test » (null) de « test présent mais inutilisable ».
                val related = selection.preferredTenKm?.let { SportReasons.Reference(SportReasons.ReferenceKind.TEN_KM_TEST, it.id, it.at) }
                    ?: relatedButNotApplicable(pack, tests)
                val testAlt = SportReasons.Alternative(SportReasons.Action.TAKE_RUN_TEST)
                blockers.add(reason(SportReasons.Code.RUN_REFERENCE_MISSING, why ?: "Aucune référence de vitesse maximale valide : aucune allure spécifique ne peut être prescrite sans invention.",
                    SportReasons.Facts(runKind = kind, maxAgeDays = if (related?.kind == SportReasons.ReferenceKind.COOPER_ESTIMATE)
                        RunTrainingZones.COOPER_WINDOW_DAYS else RunTrainingZones.WINDOW_DAYS, reference = related),
                    if (selection.preferredTenKm == null) testAlt else null))
                if (selection.preferredTenKm == null)
                    blockers.add(reason(SportReasons.Code.GUIDANCE_TAKE_RUN_TEST,
                        "Voie réellement disponible : passe un test Luc Léger complet ou un Cooper de 12 min mesuré sur terrain plat depuis Tests ; un 10 km chronométré fournit une référence plus directe.",
                        SportReasons.Facts(runKind = kind, reference = related), testAlt))
                return done(null, blockers.distinct(), emptyList())
            }
            val refFacts = SportReasons.Facts(
                runKind = kind, vmaMetersPerSecond = ref.vmaMs,
                reference = SportReasons.Reference(if (ref.estimated) SportReasons.ReferenceKind.COOPER_ESTIMATE else SportReasons.ReferenceKind.LEGER_TEST,
                    id = selection.test?.id, at = ref.at),
            )
            notices.add(if (ref.estimated)
                reason(SportReasons.Code.RUN_ZONES_FROM_COOPER_ESTIMATE,
                    "VMA estimée depuis le test Cooper (${ref.basis}) ; approximation prudente. Un 10 km chronométré rendra les allures plus justes.", refFacts)
            else
                reason(SportReasons.Code.RUN_ZONES_FROM_LEGER, "Zones issues du test Luc Léger (${ref.basis}).", refFacts))
        }
        val vmaBasis = vmaRef?.let { if (it.estimated) StepPrescriptions.PaceBasis.COOPER_ESTIMATE else StepPrescriptions.PaceBasis.LEGER_TEST }

        val id = "on-demand-run-${kind.name.lowercase()}-$now"
        val walk = Step("$id-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
            instruction = "Marcher progressivement, sans charge ajoutée.", purpose = "Échauffement général.")
        val ankle = Step("$id-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
            instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer chevilles et appuis.")
        val jog = Step("$id-jog", "run", Block.WARMUP, 1, seconds = 300, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = easyPace + 45, paceHigh = easyPace + 65,
            instruction = "Trottiner en gardant une conversation facile.", purpose = "Échauffement couru, allure chiffrée.")
        val cool = Step("$id-cool", "run", Block.COOLDOWN, 1, seconds = 300, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = easyPace + 90, paceHigh = easyPace + 120,
            instruction = "Ralentir progressivement, respiration facile.", purpose = "Retour au calme chiffré.")
        val breathe = Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
            instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la séance.")

        val main: Step = when (kind) {
            Kind.EASY -> easyMain(budgetMinutes, input, now, easyPace)
            Kind.TEMPO -> {
                val w = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.TEMPO)!!
                vmaMain("$id-main", 1, tempoSeconds(budgetMinutes), 0, w,
                    "Courir ${w.labelFr()}. Tenir la fenêtre sur la durée ; ralentir dès que l'allure sort de la fenêtre.",
                    "Tempo continu dans la zone issue du test ; effort soutenu mais contrôlé.")
            }
            Kind.THRESHOLD -> {
                val w = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.SEUIL)!!
                vmaMain("$id-main", 2, 10 * 60, 90, w,
                    "2 séries de 10 min ${w.labelFr()} ; récupération 90 s en marchant.",
                    "Travail au seuil, fenêtre issue du test ; deux séries avec récupération complète.")
            }
            Kind.SHORT_INTERVALS -> {
                val w = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.VMA)!!
                val sets = shortIntervalSets(budgetMinutes)
                vmaMain("$id-main", sets, 45, 75, w,
                    "$sets × 45 s ${w.labelFr()} ; récupération 75 s en marchant. La fenêtre découle du test : ne pas sprinter au-delà.",
                    "Fractionné court en zone VMA sourcée ; à la VMA, pas à fond.")
            }
            Kind.LONG_INTERVALS -> {
                val w = RunTrainingZones.paceWindow(vmaRef, if (vmaRef?.estimated == true) RunTrainingZones.ZoneKind.VMA else RunTrainingZones.ZoneKind.SEUIL)!!
                vmaMain("$id-main", 4, 240, 120, w,
                    "4 × 4 min ${w.labelFr()} ; récupération 2 min en marchant.",
                    "Fractionné long au seuil, fenêtre issue du test ; séries complètes ou réduction annoncée.")
            }
            Kind.VMA -> {
                val w = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.VMA)!!
                vmaMain("$id-main", 6, 60, 90, w,
                    "6 × 60 s ${w.labelFr()} ; récupération 90 s en marchant. Vitesse de la zone VMA, pas un sprint maximal.",
                    "Travail VMA en fenêtre sourcée ; à la VMA, jamais au-delà.")
            }
            Kind.LONG_RUN -> longRunMain(budgetMinutes, input, now, easyPace, blockers, notices, E)
                ?: return done(null, blockers.distinct(), notices.reasons.toList())
        }

        val (mainEffort, mainType, mainZone) = when (kind) {
            Kind.EASY -> Triple<Effort, WorkType, RunTrainingZones.ZoneKind?>(Effort.EASY, WorkType.EASY_RUN, null)
            Kind.TEMPO -> Triple(Effort.SUSTAINED, WorkType.TEMPO, RunTrainingZones.ZoneKind.TEMPO)
            Kind.THRESHOLD -> Triple(Effort.HARD, WorkType.THRESHOLD, RunTrainingZones.ZoneKind.SEUIL)
            Kind.SHORT_INTERVALS -> Triple(Effort.HARD, WorkType.SHORT_INTERVALS, RunTrainingZones.ZoneKind.VMA)
            Kind.LONG_INTERVALS -> Triple(Effort.HARD, WorkType.LONG_INTERVALS,
                if (vmaRef?.estimated == true) RunTrainingZones.ZoneKind.VMA else RunTrainingZones.ZoneKind.SEUIL)
            Kind.VMA -> Triple(Effort.HARD, WorkType.VMA, RunTrainingZones.ZoneKind.VMA)
            Kind.LONG_RUN -> Triple(Effort.EASY, WorkType.LONG_RUN, null)
        }
        val intents = mapOf(
            walk.id to Intent(Role.WARMUP, Effort.VERY_EASY, loadBasis = LoadBasis.NOT_APPLICABLE),
            ankle.id to Intent(Role.WARMUP, Effort.VERY_EASY, loadBasis = LoadBasis.NOT_APPLICABLE),
            jog.id to Intent(Role.WARMUP, Effort.EASY, paceBasis = easyBasis, loadBasis = LoadBasis.NOT_APPLICABLE),
            main.id to Intent(Role.WORK, mainEffort, mainType,
                paceBasis = if (mainZone != null) vmaBasis else easyBasis, paceBasisAt = if (mainZone != null) vmaRef?.at else null,
                zone = mainZone, loadBasis = LoadBasis.NOT_APPLICABLE),
            cool.id to Intent(Role.COOLDOWN, Effort.VERY_EASY, paceBasis = easyBasis, loadBasis = LoadBasis.NOT_APPLICABLE),
            breathe.id to Intent(Role.COOLDOWN, Effort.VERY_EASY, loadBasis = LoadBasis.NOT_APPLICABLE),
        )

        val plan = Plan(
            id = id,
            name = "${kind.label} à la demande",
            sport = "run",
            steps = listOf(walk, ankle, jog, main, cool, breathe),
            reasons = notices.texts.distinct(),
        )
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        // Erreurs attribuées à leur étape : une restriction de douleur reste une cause de
        // douleur (zone, douleurs concernées), pas une « séance invalide » anonyme.
        val errors: List<SportReasons.Reason> = buildList {
            plan.steps.forEach { s ->
                engine.stepSafetyErrors(s, input, false).forEach { e ->
                    val text = "Séance ${kind.label} invalide : $e"
                    val zonePains = activePain.filter { e == "Restriction active : ${BodyLocation.zones[it.zone] ?: it.zone}" }
                    add(if (zonePains.isNotEmpty())
                        reason(SportReasons.Code.PAIN_ZONE_BLOCKS_DISCIPLINE, text, SportReasons.Facts(sport = "run", runKind = kind, stepId = s.id, exerciseId = s.exercise,
                            painIds = zonePains.map { it.id }, bodyZones = zonePains.map { it.zone }.distinct(), detail = e))
                    else reason(SportReasons.Code.SAFETY_REFUSAL, text, SportReasons.Facts(sport = "run", runKind = kind, stepId = s.id, exerciseId = s.exercise, detail = e)))
                }
            }
            Validator(pack).errors(plan, input.equipment).forEach {
                add(reason(SportReasons.Code.PLAN_INVALID, "Séance ${kind.label} invalide : $it", SportReasons.Facts(runKind = kind, detail = it)))
            }
        }
        // CW-ENGINES-002 (défaut corrigé) : une même restriction n'est plus répétée une fois par étape.
        if (errors.isNotEmpty())
            return done(null, errors.distinctBy { it.legacyText }, notices.reasons.toList())
        if (easyDefault)
            notices.add(reason(SportReasons.Code.EASY_PACE_DEFAULT, "Aucune allure facile enregistrée : plage prudente par défaut pour l'échauffement et le retour au calme, dite comme telle ; aucune performance supposée.",
                SportReasons.Facts(paceSecondsPerKm = easyPace, reference = SportReasons.Reference(SportReasons.ReferenceKind.CATALOGUE_DEFAULT)),
                SportReasons.Alternative(SportReasons.Action.SET_EASY_PACE)))
        return done(plan, emptyList(), notices.distinct(), intents)
    }

    // — course facile : comportement cp46 exact (volume prudent/démontré) —

    private fun easyMain(budget: Int, input: Input, now: Long, easyPace: Int): Step {
        // SPORT 50 : la référence de course facile utilise la durée ADMISSIBLE
        // (active si mesurée, écoulée sinon selon le verdict) — une sortie avec
        // pauses rejetée ne gonfle jamais le volume démontré.
        val demonstratedSeconds = lastAdmissibleRun(input, now)?.second
        val requestedSeconds = ((budget - 18) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null -> 1800.coerceAtMost(requestedSeconds)
            else -> (demonstratedSeconds * 1.25).toLong().coerceAtMost(requestedSeconds.toLong()).toInt()
        }
        return Step(
            "on-demand-run-main", "run", Block.MAIN, 1, seconds = mainSeconds, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = easyPace, paceHigh = easyPace + 20,
            instruction = "Rester à l’allure facile ; ralentir si la conversation devient difficile.",
            purpose = "Volume courant à allure confortable, fondé sur ton budget du jour.",
        )
    }

    // — sortie longue : durée BORNÉE par le niveau démontré, sans VMA —

    /**
     * Correctif de la rigidité [RunSessions.Kind.LONG_RUN] (70 min fixes + VMA
     * exigée) : l'endurance fondamentale se construit prudemment depuis l'allure
     * facile RÉELLEMENT déclarée et la dernière sortie continue DÉMONTRÉE.
     * - jamais de VMA déduite ou inventée ;
     * - durée = min(dernière sortie démontrée × 1,25 ; budget - échauffement/retour) ;
     * - sans sortie continue d'au moins 40 minutes démontrée : refus explicatif avec
     *   la voie réelle (allonger progressivement la course facile), jamais une
     *   longue distance inventée ;
     * - une demande de 35 min ne reçoit jamais 70 min.
     */
    private fun longRunMain(
        budget: Int,
        input: Input,
        now: Long,
        easyPace: Int,
        blockers: SportReasons.Trace,
        notices: SportReasons.Trace,
        engineId: SportReasons.Engine,
    ): Step? {
        // Règle Android (#106) : seul un effort de course continu, récent et confirmé
        // démontre une base ; la durée totale d'une activité ne suffit pas (voir [longRunGate]).
        val gate = longRunGate(input, now)
        val demonstratedSeconds = gate.admissibleSeconds
        val alt = SportReasons.Alternative(SportReasons.Action.BUILD_EASY_RUN_BASE, minutes = LONG_RUN_MIN_DEMONSTRATED_SECONDS / 60)
        if (demonstratedSeconds == null || demonstratedSeconds < LONG_RUN_MIN_DEMONSTRATED_SECONDS) {
            blockers.add(if (demonstratedSeconds == null)
                SportReasons.Reason(engineId, SportReasons.Code.LONG_RUN_NO_BASE,
                    "Sortie longue : aucun effort continu récent de course confirmé dans ton historique (la durée totale d’une activité ne suffit pas). Une sortie longue se construit — commence par une course facile d'environ 40 minutes, puis allonge progressivement ; aucune longue distance n'est inventée.",
                    SportReasons.Facts(runKind = Kind.LONG_RUN, requiredSeconds = gate.requiredSeconds), alt)
            else
                SportReasons.Reason(engineId, SportReasons.Code.LONG_RUN_BASE_TOO_SHORT,
                    "Sortie longue : ta dernière sortie continue démontrée est de ${demonstratedSeconds / 60} min. Une sortie longue demande une base d'endurance d'au moins ${LONG_RUN_MIN_DEMONSTRATED_SECONDS / 60} min déjà réalisées ; allonge d'abord la course facile — aucune longue distance n'est inventée.",
                    SportReasons.Facts(runKind = Kind.LONG_RUN, referenceSeconds = demonstratedSeconds, requiredSeconds = gate.requiredSeconds, reference = gate.reference), alt))
            return null
        }
        val overheadMinutes = 18
        val budgetMainSeconds = ((budget - overheadMinutes) * 60).coerceAtLeast(300)
        val capped = (demonstratedSeconds * LONG_RUN_DEMONSTRATED_FACTOR).toLong()
        val mainSeconds = capped.coerceAtMost(budgetMainSeconds.toLong()).toInt()
        // Plage d'endurance : l'allure facile déclarée, légèrement élargie vers le bas
        // (conversation obligatoire) — aucune VMA déduite.
        val paceLow = easyPace + 10
        val paceHigh = easyPace + 50
        notices.add(SportReasons.Reason(engineId, SportReasons.Code.LONG_RUN_CAPPED,
            "Sortie longue bornée par ton niveau démontré : dernière sortie continue ${demonstratedSeconds / 60} min × $LONG_RUN_DEMONSTRATED_FACTOR → plafond ${capped / 60} min, dans ton budget ($budget min).",
            SportReasons.Facts(runKind = Kind.LONG_RUN, referenceSeconds = demonstratedSeconds, factor = LONG_RUN_DEMONSTRATED_FACTOR,
                capSeconds = capped, plannedSeconds = mainSeconds.toLong(), budgetMinutes = budget, reference = gate.reference)))
        notices.add(SportReasons.Reason(engineId, SportReasons.Code.LONG_RUN_EASY_PACE_BASIS,
            "Endurance fondamentale à l'allure facile déclarée, conversation possible ; aucune VMA n'est déduite d'une sortie longue.",
            SportReasons.Facts(runKind = Kind.LONG_RUN, paceSecondsPerKm = easyPace)))
        return Step(
            "on-demand-run-longrun-main", "run", Block.MAIN, 1, seconds = mainSeconds, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = paceLow, paceHigh = paceHigh,
            instruction = "Sortie longue en endurance fondamentale (${RunningGoals.paceLabel(paceLow.toDouble())} à ${RunningGoals.paceLabel(paceHigh.toDouble())}) ; conversation possible ; ni accélération finale ni distance imposée.",
            purpose = "Sortie longue bornée par le niveau démontré et le budget ; allure facile déclarée, aucune VMA déduite.",
        )
    }

    // — types VMA-dépendants : fenêtres sourcées —

    private fun vmaMain(
        stepId: String, sets: Int, seconds: Int, rest: Int,
        window: RunTrainingZones.PaceWindow, instruction: String, purpose: String,
    ): Step = Step(
        stepId, "run", Block.MAIN, sets = sets, seconds = seconds, rest = rest,
        load = Load(LoadKind.BODYWEIGHT),
        paceLow = window.fastestSecondsPerKm, paceHigh = window.slowestSecondsPerKm,
        instruction = instruction, purpose = purpose,
    )

    /** Tempo borné par le budget : 12 à 20 minutes de tempo continu, jamais au-delà du disponible. */
    private fun tempoSeconds(budget: Int): Int = when {
        budget < 32 -> 12 * 60
        else -> 20 * 60
    }

    /** Fractionné court borné par le budget : 6 à 8 × 45 s selon le temps disponible. */
    private fun shortIntervalSets(budget: Int): Int = when {
        budget < 32 -> 6
        else -> 8
    }
}
