package com.programmesport

import com.programmesport.SportReasons.Action
import com.programmesport.SportReasons.Alternative
import com.programmesport.SportReasons.Code
import com.programmesport.SportReasons.Facts
import com.programmesport.SportReasons.Reason
import com.programmesport.StepPrescriptions.Effort
import com.programmesport.StepPrescriptions.Intent
import com.programmesport.StepPrescriptions.LoadBasis
import com.programmesport.StepPrescriptions.Role
import com.programmesport.StepPrescriptions.WorkType

/**
 * SÉANCE LIBRE MULTISPORT (mission 49).
 *
 * Le catalogue reconnaît walk, bike, swim, climb, hyrox, ruck — la demande libre
 * doit pouvoir les choisir. Ce module construit des squelettes RÉELS par
 * discipline, en réutilisant les fiches, stations et règles existantes :
 * aucune deuxième architecture de programmation, aucun contenu inventé.
 *
 * Contenu réellement distinct par discipline :
 * - WALK / randonnée : marche chiffrée en durée, intensité conversation,
 *   volume borné par le démontré ; terrain inconnu = consigne prudente DITE ;
 * - RUCK : marche avec charge — le poids porté est DÉMONTRÉ (carriedKg d'une
 *   activité ruck comparable) ou INCONNU (méthode de choix prudente + saisie) ;
 *   restrictions anatomiques (dos/épaules) respectées ;
 * - BIKE : endurance chiffrée en durée, intensité par conversation/RPE ; AUCUNE
 *   puissance ni vitesse inventée — le catalogue n'a pas de zones vélo : le travail
 *   « ciblé » vélo est REFUSÉ honnêtement avec la voie de calibration ;
 * - SWIM : crawl en PISCINE SURVEILLÉE confirmée uniquement (règle du pack) ;
 *   durée prudente bornée par le démontré, aucune distance inventée ;
 * - HYROX / hybride : RÉUTILISE [HyroxPrograms] (stations réelles, alternance
 *   course/stations, standards jamais extrapolés) — l'objectif hyrox actif est requis ; pas de deuxième programme empilé ;
 * - CLIMB : le catalogue ne contient AUCUNE fiche d'escalade techniquement
 *   définie — prescription structurée REFUSÉE honnêtement, pratique libre
 *   enregistrable explicitement distinguée (aucune compétence d'escalade
 *   inventée).
 *
 * Sécurité commune : douleurs red flag / no_impact / zones, récupération et
 * disponibilité ; aucune dette de séance ; rien n'est écrit.
 */
object MultisportOnDemand {

    private const val DAY = 86_400_000L

    /**
     * TYPE de séance multisport (mission 49B) — DISTINCT de la discipline et des
     * types course (RunSessionsOnDemand) et musculation (SessionFocus).
     *
     * - ENDURANCE : défaut = comportement cp49 exact (volume borné par le démontré) ;
     * - INTERVALS : fractionné par DURÉES, honnêtement justifiable sans aucune
     *   référence de vitesse personnelle : les efforts sont bornés en temps avec
     *   une intensité décrite en conversation/RPE, jamais en km/h inventés. La
     *   natation est EXCLUE : aucune référence d'allure aquatique n'existe au
     *   catalogue, le fractionné y est refusé honnêtement avec la voie réelle ;
     * - HILLY_WALK : randonnée vallonnée — le relief n'est pas connu : intensité
     *   par perception (montée = conversation difficile acceptée), aucun dénivelé
     *   inventé (le GEO n'est jamais requis).
     */
    @kotlinx.serialization.Serializable
    enum class MultisportSessionKind(val label: String) {
        ENDURANCE("Endurance"),
        INTERVALS("Fractionné"),
        HILLY_WALK("Randonnée vallonnée"),
        ;
    }

    /** Progression prudente : dernière sortie continue démontrée × 1,25. */
    private const val DEMONSTRATED_FACTOR = 1.25

    /** Sans historique : volumes prudents de démarrage, jamais gonflés. */
    private const val WALK_PRUDENT_SECONDS = 30 * 60
    private const val BIKE_PRUDENT_SECONDS = 30 * 60
    private const val SWIM_PRUDENT_SECONDS = 20 * 60
    private const val RUCK_PRUDENT_SECONDS = 30 * 60

    /** Base minimale démontrée pour un ruck chargé au-delà de la prudente. */
    private const val RUCK_DEMONSTRATED_MIN_SECONDS = 30 * 60

    /** Plafond prudent donné quand la charge portée est inconnue (« environ 20 % du poids du corps au maximum »). */
    private const val RUCK_UNKNOWN_MAX_BODYWEIGHT_PERCENT = 20

    data class Report(
        val plan: Plan?,
        val blockers: List<String>,
        val notices: List<String>,
    )

