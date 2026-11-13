package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Step
import com.programmesport.Plan
import com.programmesport.StepPaceReference
import com.programmesport.StepPaceOrigin
import com.programmesport.StepPrescriptions
import com.programmesport.StepPresentation
import com.programmesport.experience.journal.ActivityDurations
import com.programmesport.experience.journal.SportNames
import com.programmesport.number
import java.time.Instant
import java.time.ZoneId

/*
 * Les mots d'une séance à la demande (« Changer ma séance », Assistant) : décisions CV-SEANCE-1, 2 et 3, convergence du
 * 18 octobre 2026. Les moteurs (`SessionOnDemand`, `MultisportOnDemand`, `RunSessionsOnDemand`, `HyroxPrograms`, branche
 * Work) restent seuls juges : ils composent la séance ou la refusent. Ici, l'Experience nomme la séance et ses étapes,
 * écrit « À savoir » à partir de faits, et associe à un refus connu sa phrase et son action, sans plus. Les phrases des
 * moteurs servent au diagnostic ; une phrase non reconnue s'affiche une seule fois, en petit, comme leurs mots :
 * « Le moteur indique : « … » » (ENGINES §2.5 ; c'est le seul « moteur » admis à l'écran, CV-COMMUN-3).
 *
 * Tant que les moteurs n'exposent pas de causes typées (CV-MOTEURS-1 §1, CW-ENGINES-002), [OnDemandPhrases] reconnaît
 * leurs phrases, comme `CoachDecisions` : chaque reconnaissance est couverte par un test, toute autre phrase reste ses mots.
 *
 * ## Adaptateur Work (CW-TRAINING-007)
 *
 * - [OnDemandRequest2027] depuis `SessionOnDemandRequest`, champ à champ : `kind`, `minutes`, `runKind`, `multisportKind`,
 *   `focus`, chaque énumération par `valueOf(x.name)`.
 * - Titre de séance : `plan.copy(name = sessionTitleFr(request, hyroxGoal?.name))` à l'acceptation, avant l'écriture (le
 *   journal garde ce nom, `AppModel.kt:932`) et hors de l'empreinte comparée au départ : `doseSignature`
 *   (`SessionChange.kt:397-403`) ne lit pas le nom. Titre d'étape : [OnDemandWords.stepTitleFr] remplace `names[step.exercise]`
 *   dans l'aperçu (`SessionChange.kt:340`), la séance vivante, le bilan et l'Assistant (`SessionOnDemandConversation.kt:359`) ;
 *   la fiche qui s'ouvre au toucher garde le nom du catalogue. [OnDemandWords.continuousDoseFr] remplace « 1 série · 30 min ».
 * - [OnDemandReport2027] depuis `SessionOnDemandProposal` : `notices` puis `plan.adjustments` (la même liste, passée deux
 *   fois, `SessionOnDemand.kt:507-509` : [OnDemandWords.lines] ne dit chaque phrase qu'une fois), `blockers`,
 *   `plan.estimatedMinutes`. Les faits typés viennent des données que lit le moteur, en attendant qu'il les expose : voir
 *   chaque type. Work affiche une seule liste et retire les `joinToString` de `SessionChangeSheet.kt:380-385`, `:427-432`
 *   et `:397-402`.
 * - Refus : `refusal(report.blockers.map { OnDemandPhrases.refusal(it, sessionOpen) }, context)`. Les actions
 *   ([OnDemandAction2027]) ouvrent des écrans existants ; aucune n'écrit avant la confirmation de l'écran ouvert. Les refus
 *   prévisibles ([OnDemandWords.isPredictable]) se calculent dès le choix du sport et du type, par un appel pur.
 */

/** Miroir de `SessionKind`. */
enum class OnDemandKind2027 { STRENGTH, RUN, MOBILITY, CALISTHENICS, WALK, BIKE, SWIM, HYROX, RUCK, CLIMB }

/** Miroir de `RunSessionsOnDemand.Kind`. */
enum class OnDemandRunKind2027 { EASY, TEMPO, THRESHOLD, SHORT_INTERVALS, LONG_INTERVALS, VMA, LONG_RUN }

/** Miroir de `MultisportOnDemand.MultisportSessionKind`. */
enum class OnDemandMultisportKind2027 { ENDURANCE, INTERVALS, HILLY_WALK }

/** Miroir de `SessionFocus`. */
enum class OnDemandFocus2027 { FULL_BODY, UPPER_BODY, LOWER_BODY, PUSH, PULL, GENERAL_STRENGTH }

/** Miroir de `SessionOnDemandRequest` : ce qui nomme la séance. */
data class OnDemandRequest2027(
    val kind: OnDemandKind2027,
    /** La durée choisie ; null : aucune durée choisie (le moteur prend celle des réglages). */
    val minutes: Int? = null,
    val runKind: OnDemandRunKind2027? = null,
    val multisportKind: OnDemandMultisportKind2027? = null,
    val focus: OnDemandFocus2027? = null,
)

/**
 * D'où vient la durée de l'effort principal (première ligne d'« À savoir »). Le moteur ne la dit qu'en phrase (« Volume
 * borné par votre dernier walk démontré (40 min × 1.25)… ») ; l'adaptateur la lit dans les mêmes données :
 * - [mainSeconds] : `Step.seconds` de l'étape d'effort continue (`…-walk`, `…-ride`, `…-swim`, `on-demand-run-main`,
 *   `on-demand-run-longrun-main`) ;
 * - [sport] : `walk`, `ruck`, `run`, `bike` ou `swim` ;
 * - [referenceSeconds], [referenceAt] : `duration` et `at` de l'activité que le moteur retient (`MultisportOnDemand.walk`,
 *   `bike`, `swim` et `RunSessionsOnDemand.easyMain` : la plus récente de ce sport ; `longRunMain` : l'effort continu
 *   confirmé le plus récent) ; null : aucune, la durée est prudente ;
 * - [factor] : `DEMONSTRATED_FACTOR` (1,25).
 */
