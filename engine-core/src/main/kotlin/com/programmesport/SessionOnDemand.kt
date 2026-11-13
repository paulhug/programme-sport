package com.programmesport

import com.programmesport.SportReasons.Action
import com.programmesport.SportReasons.Alternative
import com.programmesport.SportReasons.Code
import com.programmesport.SportReasons.Facts
import com.programmesport.SportReasons.Reason
import com.programmesport.SportReasons.texts
import com.programmesport.StepPrescriptions.Effort
import com.programmesport.StepPrescriptions.Intent
import com.programmesport.StepPrescriptions.LoadBasis
import com.programmesport.StepPrescriptions.PaceBasis
import com.programmesport.StepPrescriptions.Role
import com.programmesport.StepPrescriptions.WorkType
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * TYPE DE SÉANCE — un choix DISTINCT de la discipline (SessionKind).
 *
 * Un focus « haut du corps » doit RÉELLEMENT travailler le haut du corps : il ne
 * peut pas être un Full Body renommé. La sélection est fondée sur les zones et les
 * transferts RÉELS des fiches du catalogue, jamais sur un libellé.
 *
 * Rétrocompatibilité : FULL_BODY est le défaut — sans focus exprimé, le comportement
 * du checkpoint 46 est conservé à l'identique (socle foundation + compléments).
 */
@kotlinx.serialization.Serializable
enum class SessionFocus(val label: String) {
    FULL_BODY("Full Body"),
    UPPER_BODY("Haut du corps"),
    LOWER_BODY("Bas du corps"),
    PUSH("Poussée"),
    PULL("Tirage"),
    GENERAL_STRENGTH("Renforcement général"),
    ;

    /**
     * Qualités ciblées par ce focus — fondées sur les transferts du catalogue.
     * FULL_BODY vise poussée, tirage et jambes : la couverture honnête d'un vrai
     * full body. Sans sélection de matériel, `propose` conserve le squelette
     * foundation du cp46 — ces qualités ne servent QUE lorsque le squelette
     * focus est explicitement mobilisé (focus exprimé ou matériel de séance).
     */
    internal val targetQualities: Set<String>
        get() = when (this) {
            FULL_BODY -> setOf("push", "pull", "legs")
            UPPER_BODY -> setOf("push", "pull")
            LOWER_BODY -> setOf("legs")
            PUSH -> setOf("push")
            PULL -> setOf("pull")
            GENERAL_STRENGTH -> setOf("push", "pull", "legs")
        }

    /** Zones anatomiques attendues pour que le focus soit HONNÊTE. */
    internal val expectedZones: Set<String>
        get() = when (this) {
            FULL_BODY -> setOf("epaule", "coude", "poignet", "hanche", "genou", "cheville")
            UPPER_BODY -> setOf("epaule", "coude", "poignet")
            LOWER_BODY -> setOf("hanche", "genou", "cheville")
            PUSH -> setOf("epaule", "coude")
            PULL -> setOf("epaule", "coude")
            GENERAL_STRENGTH -> setOf("epaule", "coude", "hanche", "genou")
        }
}

/**
 * Séance alternative à la demande (P0 Experience 2027) — composition adaptative.
 *
 * L'utilisateur exprime spontanément ce qu'il veut faire aujourd'hui — discipline, durée
 * disponible, matériel, disciplines exclues. Le moteur construit une séance COMPLÈTE et
 * COHÉRENTE visant RÉELLEMENT la durée demandée, ou une impossibilité justifiée. Jamais
 * une chaîne de questions quand la demande est déjà suffisamment précise.
 *
 * La durée demandée est une CONTRAINTE DE PLANIFICATION, pas une obligation de remplir
 * un chronomètre. Trois notions distinctes : le temps disponible ; le volume et
 * l'intensité adaptés aux capacités DÉMONTRÉES et à la récupération ; le contenu
 * réellement constructible avec les exercices autorisés. La durée cible ne justifie
 * JAMAIS à elle seule une augmentation de volume.
 *
 * Politique de volume « démontré » (le cœur du moteur) :
 * - sans exposition comparable d'un exercice : sa dose reste EXACTEMENT celle du
 *   catalogue, en un seul passage — une capacité inconnue n'autorise pas
 *   l'accumulation, et « aucune donnée » n'est ni un niveau débutant ni une permission ;
 * - avec des séries démontrées E (exposition comparable ≤ 28 j) : plafond de séries
 *   par passage ceil(E × 1,5), borné par catalogue + 3 (modéré) / + 2 (difficile) ;
 * - plusieurs passages (≤ 4) seulement si CHAQUE exercice principal a une exposition
 *   démontrée ; les étapes difficiles sont limitées à 2 passages (prudence nerveuse) ;
 * - la structure est MONOTONE dans le budget (passages, puis séries, puis compléments,
 *   choisis gloutonnement) : une minute de budget en plus ne retire jamais une
 *   structure, un changement de prescription exige une raison sportive ;
 * - tout exercice ajouté (compléments compris) passe par les filtres de douleur et de
 *   matériel AVANT insertion — jamais de réintroduction après filtrage ;
 * - quand les données ne permettent pas d'utiliser utilement le budget, la séance plus
 *   courte est proposée avec l'écart DIT (les deux nombres), jamais comblée.
 *
 * Lois métier, calquées sur celles du Coach et non négociables ici :
 * - pure fonction : rien n'est écrit dans le journal, les préférences ou les objectifs ;
 *   rien n'est marqué manqué, rattrapé ou réalisé ;
 * - une séance proposée est une PROPOSITION ; l'accepter produit un départ de séance
 *   (contrat Work), jamais une activité réalisée ; refuser ne modifie rien du tout ;
 * - la sécurité existante (stepSafetyErrors, Validator, douleurs, anatomie,
 *   périodisation, récupération, matériel confirmé) est appliquée à l'identique ;
 *   un exercice DIFFICILE n'entre que si la règle « référence spécifique à construire »
 *   est déjà satisfaite par une exposition MAIN réelle — sans exposition, la séance est
 *   construite sur les étapes modérées du catalogue, jamais sur un hard retourné ni un
 *   calibration=true forcé ;
 * - la récupération et la périodisation suspendent le travail difficile ÉTAPE PAR
 *   ÉTAPE : une étape interdite reste interdite, une étape indépendante n'est pas
 *   écartée artificiellement (Coach.serves est évalué sur l'étape, pas sur le plan) ;
 * - aucune charge n'est inventée : fondée sur une exposition réalisée comparable, ou
 *   « poids du corps » + méthode de choix explicite ; un niveau déclaré ne transforme
 *   jamais une capacité inconnue en performance démontrée (contrat AthleteProfile) ;
 * - chaque notice correspond à une décision EFFECTIVEMENT prise par le moteur ;
 * - une demande ponctuelle ne change JAMAIS la priorité sportive de fond.
 */
data class SessionOnDemandRequest(
    /** Ce que l'utilisateur veut faire : STRENGTH, RUN, MOBILITY, CALISTHENICS. */
    val kind: SessionKind,
    /** Budget disponible en minutes, 10..180 ; null = budget indicatif des réglages. */
    val minutes: Int? = null,
    /** Filtre explicite « sans matériel » demandé par l'utilisateur. */
    val bodyweightOnly: Boolean = false,
    /** Composition avec matériel demandée explicitement ; seuls les équipements confirmés dans Input sont utilisables. */
    val gymSetup: Boolean = false,
    /** Type de séance — DISTINCT de la discipline ; null = comportement cp46 (Full Body). */
    val focus: SessionFocus? = null,
    /**
     * Matériel déclaré POUR LA SÉANCE COURANTE (ids du catalogue, ex. "dumbbells",
     * "bar20", "lat_machine"). Vide = inventaire confirmé permanent. Ce choix ne
     ** modifie JAMAIS l'inventaire permanent* — il borne la sélection de la séance :
     * un exercice n'entre que si tout son matériel requis est dans cet ensemble
     * (ou ne requiert rien). « Avec matériel » n'est PAS « salle équipée ».
     */
    val sessionEquipment: Set<String> = emptySet(),
    /** Disciplines que l'utilisateur refuse explicitement de pratiquer aujourd'hui. */
    val excludedSports: Set<String> = emptySet(),
    val at: Long,
    /**
     * Type de séance de COURSE (mission 48) — DISTINCT de la discipline et du focus.
     * null / EASY = course facile cp46 exact ; les autres types réels (tempo, seuil,
     * fractionnés, VMA, sortie longue) réutilisent les zones et références du moteur.
     */
    val runKind: RunSessionsOnDemand.Kind? = null,
    val multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
) {
    /** Compatibility for existing hosts using the pre-46 positional constructor. */
    constructor(kind: SessionKind, minutes: Int?, bodyweightOnly: Boolean, excludedSports: Set<String>, at: Long)
        : this(kind = kind, minutes = minutes, bodyweightOnly = bodyweightOnly, gymSetup = false, excludedSports = excludedSports, at = at)

    constructor(kind: SessionKind, minutes: Int?, bodyweightOnly: Boolean, gymSetup: Boolean, excludedSports: Set<String>, at: Long)
        : this(kind, minutes, bodyweightOnly, gymSetup, null, emptySet(), excludedSports, at)

    fun valid(): Boolean =
        (minutes == null || minutes in 10..180) && kind.sport !in excludedSports &&
            !(bodyweightOnly && gymSetup) &&
            (multisportKind != MultisportOnDemand.MultisportSessionKind.HILLY_WALK || kind in setOf(SessionKind.WALK, SessionKind.RUCK))

    /** Focus effectif : sans choix exprimé, le comportement cp46 (Full Body) est conservé. */
    internal fun effectiveFocus(): SessionFocus = focus ?: SessionFocus.FULL_BODY
}

@kotlinx.serialization.Serializable
enum class SessionKind(val sport: String, val label: String) {
    STRENGTH("strength", "Musculation"),
    RUN("run", "Course"),
    MOBILITY("mobility", "Mobilité"),
    CALISTHENICS("strength", "Calisthenics"),
    /** Mission 49 — séance libre multisport : les disciplines reconnues du pack. */
    WALK("walk", "Marche / randonnée"),
    BIKE("bike", "Vélo"),
    SWIM("swim", "Natation"),
    HYROX("hyrox", "HYROX / hybride"),
    RUCK("ruck", "Marche avec charge (ruck)"),
    CLIMB("climb", "Escalade"),
}

enum class SessionProposalState { PROPOSED, ACCEPTED, REFUSED }

data class SessionOnDemandPlan(
    /** Séance complète, déjà validée : aucune étape de re-calcul côté Work. */
    val plan: Plan,
    /** Durée estimée par le moteur, incluant transitions et retours au calme. */
    val estimatedMinutes: Int,
    /** Ce qui a été adapté (retraits, composition, réduction), dit honnêtement. */
    val adjustments: List<String>,
    val goalsServed: List<Goal>,
    val reasons: List<String>,
)

data class SessionOnDemandProposal(
    val request: SessionOnDemandRequest,
    val plan: SessionOnDemandPlan?,
    /** Impossibilité justifiée : chaque bloqueur est nommé, aucun n'est inventé. */
    val blockers: List<String>,
    val notices: List<String>,
    val state: SessionProposalState = SessionProposalState.PROPOSED,
) {
    fun acceptable(): Boolean = plan != null && blockers.isEmpty() && state == SessionProposalState.PROPOSED
}

object SessionOnDemand {

    /** D35 qualified hip method; keeps its protocol/side bounds separate from generic mobility. */
    fun hipRomSplit(pack: Pack, journal: SelfJournal, now: Long,
        request: com.programmesport.chemin.c5.D35HipRom.Request): com.programmesport.chemin.c5.D35HipRom.Report =
        com.programmesport.chemin.c5.D35HipRom.build(pack, journal, now, request)

    private const val DAY = 86_400_000L
    private const val REFERENCE_WINDOW_DAYS = 28
    private const val MIN_MINUTES = 10
    private const val MAX_MINUTES = 180
    private const val MAX_ROUNDS = 4
    /** Les étapes difficiles ne traversent jamais plus de 2 passages (prudence nerveuse). */
    private const val HARD_MAX_ROUNDS = 2
    private const val BOOST_STEPS = 3
    /** Séries démontrées × 1,5 = plafond par passage, borné par catalogue + 3/+2. */
    private const val DEMONSTRATED_FACTOR = 1.5
    /** Au-delà, une séance a la place de compléments (tronc, mobilité) du catalogue. */
    private const val SUPPLEMENT_THRESHOLD_MINUTES = 40
    /** Course : volume principal plafonné à la dernière sortie continue démontrée × 1,25. */
    private const val RUN_DEMONSTRATED_FACTOR = 1.25
    /** Course sans sortie démontrée : volume principal prudent de 30 minutes, jamais 162. */
    private const val RUN_PRUDENT_MAIN_SECONDS = 1800