    /** CW-ENGINES-002 — le même rapport, ses causes typées (une par chaîne, même ordre) et les intentions par étape. */
    data class Explained(
        val report: Report,
        val refusals: List<Reason>,
        val notices: List<Reason>,
        val intents: Map<String, Intent>,
    ) {
        val prescriptions: List<StepPrescriptions.Prescription>
            get() = report.plan?.let { StepPrescriptions.of(it, intents) }.orEmpty()
    }

    private val E = SportReasons.Engine.MULTISPORT_ON_DEMAND
    private fun reason(code: Code, text: String, facts: Facts = Facts(), alt: Alternative? = null) = Reason(E, code, text, facts, alt)
    private fun explained(plan: Plan?, b: List<Reason>, n: List<Reason>, intents: Map<String, Intent> = emptyMap()) =
        Explained(Report(plan, b.map { it.legacyText }, n.map { it.legacyText }), b, n, if (plan == null) emptyMap() else intents)

    fun build(
        pack: Pack,
        input: Input,
        now: Long,
        kind: SessionKind,
        budget: Int,
        /** Disponibilité EFFECTIVE (47B) : inventaire confirmé ∩ matériel de séance déclaré. */
        effectiveEquipmentIds: Set<String> = input.equipment.filter { it.confirmed }.map { it.id }.toSet(),
        /** TYPE de séance multisport — null/ENDURANCE = comportement cp49 exact. */
        sessionType: MultisportSessionKind? = null,
    ): Report = explain(pack, input, now, kind, budget, effectiveEquipmentIds, sessionType).report

    /** [build] avec ses causes typées et les intentions par étape : mêmes décisions, mêmes chaînes. */
    fun explain(
        pack: Pack,
        input: Input,
        now: Long,
        kind: SessionKind,
        budget: Int,
        effectiveEquipmentIds: Set<String> = input.equipment.filter { it.confirmed }.map { it.id }.toSet(),
        sessionType: MultisportSessionKind? = null,
    ): Explained {
        val blockers = SportReasons.Trace()
        val notices = SportReasons.Trace()
        if (input.live) blockers.add(reason(Code.SESSION_ALREADY_ACTIVE, "Termine ou interromps explicitement la séance en cours avant d'en préparer une autre.",
            alt = Alternative(Action.RESUME_OR_STOP_SESSION)))
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers.add(reason(Code.RED_FLAG_PAIN, "Signal d'alerte actif : aucune proposition d'effort.",
            Facts(painIds = activePain.filter { it.redFlag }.map { it.id }), Alternative(Action.CONSULT_PROFESSIONAL)))
        if (blockers.isNotEmpty()) return explained(null, blockers.distinct(), emptyList())
        val type = sessionType ?: MultisportSessionKind.ENDURANCE
        // Fractionné en natation : AUCUNE référence d'allure aquatique au catalogue —
        // refus honnête avec la voie réelle, jamais des durées « d'effort » inventées
        // sans garde-fou de perception fiable dans l'eau.
        if (type == MultisportSessionKind.INTERVALS && kind == SessionKind.SWIM) {
            return explained(
                null,
                listOf(
                    reason(Code.SWIM_INTERVALS_UNSUPPORTED, "Fractionné en natation : le catalogue ne définit aucune allure ni distance de référence en piscine permettant de borner honnêtement des efforts. Endurance en piscine surveillée reste proposable ; la pratique libre reste enregistrable.",
                        Facts(sport = "swim", multisportKind = type), Alternative(Action.RECORD_FREE_PRACTICE, sport = "swim")),
                    reason(Code.GUIDANCE_SWIM_REFERENCES_MISSING, "Voie réellement disponible : des fiches techniques de natation avec allures de référence (comme le Luc Léger pour la course) — aucune n'existe encore au catalogue.",
                        Facts(sport = "swim", multisportKind = type)),
                ),
                emptyList(),
            )
        }
        return when (kind) {
            SessionKind.WALK -> walk(input, now, budget, activePain, notices, ruck = false, type)
            SessionKind.RUCK -> walk(input, now, budget, activePain, notices, ruck = true, type)
            SessionKind.BIKE -> bike(input, now, budget, activePain, notices, effectiveEquipmentIds, type)
            SessionKind.SWIM -> swim(input, now, budget, activePain, notices, effectiveEquipmentIds)
            else -> explained(null, emptyList(), emptyList()) // hyrox/climb gérés par propose
        }
    }

    // — douleurs communes —

    private fun painBlocking(activePain: List<Pain>, zones: Set<String>): Boolean =
        activePain.any { p -> "zone" in p.rules && zones.any { z -> BodyLocation.affects(p.zone, setOf(z)) } }