data class VolumeBasis2027(
    val sport: String,
    val mainSeconds: Long,
    val referenceSeconds: Long? = null,
    val referenceAt: Long? = null,
    val factor: Double = 1.25,
    /** La référence est une course sans arrêt (sortie longue). */
    val continuous: Boolean = false,
)

/** Le sac d'une marche chargée : `carriedKg` du dernier ruck d'au moins 30 min (`MultisportOnDemand.walk`), sinon null. */
data class CarriedLoad2027(val kg: Double?)

/** Une confirmation ponctuelle (CV-SEANCE-4) : elle vaut pour la séance seulement et n'écrit rien dans le profil. */
enum class OnDemandConfirmation2027 { SUPERVISED_POOL, INDOOR_BIKE }

/** Ce que l'aperçu dit d'une proposition : miroir de `SessionOnDemandProposal`, et les faits que l'écran dit. */
data class OnDemandReport2027(
    val request: OnDemandRequest2027,
    /** `plan.estimatedMinutes` ; null sans séance. */
    val estimatedMinutes: Int? = null,
    /** `budget` du moteur : la durée choisie, sinon celle des réglages, sinon 45 min (20 min en mobilité). */
    val budgetMinutes: Int? = null,
    val volume: VolumeBasis2027? = null,
    /** Date du test réellement retenu pour les allures ; [paceTestEstimated] distingue le Cooper du Léger. */
    val paceTestAt: Long? = null,
    /** Marche chargée seulement. */
    val carried: CarriedLoad2027? = null,
    val confirmations: Set<OnDemandConfirmation2027> = emptySet(),
    /** Le matériel choisi pour la séance (`sessionEquipment`), par ses noms du catalogue (`Pack.equipment[].name`). */
    val sessionEquipmentFr: List<String> = emptyList(),
    /** Le nom de la séance prévue que celle-ci remplace ; null si rien n'était prévu. */
    val replacedPlannedFr: String? = null,
    /** `notices`, puis `plan.adjustments` : les mots du moteur. */
    val notices: List<String> = emptyList(),
    val blockers: List<String> = emptyList(),
    /** D-44 : un Cooper donne une approximation, jamais une mesure de palier. */
    val paceTestEstimated: Boolean = false,
    /** Estimation d'affichage du même plan (préparation et repos prescrits compris), jamais un temps mesuré.
     * RAM seulement. Null pour les rapports historiques sans plan ; [estimatedMinutes] garde le calcul de composition. */
    val displayMinutes: Int? = null,
)

/** Le bloc « À savoir » : trois lignes au plus, puis, en petit, les phrases non reconnues. */
data class OnDemandLines2027(
    val titleFr: String,
    /** Vide : le bloc ne s'affiche pas. */
    val linesFr: List<String>,
    /** « Le moteur indique : « … » », une fois par phrase non reconnue, en petit. */
    val engineFr: List<String>,
    /** Les phrases du moteur telles quelles, seulement si `developerDiagnosticsEnabled` est actif. */
    val diagnosticFr: List<String>,
)

/** Les avis connus des moteurs à la demande (texte de `f7602b1a`) ; [UNKNOWN] : leurs mots, dits une fois en petit. */
enum class OnDemandNotice2027 {
    VOLUME_PRUDENT, VOLUME_FROM_LAST, DURATION_SHORTER, SESSION_EQUIPMENT, POOL_RULE, CARRIED_KNOWN, CARRIED_UNKNOWN, PACE_ZONES,
    /** Détail du calcul, ou consigne déjà dite par l'étape : diagnostic seulement. */
    CALCULATION,
    UNKNOWN,
}

/** Pourquoi aucune séance guidée n'est proposée : miroir candidat des refus des moteurs à la demande (CV-MOTEURS-1 §1). */
enum class OnDemandRefusal2027 {
    CLIMB_NOT_GUIDED, SWIM_INTERVALS, HYROX_NO_GOAL, HYROX_NO_EASY_PACE, RUN_TEST_MISSING, LONG_RUN_BASE_MISSING,
    DURATION_TOO_SHORT, SESSION_OPEN,
    /** Les causes déjà dites ailleurs (ENGINES §2.5, mêmes mots que `TrajectoryExplainer`). */
    RED_FLAG, SPORT_PAUSED,
    /** « La course facile reste disponible » (`SessionOnDemand.kt:336`) : rappel joint à un refus de type de course, rien à dire de plus. */
    EASY_RUN_STILL_OFFERED,
    UNKNOWN,
}

data class Refusal2027(
    val cause: OnDemandRefusal2027,
    /** [OnDemandRefusal2027.DURATION_TOO_SHORT] : la durée la plus courte que le moteur sait tenir (`firstFeasibleBudget`). */
    val neededMinutes: Int? = null,
    /** Les mots du moteur : diagnostic, et seule phrase montrée (en petit) quand la cause est inconnue. */
    val engineText: String? = null,
)

/** Ce que le refus ne porte pas et que l'hôte connaît. */
data class RefusalContext2027(
    /** Un test Cooper est dans l'historique (`TestResult.protocol == "cooper_720"`). */
    val cooperInHistory: Boolean = false,
    /**
     * La plus longue course confirmée sans arrêt des 28 derniers jours, en minutes (même filtre que
     * `RunSessionsOnDemand.longRunMain`, mais le maximum sur la fenêtre) ; null : aucune, la phrase n'en parle pas.
     */
    val longestConfirmedRunMinutes: Int? = null,
    /** D-44 : la référence de 10 km retenue empêche de convertir un ancien Cooper. */
    val preferredTenKm: Boolean = false,
)