    /** Contrat minimal du bouton « Changer ma séance » : entrée courte, sortie exploitable immédiatement. */
    fun propose(
        pack: Pack,
        input: Input,
        now: Long,
        request: SessionOnDemandRequest,
        /** Résultats de tests standardisés (mission 48) — optionnel : la référence VMA des types course en a besoin. */
        tests: List<TestResult> = emptyList(),
    ): SessionOnDemandProposal = proposeExplained(pack, input, now, request, tests).proposal

    /**
     * CW-ENGINES-002 — la MÊME proposition que [propose] (mêmes décisions, mêmes phrases),
     * avec une cause typée par phrase ([SportReasons.Reason.legacyText] = la phrase historique)
     * et l'intention de chaque étape du plan. Les causes des moteurs délégués (course typée,
     * multisport, hybride) sont transmises telles quelles, avec leur moteur d'origine.
     */
    data class ExplainedProposal(
        val proposal: SessionOnDemandProposal,
        /** Une raison par phrase de [SessionOnDemandProposal.blockers], même ordre. */
        val refusals: List<Reason>,
        /** Une raison par phrase de [SessionOnDemandProposal.notices], même ordre. */
        val notices: List<Reason>,
        val intents: Map<String, Intent>,
    ) {
        val prescriptions: List<StepPrescriptions.Prescription>
            get() = proposal.plan?.plan?.let { StepPrescriptions.of(it, intents) }.orEmpty()
    }