    private fun painIds(activePain: List<Pain>, zones: Set<String>): List<String> =
        activePain.filter { p -> "zone" in p.rules && zones.any { z -> BodyLocation.affects(p.zone, setOf(z)) } }.map { it.id }

    /** Dernière sortie ADMISSIBLE de la discipline (verdict Sport 50) et sa durée admissible. */
    /**
     * CW-ENGINES-002 (CV-MOTEURS-1 §3) — une activité sert-elle de RÉFÉRENCE DE VOLUME pour
     * [sport] ? Règle existante exposée telle quelle : même sport exact ET durée admissible
     * (verdict Sport 50). Une « randonnée » (`hike`, absente du pack) n'est donc PAS une
     * référence de marche : elle reste une occurrence pratiquée, sans dose déduite.
     */
    enum class VolumeReference { COUNTED, DURATION_REJECTED, OTHER_SPORT }

    fun volumeReference(activity: Activity, sport: String): VolumeReference = when {
        activity.sport != sport -> VolumeReference.OTHER_SPORT
        ActiveDuration.admissibleSeconds(activity) == null -> VolumeReference.DURATION_REJECTED
        else -> VolumeReference.COUNTED
    }

    private fun lastAdmissible(input: Input, now: Long, sport: String): Pair<Activity, Long>? =
        input.activities
            .filter { it.at <= now && it.sport == sport }
            .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
            .maxByOrNull { it.first.at }

    private fun paused(input: Input, sport: String, text: String): Reason? =
        if (input.settings.availability[sport]?.let { it != "active" } == true)
            reason(Code.DISCIPLINE_PAUSED, text, Facts(sport = sport), Alternative(Action.REACTIVATE_DISCIPLINE, sport = sport))
        else null

    private val warm = Intent(Role.WARMUP, Effort.VERY_EASY, loadBasis = LoadBasis.NOT_APPLICABLE)
    private val mobility = Intent(Role.MOBILITY, Effort.VERY_EASY, loadBasis = LoadBasis.NOT_APPLICABLE)
    private val calm = Intent(Role.COOLDOWN, Effort.VERY_EASY, loadBasis = LoadBasis.NOT_APPLICABLE)

    // — marche / randonnée / ruck —