/** Ce que l'hôte ouvre sous un refus ; l'Experience ne navigue pas. */
enum class OnDemandAction2027 {
    /** Formulaire d'activité existant, Escalade présélectionnée, champs vides, rien d'écrit avant « Enregistrer ». */
    LOG_CLIMB,
    CREATE_HYROX_GOAL,
    SET_EASY_PACE,
    /** Tests physiques, au Luc Léger. */
    TAKE_LUC_LEGER,
    /** Change le type en Course facile et recalcule (appel pur). */
    SEE_EASY_RUN,
    /** Recalcule à [RefusalAction2027.minutes]. */
    SEE_WITH_MINUTES,
    RESUME_SESSION,
    OPEN_PREFERENCES,
}

data class RefusalAction2027(val action: OnDemandAction2027, val labelFr: String, val minutes: Int? = null)

data class RefusalScene2027(
    val titleFr: String,
    val linesFr: List<String>,
    val actions: List<RefusalAction2027>,
    /** « Le moteur indique : « … » », en petit. */
    val engineFr: List<String>,
    /** Les phrases du moteur telles quelles, seulement avec les diagnostics développeur. */
    val diagnosticFr: List<String>,
    /** Le refus se sait dès le choix du sport et du type : ni durée ni « Voir la séance ». */
    val predictable: Boolean,
)

/** Une ligne candidate d'« À savoir » : sa place, sa priorité sous la limite de trois, les avis du moteur qu'elle rend. */
private class KnowLine(val text: String, val order: Int, val priority: Int, val kinds: Set<OnDemandNotice2027>)

object OnDemandWords {
    /** Format Claude repris de SessionSwitch.minutesFr ; sa scène complète attend encore son port Android. */
    private fun minutesFr(m: Int): String = when {
        m < 60 -> "$m min"
        m % 60 == 0 -> "${m / 60} h"
        else -> "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
    }

    const val INDOOR_BIKE_FR = "Vélo d'intérieur"
    const val KNOW_TITLE_FR = "À savoir"
    const val REFUSAL_TITLE_FR = "Pas de séance guidée pour l'instant"
    const val NOTHING_FR = "Aucune séance compatible pour l'instant : rien n'est inventé, rien n'est à rattraper."
    const val SWIM_INTERVALS_FR = "Fractionné en natation : pas encore proposé."
    /** Sous la puce « Sortie longue », tant que la condition manque. */
    const val LONG_RUN_CHIP_FR = "après une course de 40 min sans arrêt"
    const val UNNAMED_STEP_FR = "Exercice"

    private const val MAX_LINES = 3
    private val CARDIO_IDS = setOf("run", "walk", "bike_easy", "swim_freestyle")
    private val CARDIO_TYPES = setOf("run", "walk", "cardio")
    private val MONTHS = arrayOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")

    // — CV-SEANCE-1 : titres —

    /** Le nom de la discipline, celui de [SportNames] ; le vélo à la demande est un vélo d'intérieur (CV-SEANCE-4). */
    fun disciplineFr(kind: OnDemandKind2027): String = when (kind) {
        OnDemandKind2027.STRENGTH -> SportNames.fr("strength")
        OnDemandKind2027.CALISTHENICS -> "Musculation au poids du corps"
        OnDemandKind2027.RUN -> SportNames.fr("run")
        OnDemandKind2027.MOBILITY -> SportNames.fr("mobility")
        OnDemandKind2027.WALK -> SportNames.fr("walk")
        OnDemandKind2027.BIKE -> INDOOR_BIKE_FR
        OnDemandKind2027.SWIM -> SportNames.fr("swim")
        OnDemandKind2027.HYROX -> SportNames.fr("hyrox")
        OnDemandKind2027.RUCK -> SportNames.fr("ruck")
        OnDemandKind2027.CLIMB -> SportNames.fr("climb")
    }

    fun runKindFr(k: OnDemandRunKind2027): String = when (k) {
        OnDemandRunKind2027.EASY -> "course facile"
        OnDemandRunKind2027.TEMPO -> "tempo"
        OnDemandRunKind2027.THRESHOLD -> "seuil"
        OnDemandRunKind2027.SHORT_INTERVALS -> "fractionné court"
        OnDemandRunKind2027.LONG_INTERVALS -> "fractionné long"
        OnDemandRunKind2027.VMA -> "VMA"
        OnDemandRunKind2027.LONG_RUN -> "sortie longue"
    }

    fun multisportKindFr(k: OnDemandMultisportKind2027): String = when (k) {
        OnDemandMultisportKind2027.ENDURANCE -> "endurance"
        OnDemandMultisportKind2027.INTERVALS -> "fractionné"
        OnDemandMultisportKind2027.HILLY_WALK -> "randonnée vallonnée"
    }

    /** « Full Body » garde sa casse (le fil de « Changer ma séance » le dit ainsi) ; les autres types sont des mots communs. */
    fun focusFr(f: OnDemandFocus2027): String = when (f) {
        OnDemandFocus2027.FULL_BODY -> "Full Body"
        OnDemandFocus2027.UPPER_BODY -> "haut du corps"
        OnDemandFocus2027.LOWER_BODY -> "bas du corps"
        OnDemandFocus2027.PUSH -> "poussée"
        OnDemandFocus2027.PULL -> "tirage"
        OnDemandFocus2027.GENERAL_STRENGTH -> "renforcement général"
    }

