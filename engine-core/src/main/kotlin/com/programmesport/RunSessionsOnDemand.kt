package com.programmesport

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
    ): Report {
        val blockers = mutableListOf<String>()
        val notices = mutableListOf<String>()
        if (input.live) blockers += "Terminez ou interrompez explicitement la séance en cours avant d'en préparer une autre."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Un signal d'alerte actif interdit toute proposition d'effort."
        if (activePain.any { "no_run" in it.rules || "no_impact" in it.rules })
            blockers += "Une restriction active concerne la course ou les impacts : aucune séance de course n'est proposée."
        if (input.settings.availability["run"]?.let { it != "active" } == true)
            blockers += "La course est en pause ou indisponible dans vos préférences."
        if (blockers.isNotEmpty()) return Report(null, blockers.distinct(), emptyList())

        val easy = input.settings.easyPace
        val easyDefault = easy == null
        val easyPace = easy ?: 480

        // Référence VMA : uniquement pour les types VMA-dépendants. Jamais inventée :
        // Luc Léger en km/h converti en m/s ; conversion Cooper non qualifiée, sinon refus.
        val vmaDependent = kind in setOf(Kind.TEMPO, Kind.THRESHOLD, Kind.SHORT_INTERVALS, Kind.LONG_INTERVALS, Kind.VMA)
        var vmaRef: RunTrainingZones.VmaReference? = null
        if (vmaDependent) {
            val (ref, reason) = RunTrainingZones.applicable(pack, tests, now)
            vmaRef = ref
            if (ref == null) {
                blockers += reason ?: "Aucune référence de vitesse maximale valide : aucune allure spécifique ne peut être prescrite sans invention."
                blockers += "Voie réellement disponible : passez un test Luc Léger complet depuis la section Tests ; la conversion Cooper en zones n’est pas qualifiée — c'est la seule façon d'obtenir des allures tempo/seuil/VMA chiffrées et comparables."
                return Report(null, blockers.distinct(), emptyList())
            }
            notices += if (ref.estimated)
                "VMA estimée depuis le test Cooper (${ref.basis}) ; zones indicatives, à confirmer par un Luc Léger complet."
            else
                "Zones issues du test Luc Léger (${ref.basis})."
        }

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
            Kind.EASY -> easyMain(budgetMinutes, input, now, easyPace, notices)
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
                val w = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.SEUIL)!!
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
            Kind.LONG_RUN -> longRunMain(budgetMinutes, input, now, vmaRef, easyPace, blockers, notices)
                ?: return Report(null, blockers.distinct(), notices)
        }

        val plan = Plan(
            id = id,
            name = "${kind.label} à la demande",
            sport = "run",
            steps = listOf(walk, ankle, jog, main, cool, breathe),
            reasons = notices.distinct(),
        )
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val errors = buildList {
            plan.steps.forEach { s -> addAll(engine.stepSafetyErrors(s, input, false)) }
            addAll(Validator(pack).errors(plan, input.equipment))
        }
        if (errors.isNotEmpty())
            return Report(null, errors.map { "Séance ${kind.label} invalide : $it" }, notices)
        if (easyDefault)
            notices += "Aucune allure facile enregistrée : plage prudente par défaut pour l'échauffement et le retour au calme, dite comme telle ; aucune performance supposée."
        return Report(plan, emptyList(), notices.distinct())
    }

    // — course facile : comportement cp46 exact (volume prudent/démontré) —

    private fun easyMain(budget: Int, input: Input, now: Long, easyPace: Int, notices: MutableList<String>): Step {
        val demonstratedSeconds = input.activities
            .filter { it.at <= now && it.sport == "run" }
            .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.let { a to it } }
            .maxByOrNull { it.first.at }?.second
        val requestedSeconds = ((budget - 18) * 60).coerceAtLeast(300)
        val mainSeconds = when {
            demonstratedSeconds == null -> 1800.coerceAtMost(requestedSeconds)
            else -> (demonstratedSeconds * 1.25).toLong().coerceAtMost(requestedSeconds.toLong()).toInt()
        }
        return Step(
            "on-demand-run-main", "run", Block.MAIN, 1, seconds = mainSeconds, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = easyPace, paceHigh = easyPace + 20,
            instruction = "Rester à l’allure facile ; ralentir si la conversation devient difficile.",
            purpose = "Volume courant à allure confortable, fondé sur votre budget du jour.",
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
        vmaRef: RunTrainingZones.VmaReference?,
        easyPace: Int,
        blockers: MutableList<String>,
        notices: MutableList<String>,
    ): Step? {
        // A total activity duration can contain rests or intervals. It does not
        // demonstrate one continuous run. Only a confirmed, recent main running
        // effort is applicable; never add separate repetitions into a longer run.
        val demonstratedSeconds = input.activities
            .filter { ActivityFacts.isCompleted(it) && ActivityFacts.isTrainingInput(it) && it.conflicts.isEmpty() &&
                it.effortContinuity !in setOf(EffortContinuity.PAUSES_DECLARED, EffortContinuity.DATA_GAPS) && it.sport == "run" && it.context == "normal" &&
                it.at in (now - 28 * DAY)..now && it.reviewState == ReviewState.VERIFIED }
            .sortedByDescending { it.at }
            .firstNotNullOfOrNull { activity ->
                if (ActiveDuration.demonstratesContinuousRun(activity)) ActiveDuration.admissibleSeconds(activity)
                else activity.sets.filter { effort ->
                effort.exercise == "run" && effort.block == Block.MAIN && effort.context == "normal" &&
                    effort.at in (now - 28 * DAY)..now && effort.techniqueOk == true && (effort.seconds ?: 0) > 0
            }.maxOfOrNull { it.seconds!!.toLong() } }
        if (demonstratedSeconds == null || demonstratedSeconds < LONG_RUN_MIN_DEMONSTRATED_SECONDS) {
            blockers += if (demonstratedSeconds == null)
                "Sortie longue : aucun effort continu récent de course confirmé dans votre historique (la durée totale d’une activité ne suffit pas). Une sortie longue se construit — commencez par une course facile d'environ 40 minutes, puis allongez progressivement ; aucune longue distance n'est inventée."
            else
                "Sortie longue : votre dernière sortie continue démontrée est de ${demonstratedSeconds / 60} min. Une sortie longue demande une base d'endurance d'au moins ${LONG_RUN_MIN_DEMONSTRATED_SECONDS / 60} min déjà réalisées ; allongez d'abord la course facile — aucune longue distance n'est inventée."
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
        notices += "Sortie longue bornée par votre niveau démontré : dernière sortie continue ${demonstratedSeconds / 60} min × $LONG_RUN_DEMONSTRATED_FACTOR → plafond ${capped / 60} min, dans votre budget ($budget min)."
        notices += "Endurance fondamentale à l'allure facile déclarée, conversation possible ; aucune VMA n'est déduite d'une sortie longue."
        return Step(
            "on-demand-run-longrun-main", "run", Block.MAIN, 1, seconds = mainSeconds, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = paceLow, paceHigh = paceHigh,
            instruction = "Sortie longue en endurance fondamentale (${RunningGoals.paceLabel(paceLow.toDouble())} à ${RunningGoals.paceLabel(paceHigh.toDouble())}/km) ; conversation possible ; ni accélération finale ni distance imposée.",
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