    fun proposeExplained(
        pack: Pack,
        input: Input,
        now: Long,
        request: SessionOnDemandRequest,
        tests: List<TestResult> = emptyList(),
    ): ExplainedProposal {
        val blockers = SportReasons.Trace()
        val notices = SportReasons.Trace()
        fun reason(code: Code, text: String, facts: Facts = Facts(), alt: Alternative? = null) = Reason(E, code, text, facts, alt)
        fun refused(b: List<Reason>, n: List<Reason>) = ExplainedProposal(
            SessionOnDemandProposal(request, null, b.texts(), n.texts()), b, n, emptyMap(),
        )
        if (!request.valid()) {
            blockers.add(when {
                request.kind.sport in request.excludedSports -> reason(Code.DISCIPLINE_EXCLUDED_TODAY,
                    "La demande exclut explicitement ${request.kind.label.lowercase()} aujourd'hui : aucune séance de cette discipline n'est produite.",
                    Facts(sport = request.kind.sport, sports = request.excludedSports.toList()), Alternative(Action.CHOOSE_OTHER_DISCIPLINE))
                request.minutes != null && request.minutes !in MIN_MINUTES..MAX_MINUTES -> reason(Code.INVALID_DURATION,
                    "Durée demandée invalide : le budget doit rester entre $MIN_MINUTES et $MAX_MINUTES minutes.",
                    Facts(requestedMinutes = request.minutes, minMinutes = MIN_MINUTES, maxMinutes = MAX_MINUTES))
                // Validation Android (#106) : HILLY_WALK n'existe que pour la marche et le ruck. La
                // chaîne historique Android (« Durée demandée invalide… ») est conservée telle quelle
                // (libellé à revoir par Claude) ; le code typé dit la vraie cause.
                request.multisportKind == MultisportOnDemand.MultisportSessionKind.HILLY_WALK &&
                    request.kind !in setOf(SessionKind.WALK, SessionKind.RUCK) -> reason(Code.SESSION_TYPE_NOT_APPLICABLE,
                    "Durée demandée invalide : le budget doit rester entre $MIN_MINUTES et $MAX_MINUTES minutes.",
                    Facts(sport = request.kind.sport, multisportKind = request.multisportKind, detail = "multisportKind+kind"))
                // Demande « sans matériel » ET « salle équipée » : contradiction, pas une durée.
                // CW-ENGINES-002 (défaut corrigé) : la demande contradictoire n'est plus présentée comme une durée invalide.
                else -> reason(Code.CONTRADICTORY_EQUIPMENT_REQUEST,
                    "Demande contradictoire : « sans matériel » et « salle équipée » ne peuvent pas être demandés ensemble. Choisis l'un des deux.",
                    Facts(requestedMinutes = request.minutes, detail = "bodyweightOnly+gymSetup"))
            })
            return refused(blockers.distinct(), notices.reasons.toList())
        }
        if (input.live || input.declined) {
            blockers.add(reason(if (input.live) Code.SESSION_ALREADY_ACTIVE else Code.PROPOSAL_DECLINED_TODAY,
                "Une séance est en direct ou refusée dans ce contexte : la demande à la demande est suspendue pour ne pas écrire deux fois le même jour.",
                alt = if (input.live) Alternative(Action.RESUME_OR_STOP_SESSION) else null))
            return refused(blockers.distinct(), notices.reasons.toList())
        }
        val activePain = input.pain.filter {
            it.status != "resolved" && (it.until == null || it.until!! > now)
        }
        if (activePain.any { it.redFlag }) {
            blockers.add(reason(Code.RED_FLAG_PAIN, "Douleur signalée avec signe d'alerte : aucune séance d'entraînement n'est proposée. Consulte un professionnel de santé ; cette restriction ne se contourne pas.",
                Facts(painIds = activePain.filter { it.redFlag }.map { it.id }), Alternative(Action.CONSULT_PROFESSIONAL)))
            return refused(blockers.distinct(), notices.reasons.toList())
        }
        val settingsBudget = input.settings.coachMaxMinutes
        val budget = request.minutes ?: settingsBudget ?: when (request.kind) {
            SessionKind.MOBILITY -> 20
            else -> 45
        }
        if (settingsBudget != null && request.minutes != null && request.minutes > settingsBudget) {
            notices.add(reason(Code.BUDGET_ABOVE_SETTINGS, "Budget demandé (${request.minutes} min) supérieur au budget indicatif des réglages (${settingsBudget} min) : la séance reste fondée sur la demande du jour.",
                Facts(requestedMinutes = request.minutes, settingsMinutes = settingsBudget, budgetMinutes = budget)))
        }
        if (request.minutes == null && settingsBudget != null)
            notices.add(reason(Code.BUDGET_FROM_SETTINGS, "Aucune durée demandée : le budget indicatif des réglages (${settingsBudget} min) est utilisé.",
                Facts(settingsMinutes = settingsBudget, budgetMinutes = budget)))
        if (request.excludedSports.isNotEmpty())
            notices.add(reason(Code.SPORTS_EXCLUDED_TODAY, "Discipline(s) explicitement écartée(s) aujourd'hui : ${request.excludedSports.joinToString()}. Aucun contenu de ces disciplines n'est ajouté, même pour compléter la séance.",
                Facts(sports = request.excludedSports.toList())))

        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val goals = Coach.focusedGoals(input)
        val rec = engine.recommend(input)
        val anatomy = AnatomicalLoad.review(pack, input, now)
        val periodizationByGoal = goals.associateBy { it.id }.mapValues { CoachPeriodization.review(it.value, now) }
        val recoveryByGoal = goals.associateBy { it.id }.mapValues { CoachRecovery.review(pack, input, it.value, now) }

        // 0bis. Matériel de la SÉANCE COURANTE (47B) : une sélection explicite est une
        //    CONFIRMATION valable pour cette séance uniquement — elle ne requiert PAS
        //    une écriture préalable dans l'inventaire permanent (contrat raccord
        //    Work 46 : le sportif choisit ce qu'il a là où il s'entraîne). Pure
        //    fonction : rien n'est écrit dans le profil, ni maintenant ni jamais.
        //    - vide : disponibilité = inventaire permanent confirmé (cp46 exact) ;
        //    - non vide : disponibilité = les ids déclarés présents AU CATALOGUE
        //      (un id inconnu du pack n'est jamais inventé ni mobilisé) ; le reste
        //      de l'inventaire permanent est ÉCARTÉ pour cette séance — le choix
        //      décrit le contexte réel du jour.
        val permanentConfirmedIds = input.equipment.filter { it.confirmed }.map { it.id }.toSet()
        val sessionIds = request.sessionEquipment.intersect(pack.equipment.map { it.id }.toSet())
        val unknownIds = request.sessionEquipment - sessionIds
        if (unknownIds.isNotEmpty())
            notices.add(reason(Code.EQUIPMENT_UNKNOWN_TO_CATALOG, "Matériel déclaré inconnu du catalogue (${unknownIds.joinToString()}) : il n'est ni inventé ni mobilisé. Sélectionne un matériel existant dans l'application.",
                Facts(equipmentIds = unknownIds.toList())))
        val effectiveEquipmentIds: Set<String> =
            if (request.sessionEquipment.isEmpty()) permanentConfirmedIds else sessionIds
        if (request.sessionEquipment.isNotEmpty()) {
            notices.add(if (sessionIds.isNotEmpty())
                reason(Code.SESSION_EQUIPMENT_CONFIRMED, "Matériel de la séance : ${sessionIds.joinToString()} — confirmation valable pour CETTE séance uniquement ; l'inventaire permanent n'est pas modifié. Les exercices sont sélectionnés sur ce matériel en priorité.",
                    Facts(equipmentIds = sessionIds.toList()))
            else
                reason(Code.SESSION_EQUIPMENT_NONE_IN_CATALOG, "Matériel de la séance : aucun matériel déclaré n'existe au catalogue — la sélection se limite au poids du corps, honnêtement.",
                    Facts(equipmentIds = request.sessionEquipment.toList())))
            val notPermanent = sessionIds - permanentConfirmedIds
            if (notPermanent.isNotEmpty())
                notices.add(reason(Code.SESSION_EQUIPMENT_NOT_PERMANENT, "Matériel utilisé sans confirmation permanente (${notPermanent.joinToString()}) : valable pour cette séance ; confirme-le dans le matériel si tu l'utilises régulièrement.",
                    Facts(equipmentIds = notPermanent.toList()), Alternative(Action.CONFIRM_EQUIPMENT_FOR_SESSION)))
        }

        // 1. Squelette disciplinaire : étapes réelles du catalogue, sélection fondée sur
        //    les expositions (un exercice difficile exige une référence réelle).
        //    TYPE DE SÉANCE (mission 47) : le focus est un choix DISTINCT de la
        //    discipline — null = comportement cp46 conservé à l'identique.
        //    47B : une sélection EXPLICITE de matériel mobilise aussi le squelette
        //    focus (Full Body compris) — sinon le matériel demandé serait ignoré.
        val focus = request.effectiveFocus()
        val focused = request.kind.sport == "strength" && (focus != SessionFocus.FULL_BODY || sessionIds.isNotEmpty())
        // CW-PLANNING-003 : même disponibilité que le Coach, y compris sans type de course.
        // La cause est émise ici ; le pont Experience ne reconnaît aucune phrase.
        if (request.kind == SessionKind.RUN &&
            (request.runKind == null || request.runKind == RunSessionsOnDemand.Kind.EASY) &&
            input.settings.availability["run"]?.let { it != "active" } == true
        ) {
            blockers.add(reason(Code.DISCIPLINE_PAUSED,
                "La course est en pause ou indisponible dans tes préférences.",
                Facts(sport = "run"), Alternative(Action.REACTIVATE_DISCIPLINE, sport = "run")))
            return refused(blockers.distinct(), notices.reasons.toList())
        }
        // Intentions transmises par les moteurs délégués (course typée, multisport, hybride).
        var delegated: Map<String, Intent> = emptyMap()
        val skeleton: Plan? = when (request.kind) {
            SessionKind.STRENGTH, SessionKind.CALISTHENICS -> when {
                focused -> focusSkeleton(pack, input, now, focus, effectiveEquipmentIds, sessionIds)
                request.gymSetup -> gymSkeleton(strengthSkeleton(pack, input, now))
                else -> strengthSkeleton(pack, input, now)
            }
            SessionKind.RUN -> when {
                request.runKind != null && request.runKind != RunSessionsOnDemand.Kind.EASY -> {
                    val run = RunSessionsOnDemand.explain(pack, input, tests, now, request.runKind!!, budget)
                    notices.addAll(run.notices)
                    if (run.report.plan == null) blockers.addAll(run.refusals)
                    delegated = run.intents
                    run.report.plan
                }
                else -> runTemplate(input, budget, now)
            }
            SessionKind.MOBILITY -> pack.templates.firstOrNull { it.id == "mobility" }
            // Mission 49 — séance libre multisport : squelettes RÉELS par discipline,
            // réutilisant les moteurs existants (aucune deuxième architecture).
            SessionKind.WALK, SessionKind.RUCK, SessionKind.BIKE, SessionKind.SWIM -> {
                val multi = MultisportOnDemand.explain(pack, input, now, request.kind, budget, effectiveEquipmentIds, request.multisportKind)
                notices.addAll(multi.notices)
                if (multi.report.plan == null) blockers.addAll(multi.refusals)
                delegated = multi.intents
                multi.report.plan
            }
            SessionKind.HYROX -> {
                // Réutilisation PURE de HyroxPrograms : stations réelles, alternance
                // course/force, standards jamais extrapolés. L'objectif hyrox actif
                // est requis — aucun deuxième programme empilé, aucune séance fictive.
                val hyrox = HyroxPrograms.explain(pack, input, now)
                if (hyrox.report.plan == null) {
                    blockers.addAll(hyrox.refusals.ifEmpty {
                        listOf(reason(Code.HYROX_GOAL_REQUIRED, "Le format hybride requiert un objectif hyrox actif : crée-le pour obtenir les stations réelles ; aucune séance fictive n'est inventée.",
                            Facts(sport = "hyrox"), Alternative(Action.CREATE_HYROX_GOAL)))
                    })
                    null
                } else {
                    delegated = hyrox.intents
                    hyrox.report.plan
                }
            }
            SessionKind.CLIMB -> {
                // Le catalogue n'a AUCUNE fiche d'escalade techniquement définie :
                // prescription structurée refusée honnêtement ; la pratique libre
                // reste enregistrable — distinction explicite, rien d'inventé.
                blockers.add(reason(Code.CLIMBING_NOT_PRESCRIBABLE, "Escalade : le catalogue ne définit aucune fiche technique d'escalade permettant une prescription structurée sûre (aucune compétence d'escalade supposée). La pratique libre d'escalade reste enregistrable dans le journal ; une prescription structurée exigerait des fiches techniques réelles au catalogue.",
                    Facts(sport = "climb"), Alternative(Action.RECORD_FREE_PRACTICE, sport = "climb")))
                null
            }
        }
        if (skeleton == null) {
            if (request.runKind != null && request.runKind != RunSessionsOnDemand.Kind.EASY) {
                // Refus d'un type de course : la voie de calibration est DITE par les
                // bloqueurs ci-dessus ; la course facile reste explicitement offerte
                // comme alternative — aucune impasse, aucune boucle de confirmations.
                blockers.add(reason(Code.GUIDANCE_EASY_RUN_AVAILABLE, "La course facile reste disponible : elle est toujours proposable prudemment, sans référence.",
                    Facts(sport = "run", runKind = request.runKind), Alternative(Action.SWITCH_TO_EASY_RUN, sport = "run", runKind = RunSessionsOnDemand.Kind.EASY)))
                if (blockers.size == 1)
                    blockers.add(reason(Code.RUN_KIND_NOT_PRESCRIBABLE, "Le type de course « ${request.runKind.label} » ne peut pas être prescrit dans ce contexte.",
                        Facts(sport = "run", runKind = request.runKind)))
            } else if (focused) {
                blockers.add(reason(Code.FOCUS_NOT_COVERED, "Aucun exercice du catalogue ne couvre le type « ${focus.label} » avec le matériel réellement disponible (${if (effectiveEquipmentIds.isEmpty()) "aucun" else effectiveEquipmentIds.joinToString()}). Aucune séance « équivalente » n'est inventée : élargis le matériel déclaré ou choisis un autre type.",
                    Facts(focus = focus, equipmentIds = effectiveEquipmentIds.toList()), Alternative(Action.WIDEN_EQUIPMENT)))
            } else if (blockers.isEmpty()) {
                // CW-ENGINES-002 (défaut corrigé) : ce message n'est vrai que si AUCUNE cause
                // réelle n'a été dite ; il s'ajoutait à tort après le refus d'un moteur délégué.
                blockers.add(reason(Code.NO_TEMPLATE, "Aucun template de référence ne permet de construire cette séance dans le pack actuel. La demande est conservée telle quelle ; rien n'est inventé.",
                    Facts(sport = request.kind.sport, multisportKind = request.multisportKind)))
            }
            return refused(blockers.distinct(), notices.reasons.toList())
        }

        // 2. Douleurs : chaque étape de CHAQUE bloc est examinée ; retrait ou
        //    substitution directe réelle, jamais une variante inventée.
        val painFiltered = filterPain(pack, skeleton, activePain, input.equipment, now, notices)
        // 3. Matériel : sans équipement confirmé, les étapes MAIN qui en exigent sont retirées.
        val equipmentFiltered = filterEquipment(pack, painFiltered, input, request, notices)
        // 4. Récupération / périodisation : ÉTAPE PAR ÉTAPE — une étape difficile qui
        //    sert un objectif suspendu est retirée ; une étape indépendante reste.
        val recoveryFiltered = filterHardWork(
            pack, equipmentFiltered, goals, periodizationByGoal, recoveryByGoal, notices,
        )

        fun steps(block: Block) = recoveryFiltered.steps.filter { it.block == block }
        if (steps(Block.MAIN).isEmpty()) {
            blockers.add(reason(Code.NO_MAIN_EXERCISE_LEFT, "Aucun exercice principal ne survit aux restrictions du jour (matériel, douleurs, récupération). Aucune séance « de remplacement » n'est inventée : précise le matériel disponible ou demande une mobilité.",
                Facts(sport = request.kind.sport), Alternative(Action.REQUEST_MOBILITY)))
            return refused(blockers.distinct(), notices.reasons.toList())
        }
        for (block in listOf(Block.WARMUP, Block.COOLDOWN)) {
            if (steps(block).isEmpty()) {
                blockers.add(reason(Code.BLOCK_FULLY_RESTRICTED, "Bloc ${block.name.lowercase()} entièrement couvert par des restrictions actives : aucune séance complète et sûre ne peut être assemblée honnêtement. Aucun équivalent approximatif n'est inventé.",
                    Facts(block = block, painIds = activePain.map { it.id })))
                return refused(blockers.distinct(), notices.reasons.toList())
            }
        }

        // 5. Composition adaptative : la durée demandée est visée réellement — passages
        //    des exercices principaux, séries ajustées dans les plafonds prudents du
        //    catalogue, compléments proportionnés. Rien d'inventé, rien de gonflé.
        // Capacités DÉMONTRÉES par exercice : sans exposition comparable, la capacité
        // est inconnue et la dose du catalogue reste la référence (ni débutant ni
        // permission d'accumuler).
        val demonstrated = recoveryFiltered.steps
            .filter { it.block == Block.MAIN }
            .map { it to demonstratedSets(input, it.exercise, now) }
        val demonstratedByExercise = demonstrated.map { it.first.exercise to it.second }.toMap()

        // Restrictions vivantes : TOUT exercice ajouté après ce point (compléments
        // compris) doit les repasser — douleur, matériel, corps seulement.
        fun respectsRestrictions(step: Step): Boolean {
            val exercise = pack.exercises.firstOrNull { it.id == step.exercise } ?: return false
            val painConflict = activePain.any { p ->
                "zone" in p.rules && BodyLocation.affects(p.zone, exercise.zones)
            }
            if (painConflict) return false
            val missing = exercise.equipment.filter { it !in effectiveEquipmentIds }
            if (missing.isNotEmpty() && step.block == Block.MAIN) return false
            return !request.bodyweightOnly || exercise.equipment.isEmpty()
        }

        // MOUVEMENTS DE CATALOGUE RÉELS disponibles pour servir le budget demandé : fiches,
        // matériel et zones existants, dose du catalogue, restrictions déjà passées.
        // Un mouvement retiré par les filtres du jour (douleur, matériel, récupération) ne
        // revient JAMAIS : jamais de réintroduction après filtrage.
        val removedExercises = skeleton.steps.map { it.exercise }.toSet() -
            recoveryFiltered.steps.map { it.exercise }.toSet()
        val suspendedGoals = goals.filter { g ->
            CoachPeriodization.blocksDirectHardWork(periodizationByGoal.getValue(g.id)) ||
                recoveryByGoal.getValue(g.id).blocksHardWork
        }
        // Un mouvement DIFFICILE qui sert un objectif suspendu ne peut pas non plus être
        // ajouté par la composition : la suspension vaut pour la séance entière.
        val suspendedHard = if (suspendedGoals.isEmpty()) emptySet() else
            pack.templates.flatMap { it.steps }.filter { it.hard }
                .filter { step -> suspendedGoals.any { g -> Coach.serves(pack, recoveryFiltered.copy(steps = listOf(step)), g) } }
                .map { it.exercise }.toSet()
        val catalogue = cataloguePool(
            pack, input, now, recoveryFiltered.steps, effectiveEquipmentIds, request.bodyweightOnly,
            allowEquipment = request.gymSetup || request.sessionEquipment.isNotEmpty(),
            qualities = if (focused) focus.targetQualities else null,
            restrictions = { s -> respectsRestrictions(s) }, mobility = request.kind == SessionKind.MOBILITY,
            excluded = removedExercises + suspendedHard,
        )
        // Discipline-calibré : la course porte un volume plafonné par la sortie démontrée
        // (jamais 162 min sans historique), la mobilité sert le temps demandé par les
        // mouvements de mobilité du catalogue, le calisthenics reste strict (contrainte
        // technique et nerveuse), la musculation compose passages/séries sur plafonds démontrés.
        val composed = when (request.kind) {
            SessionKind.STRENGTH ->
                compose(pack, recoveryFiltered, budget, demonstratedByExercise, { s -> respectsRestrictions(s) }, notices, catalogue)
            SessionKind.CALISTHENICS ->
                compose(pack, recoveryFiltered, budget, demonstratedByExercise, { s -> respectsRestrictions(s) }, notices, catalogue)
                    .let { capped ->
                        // Calisthenics : contrainte technique et nerveuse — un seul
                        // passage au-delà du catalogue jamais ; la dose démontrée reste
                        // la limite, les répétitions de passages sont exclues.
                        capped.copy(steps = capped.steps.filterNot { it.id.startsWith("od-r") && it.hard })
                    }
            // Course typée (mission 48) : le squelette VENU DE RunSessionsOnDemand
            // est le plan réel — les allures chiffrées des efforts ne sont JAMAIS
            // recomposées ni écrasées ; les filtres de sécurité l'ont déjà traversé.
            SessionKind.RUN -> recoveryFiltered
            // Mobilité : ni charge ni capacité à démontrer — le temps demandé se sert des
            // mouvements de mobilité réels du catalogue.
            SessionKind.MOBILITY ->
                composeMobility(recoveryFiltered, budget, catalogue.filter { it.block == Block.MOBILITY }, notices)
            SessionKind.WALK, SessionKind.RUCK, SessionKind.BIKE,
            SessionKind.SWIM, SessionKind.HYROX, SessionKind.CLIMB -> recoveryFiltered
        }

        if (Coach.estimateMinutes(composed) > budget) {
            val feasible = if (request.kind == SessionKind.MOBILITY) Coach.estimateMinutes(composed).takeIf { it in MIN_MINUTES..MAX_MINUTES }
                else firstFeasibleBudget(pack, recoveryFiltered)
            val durationMessage = if (feasible == null) "Budget de $budget minutes insuffisant : aucune durée admissible n'est déterminable dans la plage de $MIN_MINUTES à $MAX_MINUTES minutes. Choisis une autre discipline."
                else "Budget de $budget minutes insuffisant : la séance complète la plus réduite possible (échauffement, travail, retour au calme) demande $feasible minutes dans ce contexte. Une séance tronquée ne serait pas honnête ; demande au moins $feasible minutes ou une autre discipline."
            blockers.add(reason(Code.BUDGET_TOO_SHORT, durationMessage,
                Facts(sport = request.kind.sport, budgetMinutes = budget, requiredMinutes = feasible), feasible?.let { Alternative(Action.REQUEST_AT_LEAST_MINUTES, minutes = it) }))
            return refused(blockers.distinct(), notices.reasons.toList())
        }

        val candidate = composed.copy(id = "on-demand-${request.kind.name.lowercase()}-$now", reasons = emptyList())
        // Les DISCLOSURES du squelette (ex. « aucune allure enregistrée : plage prudente par
        // défaut ») sont honnêtes : elles remontent dans les notices, jamais effacées.
        composed.reasons.forEach { disclosure ->
            notices.add(reason(Code.SKELETON_DISCLOSURE, disclosure, Facts(sport = request.kind.sport)))
        }

        // 6. Charges : fondées sur les faits, sinon méthode explicite — jamais une devinette.
        val loadBases = mutableMapOf<String, LoadBasis>()
        val loaded = applyKnownLoads(pack, input, candidate, now, notices, loadBases)

        // 7. Sécurité Coach appliquée à l'identique — aucun contournement de la demande.
        val validator = Validator(pack)
        // 47B : la validation reçoit la vue MATÉRIEL DE SÉANCE — le matériel déclaré
        // pour cette séance y est confirmé (pure vue, aucune écriture permanente) ;
        // sans sélection, l'inventaire permanent confirmé est utilisé tel quel.
        val sessionEquipmentView: List<Equipment> =
            if (request.sessionEquipment.isEmpty()) input.equipment
            else {
                // La vue de séance CONFIRME le matériel déclaré pour cette séance en
                // conservant ses caractéristiques d'origine (valeurs, tare, bandes) :
                // une confirmation de séance n'invente jamais de capacité.
                val catalogIds = pack.equipment.map { it.id }.toSet()
                val declared = request.sessionEquipment.intersect(catalogIds)
                input.equipment.map { eq ->
                    when {
                        eq.id in declared -> eq.copy(confirmed = true)
                        // Hors de la sélection de séance : écarté pour CETTE séance.
                        else -> eq.copy(confirmed = false)
                    }
                }
            }
        val errors = loaded.steps.flatMap { engine.stepSafetyErrors(it, input, loaded.calibration, rec.qualities) } +
            validator.errors(loaded, sessionEquipmentView)
        if (errors.isNotEmpty()) {
            blockers.addAll(errors.distinct().map { reason(Code.SAFETY_REFUSAL, "Sécurité : $it", Facts(sport = request.kind.sport, detail = it)) })
            return refused(blockers.distinct(), notices.reasons.toList())
        }
        if (request.kind.sport != "mobility" && AnatomicalLoad.hardOverlap(pack, loaded, anatomy).isNotEmpty()) {
            val zones = AnatomicalLoad.hardOverlap(pack, loaded, anatomy)
            blockers.add(reason(Code.ANATOMICAL_LOAD_HIGH, "Charge anatomique récente élevée sur ${zones.joinToString { BodyLocation.zones[it] ?: it }} : le travail difficile demandé recouvre ces zones aujourd'hui. Une mobilité légère reste possible sur demande.",
                Facts(bodyZones = zones.toList()), Alternative(Action.REQUEST_MOBILITY)))
            return refused(blockers.distinct(), notices.reasons.toList())
        }
        if (request.bodyweightOnly && loaded.steps.any { s ->
                s.load.kind != LoadKind.BODYWEIGHT ||
                    pack.exercises.find { it.id == s.exercise }?.equipment.orEmpty().isNotEmpty()
            }
        ) {
            blockers.add(reason(Code.BODYWEIGHT_ONLY_CONFLICT, "Contexte sans matériel : les exercices de cette séance nécessitent un équipement non disponible. Aucune variante « équivalente » n'est inventée à la place.",
                Facts(exerciseId = loaded.steps.firstOrNull { s -> s.load.kind != LoadKind.BODYWEIGHT || pack.exercises.find { it.id == s.exercise }?.equipment.orEmpty().isNotEmpty() }?.exercise)))
            return refused(blockers.distinct(), notices.reasons.toList())
        }

        val estimated = Coach.estimateMinutes(loaded)
        // Écart honnête : la notice n'est émise QUE si l'écart existe, et dit les deux
        // nombres. Une notice ne « satisfait » pas une demande inadaptée : elle nomme
        // la limite réelle et l'option la plus utile.
        if (estimated < budget) {
            // La CAUSE PRÉCISE de l'écart, et ce qu'il faut mesurer pour l'élargir. Une prise
            // de repères courte n'est jamais présentée comme une séance de la durée demandée.
            val withoutReference = recoveryFiltered.steps
                .filter { it.block == Block.MAIN }
                .mapNotNull { s -> s.exercise.takeIf { demonstratedByExercise[it] == null } }
                .distinct()
            val runHistory = input.activities
                .filter { it.at <= now && it.sport == "run" }
                .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
                .maxByOrNull { it.first.at }?.second
            val runWithoutHistory = request.kind == SessionKind.RUN && runHistory == null
            val cause = when {
                request.kind == SessionKind.MOBILITY ->
                    "aucune capacité n'est en cause (ni charge, ni effort) : le temps disponible est servi par les mouvements de mobilité réels du catalogue, chacun à sa dose ; répéter un mouvement n'y ajouterait rien — il manque ${budget - estimated} min de contenu réel"
                runWithoutHistory ->
                    "aucune sortie course démontrée : le volume principal reste plafonné à ${RUN_PRUDENT_MAIN_SECONDS / 60} minutes prudentes, jamais extrapolé à partir de la demande"
                request.kind == SessionKind.RUN ->
                    "le volume principal est plafonné à ta dernière sortie démontrée (× 1,25) ; l'échauffement et le retour au calme sont fixes, d'où l'écart de ${budget - estimated} min"
                withoutReference.isNotEmpty() ->
                    "aucune exposition démontrée comparable pour ${withoutReference.joinToString(", ")} : leur dose reste celle du catalogue, en un seul passage, et leurs séries ne sont pas gonflées sans preuve ; les exercices démontrés, eux, servent le budget"
                else ->
                    "les prescriptions sûres du catalogue et tes restrictions actuelles plafonnent la séance à cette durée"
            }
            val toMeasure = when {
                request.kind == SessionKind.MOBILITY ->
                    "Ce qu'il faut confirmer pour une séance plus complète : aucun relevé à faire — ce reliquat vient du contenu du catalogue de mobilité, pas d'une capacité à démontrer. Pour occuper plus de temps aujourd'hui, demande une autre discipline (course, musculation) ou accepte cette séance de mobilité de $estimated min."
                runWithoutHistory ->
                    "Ce qu'il faut mesurer pour une séance plus complète : une sortie course enregistrée (durée et allure) fait foi ; sans elle, le volume prudent reste le même."
                request.kind == SessionKind.RUN ->
                    "Ce qu'il faut mesurer pour une séance plus complète : une sortie course plus longue enregistrée ferait monter le volume principal ; sans elle, le plafond prudent reste valable."
                withoutReference.isNotEmpty() ->
                    "Ce qu'il faut mesurer pour une séance plus complète : enregistre tes séries réelles de ${withoutReference.joinToString(", ")} (répétitions et charges) — la prochaine séance s'appuiera sur ces preuves et pourra servir le budget demandé."
                else ->
                    "Ce qu'il faut confirmer pour une séance plus complète : le matériel réellement disponible aujourd'hui, les séries déjà réalisées et les douleurs en cours ; puis redemande la séance."
            }
            notices.add(reason(Code.DURATION_BELOW_BUDGET, "Durée estimée $estimated min pour un budget de $budget min : les prescriptions sûres du catalogue et tes restrictions actuelles plafonnent la séance à cette durée. Le reliquat n'est pas comblé artificiellement ; allonge les repos au ressenti ou demande une seconde discipline aujourd'hui.",
                Facts(estimatedMinutes = estimated, budgetMinutes = budget)))
            notices.add(reason(Code.CALIBRATION_DURATION_SHORT,
                "$budget min demandées · $estimated min proposées : $cause. $toMeasure",
                Facts(requestedMinutes = budget, estimatedMinutes = estimated, budgetMinutes = budget, detail = cause)))
        }

        // Limitation de couverture DITE : sans étape de tirage sûre dans la séance, la
        // proposition n'est pas présentée comme un Full Body équilibré. Le catalogue
        // n'a aucun tirage modéré sans matériel — l'écart est nommé, pas masqué.
        val hasPull = loaded.steps.any { s ->
            s.block == Block.MAIN && pack.exercises.find { it.id == s.exercise }?.transfers?.get("pull").let { it != null && it > 0 }
        }
        if (request.kind == SessionKind.STRENGTH || request.kind == SessionKind.CALISTHENICS) {
            if (!hasPull)
                notices.add(reason(Code.COVERAGE_PULL_MISSING, "Couverture incomplète assumée : aucun mouvement de tirage ne peut être travaillé de façon sûre dans ce contexte (aucun tirage modéré sans matériel dans le catalogue, barre ou exposition de tractions absente). La séance reste un Full Body partiel — poussée, jambes, chaîne postérieure, mollets — et ne se présente pas comme équilibrée en tirage."))
            else
                notices.add(reason(Code.COVERAGE_COMPLETE, "Couverture complète : poussée, tirage, jambes, chaîne postérieure et gainage sont tous présents dans cette séance."))
        }

        val served = goals.filter { Coach.serves(pack, loaded, it) }
        recoveryByGoal.values.filter { it.blocksHardWork }.forEach {
            notices.add(reason(Code.GOAL_HARD_WORK_SUSPENDED, "Objectif ${it.goal.name} · ${it.stage} : le travail difficile ou spécifique reste suspendu jusqu'à une exposition réelle compatible.",
                Facts(goalIds = listOf(it.goal.id), recoveryStage = it.stage, percent = it.volumePercent, gapDays = it.gapDays)))
        }
        val reasons = buildList {
            add("Séance construite sur ta demande du jour : ${request.kind.label}" + (request.minutes?.let { ", $it minutes disponibles" } ?: "") + ".")
            addAll(notices.texts)
            add("Le programme de fond et tes objectifs restent inchangés : cette proposition n'est ni une activité réalisée, ni un changement de priorité sportive.")
            add("La séance initialement prévue n'est ni enregistrée comme réalisée, ni marquée manquée : rien à rattraper.")
            served.forEach { g ->
                add("Entretien compatible avec l'objectif ${g.name} : aucune priorité modifiée pour autant.")
            }
            if (loaded.calibration) add("Repères à construire : cette proposition ne prouve aucune capacité actuelle.")
        }

        val finalNotices = notices.distinct()
        val intents = loaded.steps.associate { step ->
            step.id to (delegated[step.id] ?: localIntent(request, input, step, loadBases[step.id]))
        }
        return ExplainedProposal(
            SessionOnDemandProposal(
                request,
                SessionOnDemandPlan(loaded, estimated, finalNotices.texts(), served, reasons.distinct()),
                emptyList(),
                finalNotices.texts(),
            ),
            emptyList(), finalNotices, intents,
        )
    }