    /**
     * « {Discipline} · {type} », fixé à l'acceptation : « Course · tempo », « Vélo d'intérieur · fractionné », « HYROX ·
     * {objectif} », « Mobilité ». Jamais « à la demande », jamais « ruck ». La course facile se nomme par son type, qui dit
     * déjà la discipline (« Course facile »).
     */
    fun sessionTitleFr(request: OnDemandRequest2027, hyroxGoalFr: String? = null): String {
        val discipline = disciplineFr(request.kind)
        return when (request.kind) {
            OnDemandKind2027.RUN -> when (val k = request.runKind ?: OnDemandRunKind2027.EASY) {
                OnDemandRunKind2027.EASY -> "Course facile"
                else -> "$discipline · ${runKindFr(k)}"
            }
            OnDemandKind2027.WALK, OnDemandKind2027.RUCK, OnDemandKind2027.BIKE, OnDemandKind2027.SWIM ->
                "$discipline · ${multisportKindFr(request.multisportKind ?: OnDemandMultisportKind2027.ENDURANCE)}"
            OnDemandKind2027.STRENGTH -> "$discipline · ${focusFr(request.focus ?: OnDemandFocus2027.FULL_BODY)}"
            OnDemandKind2027.CALISTHENICS -> request.focus?.takeIf { it != OnDemandFocus2027.FULL_BODY }?.let { "$discipline · ${focusFr(it)}" } ?: discipline
            OnDemandKind2027.HYROX -> hyroxGoalFr?.trim()?.takeIf { it.isNotEmpty() }?.let { "$discipline · $it" } ?: discipline
            OnDemandKind2027.MOBILITY, OnDemandKind2027.CLIMB -> discipline
        }
    }

    /**
     * Le titre d'une étape : l'activité et son rôle (« Course · échauffement », « Course · VMA », « Marche rapide »,
     * « Vélo d'intérieur · effort soutenu », « Crawl en piscine »). « Course facile » est réservé à l'effort d'une course
     * facile. Les autres étapes (mobilité, force, stations) gardent [catalogNameFr], le nom de la fiche qui s'ouvre au toucher.
     *
     * Le moteur n'expose pas encore le rôle d'une étape (CV-MOTEURS-1 §1, point 2) : il se lit au bloc, au type de séance
     * et à l'ordre. Dans un fractionné, l'étape continue qui précède les efforts répétés du même exercice est l'échauffement
     * (`…-warm-walk`, `…-warm-ride`). En course HYROX, une course du travail principal relie deux stations ; en marche
     * chargée, l'effort reste « Marche chargée » quel que soit le type.
     */
    fun stepTitleFr(request: OnDemandRequest2027, step: Step, steps: List<Step>, catalogNameFr: String?): String {
        val catalog = catalogNameFr?.trim()?.takeIf { it.isNotEmpty() } ?: UNNAMED_STEP_FR
        val type = request.multisportKind ?: OnDemandMultisportKind2027.ENDURANCE
        val later = steps.dropWhile { it.id != step.id }.drop(1)
        val warmup = step.block == Block.WARMUP || step.block == Block.MAIN && type == OnDemandMultisportKind2027.INTERVALS &&
            request.kind in setOf(OnDemandKind2027.WALK, OnDemandKind2027.RUCK, OnDemandKind2027.BIKE) &&
            later.any { it.block == Block.MAIN && it.exercise == step.exercise }
        return when (step.exercise) {
            "run" -> when {
                step.block == Block.WARMUP -> "Course · échauffement"
                step.block == Block.COOLDOWN -> "Course · retour au calme"
                step.block != Block.MAIN -> catalog
                request.kind == OnDemandKind2027.HYROX -> "Course · entre les stations"
                request.kind != OnDemandKind2027.RUN -> catalog
                else -> when (val k = request.runKind ?: OnDemandRunKind2027.EASY) {
                    OnDemandRunKind2027.EASY -> "Course facile"
                    else -> "Course · ${runKindFr(k)}"
                }
            }
            "walk" -> when {
                warmup -> "Marche · échauffement"
                step.block != Block.MAIN -> catalog
                request.kind == OnDemandKind2027.RUCK -> SportNames.fr("ruck")
                request.kind != OnDemandKind2027.WALK -> catalog
                type == OnDemandMultisportKind2027.INTERVALS -> "Marche rapide"
                type == OnDemandMultisportKind2027.HILLY_WALK -> "Marche en terrain vallonné"
                else -> SportNames.fr("walk")
            }
            "bike_easy" -> when {
                request.kind != OnDemandKind2027.BIKE -> catalog
                warmup -> "$INDOOR_BIKE_FR · échauffement"
                type == OnDemandMultisportKind2027.INTERVALS -> "$INDOOR_BIKE_FR · effort soutenu"
                else -> "$INDOOR_BIKE_FR · endurance"
            }
            "swim_freestyle" -> "Crawl en piscine"
            else -> catalog
        }
    }

    /**
     * « 30 min d'affilée » : la dose d'une étape cardio continue unique, au lieu de « 1 série · 30 min ». Null : la dose
     * habituelle s'applique (`Prescriptions`). [exerciseType] : `Exercise.type` du catalogue (`run`, `walk`, `cardio`).
     */
    fun continuousDoseFr(step: Step, exerciseType: String? = null): String? {
        val seconds = step.seconds ?: return null
        val cardio = step.exercise in CARDIO_IDS || exerciseType in CARDIO_TYPES
        return if (cardio && step.sets == 1 && seconds > 0 && step.reps == null && step.distanceM == null)
            "${ActivityDurations.durationFr(seconds.toLong())} d'affilée" else null
    }

    /** Capture les mots issus de la demande acceptée, sans recalculer ni modifier une prescription. */
    fun namedPlan(plan: Plan, request: OnDemandRequest2027, hyroxGoalFr: String? = null,
                  intents: Map<String, StepPrescriptions.Intent> = emptyMap()): Plan = plan.copy(
        name = sessionTitleFr(request, hyroxGoalFr),
        steps = plan.steps.map { step ->
            // Les autres exercices gardent leur fiche de catalogue, y compris après adaptation.
            if (step.exercise !in CARDIO_IDS) step else step.copy(presentation = StepPresentation(
                step.exercise, step.block, stepTitleFr(request, step, plan.steps, when (step.exercise) {
                    "walk" -> "Marche"; "bike_easy" -> INDOOR_BIKE_FR; "swim_freestyle" -> "Crawl en piscine"; else -> neutralTitle(step)
                }), paceReference(step, intents[step.id])))
        },
    )

