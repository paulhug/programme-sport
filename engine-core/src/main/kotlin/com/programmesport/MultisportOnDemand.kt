package com.programmesport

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

    data class Report(
        val plan: Plan?,
        val blockers: List<String>,
        val notices: List<String>,
    )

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
    ): Report {
        val blockers = mutableListOf<String>()
        val notices = mutableListOf<String>()
        if (input.live) blockers += "Terminez ou interrompez explicitement la séance en cours avant d'en préparer une autre."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Signal d'alerte actif : aucune proposition d'effort."
        if (blockers.isNotEmpty()) return Report(null, blockers.distinct(), emptyList())
        val type = sessionType ?: MultisportSessionKind.ENDURANCE
        // Fractionné en natation : AUCUNE référence d'allure aquatique au catalogue —
        // refus honnête avec la voie réelle, jamais des durées « d'effort » inventées
        // sans garde-fou de perception fiable dans l'eau.
        if (type == MultisportSessionKind.INTERVALS && kind == SessionKind.SWIM) {
            return Report(
                null,
                listOf(
                    "Fractionné en natation : le catalogue ne définit aucune allure ni distance de référence en piscine permettant de borner honnêtement des efforts. Endurance en piscine surveillée reste proposable ; la pratique libre reste enregistrable.",
                    "Voie réellement disponible : des fiches techniques de natation avec allures de référence (comme le Luc Léger pour la course) — aucune n'existe encore au catalogue.",
                ),
                emptyList(),
            )
        }
        return when (kind) {
            SessionKind.WALK -> walk(input, now, budget, activePain, notices, ruck = false, type)
            SessionKind.RUCK -> walk(input, now, budget, activePain, notices, ruck = true, type)
            SessionKind.BIKE -> bike(input, now, budget, activePain, notices, effectiveEquipmentIds, type)
            SessionKind.SWIM -> swim(input, now, budget, activePain, notices, effectiveEquipmentIds)
            else -> Report(null, emptyList(), emptyList()) // hyrox/climb gérés par propose
        }
    }

    // — douleurs communes —

    private fun painBlocking(activePain: List<Pain>, zones: Set<String>): Boolean =
        activePain.any { p -> "zone" in p.rules && zones.any { z -> BodyLocation.affects(p.zone, setOf(z)) } }

    // — marche / randonnée / ruck —

    private fun walk(
        input: Input,
        now: Long,
        budget: Int,
        activePain: List<Pain>,
        notices: MutableList<String>,
        ruck: Boolean,
        type: MultisportSessionKind,
    ): Report {
        val blockers = mutableListOf<String>()
        if (input.settings.availability["walk"]?.let { it != "active" } == true)
            blockers += "La marche est en pause ou indisponible dans vos préférences."
        if (painBlocking(activePain, setOf("hanche", "genou", "cheville")))
            blockers += "Une douleur active couvre les appuis (hanche, genou ou cheville) : la marche est reportée, pas contournée."
        if (ruck && painBlocking(activePain, setOf("dos", "epaule")))
            blockers += "Une douleur active couvre le dos ou les épaules : la marche avec charge est reportée — aucune variante inventée."
        if (blockers.isNotEmpty()) return Report(null, blockers.distinct(), emptyList())

        val sport = if (ruck) "ruck" else "walk"
        val demonstratedSeconds = input.activities
            .filter { it.at <= now && it.sport == sport }
            .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
            .maxByOrNull { it.first.at }?.second
        val overhead = 12
        val budgetMainSeconds = ((budget - overhead) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null ->
                (if (ruck) RUCK_PRUDENT_SECONDS else WALK_PRUDENT_SECONDS).coerceAtMost(budgetMainSeconds)
            else -> (demonstratedSeconds * DEMONSTRATED_FACTOR).toLong().coerceAtMost(budgetMainSeconds.toLong()).toInt()
        }
        notices += if (demonstratedSeconds == null)
            "Aucune sortie $sport démontrée : volume prudent de démarrage (${mainSeconds / 60} min), aucune performance supposée."
        else
            "Volume borné par votre dernier $sport démontré (${demonstratedSeconds / 60} min × $DEMONSTRATED_FACTOR), dans votre budget du jour."

        // Charge portée : DÉMONTRÉE ou INCONNUE — jamais inventée. La charge portée
        // est une donnée d'ACTIVITÉ (carriedKg, comme EnduranceProgress l'exige pour
        // la comparabilité ruck) : le step de marche reste au poids du corps, la
        // convention du lest est explicite dans l'instruction et la notice.
        var loadNote: String? = null
        if (ruck) {
            val demonstratedCarried = input.activities
                .filter { it.at <= now && it.sport == "ruck" && it.carriedKg != null && (ActiveDuration.admissibleSeconds(it) ?: 0) >= RUCK_DEMONSTRATED_MIN_SECONDS }
                .maxByOrNull { it.at }?.carriedKg
            if (demonstratedCarried != null) {
                loadNote = "Poids porté : ${demonstratedCarried} kg, repris de votre dernier ruck démontré — aucune extrapolation. Saisissez le poids réellement porté à la validation ; la comparabilité ruck exige la même charge déclarée."
                notices += "Charge portée reprise de votre dernier ruck démontré (${demonstratedCarried} kg déclarés) — aucune extrapolation ; saisie réelle exigée à la validation."
            } else {
                loadNote = "Poids porté INCONNU — aucune donnée initiale. Commencez léger (sac à dos comfortable, environ 20 % du poids du corps au maximum), ajustez dès que la posture change, et saisissez le poids réellement porté ; il ne sera jamais estimé ni remplacé par 0 kg."
                notices += "Charge portée inconnue : méthode de choix prudente donnée, saisie réelle exigée — jamais 0 kg ni une charge inventée."
            }
        }

        val id = if (ruck) "on-demand-ruck-$now" else "on-demand-walk-$now"
        val baseInstruction = buildString {
            append("Marcher à un rythme permettant la conversation ; terrain inconnu : restez sur des chemins praticables, adaptez l'allure au relief réel, aucun terrain n'est simulé.")
            if (ruck) {
                append(" ")
                append(loadNote ?: "")
                append(" Gardez le dos droit et les épaules relâchées ; arrêtez au premier signal de douleur.")
            }
        }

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
                notices += "Fractionné en marche : $sets efforts de ${workSeconds / 60} min en marche rapide (conversation hachée), récupération ${restSeconds / 60} min en marche lente — borné par durées et perception, AUCUNE vitesse de référence inventée."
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
                notices += "Randonnée vallonnée : le relief réel est inconnu — l'intensité est bornée par perception (montée : conversation difficile acceptée ; descente : prudence, appuis sûrs), aucun dénivelé n'est inventé ni requis."
                listOf(
                    Step("$id-walk", "walk", Block.MAIN, 1, seconds = mainSeconds, rest = 0, load = Load(LoadKind.BODYWEIGHT),
                        instruction = baseInstruction + " Terrain vallonné : en montée, acceptez que la conversation devienne difficile ; en descente, raccourcissez le pas et gardez des appuis sûrs. Aucun dénivelé cible : le relief réel décide.",
                        purpose = "Randonnée vallonnée bornée par le niveau démontré ; intensité par perception, aucun terrain simulé."),
                )
            }
            MultisportSessionKind.ENDURANCE -> listOf(
                Step("$id-walk", "walk", Block.MAIN, 1, seconds = mainSeconds, rest = 0, load = Load(LoadKind.BODYWEIGHT),
                    instruction = baseInstruction,
                    purpose = if (ruck) "Marche avec charge bornée par le niveau démontré ; charge démontrée ou inconnue dite, jamais inventée."
                    else "Marche d'endurance bornée par le niveau démontré et le budget."),
            )
        }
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
            reasons = notices.distinct(),
        )
        return Report(plan, emptyList(), notices.distinct())
    }

    // — vélo —

    private fun bike(input: Input, now: Long, budget: Int, activePain: List<Pain>, notices: MutableList<String>, effectiveEquipmentIds: Set<String>, type: MultisportSessionKind): Report {
        val blockers = mutableListOf<String>()
        if ("bike" !in effectiveEquipmentIds)
            blockers += "Le vélo exige un vélo stationnaire confirmé (Exercices → Matériel, ou déclaré pour cette séance) ou une pratique libre enregistrée : aucune séance structurée n'est prescrite sans matériel confirmé."
        if (input.settings.availability["bike"]?.let { it != "active" } == true)
            blockers += "Le vélo est en pause ou indisponible dans vos préférences."
        if (painBlocking(activePain, setOf("hanche", "genou", "cheville")))
            blockers += "Une douleur active couvre les appuis : le vélo est reporté, pas contourné."
        if (blockers.isNotEmpty()) return Report(null, blockers.distinct(), emptyList())

        val demonstratedSeconds = input.activities
            .filter { it.at <= now && it.sport == "bike" }
            .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
            .maxByOrNull { it.first.at }?.second
        val budgetMainSeconds = ((budget - 12) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null -> BIKE_PRUDENT_SECONDS.coerceAtMost(budgetMainSeconds)
            else -> (demonstratedSeconds * DEMONSTRATED_FACTOR).toLong().coerceAtMost(budgetMainSeconds.toLong()).toInt()
        }
        notices += if (demonstratedSeconds == null)
            "Aucune sortie vélo démontrée : volume prudent de démarrage, aucune puissance ni vitesse supposée."
        else
            "Volume borné par votre dernière sortie vélo démontrée (${demonstratedSeconds / 60} min × $DEMONSTRATED_FACTOR)."
        // Travail ciblé : le catalogue n'a AUCUNE zone de puissance vélo — dit honnêtement.
        notices += if (type == MultisportSessionKind.INTERVALS)
            "Fractionné borné par les durées et la perception : aucune zone de puissance vélo ni vitesse cible n'est inventée."
        else "Endurance à intensité conversation uniquement : le catalogue ne définit aucune zone de puissance vélo, aucun travail ciblé n'est inventé ; une séance libre reste enregistrable à toute intensité réelle."

        val id = "on-demand-bike-$now"
        // Contenu RÉELLEMENT distinct par type : INTERVALS = efforts bornés par
        // DURÉES et perception (aucune puissance/watts inventés — le catalogue n'a
        // pas de zones vélo), ENDURANCE = cp49 exact.
        val mainSteps: List<Step> = when (type) {
            MultisportSessionKind.INTERVALS -> {
                val workSeconds = 240
                val restSeconds = 120
                val sets = (mainSeconds / (workSeconds + restSeconds)).coerceIn(3, 6)
                notices += "Fractionné vélo : $sets efforts de ${workSeconds / 60} min à intensité soutenue (la conversation devient hachée), récupération ${restSeconds / 60} min facile — borné par durées et perception, AUCUNE puissance ni vitesse inventée."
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
            else -> listOf(
                Step("$id-ride", "bike_easy", Block.MAIN, 1, seconds = mainSeconds, rest = 0,
                    load = Load(LoadKind.BODYWEIGHT),
                    instruction = "Pédaler à une intensité permettant la conversation ; réglage de selle vérifié. Aucune puissance cible n'est prescrite : le catalogue n'en définit pas.",
                    purpose = "Endurance vélo bornée par le niveau démontré ; intensité conversation, aucune valeur inventée."),
            )
        }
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
            steps = steps, reasons = notices.distinct(),
        )
        return Report(plan, emptyList(), notices.distinct())
    }

    // — natation —

    private fun swim(input: Input, now: Long, budget: Int, activePain: List<Pain>, notices: MutableList<String>, effectiveEquipmentIds: Set<String>): Report {
        val blockers = mutableListOf<String>()
        if ("pool" !in effectiveEquipmentIds)
            blockers += "La natation structurée exige un accès à un bassin confirmé (Exercices → Matériel, ou déclaré pour cette séance) et un bassin SURVEILLÉ : aucune séance n'est prescrite sans cela ; la pratique libre reste enregistrable."
        if (input.settings.availability["swim"]?.let { it != "active" } == true)
            blockers += "La natation est en pause ou indisponible dans vos préférences."
        if (painBlocking(activePain, setOf("epaule", "dos")))
            blockers += "Une douleur active couvre les épaules ou le dos : la natation est reportée, pas contournée."
        if (blockers.isNotEmpty()) return Report(null, blockers.distinct(), emptyList())

        val demonstratedSeconds = input.activities
            .filter { it.at <= now && it.sport == "swim" }
            .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
            .maxByOrNull { it.first.at }?.second
        val budgetMainSeconds = ((budget - 10) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null -> SWIM_PRUDENT_SECONDS.coerceAtMost(budgetMainSeconds)
            else -> (demonstratedSeconds * DEMONSTRATED_FACTOR).toLong().coerceAtMost(budgetMainSeconds.toLong()).toInt()
        }
        notices += if (demonstratedSeconds == null)
            "Aucune séance de natation démontrée : durée prudente de démarrage, AUCUNE distance ni compétence aquatique supposée."
        else
            "Durée bornée par votre dernière séance démontrée (${demonstratedSeconds / 60} min × $DEMONSTRATED_FACTOR) ; aucune distance imposée."
        notices += "Piscine surveillée obligatoire (règle du pack) ; le pack ne couvre pas la natation en eau libre."

        val id = "on-demand-swim-$now"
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
            steps = steps, reasons = notices.distinct(),
        )
        return Report(plan, emptyList(), notices.distinct())
    }
}