    /**
     * Intention d'une étape composée ICI (musculation, calisthenics, mobilité, course facile).
     * Descriptive seulement : rôle par bloc, effort lu du drapeau `hard` du catalogue (aucun
     * nouveau seuil), allure facile déclarée ou plage prudente par défaut (480 s/km).
     */
    private fun localIntent(request: SessionOnDemandRequest, input: Input, step: Step, loadBasis: LoadBasis?): Intent {
        val role = StepPrescriptions.roleOfBlock(step.block)
        val paceBasis = if (step.paceLow == null) null
        else if (input.settings.easyPace != null) PaceBasis.DECLARED_EASY_PACE else PaceBasis.DEFAULT_PRUDENT_PACE
        return when {
            request.kind == SessionKind.RUN && step.block == Block.MAIN ->
                Intent(Role.WORK, Effort.EASY, WorkType.EASY_RUN, paceBasis, loadBasis = LoadBasis.NOT_APPLICABLE)
            request.kind == SessionKind.MOBILITY ->
                Intent(if (step.block == Block.MAIN) Role.MOBILITY else role, Effort.VERY_EASY, WorkType.MOBILITY, paceBasis, loadBasis = LoadBasis.NOT_APPLICABLE)
            step.block == Block.MAIN ->
                Intent(Role.WORK, if (step.hard) Effort.HARD else Effort.MODERATE, WorkType.STRENGTH, paceBasis, loadBasis = loadBasis)
            else -> Intent(role, Effort.EASY, null, paceBasis, loadBasis = LoadBasis.NOT_APPLICABLE)
        }
    }

    private val E = SportReasons.Engine.SESSION_ON_DEMAND
    private fun reason(code: Code, text: String, facts: Facts = Facts()) = Reason(E, code, text, facts)

    /** Accepter : produit le point de départ d'une séance (contrat Work), jamais une activité réalisée. */
    fun accept(proposal: SessionOnDemandProposal, now: Long): Session? {
        val plan = proposal.plan?.plan ?: return null
        if (!proposal.acceptable()) return null
        return Session(
            id = "on-demand-session-$now",
            plan = plan,
            started = now,
            current = plan.steps.firstOrNull()?.id,
            stage = Stage.WARMUP,
            initialPlan = plan,
        )
    }

    /** Refuser : aucun journal, aucune trace, aucun objectif touché. */
    fun decline(proposal: SessionOnDemandProposal): SessionOnDemandProposal =
        proposal.copy(state = SessionProposalState.REFUSED)

    // — sélection —