    private fun paceReference(step: Step, intent: StepPrescriptions.Intent?): StepPaceReference? {
        val low = step.paceLow ?: return null
        val source = intent ?: return null
        val origin = when (source.paceBasis ?: return null) {
            StepPrescriptions.PaceBasis.DECLARED_EASY_PACE -> StepPaceOrigin.DECLARED_EASY_PACE
            StepPrescriptions.PaceBasis.DEFAULT_PRUDENT_PACE -> StepPaceOrigin.DEFAULT_PRUDENT_PACE
            StepPrescriptions.PaceBasis.LEGER_TEST -> StepPaceOrigin.LEGER_TEST
            StepPrescriptions.PaceBasis.COOPER_ESTIMATE -> StepPaceOrigin.COOPER_ESTIMATE
        }
        return StepPaceReference(origin, source.paceBasisAt, low, step.paceHigh ?: low)
    }

    /** Lecture durable commune aperçu / séance / bilan. Aucune intensité déduite d'un ancien nom. */
    fun savedStepTitleFr(step: Step, catalogNameFr: String?): String =
        step.presentation?.takeIf { it.exercise == step.exercise && it.block == step.block && it.titleFr.isNotBlank() }
            ?.titleFr ?: when (step.exercise) {
                "run" -> neutralTitle(step)
                else -> catalogNameFr?.takeIf(String::isNotBlank) ?: UNNAMED_STEP_FR
            }

    private fun neutralTitle(step: Step): String = when (step.block) {
        Block.WARMUP -> "Course · échauffement"
        Block.COOLDOWN -> "Course · retour au calme"
        else -> "Course"
    }

    // — CV-SEANCE-2 : « À savoir » —

    /** « le 12 oct. », « le 1er oct. », et l'année seulement si ce n'est pas celle de [now]. */
    fun dayFr(at: Long, zone: ZoneId, now: Long): String {
        val d = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val year = Instant.ofEpochMilli(now).atZone(zone).year
        return "le ${if (d.dayOfMonth == 1) "1er" else d.dayOfMonth} ${MONTHS[d.monthValue - 1]}" + if (d.year != year) " ${d.year}" else ""
    }

    private fun minutes(seconds: Long) = ActivityDurations.durationFr(seconds)

    /** « marche », « course », « séance de vélo » : le nom de [SportNames], accordé à « dernière ». */
    private fun nounFr(sport: String): String = when (sport) {
        "walk", "ruck", "run" -> SportNames.fr(sport).lowercase()
        else -> "séance de ${SportNames.fr(sport).lowercase()}"
    }

    private fun moreFr(factor: Double): String {
        val pct = Math.round((factor - 1.0) * 100).toInt()
        return when {
            pct == 25 -> "un quart de plus que"
            pct <= 0 -> "autant que"
            else -> "$pct % de plus que"
        }
    }

    /** Ligne 1 : d'où vient la durée de l'effort. « Démontré » n'y est jamais : c'est la dernière séance enregistrée. */
    fun volumeFr(v: VolumeBasis2027, budgetMinutes: Int?, zone: ZoneId, now: Long): String {
        val main = minutes(v.mainSeconds)
        val ref = v.referenceSeconds ?: return "$main : une durée prudente pour commencer, sans ${nounFr(v.sport)} enregistrée."
        // Le budget a raccourci l'effort : la durée choisie décide, pas l'historique.
        if (v.mainSeconds + 59 < (ref * v.factor).toLong())
            return "$main : ce que laissent ${budgetMinutes?.let { "tes " + minutesFr(it) } ?: "la durée choisie"}, échauffement et retour au calme compris."
        val noun = nounFr(v.sport) + if (v.continuous) " sans arrêt" else ""
        val facts = listOfNotNull(minutes(ref), v.referenceAt?.let { dayFr(it, zone, now) }).joinToString(", ")
        return "$main : ${moreFr(v.factor)} ta dernière $noun ($facts)."
    }

    /** Ligne 2 : l'écart avec la durée choisie, seulement s'il existe. */
    fun gapFr(requestedMinutes: Int?, estimatedMinutes: Int?): String? {
        val asked = requestedMinutes ?: return null
        val est = estimatedMinutes ?: return null
        return when {
            est < asked -> "Plus courte que tes ${minutesFr(asked)} : la séance s'arrête à ce que ton historique justifie."
            est > asked -> "Tu avais ${minutesFr(asked)} : environ ${minutesFr(est - asked)} de plus."
            else -> null
        }
    }

    /** Même référence que l'en-tête de l'aperçu ; l'écart ne prouve aucune cause sportive. */
    fun displayGapFr(requestedMinutes: Int?, displayMinutes: Int?): String? {
        val asked = requestedMinutes ?: return null
        val estimated = displayMinutes ?: return null
        if (asked == estimated) return null
        return "Tu avais ${minutesFr(asked)} : contenu estimé à environ ${minutesFr(estimated)}, préparation et repos prescrits compris. Les pauses volontaires peuvent prolonger le temps total."
    }

    /** Ligne 3 : la portée d'une confirmation, qui ne vaut que pour cette séance. */
    fun scopeFr(confirmations: Set<OnDemandConfirmation2027>, equipmentFr: List<String>): String? {
        val keep = "ton matériel enregistré ne change pas."
        return when {
            OnDemandConfirmation2027.SUPERVISED_POOL in confirmations -> "Piscine surveillée confirmée pour cette séance seulement ; $keep"
            OnDemandConfirmation2027.INDOOR_BIKE in confirmations -> "$INDOOR_BIKE_FR confirmé pour cette séance seulement ; $keep"
            equipmentFr.isNotEmpty() -> "Matériel confirmé pour cette séance seulement : ${equipmentFr.joinToString(", ") { lowerName(it) }} ; $keep"
            else -> null
        }
    }