    private fun walk(
        input: Input,
        now: Long,
        budget: Int,
        activePain: List<Pain>,
        notices: SportReasons.Trace,
        ruck: Boolean,
        type: MultisportSessionKind,
    ): Explained {
        val blockers = SportReasons.Trace()
        paused(input, "walk", "La marche est en pause ou indisponible dans tes préférences.")?.let(blockers::add)
        val legs = setOf("hanche", "genou", "cheville")
        if (painBlocking(activePain, legs))
            blockers.add(reason(Code.PAIN_ZONE_BLOCKS_DISCIPLINE, "Une douleur active couvre les appuis (hanche, genou ou cheville) : la marche est reportée, pas contournée.",
                Facts(sport = if (ruck) "ruck" else "walk", bodyZones = legs.toList(), painIds = painIds(activePain, legs))))
        val back = setOf("dos", "epaule")
        if (ruck && painBlocking(activePain, back))
            blockers.add(reason(Code.PAIN_ZONE_BLOCKS_DISCIPLINE, "Une douleur active couvre le dos ou les épaules : la marche avec charge est reportée — aucune variante inventée.",
                Facts(sport = "ruck", bodyZones = back.toList(), painIds = painIds(activePain, back))))
        if (blockers.isNotEmpty()) return explained(null, blockers.distinct(), emptyList())

        val sport = if (ruck) "ruck" else "walk"
        // SPORT 50 : volume démontré sur la durée ADMISSIBLE (active mesurée en
        // priorité) — les sorties rejetées (données incohérentes, périodes sans
        // données) ne gonflent jamais le niveau démontré.
        val last = lastAdmissible(input, now, sport)
        val demonstratedSeconds = last?.second
        val overhead = 12
        val budgetMainSeconds = ((budget - overhead) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null ->
                (if (ruck) RUCK_PRUDENT_SECONDS else WALK_PRUDENT_SECONDS).coerceAtMost(budgetMainSeconds)
            else -> (demonstratedSeconds * DEMONSTRATED_FACTOR).toLong().coerceAtMost(budgetMainSeconds.toLong()).toInt()
        }
        notices.add(if (demonstratedSeconds == null)
            reason(Code.VOLUME_PRUDENT_NO_REFERENCE, "Aucune sortie $sport démontrée : volume prudent de démarrage (${mainSeconds / 60} min), aucune performance supposée.",
                Facts(sport = sport, plannedSeconds = mainSeconds.toLong(), budgetMinutes = budget))
        else
            reason(Code.VOLUME_FROM_REFERENCE, "Volume borné par ton dernier $sport démontré (${demonstratedSeconds / 60} min × $DEMONSTRATED_FACTOR), dans ton budget du jour.",
                Facts(sport = sport, referenceSeconds = demonstratedSeconds, factor = DEMONSTRATED_FACTOR, plannedSeconds = mainSeconds.toLong(),
                    budgetMinutes = budget, reference = RunSessionsOnDemand.reference(last.first))))

        // Charge portée : DÉMONTRÉE ou INCONNUE — jamais inventée. La charge portée
        // est une donnée d'ACTIVITÉ (carriedKg, comme EnduranceProgress l'exige pour
        // la comparabilité ruck) : le step de marche reste au poids du corps, la
        // convention du lest est explicite dans l'instruction et la notice.
        var loadNote: String? = null
        var carried: StepPrescriptions.CarriedLoad? = null
        if (ruck) {
            // Règle Android (#106) conservée : dernier ruck dont la charge ET la durée
            // admissible (≥ seuil) sont démontrées.
            val carriedActivity = input.activities
                .filter { it.at <= now && it.sport == "ruck" && it.carriedKg != null && (ActiveDuration.admissibleSeconds(it) ?: 0) >= RUCK_DEMONSTRATED_MIN_SECONDS }
                .maxByOrNull { it.at }
            val demonstratedCarried = carriedActivity?.carriedKg
            if (demonstratedCarried != null) {
                loadNote = "Poids porté : ${demonstratedCarried} kg, repris de ton dernier ruck démontré — aucune extrapolation. Saisis le poids réellement porté à la validation ; la comparabilité ruck exige la même charge déclarée."
                carried = StepPrescriptions.CarriedLoad(demonstratedCarried, StepPrescriptions.CarriedBasis.FROM_REFERENCE, carriedActivity.id, carriedActivity.at)
                notices.add(reason(Code.CARRIED_LOAD_FROM_REFERENCE, "Charge portée reprise de ton dernier ruck démontré (${demonstratedCarried} kg déclarés) — aucune extrapolation ; saisie réelle exigée à la validation.",
                    Facts(sport = "ruck", carriedKg = demonstratedCarried, reference = RunSessionsOnDemand.reference(carriedActivity)),
                    Alternative(Action.ENTER_CARRIED_LOAD_AT_END)))
            } else {
                loadNote = "Poids porté INCONNU — aucune donnée initiale. Commence léger (sac à dos confortable, environ 20 % du poids du corps au maximum), ajuste dès que la posture change, et saisis le poids réellement porté ; il ne sera jamais estimé ni remplacé par 0 kg."
                carried = StepPrescriptions.CarriedLoad(null, StepPrescriptions.CarriedBasis.UNKNOWN, maxBodyweightPercent = RUCK_UNKNOWN_MAX_BODYWEIGHT_PERCENT)
                notices.add(reason(Code.CARRIED_LOAD_UNKNOWN, "Charge portée inconnue : méthode de choix prudente donnée, saisie réelle exigée — jamais 0 kg ni une charge inventée.",
                    Facts(sport = "ruck", maxCarriedBodyweightPercent = RUCK_UNKNOWN_MAX_BODYWEIGHT_PERCENT),
                    Alternative(Action.ENTER_CARRIED_LOAD_AT_END)))
            }
        }

        val id = if (ruck) "on-demand-ruck-$now" else "on-demand-walk-$now"
        val baseInstruction = buildString {
            append("Marcher à un rythme permettant la conversation ; terrain inconnu : reste sur des chemins praticables, adapte l'allure au relief réel, aucun terrain n'est simulé.")
            if (ruck) {
                append(" ")
                append(loadNote ?: "")
                append(" Garde le dos droit et les épaules relâchées ; arrête au premier signal de douleur.")
            }
        }
        val intents = mutableMapOf<String, Intent>()

        // Contenu RÉELLEMENT distinct par type (mission 49B) :
        // - INTERVALS : marche rapide / récupération par DURÉES, intensité par
        //   perception (marche rapide = conversation hachée), AUCUNE vitesse inventée ;
        // - HILLY_WALK : randonnée vallonnée — perception en montée (conversation
        //   difficile acceptée), aucun dénivelé inventé (le GEO n'est jamais requis) ;
        // - ENDURANCE : comportement cp49 exact.
        val mainSteps: List<Step> = when (type) {
            MultisportSessionKind.INTERVALS -> {
                val workSeconds = 120
                val restSeconds = 120
                val sets = ((mainSeconds / (workSeconds + restSeconds))).coerceIn(3, 8)
                notices.add(reason(Code.INTERVALS_BY_PERCEPTION, "Fractionné en marche : $sets efforts de ${workSeconds / 60} min en marche rapide (conversation hachée), récupération ${restSeconds / 60} min en marche lente — borné par durées et perception, AUCUNE vitesse de référence inventée.",
                    Facts(sport = sport, multisportKind = type, sets = sets, workSeconds = workSeconds, restSeconds = restSeconds)))
                intents["$id-warm-walk"] = Intent(Role.WARMUP, Effort.EASY, loadBasis = LoadBasis.NOT_APPLICABLE, carried = carried)
                intents["$id-fast-walk"] = Intent(Role.WORK, Effort.SUSTAINED, WorkType.PERCEIVED_INTERVALS, loadBasis = LoadBasis.NOT_APPLICABLE, carried = carried)
                listOf(
                    Step("$id-warm-walk", "walk", Block.MAIN, 1, seconds = (5 * 60).coerceAtMost(mainSeconds / 3), rest = 0,
                        load = Load(LoadKind.BODYWEIGHT),
                        instruction = "Marche d'échauffement à rythme facile, conversation possible.",
                        purpose = "Élever la température avant les efforts."),
                    Step("$id-fast-walk", "walk", Block.MAIN, sets, seconds = workSeconds, rest = restSeconds,
                        load = Load(LoadKind.BODYWEIGHT),
                        instruction = "$sets × ${workSeconds / 60} min en marche rapide : la conversation devient hachée, sans essoufflement incontrôlable ; récupération ${restSeconds / 60} min en marche lente. Aucune vitesse cible : la perception borne l'effort." +
                            (loadNote?.let { " $it" } ?: ""),
                        purpose = "Fractionné marche par durées et perception — aucune vitesse inventée" +
                            (if (ruck) " ; charge portée démontrée ou inconnue dite, jamais inventée." else ".")),
                )
            }
            MultisportSessionKind.HILLY_WALK -> {
                notices.add(reason(Code.TERRAIN_UNKNOWN, "Randonnée vallonnée : le relief réel est inconnu — l'intensité est bornée par perception (montée : conversation difficile acceptée ; descente : prudence, appuis sûrs), aucun dénivelé n'est inventé ni requis.",
                    Facts(sport = sport, multisportKind = type)))
                intents["$id-walk"] = Intent(Role.WORK, Effort.MODERATE, WorkType.HILLY, loadBasis = LoadBasis.NOT_APPLICABLE, carried = carried)
                listOf(
                    Step("$id-walk", "walk", Block.MAIN, 1, seconds = mainSeconds, rest = 0, load = Load(LoadKind.BODYWEIGHT),
                        instruction = baseInstruction + " Terrain vallonné : en montée, accepte que la conversation devienne difficile ; en descente, raccourcis le pas et garde des appuis sûrs. Aucun dénivelé cible : le relief réel décide.",
                        purpose = "Randonnée vallonnée bornée par le niveau démontré ; intensité par perception, aucun terrain simulé."),
                )
            }
            MultisportSessionKind.ENDURANCE -> {
                intents["$id-walk"] = Intent(Role.WORK, Effort.EASY, WorkType.ENDURANCE, loadBasis = LoadBasis.NOT_APPLICABLE, carried = carried)
                listOf(
                    Step("$id-walk", "walk", Block.MAIN, 1, seconds = mainSeconds, rest = 0, load = Load(LoadKind.BODYWEIGHT),
                        instruction = baseInstruction,
                        purpose = if (ruck) "Marche avec charge bornée par le niveau démontré ; charge démontrée ou inconnue dite, jamais inventée."
                        else "Marche d'endurance bornée par le niveau démontré et le budget."),
                )
            }
        }
        intents["$id-ankle"] = warm
        intents["$id-hip"] = mobility
        intents["$id-breathe"] = calm
        val steps = listOf(
            Step("$id-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
                instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer les appuis."),
        ) + mainSteps + listOf(
            Step("$id-hip", "hip_stretch", Block.MOBILITY, 1, seconds = 30, rest = 0, perSide = true,
                instruction = "Étirement doux des fléchisseurs de hanche, sans forcer.", purpose = "Mobilité après marche."),
            Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
                instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la séance."),
        )
        val plan = Plan(
            id = id,
            name = if (ruck) "Ruck à la demande" else "Marche / randonnée à la demande",
            sport = sport,
            steps = steps,
            reasons = notices.texts.distinct(),
        )
        return explained(plan, emptyList(), notices.distinct(), intents)
    }

    /** D38-only frame: reuse the existing walking preparation/return, without its 30min/x1.25 dose policy.
     * The policy owner must supply an already-demonstrated total bound and the explicitly chosen bag.
     * No existing WALK/RUCK entry point changes behaviour.
     */
    internal fun d38LoadedWalkFrame(pack: Pack, input: Input, now: Long, totalBoundSeconds: Long,
        carriedKg: Double, terrain: LoadedTerrain): Report {
        val budget = (totalBoundSeconds / 60).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if (budget <= 0) return Report(null, listOf("Je ne peux pas préparer cette sortie avec sac pour l'instant."), emptyList())
        val original = build(pack, input, now, SessionKind.WALK, budget,
            sessionType = if (terrain == LoadedTerrain.HILLY) MultisportSessionKind.HILLY_WALK else MultisportSessionKind.ENDURANCE)
        // Detailed recovery/validation explanations remain in the existing motor's Explained API.
        val plan = original.plan ?: return Report(null, listOf("Je ne peux pas préparer cette sortie avec sac pour l'instant."), emptyList())
        val main = plan.steps.singleOrNull { it.block == Block.MAIN && it.exercise == "walk" }
            ?: return Report(null, listOf("Je ne peux pas préparer cette sortie avec sac pour l'instant."), emptyList())
        val fixed = plan.copy(steps = plan.steps.filter { it != main })
        val mainSeconds = budget * 60L - Coach.estimateMinutes(fixed) * 60L
        // 300s is the existing walking MAIN minimum above, not a new D38 starting dose.
        if (mainSeconds < 300 || mainSeconds > Int.MAX_VALUE)
            return Report(null, listOf("Je ne peux pas préparer cette sortie avec sac pour l'instant."), emptyList())
        val location = if (terrain == LoadedTerrain.FLAT) "plat" else "vallonné"
        val notes = listOf("2 h au plus, préparation comprise.",
            "Sac de ${LoadedCarryFacts.amount(carriedKg)} kg, terrain $location.")
        val proposed = plan.copy(id = "d38-loaded-walk-$now", name = "Marche avec sac · $location", sport = "ruck",
            steps = plan.steps.map { if (it != main) it else main.copy(seconds = mainSeconds.toInt(),
                instruction = "Marche à un rythme permettant la conversation, sur le terrain $location. Sac de ${LoadedCarryFacts.amount(carriedKg)} kg. Garde le dos droit et les épaules relâchées ; arrête en cas de douleur.",
                purpose = "Marcher avec ton sac à un rythme confortable.") },
            reasons = notes, pack = pack.version)
        if (Coach.estimateMinutes(proposed) * 60L > totalBoundSeconds)
            return Report(null, listOf("Je ne peux pas préparer cette sortie avec sac pour l'instant."), notes)
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val errors = Validator(pack).errors(proposed, input.equipment) + proposed.steps.flatMap { engine.stepSafetyErrors(it, input, false) }
        return if (errors.isEmpty()) Report(proposed, emptyList(), notes)
            else Report(null, listOf("Cette sortie ne convient pas à tes restrictions ou à ton matériel."), notes)
    }

    // — vélo —

    private fun bike(input: Input, now: Long, budget: Int, activePain: List<Pain>, notices: SportReasons.Trace, effectiveEquipmentIds: Set<String>, type: MultisportSessionKind): Explained {
        val blockers = SportReasons.Trace()
        if ("bike" !in effectiveEquipmentIds)
            blockers.add(reason(Code.EQUIPMENT_NOT_CONFIRMED, "Le vélo exige un vélo stationnaire confirmé (Exercices → Matériel, ou déclaré pour cette séance) ou une pratique libre enregistrée : aucune séance structurée n'est prescrite sans matériel confirmé.",
                Facts(sport = "bike", equipmentIds = listOf("bike")), Alternative(Action.CONFIRM_EQUIPMENT_FOR_SESSION, sport = "bike")))
        paused(input, "bike", "Le vélo est en pause ou indisponible dans tes préférences.")?.let(blockers::add)
        val legs = setOf("hanche", "genou", "cheville")
        if (painBlocking(activePain, legs))
            blockers.add(reason(Code.PAIN_ZONE_BLOCKS_DISCIPLINE, "Une douleur active couvre les appuis : le vélo est reporté, pas contourné.",
                Facts(sport = "bike", bodyZones = legs.toList(), painIds = painIds(activePain, legs))))
        if (blockers.isNotEmpty()) return explained(null, blockers.distinct(), emptyList())

        val last = lastAdmissible(input, now, "bike")
        val demonstratedSeconds = last?.second
        val budgetMainSeconds = ((budget - 12) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null -> BIKE_PRUDENT_SECONDS.coerceAtMost(budgetMainSeconds)
            else -> (demonstratedSeconds * DEMONSTRATED_FACTOR).toLong().coerceAtMost(budgetMainSeconds.toLong()).toInt()
        }
        notices.add(if (demonstratedSeconds == null)
            reason(Code.VOLUME_PRUDENT_NO_REFERENCE, "Aucune sortie vélo démontrée : volume prudent de démarrage, aucune puissance ni vitesse supposée.",
                Facts(sport = "bike", plannedSeconds = mainSeconds.toLong(), budgetMinutes = budget))
        else
            reason(Code.VOLUME_FROM_REFERENCE, "Volume borné par ta dernière sortie vélo démontrée (${demonstratedSeconds / 60} min × $DEMONSTRATED_FACTOR).",
                Facts(sport = "bike", referenceSeconds = demonstratedSeconds, factor = DEMONSTRATED_FACTOR, plannedSeconds = mainSeconds.toLong(),
                    budgetMinutes = budget, reference = RunSessionsOnDemand.reference(last.first))))
        // Travail ciblé : le catalogue n'a AUCUNE zone de puissance vélo — dit honnêtement.
        notices.add(if (type == MultisportSessionKind.INTERVALS)
            reason(Code.BIKE_NO_POWER_ZONES, "Fractionné borné par les durées et la perception : aucune zone de puissance vélo ni vitesse cible n'est inventée.",
                Facts(sport = "bike", multisportKind = type))
        else reason(Code.BIKE_NO_POWER_ZONES, "Endurance à intensité conversation uniquement : le catalogue ne définit aucune zone de puissance vélo, aucun travail ciblé n'est inventé ; une séance libre reste enregistrable à toute intensité réelle.",
            Facts(sport = "bike")))

        val id = "on-demand-bike-$now"
        val intents = mutableMapOf<String, Intent>()
        // Contenu RÉELLEMENT distinct par type : INTERVALS = efforts bornés par
        // DURÉES et perception (aucune puissance/watts inventés — le catalogue n'a
        // pas de zones vélo), ENDURANCE = cp49 exact.
        val mainSteps: List<Step> = when (type) {
            MultisportSessionKind.INTERVALS -> {
                val workSeconds = 240
                val restSeconds = 120
                val sets = (mainSeconds / (workSeconds + restSeconds)).coerceIn(3, 6)
                notices.add(reason(Code.INTERVALS_BY_PERCEPTION, "Fractionné vélo : $sets efforts de ${workSeconds / 60} min à intensité soutenue (la conversation devient hachée), récupération ${restSeconds / 60} min facile — borné par durées et perception, AUCUNE puissance ni vitesse inventée.",
                    Facts(sport = "bike", multisportKind = type, sets = sets, workSeconds = workSeconds, restSeconds = restSeconds)))
                intents["$id-warm-ride"] = Intent(Role.WARMUP, Effort.EASY, loadBasis = LoadBasis.NOT_APPLICABLE)
                intents["$id-fast-ride"] = Intent(Role.WORK, Effort.SUSTAINED, WorkType.PERCEIVED_INTERVALS, loadBasis = LoadBasis.NOT_APPLICABLE)
                listOf(
                    Step("$id-warm-ride", "bike_easy", Block.MAIN, 1, seconds = (5 * 60).coerceAtMost(mainSeconds / 3), rest = 0,
                        load = Load(LoadKind.BODYWEIGHT),
                        instruction = "Pédalage d'échauffement à intensité facile, réglage de selle vérifié.",
                        purpose = "Élever la température avant les efforts."),
                    Step("$id-fast-ride", "bike_easy", Block.MAIN, sets, seconds = workSeconds, rest = restSeconds,
                        load = Load(LoadKind.BODYWEIGHT),
                        instruction = "$sets × ${workSeconds / 60} min à intensité soutenue : la conversation devient hachée, sans essoufflement incontrôlable ; récupération ${restSeconds / 60} min facile. Aucune puissance cible : la perception borne l'effort.",
                        purpose = "Fractionné vélo par durées et perception — aucune valeur inventée."),
                )
            }
            else -> {
                intents["$id-ride"] = Intent(Role.WORK, Effort.EASY, WorkType.ENDURANCE, loadBasis = LoadBasis.NOT_APPLICABLE)
                listOf(
                    Step("$id-ride", "bike_easy", Block.MAIN, 1, seconds = mainSeconds, rest = 0,
                        load = Load(LoadKind.BODYWEIGHT),
                        instruction = "Pédaler à une intensité permettant la conversation ; réglage de selle vérifié. Aucune puissance cible n'est prescrite : le catalogue n'en définit pas.",
                        purpose = "Endurance vélo bornée par le niveau démontré ; intensité conversation, aucune valeur inventée."),
                )
            }
        }
        intents["$id-ankle"] = warm
        intents["$id-hip"] = mobility
        intents["$id-breathe"] = calm
        val steps = listOf(
            Step("$id-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
                instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer les appuis."),
        ) + mainSteps + listOf(
            Step("$id-hip", "hip_stretch", Block.MOBILITY, 1, seconds = 30, rest = 0, perSide = true,
                instruction = "Étirement doux des fléchisseurs de hanche, sans forcer.", purpose = "Mobilité après vélo."),
            Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
                instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la séance."),
        )
        val plan = Plan(
            id = id, name = "Vélo endurance à la demande", sport = "bike",
            steps = steps, reasons = notices.texts.distinct(),
        )
        return explained(plan, emptyList(), notices.distinct(), intents)
    }

    // — natation —

    private fun swim(input: Input, now: Long, budget: Int, activePain: List<Pain>, notices: SportReasons.Trace, effectiveEquipmentIds: Set<String>): Explained {
        val blockers = SportReasons.Trace()
        if ("pool" !in effectiveEquipmentIds)
            blockers.add(reason(Code.POOL_NOT_CONFIRMED, "La natation structurée exige un accès à un bassin confirmé (Exercices → Matériel, ou déclaré pour cette séance) et un bassin SURVEILLÉ : aucune séance n'est prescrite sans cela ; la pratique libre reste enregistrable.",
                Facts(sport = "swim", equipmentIds = listOf("pool")), Alternative(Action.CONFIRM_SUPERVISED_POOL, sport = "swim")))
        paused(input, "swim", "La natation est en pause ou indisponible dans tes préférences.")?.let(blockers::add)
        val upper = setOf("epaule", "dos")
        if (painBlocking(activePain, upper))
            blockers.add(reason(Code.PAIN_ZONE_BLOCKS_DISCIPLINE, "Une douleur active couvre les épaules ou le dos : la natation est reportée, pas contournée.",
                Facts(sport = "swim", bodyZones = upper.toList(), painIds = painIds(activePain, upper))))
        if (blockers.isNotEmpty()) return explained(null, blockers.distinct(), emptyList())

        val last = lastAdmissible(input, now, "swim")
        val demonstratedSeconds = last?.second
        val budgetMainSeconds = ((budget - 10) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null -> SWIM_PRUDENT_SECONDS.coerceAtMost(budgetMainSeconds)
            else -> (demonstratedSeconds * DEMONSTRATED_FACTOR).toLong().coerceAtMost(budgetMainSeconds.toLong()).toInt()
        }
        notices.add(if (demonstratedSeconds == null)
            reason(Code.VOLUME_PRUDENT_NO_REFERENCE, "Aucune séance de natation démontrée : durée prudente de démarrage, AUCUNE distance ni compétence aquatique supposée.",
                Facts(sport = "swim", plannedSeconds = mainSeconds.toLong(), budgetMinutes = budget))
        else
            reason(Code.VOLUME_FROM_REFERENCE, "Durée bornée par ta dernière séance démontrée (${demonstratedSeconds / 60} min × $DEMONSTRATED_FACTOR) ; aucune distance imposée.",
                Facts(sport = "swim", referenceSeconds = demonstratedSeconds, factor = DEMONSTRATED_FACTOR, plannedSeconds = mainSeconds.toLong(),
                    budgetMinutes = budget, reference = RunSessionsOnDemand.reference(last.first))))
        notices.add(reason(Code.SUPERVISED_POOL_RULE, "Piscine surveillée obligatoire (règle du pack) ; le pack ne couvre pas la natation en eau libre.",
            Facts(sport = "swim"), Alternative(Action.CONFIRM_SUPERVISED_POOL, sport = "swim")))

        val id = "on-demand-swim-$now"
        val intents = mapOf(
            "$id-shoulder" to warm,
            "$id-swim" to Intent(Role.WORK, Effort.EASY, WorkType.ENDURANCE, loadBasis = LoadBasis.NOT_APPLICABLE),
            "$id-hip" to mobility,
            "$id-breathe" to calm,
        )
        val steps = listOf(
            Step("$id-shoulder", "wall_slide", Block.WARMUP, 1, reps = 8, rest = 15,
                instruction = "Mobiliser les épaules au mur, lentement, sans forcer.", purpose = "Préparer les épaules au crawl."),
            Step("$id-swim", "swim_freestyle", Block.MAIN, 1, seconds = mainSeconds, rest = 0,
                load = Load(LoadKind.BODYWEIGHT),
                instruction = "Nager en crawl dans le couloir, à un rythme permettant de respirer confortablement ; faire des pauses aux bords au besoin. Aucune distance cible : la durée est la seule référence.",
                purpose = "Endurance en piscine surveillée, durée bornée par le démontré ; aucune distance inventée."),
            Step("$id-hip", "hip_stretch", Block.MOBILITY, 1, seconds = 30, rest = 0, perSide = true,
                instruction = "Étirement doux des fléchisseurs de hanche, sans forcer.", purpose = "Mobilité après nage."),
            Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
                instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la séance."),
        )
        val plan = Plan(
            id = id, name = "Natation à la demande", sport = "swim",
            steps = steps, reasons = notices.texts.distinct(),
        )
        return explained(plan, emptyList(), notices.distinct(), intents)
    }
}