    /**
     * Même règle de référence que `Engine.stepSafetyErrors` pour un exercice difficile :
     * une série MAIN réelle de cet exercice dans les 28 derniers jours, technique non
     * échouée, contexte ni douleur ni maladie ni allégement. Utilisée pour CHOISIR les
     * étapes difficiles admises ; la vérification finale reste appliquée.
     */
    internal fun hasRecentMainExposure(input: Input, exercise: String, now: Long): Boolean =
        input.activities.any { a ->
            a.at <= now && now - a.at < REFERENCE_WINDOW_DAYS * DAY &&
                a.sets.any { r ->
                    r.exercise == exercise && r.block == Block.MAIN &&
                        r.at <= now && r.context !in setOf("pain", "light", "illness") &&
                        r.techniqueOk != false
                }
        }

    /**
     * Squelette musculation, fondé sur les TEMPLATES RÉELS du pack — rien d'inventé :
     * - socle modéré : wall_pushup, squat, bridge (MAIN de `foundation`) + calf (`legs`),
     *   valable sans aucun historique (prise de repères corps entier : poussée, jambes,
     *   chaîne postérieure, mollets) ;
     * - `pushup` (difficile) remplace wall_pushup uniquement si la règle de référence
     *   est déjà satisfaite par une exposition réelle ;
     * - `pullup` (difficile) s'ajoute uniquement avec barre CONFIRMÉE et exposition
     *   réelle ; son échauffement spécifique scap_pull l'accompagne ;
     * - limitation DITE : sans exposition ni matériel, aucune étape de tirage n'existe au
     *   catalogue en modéré sans équipement — la séance n'est pas présentée comme
     *   « équilibrée en tirage », l'écart est nommé par [propose].
     */
    internal fun strengthSkeleton(pack: Pack, input: Input, now: Long): Plan? {
        val foundation = pack.templates.firstOrNull { it.id == "foundation" } ?: return null
        val push = pack.templates.firstOrNull { it.id == "push" }
        val pull = pack.templates.firstOrNull { it.id == "pull" }
        val legs = pack.templates.firstOrNull { it.id == "legs" }

        val warmup = foundation.steps.filter { it.block == Block.WARMUP }.toMutableList()
        val cooldown = foundation.steps.filter { it.block == Block.COOLDOWN }
        val core = foundation.steps.filter { it.block == Block.CORE }
        val mobility = foundation.steps.filter { it.block == Block.MOBILITY }
        val mains = mutableListOf<Step>()

        val pushup = push?.steps?.firstOrNull { it.block == Block.MAIN && it.exercise == "pushup" }
        if (pushup != null && hasRecentMainExposure(input, "pushup", now)) {
            mains += pushup
        } else {
            foundation.steps.filter { it.block == Block.MAIN && it.exercise == "wall_pushup" }.forEach { mains += it }
        }
        foundation.steps.filter { it.block == Block.MAIN && it.exercise == "squat" }.forEach { mains += it }
        foundation.steps.filter { it.block == Block.MAIN && it.exercise == "bridge" }.forEach { mains += it }
        legs?.steps?.filter { it.block == Block.MAIN && it.exercise == "calf" }?.forEach { mains += it }

        val pullup = pull?.steps?.firstOrNull { it.block == Block.MAIN && it.exercise == "pullup" }
        val pullbarConfirmed = input.equipment.any { it.id == "pullbar" && it.confirmed }
        if (pullup != null && pullbarConfirmed && hasRecentMainExposure(input, "pullup", now)) {
            mains += pullup
            pull?.steps?.filter { it.block == Block.WARMUP && it.exercise == "scap_pull" }?.forEach { warmup += it }
        }
        if (mains.isEmpty()) return null
        return Plan(
            id = "on-demand-full-body",
            name = if (mains.any { it.exercise == "pushup" || it.exercise == "pullup" })
                "Full Body à la demande"
            else "Full Body à la demande · prise de repères",
            sport = "strength",
            steps = warmup + mains + core + mobility + cooldown,
        )
    }