    /** « Barre de traction » au milieu d'une phrase devient « barre de traction » ; un sigle (« TRX ») garde sa casse. */
    private fun lowerName(name: String): String {
        val n = name.trim()
        return if (n.length > 1 && n[1].isLowerCase()) n.replaceFirstChar { it.lowercase() } else n
    }

    fun carriedFr(c: CarriedLoad2027): String = c.kg?.takeIf { it > 0 }
        ?.let { "Sac : ${number(it)} kg, comme ta dernière marche chargée. Note le poids réel à la fin." }
        ?: "Poids du sac inconnu : commence léger, au plus 20 % de ton poids, et note le poids réel à la fin."

    fun replacedFr(plannedFr: String): String = "« ${plannedFr.trim()} » reste prévue : rien à rattraper."

    /** « Allures tirées de votre test Luc Léger du 3 oct. » : un seul point, même après « oct. ». */
    fun paceTestFr(at: Long, zone: ZoneId, now: Long): String =
        dayFr(at, zone, now).removePrefix("le ").let { "Allures tirées de ton test Luc Léger du $it" + if (it.endsWith(".")) "" else "." }

    fun cooperPaceTestFr(at: Long, zone: ZoneId): String {
        val date = java.time.format.DateTimeFormatter.ofPattern("dd/MM", java.util.Locale.FRANCE)
            .withZone(zone).format(Instant.ofEpochMilli(at))
        return "Allures estimées depuis ton test de Cooper du $date (approximation). Un 10 km chronométré les rendra plus justes."
    }

    fun engineSaysFr(text: String): String = "Le moteur indique : « ${text.trim()} »"

    /**
     * « À savoir » : trois lignes au plus, dans l'ordre base, écart, portée ou sac, séance prévue. Au-delà de trois, la base
     * et les consignes de sécurité (sac, piscine) restent ; l'écart, puis le rappel de la séance prévue, s'effacent. Une phrase
     * du moteur rendue par une ligne n'est pas répétée ; une phrase non reconnue l'est une seule fois, en petit.
     */
    fun lines(report: OnDemandReport2027, zone: ZoneId, now: Long, diagnostics: Boolean = false): OnDemandLines2027 {
        val candidates = listOfNotNull(
            report.volume?.let { KnowLine(volumeFr(it, report.budgetMinutes, zone, now), 0, 0, setOf(OnDemandNotice2027.VOLUME_PRUDENT, OnDemandNotice2027.VOLUME_FROM_LAST)) }
                ?: report.paceTestAt?.let { KnowLine(if (report.paceTestEstimated) cooperPaceTestFr(it, zone) else paceTestFr(it, zone, now), 0, 0, setOf(OnDemandNotice2027.PACE_ZONES)) },
            (if (report.displayMinutes != null) displayGapFr(report.request.minutes, report.displayMinutes)
                else gapFr(report.request.minutes, report.estimatedMinutes))
                ?.let { KnowLine(it, 1, 2, setOf(OnDemandNotice2027.DURATION_SHORTER)) },
            scopeFr(report.confirmations, report.sessionEquipmentFr)?.let {
                KnowLine(it, 2, 1, setOf(OnDemandNotice2027.SESSION_EQUIPMENT) + if (OnDemandConfirmation2027.SUPERVISED_POOL in report.confirmations) setOf(OnDemandNotice2027.POOL_RULE) else emptySet<OnDemandNotice2027>())
            },
            report.carried?.let { KnowLine(carriedFr(it), 2, 1, setOf(OnDemandNotice2027.CARRIED_KNOWN, OnDemandNotice2027.CARRIED_UNKNOWN)) },
            report.replacedPlannedFr?.trim()?.takeIf { it.isNotEmpty() }?.let { KnowLine(replacedFr(it), 3, 3, emptySet()) },
        )
        val kept = candidates.sortedBy { it.priority }.take(MAX_LINES).sortedBy { it.order }
        // Une phrase rendue par une ligne (même effacée par la limite) ou un détail de calcul ne se répète pas.
        val said = candidates.flatMap { it.kinds }.toSet() + OnDemandNotice2027.CALCULATION
        val notices = report.notices.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return OnDemandLines2027(
            KNOW_TITLE_FR, kept.map { it.text },
            notices.filter { OnDemandPhrases.notice(it) !in said }.map(::engineSaysFr),
            if (diagnostics) notices else emptyList(),
        )
    }

    // — CV-SEANCE-3 : refus —

    /** Un refus qui ne dépend pas de la durée se dit dès le choix du sport et du type. */
    fun isPredictable(cause: OnDemandRefusal2027): Boolean =
        cause !in setOf(OnDemandRefusal2027.DURATION_TOO_SHORT, OnDemandRefusal2027.UNKNOWN)

    private fun action(a: OnDemandAction2027, minutes: Int? = null) = RefusalAction2027(a, when (a) {
        OnDemandAction2027.LOG_CLIMB -> "Noter une séance d'escalade"
        OnDemandAction2027.CREATE_HYROX_GOAL -> "Créer un objectif HYROX"
        OnDemandAction2027.SET_EASY_PACE -> "Renseigner mon allure"
        OnDemandAction2027.TAKE_LUC_LEGER -> "Faire le test Luc Léger"
        OnDemandAction2027.SEE_EASY_RUN -> "Voir une course facile"
        OnDemandAction2027.SEE_WITH_MINUTES -> "Voir la séance en ${minutesFr(minutes ?: 0)}"
        OnDemandAction2027.RESUME_SESSION -> "Reprendre la séance"
        OnDemandAction2027.OPEN_PREFERENCES -> "Ouvrir les préférences"
    }, minutes)