    /**
     * Socle SALLE ÉQUIPÉE (demande explicite `gymSetup`, cf. recette « Full Body,
     * 45 minutes, salle équipée »). Le raccord confirme chaque équipement pour cette
     * séance ; aucune disponibilité globale ne se déduit du mot « salle ». Les étapes
     * à matériel n'entrent QUE sur cette demande explicite,
     * jamais par défaut : sans elle, la séance sans historique reste le socle poids du
     * corps inchangé (aucune loi affaiblie pour couvrir une recette).
     *
     * Ce socle ajoute, aux côtés des exercices du squelette de base : un TIRAGE à
     * machine ou haltères (le catalogue n'a aucun tirage modéré sans matériel) et,
     * selon l'équipement confirmé, une poussée et un travail de jambes à matériel.
     * Toutes les étapes restent MODÉRÉES (aucune `hard`, doses prudentes 2 × 8-10,
     * RIR explicite, repos complet) : une série ordinaire n'est pas un test maximal.
     *
     * CHARGES : sans exposition réalisée comparable, la charge est INCONNUE et TYPÉE
     * par équipement ([LoadKind.EQUIPMENT_UNKNOWN], kg null, interdit comme
     * résultat réalisé par ResultValidation) — elle est DITE inconnue dans
     * l'instruction avec saisie possible de la charge réellement utilisée. Le 0 kg,
     * la charge fictive et l'estimation déguisée en mesure sont exclus.
     */
    internal fun gymSkeleton(base: Plan?): Plan? {
        if (base == null) return null
        val extra = mutableListOf<Step>()
        fun step(
            id: String, exercise: String, sets: Int, reps: Int, rest: Int,
            load: Load, equipment: String,
        ) = Step(
            id = id, exercise = exercise, block = Block.MAIN, sets = sets, reps = reps,
            load = load, rest = rest, rir = 3,
            instruction = "Matériel confirmé pour cette séance : charge INCONNUE — aucune exposition réalisée comparable. " +
                "Choisis la première charge qui laisse au moins 3 répétitions en réserve sur toutes les séries, " +
                "et saisis la charge réellement utilisée ; elle ne sera jamais estimée ni remplacée par 0 kg.",
            purpose = "Prise de repères à $equipment : dose prudente, marge large, arrêt au premier changement technique.",
        )
        // Tirage : le catalogue n'a AUCUN tirage modéré sans matériel — la salle en offre.
        extra += step("od-gym-pulldown", "lat_pulldown", 2, 10, 90, Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "lat_machine"), "machine")
        extra += step("od-gym-lowrow", "low_row", 2, 10, 90, Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "cable"), "poulie")
        // Poussée et jambes : mêmes doses prudentes que le socle corps, à matériel.
        extra += step("od-gym-chestpress", "chest_press", 2, 10, 90, Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "chest_press_machine"), "machine")
        extra += step("od-gym-legpress", "leg_press", 2, 10, 120, Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "leg_press_machine"), "machine")
        extra += step("od-gym-legcurl", "leg_curl", 2, 10, 90, Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "leg_curl_machine"), "machine")
        return base.copy(
            id = "on-demand-full-body-gym",
            name = "Full Body à la demande · selon le matériel confirmé",
            steps = base.steps + extra,
        )
    }

    /**
     * Squelette par FOCUS (mission 47) : une séance « haut du corps » travaille
     * RÉELLEMENT le haut du corps — la sélection est fondée sur les zones et transferts
     * des fiches, jamais sur un renommage. Lois conservées à l'identique :
     * - MODÉRÉ d'abord : les étapes `hard` (pullup, pushup...) n'entrent qu'avec une
     *   exposition MAIN réelle de moins de 28 jours (règle « référence à construire ») ;
     * - MATÉRIEL : chaque exercice n'entre que si TOUT son matériel requis est
     *   réellement disponible — inventaire confirmé INTERSECTÉ avec le matériel
     *   déclaré pour la séance courante ; le choix de séance ne modifie jamais
     *   l'inventaire permanent. « Avec haltères » n'est pas « salle équipée » ;
     * - SÉLECTION HONNÊTE : préférer les exercices SANS matériel requis (poids du
     *   corps) quand ils couvrent le focus, puis ceux couverts par le matériel
     *   disponible ; les autres sont écartés — jamais une « équivalence » inventée ;
     * - si le focus ne peut PAS être couvert (aucun exercice compatible), le retour
     *   est null et `propose` nommera l'impossibilité au lieu de dériver vers un
     *   Full Body silencieux.
     *
     * @param availableIds équipements réellement mobilisables pour CETTE séance
     *        (inventaire confirmé ∩ matériel de séance).
     */
    internal fun focusSkeleton(
        pack: Pack,
        input: Input,
        now: Long,
        focus: SessionFocus,
        availableIds: Set<String>,
        requestedIds: Set<String> = emptySet(),
    ): Plan? {
        val foundation = pack.templates.firstOrNull { it.id == "foundation" } ?: return null
        val warmup = foundation.steps.filter { it.block == Block.WARMUP }.toMutableList()
        val cooldown = foundation.steps.filter { it.block == Block.COOLDOWN }
        val core = foundation.steps.filter { it.block == Block.CORE }
        val mobility = foundation.steps.filter { it.block == Block.MOBILITY }

        val covered = focus.targetQualities
        val expectedZones = focus.expectedZones

        fun covers(exercise: com.programmesport.Exercise): Boolean {
            val byQuality = exercise.transfers.any { (q, v) -> q in covered && v > 0 }
            val byZones = exercise.zones.any { it in expectedZones }
            return byQuality && byZones
        }

        fun equipmentOk(exercise: com.programmesport.Exercise): Boolean =
            exercise.equipment.all { it in availableIds }

        // Difficulté RÉELLE tirée du pack : un exercice est « hard » si le catalogue
        // le prescrit ainsi dans ses templates (ex. pullup, pushup). Sans exposition
        // MAIN réelle de moins de 28 jours, il n'entre pas — la loi « référence
        // spécifique à construire » n'est pas contournée.
        val hardExercises = pack.templates
            .flatMap { it.steps }
            .filter { it.hard }
            .map { it.exercise }
            .toSet()

        // 47B — LE MATÉRIEL DÉCLARÉ EST RÉELLEMENT UTILISÉ :
        // une séance « avec haltères » demandée explicitement ne devient jamais
        // silencieusement une séance au poids du corps. Pour CHAQUE qualité ciblée
        // par le focus, un exercice ÉQUIPÉ du matériel demandé est retenu en
        // priorité dès qu'un candidat compatible et autorisé existe ; le poids du
        // corps ne vient qu'en complément (et jamais comme évitement du matériel).
        fun equipped(exercise: com.programmesport.Exercise): Boolean =
            exercise.equipment.isNotEmpty() && exercise.equipment.all { it in requestedIds }

        fun eligible(exercise: com.programmesport.Exercise): Boolean =
            covers(exercise) && equipmentOk(exercise) &&
                (exercise.id !in hardExercises || hasRecentMainExposure(input, exercise.id, now))

        fun mainQuality(exercise: com.programmesport.Exercise): String? =
            covered.filter { (exercise.transfers[it] ?: 0.0) > 0 }.maxByOrNull { exercise.transfers[it] ?: 0.0 }

        val eligiblePool = pack.exercises.filter { eligible(it) }
        if (eligiblePool.isEmpty()) return null

        // Sélection : par qualité couverte, l'exercice ÉQUIPÉ du matériel demandé
        // d'abord (le plus gros transfert vers cette qualité), puis complément
        // poids du corps pour la variété — l'équilibre du focus est préservé :
        // chaque qualité reste représentée, et le matériel demandé est travaillé
        // dès que le catalogue le permet.
        val chosen = mutableListOf<com.programmesport.Exercise>()
        covered.forEach { quality ->
            // 47B : le meilleur transfert vers la qualité d'abord (id en départage
            // stable) — le matériel demandé produit l'effet attendu : l'exercice
            // ÉQUIPÉ le plus pertinent pour la qualité, pas le premier venu.
            val equippedForQuality = eligiblePool
                .filter { equipped(it) && (it.transfers[quality] ?: 0.0) > 0 }
                .sortedWith(compareBy<com.programmesport.Exercise> { -(it.transfers[quality] ?: 0.0) }.thenBy { it.id })
            val best = equippedForQuality.firstOrNull() ?: eligiblePool
                .filter { (it.transfers[quality] ?: 0.0) > 0 }
                .sortedWith(compareBy<com.programmesport.Exercise> { -(it.transfers[quality] ?: 0.0) }.thenBy { it.id })
                .firstOrNull()
            if (best != null && best !in chosen) chosen += best
        }
        // Complément (variété) : sans doublon, pool trié stable.
        eligiblePool
            .sortedWith(compareBy<com.programmesport.Exercise> { it.equipment.isNotEmpty() }.thenBy { it.id })
            .filter { it !in chosen }
            .take((4 - chosen.size).coerceAtLeast(0))
            .forEach { chosen += it }
        if (chosen.isEmpty()) return null

        // Dose prudente de démarrage : 2 × 8-10, RIR 3, repos complet — une série
        // ordinaire n'est pas un test maximal. Les expositions réelles plafonnent
        // ensuite via compose/sessionCap (lois cp43/46 inchangées).
        val mains = chosen.take(4).mapIndexed { index, ex ->
            Step(
                id = "od-focus-${focus.name.lowercase()}-$index",
                exercise = ex.id,
                block = Block.MAIN,
                sets = 2,
                reps = if (focus == SessionFocus.PULL || focus == SessionFocus.UPPER_BODY) 8 else 10,
                load = if (ex.equipment.isEmpty()) Load(LoadKind.BODYWEIGHT)
                else Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = ex.equipment.first()),
                rest = 90,
                rir = 3,
                instruction = if (ex.equipment.isEmpty())
                    "Série ordinaire à marge large : arrête chaque série dès que la technique change, aucun échec recherché."
                else
                    "Charge INCONNUE — aucune exposition réalisée comparable. Choisis la première charge qui laisse au moins 3 répétitions en réserve sur toutes les séries, puis saisis la charge réellement utilisée ; elle ne sera jamais estimée ni remplacée par 0 kg.",
                purpose = "Travail ${focus.label.lowercase()} : ${ex.fr}.",
                hard = ex.id in hardExercises,
            )
        }
        return Plan(
            id = "on-demand-${focus.name.lowercase()}",
            name = "${focus.label} à la demande",
            sport = "strength",
            steps = warmup + mains + core + mobility + cooldown,
        )
    }

    /**
     * Course à la demande : l'allure facile des réglages (ou une plage prudente dite
     * comme telle), et un volume principal proportionné au budget — la durée est visée,
     * pas seulement plafonnée. Aucune allure spécifique n'est extrapolée.
     */
    internal fun runTemplate(input: Input, budget: Int, now: Long): Plan {
        val easy = input.settings.easyPace ?: 480
        val default = input.settings.easyPace == null
        // Volume principal plafonné par la dernière sortie continue DÉMONTRÉE (× 1,25) ;
        // sans sortie observée, volume prudent de 30 minutes — jamais 162 min inventées.
        val demonstratedSeconds = input.activities
            .filter { it.at <= now && it.sport == "run" }
            .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
            .maxByOrNull { it.first.at }?.second
        val requestedSeconds = ((budget - 18) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null -> RUN_PRUDENT_MAIN_SECONDS.coerceAtMost(requestedSeconds)
            else -> (demonstratedSeconds * RUN_DEMONSTRATED_FACTOR).toLong().coerceAtMost(requestedSeconds.toLong()).toInt()
        }
        val core = listOf(
            Step("on-demand-run-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0, instruction = "Marcher progressivement, sans charge ajoutée.", purpose = "Élever progressivement l’activité."),
            Step("on-demand-run-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true, instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer chevilles et appuis."),
            Step("on-demand-run-jog", "run", Block.WARMUP, 1, seconds = 300, rest = 0, paceLow = easy + 45, paceHigh = easy + 65, instruction = "Trottiner en gardant une conversation facile.", purpose = "Préparer la course sans fatigue recherchée."),
        )
        val main = listOf(
            Step("on-demand-run-main", "run", Block.MAIN, 1, seconds = mainSeconds, rest = 0, paceLow = easy, paceHigh = easy + 20, instruction = "Rester à l’allure facile ; ralentir si la conversation devient difficile.", purpose = "Volume courant à allure confortable, fondé sur ton budget du jour."),
        )
        val suffix = listOf(
            Step("on-demand-run-cool", "run", Block.COOLDOWN, 1, seconds = 300, rest = 0, paceLow = easy + 90, paceHigh = easy + 120, instruction = "Ralentir progressivement, respiration facile.", purpose = "Faire redescendre l’effort."),
            Step("on-demand-run-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0, instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la séance."),
        )
        return Plan(
            id = "on-demand-run",
            name = "Course facile à la demande",
            sport = "run",
            steps = core + main + suffix,
            reasons = if (default) listOf("Aucune allure enregistrée : plage prudente par défaut, dite comme telle ; aucune performance supposée.") else emptyList(),
        )
    }

    /**
     * Adaptateur course typée (mission 48) : réutilise [RunSessionsOnDemand]
     * (zones et références du moteur, jamais un second moteur). Les bloqueurs du
     * type (référence VMA absente, sortie longue sans base démontrée, douleurs)
     * sont propagés TELS QUELS — aucune dégradation silencieuse vers une course
     * facile : le sportif voit la raison et la voie réelle.
     */
    internal fun runOnDemand(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        now: Long,
        kind: RunSessionsOnDemand.Kind,
        budget: Int,
        blockers: MutableList<String>,
        notices: MutableList<String>,
    ): Plan? {
        val report = RunSessionsOnDemand.explain(pack, input, tests, now, kind, budget).report
        notices += report.notices
        if (report.plan == null) {
            // Refus explicatif TEL QUEL : le sportif voit la raison exacte et la voie
            // de calibration réelle — aucune dégradation silencieuse en course facile.
            blockers += report.blockers
            return null
        }
        return report.plan
    }

    // — filtrage contextuel —

    /**
     * Douleurs : chaque étape de chaque bloc. Une zone douloureuse active qui recouvre
     * les zones de l'exercice fait retirer l'étape (substitution directe réelle pour les
     * MAIN si le catalogue en fournit une compatible) — jamais une variante inventée.
     */
    internal fun filterPain(
        pack: Pack,
        base: Plan,
        activePain: List<Pain>,
        equipment: List<Equipment>,
        now: Long,
        notices: MutableList<String>,
    ): Plan = SportReasons.Trace().let { t -> filterPain(pack, base, activePain, equipment, now, t).also { notices += t.texts } }

    internal fun filterPain(
        pack: Pack,
        base: Plan,
        activePain: List<Pain>,
        equipment: List<Equipment>,
        now: Long,
        notices: SportReasons.Trace,
    ): Plan {
        var steps = base.steps
        base.steps.forEach { step ->
            val exercise = pack.exercises.firstOrNull { it.id == step.exercise } ?: return@forEach
            val causal = activePain.filter { p ->
                "zone" in p.rules && BodyLocation.affects(p.zone, exercise.zones)
            }
            if (causal.isEmpty()) return@forEach
            val sub = if (step.block == Block.MAIN)
                PlateauResponse.substitution(pack, step, activePain, equipment, now) else null
            when {
                sub != null && sub.loadComparable -> {
                    val replacement = pack.exercises.firstOrNull { it.id == sub.toExercise } ?: return@forEach
                    steps = steps.map { if (it.id == step.id) step.copy(exercise = replacement.id, instruction = replacement.fr + " — " + step.instruction) else it }
                    notices.add(reason(Code.PAIN_SUBSTITUTION, sub.reason, Facts(exerciseId = step.exercise, replacementExerciseId = replacement.id,
                        stepId = step.id, block = step.block, painIds = causal.map { it.id }, bodyZones = sub.painZones.sorted())))
                }
                sub != null -> {
                    steps = steps.filterNot { it.id == step.id }
                    notices.add(reason(Code.PAIN_STEP_REMOVED_REPLACEMENT_LOAD_UNKNOWN, "${step.exercise} (${step.block.name.lowercase()}) : douleur active sur ${sub.painZones.sorted().joinToString()}. Le remplaçant direct (${sub.toExercise}) exige une charge à reconstruire : l'étape est retirée plutôt que remplacée par une variante dont la charge serait inventée.",
                        Facts(exerciseId = step.exercise, replacementExerciseId = sub.toExercise, stepId = step.id, block = step.block, painIds = causal.map { it.id }, bodyZones = sub.painZones.sorted())))
                }
                else -> {
                    steps = steps.filterNot { it.id == step.id }
                    notices.add(reason(Code.PAIN_STEP_REMOVED, "${step.exercise} (${step.block.name.lowercase()}) : une douleur active couvre une zone de cette étape et aucun remplaçant direct sûr n'est établi dans le catalogue. L'étape est retirée — aucune variante inventée.",
                        Facts(exerciseId = step.exercise, stepId = step.id, block = step.block, painIds = causal.map { it.id }, bodyZones = causal.map { it.zone }.distinct())))
                }
            }
        }
        return base.copy(steps = steps)
    }

    /** Matériel : sans équipement confirmé, les étapes MAIN qui en exigent sont retirées, pas imitées. */
    internal fun filterEquipment(
        pack: Pack,
        base: Plan,
        input: Input,
        request: SessionOnDemandRequest,
        notices: MutableList<String>,
    ): Plan = SportReasons.Trace().let { t -> filterEquipment(pack, base, input, request, t).also { notices += t.texts } }

    internal fun filterEquipment(
        pack: Pack,
        base: Plan,
        input: Input,
        request: SessionOnDemandRequest,
        notices: SportReasons.Trace,
    ): Plan {
        // 47B : la sélection de séance est une CONFIRMATION valable pour cette séance
        // uniquement — pas d'exigence d'écriture permanente. Ids inconnus du
        // catalogue : jamais mobilisés.
        val catalogIds = pack.equipment.map { it.id }.toSet()
        val confirmedIds = input.equipment.filter { it.confirmed }.map { it.id }.toSet()
        val availableIds: Set<String> =
            if (request.sessionEquipment.isEmpty()) confirmedIds
            else request.sessionEquipment.intersect(catalogIds)
        var steps = base.steps
        // CW-ENGINES-002 (défaut de cohérence corrigé) : « sans matériel » vaut pour TOUTE la
        // séance, comme le contrôle BODYWEIGHT_ONLY_CONFLICT qui examine chaque étape. Seuls les
        // blocs MAIN étaient filtrés : l'échauffement scap_pull (barre), ajouté avec les tractions,
        // restait après leur retrait et faisait refuser une séance au poids du corps faisable.
        base.steps.filter { it.block == Block.MAIN || request.bodyweightOnly }.forEach { step ->
            val required = pack.exercises.find { it.id == step.exercise }?.equipment.orEmpty()
            val missing = required.filter { it !in availableIds }
            val violatesBodyweightOnly = request.bodyweightOnly && required.isNotEmpty()
            if (missing.isEmpty() && !violatesBodyweightOnly) return@forEach
            steps = steps.filterNot { it.id == step.id }
            notices.add(when {
                missing.isNotEmpty() -> reason(Code.EQUIPMENT_STEP_REMOVED, "${step.exercise} : matériel non confirmé (${missing.joinToString()}). Exercice retiré ; aucune variante « équivalente » ni charge de substitution inventée.",
                    Facts(exerciseId = step.exercise, stepId = step.id, block = step.block, equipmentIds = missing))
                else -> reason(Code.BODYWEIGHT_ONLY_STEP_REMOVED, "${step.exercise} : demande sans matériel du jour. Exercice retiré ; aucune variante inventée.",
                    Facts(exerciseId = step.exercise, stepId = step.id, block = step.block, equipmentIds = required))
            })
        }
        return base.copy(steps = steps)
    }

    /**
     * Récupération et périodisation : ÉTAPE PAR ÉTAPE. Le retrait d'une étape difficile
     * est décidé avec `Coach.serves` évalué sur UN PLAN RÉDUIT À CETTE ÉTAPE — pas sur
     * le plan complet, qui retirerait indirectement des étapes indépendantes (ex. des
     * pompes pour un objectif jambes suspendu). Chaque notice ne paraît que si une
     * étape a RÉELLEMENT été retirée. Une étape interdite reste interdite.
     */
    internal fun filterHardWork(
        pack: Pack,
        base: Plan,
        goals: List<Goal>,
        periodizationByGoal: Map<String, GoalPeriodization>,
        recoveryByGoal: Map<String, GoalRecovery>,
        notices: MutableList<String>,
    ): Plan = SportReasons.Trace().let { t -> filterHardWork(pack, base, goals, periodizationByGoal, recoveryByGoal, t).also { notices += t.texts } }

    internal fun filterHardWork(
        pack: Pack,
        base: Plan,
        goals: List<Goal>,
        periodizationByGoal: Map<String, GoalPeriodization>,
        recoveryByGoal: Map<String, GoalRecovery>,
        notices: SportReasons.Trace,
    ): Plan {
        val suspended = goals.filter { g ->
            CoachPeriodization.blocksDirectHardWork(periodizationByGoal.getValue(g.id)) ||
                recoveryByGoal.getValue(g.id).blocksHardWork
        }
        if (suspended.isEmpty()) return base
        var steps = base.steps
        base.steps.filter { it.hard }.forEach { step ->
            val blocking = suspended.filter { g ->
                Coach.serves(pack, base.copy(steps = listOf(step)), g)
            }
            if (blocking.isEmpty()) return@forEach
            steps = steps.filterNot { it.id == step.id }
            notices.add(reason(Code.HARD_STEP_REMOVED_FOR_RECOVERY, "${step.exercise} : étape difficile retirée — ${blocking.map { it.name }.joinToString()} suspend le travail difficile ou spécifique jusqu'à une exposition réelle compatible. Les étapes indépendantes sont conservées.",
                Facts(exerciseId = step.exercise, stepId = step.id, block = step.block, goalIds = blocking.map { it.id },
                    recoveryStage = blocking.firstNotNullOfOrNull { g -> recoveryByGoal[g.id]?.takeIf { it.blocksHardWork }?.stage })))
        }
        return base.copy(steps = steps)
    }

    // — composition adaptative —

    /**
     * Séries d'un exercice réellement démontrées dans une exposition comparable :
     * maximum des séries MAIN validées d'une même activité récente (≤ 28 j, contexte
     * normal, technique confirmée). Null = capacité inconnue.
     */
    internal fun demonstratedSets(input: Input, exercise: String, now: Long): Int? =
        input.activities
            .filter { a -> a.at <= now && now - a.at < REFERENCE_WINDOW_DAYS * DAY }
            .flatMap { a ->
                a.sets.filter { r ->
                    r.exercise == exercise && r.block == Block.MAIN &&
                        r.at <= now && r.context !in setOf("pain", "light", "illness") &&
                        r.techniqueOk != false
                }.map { filtered -> filtered to a.id }
            }
            .groupBy { it.second }
            .maxByOrNull { it.value.first().first.at }
            ?.let { (_, rows) -> rows.size }

    /**
     * Plafond de séries par passage pour une étape, fondé sur les capacités DÉMONTRÉES :
     * - exposition comparable de E séries -> ceil(E × 1,5), borné par catalogue + 3
     *   (modéré) / + 2 (difficile) — le volume supplémentaire est justifiable ;
     * - capacité inconnue -> dose EXACTE du catalogue : la durée demandée ne justifie
     *   jamais à elle seule une augmentation de volume.
     */
    internal fun sessionCap(step: Step, demonstrated: Int?): Int {
        val ceiling = step.sets + (if (step.hard) 2 else BOOST_STEPS)
        if (demonstrated == null) return step.sets
        return (Math.ceil(demonstrated * DEMONSTRATED_FACTOR).toInt()).coerceIn(step.sets, ceiling)
    }

    /**
     * MOUVEMENTS DE CATALOGUE RÉELS pour servir le budget demandé.
     *
     * Le budget disponible peut servir des mouvements RÉELS du catalogue — fiche technique,
     * matériel et zones existants — à la **dose du catalogue** : ni séries gonflées, ni
     * charge inventée, ni exercice inventé. On ajoute des MOUVEMENTS distincts, jamais des
     * séries ; la dose reste celle de la fiche du catalogue.
     *
     * Deux conditions, non négociables :
     * - en force, un mouvement n'entre que s'il a une exposition MAIN RÉELLE récente
     *   ([hasRecentMainExposure]) : « aucune donnée » n'est ni un niveau débutant ni une
     *   permission — c'est la même loi que le squelette ;
     * - en mobilité, aucune capacité n'est en cause (ni charge, ni force) : les mouvements
     *   de mobilité réels du catalogue servent le temps demandé.
     *
     * Les autres conditions sont celles du squelette : matériel réellement disponible,
     * contractions de douleur respectées, mouvements « difficile » exclus sans exposition
     * MAIN réelle, et mouvements retirés par les filtres du jour jamais réintroduits.
     *
     * L'ordre est déterministe : d'abord les qualités que la séance ne couvre PAS encore
     * (un Full Body sans tirage gagne un mouvement de tirage s'il en existe un de possible),
     * puis le transfert le plus fort, puis l'identifiant — la composition ne change pas d'une
     * minute de budget à l'autre.
     */
    internal fun cataloguePool(
        pack: Pack,
        input: Input,
        now: Long,
        existing: List<Step>,
        availableIds: Set<String>,
        bodyweightOnly: Boolean,
        /** Le matériel n'entre JAMAIS par défaut : seulement sur une demande explicite. */
        allowEquipment: Boolean,
        /** Qualités du focus éventuel : aucun mouvement ne dilue un focus choisi. */
        qualities: Set<String>?,
        restrictions: (Step) -> Boolean,
        mobility: Boolean,
        /** Mouvements écartés par les filtres du jour : ils ne reviennent jamais. */
        excluded: Set<String> = emptySet(),
    ): List<Step> {
        val used = existing.map { it.exercise }.toSet() + excluded
        val hard = pack.templates.flatMap { it.steps }.filter { it.hard }.map { it.exercise }.toSet()
        val covered = existing.flatMap { s ->
            pack.exercises.firstOrNull { it.id == s.exercise }?.transfers.orEmpty()
                .filter { (_, v) -> v > 0 }.keys
        }.toSet()
        // La DOSE d'un mouvement reste celle du catalogue : la fiche fait foi.
        val catalogueSteps = pack.templates.flatMap { it.steps }.groupBy { it.exercise }
        return pack.exercises
            .filter { it.id !in used }
            .filter { if (mobility) it.type == "mobility" else it.type == "strength" }
            .filter { it.equipment.all { id -> id in availableIds } }
            .filter { !bodyweightOnly || it.equipment.isEmpty() }
            // Aucun matériel par défaut : sans demande explicite, la séance reste le socle
            // poids du corps du catalogue (loi du squelette « salle équipée », inchangée).
            .filter { allowEquipment || it.equipment.isEmpty() }
            .filter { qualities == null || it.transfers.any { (q, v) -> q in qualities && v > 0 } }
            // En force : une exposition MAIN RÉELLE est exigée. En mobilité : aucune
            // capacité n'est en cause, le catalogue seul fait foi.
            .filter { mobility || hasRecentMainExposure(input, it.id, now) }
            .filter { it.id !in hard || hasRecentMainExposure(input, it.id, now) }
            .sortedWith(
                compareBy<com.programmesport.Exercise> { ex ->
                    ex.transfers.none { (quality, value) -> quality !in covered && value > 0 }
                }.thenBy { ex ->
                    -(ex.transfers.filter { (q, _) -> q !in covered }.values.maxOrNull() ?: 0.0)
                }.thenBy { it.id },
            )
            .mapNotNull { ex ->
                // La fiche du catalogue, telle quelle : mêmes séries, mêmes répétitions,
                // même instruction, même charge — seule l'identification change.
                val source = catalogueSteps[ex.id]?.firstOrNull {
                    if (mobility) it.block == Block.MOBILITY else it.block == Block.MAIN
                } ?: return@mapNotNull null
                // Un mouvement principal du catalogue doit porter la RÉSERVE et le TEMPO :
                // une étape sans repère de série ne peut pas être ajoutée telle quelle.
                if (!mobility && (source.rir == null || source.tempo == null)) return@mapNotNull null
                val step = source.copy(id = "od-cat-${ex.id}")
                if (restrictions(step)) step else null
            }
            .toList()
    }

    /**
     * Volume et structure — politique « démontrée » :
     * - SANS exposition comparable d'au moins un exercice principal : un seul passage,
     *   doses du catalogue (aucun remplissage du chronomètre) ;
     * - AVEC expositions sur les exercices principaux : passages multiples
     *   (≤ [MAX_ROUNDS], ≤ [HARD_MAX_ROUNDS] pour les étapes difficiles), séries par
     *   passage plafonnées par [sessionCap], compléments du catalogue pré-filtrés ;
     * - un passage supplémentaire ne concerne QUE les exercices dont la capacité est
     *   démontrée : les autres restent à leur dose de catalogue, en un seul passage ;
     * - quand le budget reste sous la durée demandée, des MOUVEMENTS RÉELS du catalogue
     *   ([cataloguePool]) peuvent compléter la séance — jamais des séries gonflées ;
     * - sélection GLOUTONNE et MONOTONE : le budget croissant ne retire jamais une
     *   structure (une minute de plus ne change pas la prescription sans raison
     *   sportive), les séries sont réduites en dépassement — derniers passages d'abord.
     */
    internal fun compose(
        pack: Pack,
        skeleton: Plan,
        budget: Int,
        demonstratedByExercise: Map<String, Int?>,
        restrictions: (Step) -> Boolean,
        notices: SportReasons.Trace,
        catalogue: List<Step> = emptyList(),
    ): Plan {
        val byBlock = skeleton.steps.groupBy { it.block }
        val warmup = byBlock[Block.WARMUP].orEmpty()
        val mains = byBlock[Block.MAIN].orEmpty()
        val cooldown = byBlock[Block.COOLDOWN].orEmpty()
        val coreBase = byBlock[Block.CORE].orEmpty()
        val mobilityBase = byBlock[Block.MOBILITY].orEmpty()

        val caps = mains.associate { step ->
            step.exercise to sessionCap(step, demonstratedByExercise[step.exercise])
        }
        val allDemonstrated = mains.all { demonstratedByExercise[it.exercise] != null }
        // Un passage supplémentaire ne concerne QUE les exercices dont la capacité est
        // démontrée ; les autres restent à leur dose de catalogue, en un seul passage.
        val repeatable = mains.filter { demonstratedByExercise[it.exercise] != null }
            .map { it.exercise }.toSet()
        val maxRounds = if (repeatable.isEmpty()) 1 else MAX_ROUNDS

        // Compléments du catalogue, filtrés par les restrictions AVANT toute insertion.
        val supplements = if (budget >= SUPPLEMENT_THRESHOLD_MINUTES) {
            listOfNotNull(
                pack.templates.firstOrNull { it.id == "push" }?.steps
                    ?.firstOrNull { it.id == "push-4" && it.block == Block.CORE }
                    ?.takeIf { coreBase.none { s -> s.exercise == it.exercise } }
                    ?.let { it.copy(id = "od-supp-${it.id}") },
                pack.templates.firstOrNull { it.id == "push" }?.steps
                    ?.firstOrNull { it.id == "push-5" && it.block == Block.MOBILITY }
                    ?.takeIf { mobilityBase.none { s -> s.exercise == it.exercise } }
                    ?.let { it.copy(id = "od-supp-${it.id}") },
            ).filter { restrictions(it) }
        } else emptyList()
        val coreSteps = coreBase + supplements.filter { it.block == Block.CORE }
        val mobilitySteps = mobilityBase + supplements.filter { it.block == Block.MOBILITY }
        val fixed = warmup + coreSteps + mobilitySteps + cooldown

        fun candidate(rounds: Int, boost: Int, extra: List<Step> = emptyList()): Plan {
            val boosted = mains.map { step ->
                val cap = caps.getValue(step.exercise)
                if (boost > 0) step.copy(sets = (step.sets + boost).coerceAtMost(cap)) else step
            }
            val mainSteps = (1..rounds).flatMap { round ->
                // Un passage de plus ne concerne que les exercices DÉMONTRÉS ; une étape
                // difficile ne dépasse jamais HARD_MAX_ROUNDS passages (prudence nerveuse).
                val inRound = if (round == 1) boosted
                else boosted.filter { it.exercise in repeatable && (round <= HARD_MAX_ROUNDS || !it.hard) }
                if (round == 1) inRound else inRound.map { it.copy(id = "od-r$round-${it.id}") }
            }
            val steps = warmup + mainSteps + extra + coreSteps + mobilitySteps + cooldown
            return reduceToFit(skeleton.copy(steps = steps), budget)
        }

        // Ordre gloutonnement croissant : passages d'abord, puis séries, compléments
        // déjà dans fixed. Le PREMIER candidat qui atteint exactement le budget gagne ;
        // sinon on garde le meilleur sous le budget. La sélection est MONOTONE : pour
        // un budget plus grand, la structure retenue ne régresse jamais (une minute de
        // plus ne retire pas un passage sans raison sportive).
        var best: Plan = candidate(1, 0)
        var bestMinutes = Coach.estimateMinutes(best)
        var bestRounds = 1
        var bestBoost = 0
        for (rounds in 1..maxRounds) {
            for (boost in 0..BOOST_STEPS) {
                val plan = candidate(rounds, boost)
                val minutes = Coach.estimateMinutes(plan)
                if (minutes > budget) continue
                if (minutes == budget) {
                    describe(pack, plan, skeleton, rounds, boost, supplements.isNotEmpty(), allDemonstrated, notices)
                    return plan
                }
                if (minutes > bestMinutes) {
                    best = plan; bestMinutes = minutes; bestRounds = rounds; bestBoost = boost
                }
            }
        }
        // Le budget restant sert des MOUVEMENTS RÉELS du catalogue (distincts, à la dose
        // du catalogue) : des mouvements, jamais des séries gonflées.
        var extra: List<Step> = emptyList()
        for (step in catalogue) {
            // Complements may use only the remaining budget. Never reduce the already
            // selected priority volume to make room for a lower-priority movement.
            val insertion = best.steps.indexOfLast { it.block == Block.MAIN } + 1
            val next = best.copy(steps = best.steps.take(insertion) + step + best.steps.drop(insertion))
            if (Coach.estimateMinutes(next) > budget) continue
            extra = extra + step
            best = next
        }
        if (extra.isNotEmpty()) {
            notices.add(reason(Code.CATALOGUE_MOVEMENTS_ADDED,
                "Mouvements réels du catalogue ajoutés pour servir le budget demandé : " +
                    extra.joinToString(", ") { it.exercise } +
                    " (dose du catalogue, telle quelle : ni séries gonflées, ni charge inventée, aucun échec recherché). " +
                    "Aucune série n'a été gonflée, aucun mouvement n'est inventé.",
                Facts(detail = extra.joinToString(",") { it.exercise })))
        }
        describe(pack, best, skeleton, bestRounds, bestBoost, supplements.isNotEmpty(), allDemonstrated, notices)
        return best
    }

    /**
     * Mobilité : le temps demandé se sert des mouvements de mobilité RÉELS du catalogue.
     *
     * Une mobilité n'a ni charge ni capacité à démontrer : ce qui s'allonge, c'est le TEMPS
     * passé sur les mouvements RÉELS du catalogue, chacun à SA dose. Répéter un étirement
     * n'ajouterait rien (loi du catalogue) : aucun passage supplémentaire n'est inventé.
     * Les mouvements sont ajoutés un par un, dans l'ordre : la séance ne dépasse JAMAIS le
     * budget demandé, et l'écart restant est DIT.
     */
    internal fun composeMobility(
        skeleton: Plan,
        budget: Int,
        catalogue: List<Step>,
        notices: SportReasons.Trace,
    ): Plan {
        var plan = skeleton
        val added = mutableListOf<Step>()
        for (step in catalogue) {
            val next = plan.copy(steps = plan.steps + step)
            if (Coach.estimateMinutes(next) > budget) continue
            plan = next
            added += step
        }
        if (added.isNotEmpty()) {
            notices.add(reason(Code.CATALOGUE_MOVEMENTS_ADDED,
                "Mobilité : le temps disponible est servi par les mouvements de mobilité réels du catalogue " +
                    "(${added.joinToString(", ") { it.exercise }}) — chacun à sa dose, aucun mouvement répété. " +
                    "Aucune charge n'est concernée, aucune capacité n'est présumée.",
                Facts(detail = "mobility-moves=" + added.joinToString(",") { it.exercise })))
        }
        return plan
    }

    /** Réduction fine en dépassement : derniers passages d'abord, puis premier passage, puis tronc — jamais un bloc obligatoire. */
    internal fun reduceToFit(plan: Plan, budget: Int): Plan {
        var steps = plan.steps
        var guard = 0
        while (Coach.estimateMinutes(plan.copy(steps = steps)) > budget && guard < 200) {
            val laterRounds = steps.withIndex().filter { (i, s) ->
                s.block == Block.MAIN && s.sets > 1 && s.id.startsWith("od-r")
            }
            val firstRound = steps.withIndex().filter { (i, s) ->
                s.block == Block.MAIN && s.sets > 1 && !s.id.startsWith("od-r")
            }
            val core = steps.withIndex().filter { (i, s) ->
                s.block == Block.CORE && s.sets > 1
            }
            val pool = laterRounds.ifEmpty { firstRound }.ifEmpty { core }
            if (pool.isEmpty()) break
            val (index, _) = pool.maxWith(compareBy({ it.value.sets }, { it.index }))
            steps = steps.mapIndexed { i, s -> if (i == index) s.copy(sets = s.sets - 1) else s }
            guard++
        }
        return plan.copy(steps = steps)
    }

    /** Notice de composition : uniquement ce qui a RÉELLEMENT été fait, avec les nombres. */
    private fun describe(
        pack: Pack,
        plan: Plan,
        skeleton: Plan,
        rounds: Int,
        boost: Int,
        supplements: Boolean,
        allDemonstrated: Boolean,
        notices: SportReasons.Trace,
    ) {
        val actions = mutableListOf<String>()
        if (rounds > 1) actions += "$rounds passages des exercices à capacité démontrée"
        if (boost > 0) actions += "séries portées vers les plafonds justifiés par tes expositions réelles"
        if (supplements) actions += "compléments de tronc et de mobilité ajoutés depuis le catalogue, filtrés par tes restrictions"
        if (!allDemonstrated)
            actions += "dose de référence du catalogue conservée sur les exercices sans exposition démontrée comparable"
        if (actions.isNotEmpty())
            notices.add(reason(Code.VOLUME_FROM_DEMONSTRATED_CAPACITY, "Volume fondé sur tes capacités démontrées : ${actions.joinToString(" ; ")}. La durée demandée ne justifie jamais à elle seule une augmentation de volume.",
                Facts(rounds = rounds, detail = listOfNotNull(
                    "boost=$boost".takeIf { boost > 0 }, "supplements".takeIf { supplements }, "catalogueDose".takeIf { !allDemonstrated },
                ).joinToString(",").ifEmpty { null })))
    }

    /** Durée minimale honnête : un passage à dose du catalogue, compléments exclus. */
    private fun minimalMinutes(pack: Pack, skeleton: Plan): Int =
        Coach.estimateMinutes(
            skeleton.copy(
                steps = skeleton.steps.filter { it.block in setOf(Block.WARMUP, Block.MAIN, Block.COOLDOWN) },
            ),
        )

    /** Premier budget réellement faisable : le minimum annoncé au refus doit réussir. */
    private fun firstFeasibleBudget(pack: Pack, skeleton: Plan): Int? {
        for (budget in minimalMinutes(pack, skeleton).coerceAtLeast(MIN_MINUTES)..MAX_MINUTES) {
            if (Coach.estimateMinutes(reduceToFit(skeleton, budget)) <= budget) return budget
        }
        return null
    }

    // — charges —

    /** Aucune charge n'est présumée : une charge n'est proposée que fondée sur une exposition
     * réalisée comparable ; sans donnée, « poids du corps » + méthode de choix explicite.
     * L'exposition fondatrice est DITE dans l'instruction : le sportif voit d'où vient le
     * nombre, il n'est pas déguisé en prédiction. */
    internal fun applyKnownLoads(
        pack: Pack,
        input: Input,
        candidate: Plan,
        now: Long,
        notices: MutableList<String>,
    ): Plan = SportReasons.Trace().let { t -> applyKnownLoads(pack, input, candidate, now, t, null).also { notices += t.texts } }

    internal fun applyKnownLoads(
        pack: Pack,
        input: Input,
        candidate: Plan,
        now: Long,
        notices: SportReasons.Trace,
        /** Rempli par étape MAIN chargée : d'où vient la charge (exposition, poids du corps par défaut, à choisir). */
        bases: MutableMap<String, LoadBasis>?,
    ): Plan {
        val steps = candidate.steps.map { step ->
            val exercise = pack.exercises.firstOrNull { it.id == step.exercise } ?: return@map step
            if (step.block != Block.MAIN) {
                return@map if (step.load.kind == LoadKind.BODYWEIGHT) step
                else step.copy(load = Load(LoadKind.BODYWEIGHT))
            }
            // Les étapes sans répétitions (course, gainage chronométré) ne relèvent pas
            // d'une charge : elles gardent leur dose et leur allure, rien à fonder.
            if (step.reps == null) return@map step
            val exposures = ExerciseProgress.exposures(input.activities, step.exercise, now)
                .filter { it.usual && it.techniqueKnown }
                .filter { step.load.kind != LoadKind.EQUIPMENT_UNKNOWN || it.key.load.equipment == step.load.equipment }
            val historical = exposures
                .filter { e -> step.reps != null && e.sets.all { it.reps != null && it.reps!! >= step.reps!! } }
                .maxByOrNull { it.at }
            if (historical == null) {
                return@map if (exercise.equipment.isNotEmpty()) {
                    // Charge INCONNUE TYPÉE : l'exercice exige un équipement (salle) et sans
                    // exposition la charge ne peut être ni connue ni estimée. Le type porte
                    // l'équipement, le kg reste null ; l'instruction dit l'inconnue et la
                    // saisie possible. 0 kg, une charge fictive ou une estimation déguisée
                    // en mesure sont exclus ; le moteur n'apprendra que d'une valeur saisie.
                    notices.add(reason(Code.LOAD_UNKNOWN_EQUIPMENT, "${step.exercise} : charge INCONNUE (équipement ${exercise.equipment.joinToString()}) — aucune exposition réalisée comparable ; la charge réellement utilisée sera saisie, jamais estimée ni remplacée par 0 kg.",
                        Facts(exerciseId = step.exercise, stepId = step.id, equipmentIds = exercise.equipment, rir = step.rir ?: 3, load = step.load)))
                    bases?.put(step.id, LoadBasis.UNKNOWN_TO_CHOOSE)
                    step.copy(
                        instruction = step.instruction + " Charge : inconnue — aucune donnée initiale sur ce mouvement. Choisis la première charge qui laisse au moins ${step.rir ?: 3} répétition(s) en réserve sur toutes les séries, puis saisis la charge réellement utilisée.",
                    )
                } else {
                    notices.add(reason(Code.LOAD_BODYWEIGHT_NO_REFERENCE, "${step.exercise} : aucune exposition réalisée comparable — « poids du corps » et méthode de choix explicite (RIR ${step.rir ?: 3}) ; aucune performance supposée.",
                        Facts(exerciseId = step.exercise, stepId = step.id, rir = step.rir ?: 3, load = Load(LoadKind.BODYWEIGHT))))
                    bases?.put(step.id, LoadBasis.NOT_APPLICABLE)
                    // Le RIR n'est pertinent que là où une réserve se mesure (force) : sur un
                    // mouvement sans charge, l'amplitude facile tient lieu de critère.
                    val margin = step.rir?.let { "qui laisse au moins $it répétition(s) en réserve sur toutes les séries" }
                        ?: "de façon confortable, sans jamais chercher la butée"
                    step.copy(
                        load = Load(LoadKind.BODYWEIGHT),
                        instruction = step.instruction + " Charge : poids du corps. Aucune charge n'est présumée faute d'exposition réalisée comparable — choisis la première charge $margin, ou reviens au poids du corps dès que la technique change.",
                    )
                }
            }
            val load = historical.key.load
            if (step.load.kind == LoadKind.EQUIPMENT_UNKNOWN && input.equipment.none { it.allows(load) }) {
                // A past performance proves what was lifted then, not which masses are available here.
                // Keep the engine's transient prescription rather than invent inventory or block a first visit.
                val reminder = "${step.exercise} : dernière charge observée ${load.label()}, mais cette masse n'est pas confirmée dans le matériel disponible aujourd'hui. Choisis et saisis la charge réellement utilisée."
                notices.add(Reason(E, Code.LOAD_REFERENCE_NOT_CONFIRMED, reminder,
                    Facts(exerciseId = step.exercise, stepId = step.id, load = load, reps = step.reps,
                        reference = SportReasons.Reference(SportReasons.ReferenceKind.EXERCISE_EXPOSURE, historical.activity, historical.at)),
                    SportReasons.Alternative(SportReasons.Action.ENTER_LOAD_USED)))
                bases?.put(step.id, LoadBasis.UNKNOWN_TO_CHOOSE)
                return@map step.copy(instruction = step.instruction + " " + reminder)
            }
            notices.add(reason(Code.LOAD_FROM_REFERENCE, "${step.exercise} : charge reprise de ta dernière exposition réalisée comparable (${load.label()}${step.reps?.let { r -> " pour $r répétitions et plus" } ?: ""}). Ajuste à la baisse dès que la marge disparaît.",
                Facts(exerciseId = step.exercise, stepId = step.id, load = load, reps = step.reps,
                    reference = SportReasons.Reference(SportReasons.ReferenceKind.EXERCISE_EXPOSURE, historical.activity, historical.at))))
            bases?.put(step.id, LoadBasis.REFERENCE_EXPOSURE)
            step.copy(
                load = load,
                instruction = step.instruction + " Charge : ${load.label()}, reprise de ta dernière exposition réalisée comparable — aucune extrapolation.",
            )
        }
        return candidate.copy(steps = steps)
    }
}