    /** La phrase et les actions d'un refus connu ; null : rien à dire de plus (rappel joint, ou cause inconnue). */
    private fun said(r: Refusal2027, c: RefusalContext2027): Pair<String, List<RefusalAction2027>>? = when (r.cause) {
        OnDemandRefusal2027.CLIMB_NOT_GUIDED ->
            "L'application n'a pas encore de séances guidées d'escalade. Tu peux noter ta séance après l'avoir faite." to
                listOf(action(OnDemandAction2027.LOG_CLIMB))
        OnDemandRefusal2027.SWIM_INTERVALS -> SWIM_INTERVALS_FR to emptyList<RefusalAction2027>()
        OnDemandRefusal2027.HYROX_NO_GOAL -> "Les séances HYROX suivent ton objectif HYROX." to listOf(action(OnDemandAction2027.CREATE_HYROX_GOAL))
        OnDemandRefusal2027.HYROX_NO_EASY_PACE -> "Il manque ton allure facile actuelle." to listOf(action(OnDemandAction2027.SET_EASY_PACE))
        OnDemandRefusal2027.RUN_TEST_MISSING ->
            if (c.preferredTenKm)
                "Ton test de 10 km est prioritaire ; aucune allure n'est déduite de ton test de Cooper." to emptyList()
            else ("Ces séances demandent un test Luc Léger valide de moins de 28 jours ou un test de Cooper valide de moins de 8 semaines." +
                if (c.cooperInHistory) " Ton test Cooper reste dans ton historique ; ses conditions ne permettent pas cette conversion." else "") to
                listOf(action(OnDemandAction2027.TAKE_LUC_LEGER), action(OnDemandAction2027.SEE_EASY_RUN))
        OnDemandRefusal2027.LONG_RUN_BASE_MISSING ->
            ("La sortie longue s'ouvre après une course d'au moins 40 minutes sans arrêt, confirmée, dans les 28 derniers jours." +
                (c.longestConfirmedRunMinutes?.let { " Ta plus longue course confirmée : $it min." } ?: "")) to
                listOf(action(OnDemandAction2027.SEE_EASY_RUN))
        OnDemandRefusal2027.DURATION_TOO_SHORT -> r.neededMinutes?.let { m ->
            "Cette séance demande au moins ${minutesFr(m)}." to listOf(action(OnDemandAction2027.SEE_WITH_MINUTES, m))
        }
        OnDemandRefusal2027.SESSION_OPEN ->
            "Une séance est déjà en cours. Termine-la ou arrête-la avant d'en commencer une autre." to listOf(action(OnDemandAction2027.RESUME_SESSION))
        OnDemandRefusal2027.RED_FLAG -> "Un signal d'alerte est actif : aucune proposition d'effort." to emptyList<RefusalAction2027>()
        OnDemandRefusal2027.SPORT_PAUSED -> "Ce sport est en pause dans tes préférences." to listOf(action(OnDemandAction2027.OPEN_PREFERENCES))
        OnDemandRefusal2027.EASY_RUN_STILL_OFFERED, OnDemandRefusal2027.UNKNOWN -> null
    }

    /**
     * « Pas de séance guidée pour l'instant » : une phrase et une action par refus connu. Une cause inconnue dit « Aucune
     * séance compatible pour l'instant… », puis les mots du moteur en petit. Un signal d'alerte retire toute action, quelle
     * que soit l'autre attente (ENGINES §2.5) ; ses mots restent visibles, en petit (le conseil de consulter y figure).
     */
    fun refusal(refusals: List<Refusal2027>, context: RefusalContext2027 = RefusalContext2027(), diagnostics: Boolean = false): RefusalScene2027 {
        val read = refusals.map { it to said(it, context) }
        val known = read.mapNotNull { (r, s) -> s?.let { r to it } }.distinctBy { it.second.first }
        val redFlag = refusals.any { it.cause == OnDemandRefusal2027.RED_FLAG }
        // En petit : les phrases sans cause connue, et celles d'un signal d'alerte.
        val quoted = read.filter { (r, s) -> r.cause == OnDemandRefusal2027.RED_FLAG || s == null && r.cause != OnDemandRefusal2027.EASY_RUN_STILL_OFFERED }
            .mapNotNull { it.first.engineText?.trim()?.takeIf(String::isNotEmpty) }.distinct()
        val considered = refusals.filter { it.cause != OnDemandRefusal2027.EASY_RUN_STILL_OFFERED }
        return RefusalScene2027(
            REFUSAL_TITLE_FR,
            known.map { it.second.first }.ifEmpty { listOf(NOTHING_FR) },
            if (redFlag) emptyList() else known.flatMap { it.second.second }.distinct(),
            quoted.map(::engineSaysFr),
            if (diagnostics) refusals.mapNotNull { it.engineText?.trim() }.distinct() else emptyList(),
            considered.isNotEmpty() && considered.all { isPredictable(it.cause) },
        )
    }
}

/**
 * Reconnaissance provisoire des phrases des moteurs à la demande (textes de `f7602b1a`), en attendant leurs causes typées
 * (CV-MOTEURS-1 §1, CW-ENGINES-002). Même règle que `CoachDecisions` : une phrase connue devient une cause, toute autre
 * reste `UNKNOWN` avec ses mots ; jamais une cause devinée.
 */
object OnDemandPhrases {
    private val NEEDED = Regex("demande (\\d+) minutes")
    private val EXERCISE_DETAIL = Regex("^[a-z0-9_]+ : (charge INCONNUE|aucune exposition réalisée comparable|charge reprise de (?:votre|ta) dernière exposition)")
    private val CALCULATION = listOf(
        "Budget demandé (", "Aucune durée demandée : le budget indicatif", "Discipline(s) explicitement écartée(s)",
        "Volume fondé sur vos capacités démontrées", "Volume fondé sur tes capacités démontrées", "Couverture complète :", "Fractionné en marche :", "Fractionné vélo :",
        "Fractionné borné par les durées et la perception", "Endurance à intensité conversation uniquement",
        "Randonnée vallonnée : le relief réel est inconnu", "Endurance fondamentale à l'allure facile déclarée",
        "Matériel déclaré inconnu du catalogue",
    )

    private fun norm(text: String) = text.replace('’', '\'').replace(' ', ' ').replace(' ', ' ').trim()

    fun notice(text: String): OnDemandNotice2027 {
        val t = norm(text)
        return when {
            t.startsWith("Aucune sortie ") && "démontrée : volume prudent" in t -> OnDemandNotice2027.VOLUME_PRUDENT
            t.startsWith("Aucune séance de natation démontrée") -> OnDemandNotice2027.VOLUME_PRUDENT
            // D-16 : le moteur tutoie ; les phrases enregistrées avant restent reconnues sous leur ancienne forme.
            t.startsWith("Volume borné par votre derni") || t.startsWith("Volume borné par ton derni") || t.startsWith("Volume borné par ta derni") ||
                t.startsWith("Durée bornée par votre dernière séance démontrée") || t.startsWith("Durée bornée par ta dernière séance démontrée") ||
                t.startsWith("Sortie longue bornée par votre niveau démontré") || t.startsWith("Sortie longue bornée par ton niveau démontré") -> OnDemandNotice2027.VOLUME_FROM_LAST
            t.startsWith("Durée estimée ") && "pour un budget de" in t -> OnDemandNotice2027.DURATION_SHORTER
            t.startsWith("Matériel de la séance :") || t.startsWith("Matériel utilisé sans confirmation permanente") -> OnDemandNotice2027.SESSION_EQUIPMENT
            t.startsWith("Piscine surveillée obligatoire") -> OnDemandNotice2027.POOL_RULE
            t.startsWith("Charge portée reprise de votre dernier ruck") || t.startsWith("Charge portée reprise de ton dernier ruck") -> OnDemandNotice2027.CARRIED_KNOWN
            t.startsWith("Charge portée inconnue") -> OnDemandNotice2027.CARRIED_UNKNOWN
            t.startsWith("Zones issues du test Luc Léger") -> OnDemandNotice2027.PACE_ZONES
            CALCULATION.any(t::startsWith) || EXERCISE_DETAIL.containsMatchIn(t) -> OnDemandNotice2027.CALCULATION
            else -> OnDemandNotice2027.UNKNOWN
        }
    }

    /**
     * [sessionOpen] : une séance est réellement ouverte. La phrase « en direct ou refusée » (`SessionOnDemand.kt:228`)
     * couvre aussi une séance refusée ; sans séance ouverte, elle reste les mots du moteur.
     */
    fun refusal(text: String, sessionOpen: Boolean = true): Refusal2027 {
        val t = norm(text)
        val cause = when {
            t.startsWith("Escalade : le catalogue ne définit aucune fiche") -> OnDemandRefusal2027.CLIMB_NOT_GUIDED
            t.startsWith("Fractionné en natation :") || t.startsWith("Voie réellement disponible : des fiches techniques de natation") -> OnDemandRefusal2027.SWIM_INTERVALS
            t.startsWith("Définissez un objectif actif de qualité hybride") || t.startsWith("Définis un objectif actif de qualité hybride") ||
                t.startsWith("Le format hybride requiert un objectif hyrox actif") -> OnDemandRefusal2027.HYROX_NO_GOAL
            t.startsWith("Renseignez une allure facile actuelle") || t.startsWith("Renseigne une allure facile actuelle") -> OnDemandRefusal2027.HYROX_NO_EASY_PACE
            t.startsWith("Aucun test de course valide") || t.startsWith("Aucune référence de vitesse maximale valide") ||
                t.startsWith("Voie réellement disponible : passez un test Luc Léger") || t.startsWith("Voie réellement disponible : passe un test Luc Léger") -> OnDemandRefusal2027.RUN_TEST_MISSING
            t.startsWith("Sortie longue : aucun effort continu récent") || t.startsWith("Sortie longue : votre dernière sortie continue") ||
                t.startsWith("Sortie longue : ta dernière sortie continue") -> OnDemandRefusal2027.LONG_RUN_BASE_MISSING
            t.startsWith("Budget de ") && "insuffisant" in t && NEEDED.containsMatchIn(t) -> OnDemandRefusal2027.DURATION_TOO_SHORT
            t.startsWith("Terminez ou interrompez explicitement la séance en cours") || t.startsWith("Termine ou interromps explicitement la séance en cours") -> OnDemandRefusal2027.SESSION_OPEN
            t.startsWith("Une séance est en direct ou refusée") -> if (sessionOpen) OnDemandRefusal2027.SESSION_OPEN else OnDemandRefusal2027.UNKNOWN
            t.startsWith("La course facile reste disponible") -> OnDemandRefusal2027.EASY_RUN_STILL_OFFERED
            t.startsWith("Douleur signalée avec signe d'alerte") || t.startsWith("Un signal d'alerte actif") || t.startsWith("Signal d'alerte actif") -> OnDemandRefusal2027.RED_FLAG
            "en pause ou indisponible" in t -> OnDemandRefusal2027.SPORT_PAUSED
            else -> OnDemandRefusal2027.UNKNOWN
        }
        val needed = if (cause == OnDemandRefusal2027.DURATION_TOO_SHORT) NEEDED.find(t)?.groupValues?.get(1)?.toIntOrNull() else null
        return Refusal2027(cause, needed, text)
    }
}
