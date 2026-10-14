package com.programmesport

import java.util.Locale

/**
 * Séance alternative à la demande (P0 Experience 2027).
 *
 * L'utilisateur exprime spontanément ce qu'il veut faire aujourd'hui — type de séance,
 * durée disponible, matériel, intention de ne PAS pratiquer une discipline. Le moteur
 * retourne une séance complète et cohérente, ou une impossibilité justifiée. Jamais une
 * chaîne de questions quand la demande est déjà suffisamment précise.
 *
 * Lois métier, calquées sur celles du Coach et non négociables ici :
 * - pure fonction : rien n'est écrit dans le journal, les préférences ou les objectifs ;
 *   rien n'est marqué manqué, rattrapé ou réalisé ;
 * - une séance proposée est une PROPOSITION ; l'accepter produit un point de départ de
 *   séance (contrat Work), jamais une activité réalisée ;
 * - refuser ne modifie rien du tout ;
 * - la sécurité existante (Validator, douleurs actives, charge anatomique, périodisation,
 *   récupération, matos confirmé) est appliquée à l'identique : aucun contournement ;
 * - aucune charge n'est inventée : une charge n'est proposée que si une exposition
 *   réalisée comparable la fonde ; sinon « poids du corps » ou méthode de choix explicite ;
 * - une demande ponctuelle ne change JAMAIS la priorité sportive de fond : aucun
 *   objectif n'est modifié, la trajectoire Coach reste la référence du lendemain.
 */
data class SessionOnDemandRequest(
    /** Ce que l'utilisateur veut faire : STRENGTH, RUN, MOBILITY, CALISTHENICS. */
    val kind: SessionKind,
    /** Budget disponible en minutes, 10..180 ; null = budget indicatif des réglages. */
    val minutes: Int? = null,
    /** Filtre explicite « sans matériel » demandé par l'utilisateur. */
    val bodyweightOnly: Boolean = false,
    /** Disciplines que l'utilisateur refuse explicitement de pratiquer aujourd'hui. */
    val excludedSports: Set<String> = emptySet(),
    val at: Long,
) {
    fun valid(): Boolean =
        (minutes == null || minutes in 10..180) && kind.sport !in excludedSports
}

enum class SessionKind(val sport: String, val label: String) {
    STRENGTH("strength", "Musculation"),
    RUN("run", "Course"),
    MOBILITY("mobility", "Mobilité"),
    CALISTHENICS("strength", "Calisthenics"),
}

enum class SessionProposalState { PROPOSED, ACCEPTED, REFUSED }

data class SessionOnDemandPlan(
    /** Séance complète, déjà validée : aucune étape de re-calcul côté Work. */
    val plan: Plan,
    /** Durée estimée par le moteur, incluant transitions et retours au calme. */
    val estimatedMinutes: Int,
    /** Ce qui a été adapté pour tenir le budget, dit honnêtement. */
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

    /** Contrat minimal du bouton « Changer ma séance » : entrée courte, sortie exploitable immédiatement. */
    fun propose(
        pack: Pack,
        input: Input,
        now: Long,
        request: SessionOnDemandRequest,
    ): SessionOnDemandProposal {
        val blockers = mutableListOf<String>()
        val notices = mutableListOf<String>()
        if (!request.valid()) {
            blockers += if (request.kind.sport in request.excludedSports)
                "La demande exclut explicitement ${request.kind.label.lowercase(Locale.ROOT)} aujourd'hui : aucune séance de cette discipline n'est produite."
            else "Durée demandée invalide : le budget doit rester entre 10 et 180 minutes."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }
        if (input.live || input.declined) {
            blockers += "Une séance est en direct ou refusée dans ce contexte : la demande à la demande est suspendue pour ne pas écrire deux fois le même jour."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }
        val activePain = input.pain.filter {
            it.status != "resolved" && (it.until == null || it.until!! > now)
        }
        if (activePain.any { it.redFlag }) {
            blockers += "Douleur signalée avec signe d'alerte : aucune séance d'entraînement n'est proposée. Consultez un professionnel de santé ; cette restriction ne se contourne pas."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }
        val settingsBudget = input.settings.coachMaxMinutes
        val budget = request.minutes ?: settingsBudget ?: when (request.kind) {
            SessionKind.MOBILITY -> 20
            else -> 45
        }
        if (settingsBudget != null && request.minutes != null && request.minutes > settingsBudget) {
            notices += "Budget demandé (${request.minutes} min) supérieur au budget indicatif des réglages (${settingsBudget} min) : la séance reste fondée sur la demande du jour."
        }
        if (request.minutes == null && settingsBudget != null)
            notices += "Aucune durée demandée : le budget indicatif des réglages (${settingsBudget} min) est utilisé."

        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val goals = Coach.focusedGoals(input)
        val rec = engine.recommend(input)
        val anatomy = AnatomicalLoad.review(pack, input, now)
        val periodizationByGoal = goals.associateBy { it.id }.mapValues { CoachPeriodization.review(it.value, now) }
        val recoveryByGoal = goals.associateBy { it.id }.mapValues { CoachRecovery.review(pack, input, it.value, now) }

        val base: Plan? = when (request.kind) {
            SessionKind.STRENGTH, SessionKind.CALISTHENICS -> strengthTemplate(pack)
            SessionKind.RUN -> runTemplate(input, budget)
            SessionKind.MOBILITY -> pack.templates.firstOrNull { it.id == "mobility" }
        }
        if (base == null) {
            blockers += "Aucun template de référence ne permet de construire cette séance dans le pack actuel. La demande est conservée telle quelle ; rien n'est inventé."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }

        // Exclusions disciplinaires : on n'insère jamais une discipline exclue pour « compléter ».
        if (request.excludedSports.isNotEmpty())
            notices += "Discipline(s) explicitement écartée(s) aujourd'hui : ${request.excludedSports.joinToString()}. Aucun contenu de ces disciplines n'est ajouté, même pour compléter la séance."

        val contextual = substitutePainfulMains(pack, base, activePain, input.equipment, now, notices)
        val equipmentFiltered = filterEquipment(pack, contextual, input, request, notices)

        val capped = fitBudget(pack, equipmentFiltered, budget, notices)
        if (capped.steps.none { it.block == Block.MAIN }) {
            blockers += "Aucun exercice principal ne survit aux restrictions du jour (matériel, douleurs). Aucune séance « de remplacement » n'est inventée : précisez le matériel disponible ou demandez une mobilité."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }
        if (Coach.estimateMinutes(capped) > budget) {
            blockers += "Budget de $budget minutes insuffisant : même à dose minimale la séance complète (échauffement, travail, retour au calme) dépasserait ce budget. Une séance tronquée ne serait pas honnête ; demandez au moins ${Coach.estimateMinutes(capped)} minutes ou une mobilité courte."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }

        val candidate = capped.copy(
            id = "on-demand-${request.kind.name.lowercase()}-$now",
            reasons = emptyList(),
        )

        // Charges : fondées sur les faits, sinon méthode explicite — jamais une devinette.
        val loaded = applyKnownLoads(pack, input, candidate, now, notices)

        // Sécurité Coach appliquée à l'identique — aucun contournement de la demande.
        val validator = Validator(pack)
        val errors = loaded.steps.flatMap { engine.stepSafetyErrors(it, input, loaded.calibration, rec.qualities) } +
            validator.errors(loaded, input.equipment)
        if (errors.isNotEmpty()) {
            blockers += errors.distinct().map { "Sécurité : $it" }
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }
        if (request.kind.sport != "mobility" && AnatomicalLoad.hardOverlap(pack, loaded, anatomy).isNotEmpty()) {
            val zones = AnatomicalLoad.hardOverlap(pack, loaded, anatomy)
            blockers += "Charge anatomique récente élevée sur ${zones.joinToString { BodyLocation.zones[it] ?: it }} : le travail difficile demandé recouvre ces zones aujourd'hui. Une mobilité légère reste possible sur demande."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }
        if (loaded.steps.any { it.hard }) {
            val blocking = goals.filter { g ->
                (CoachPeriodization.blocksDirectHardWork(periodizationByGoal.getValue(g.id)) ||
                    recoveryByGoal.getValue(g.id).blocksHardWork) && Coach.serves(pack, loaded, g)
            }
            if (blocking.isNotEmpty()) {
                blockers += blocking.map { g ->
                    "Objectif ${g.name} : ${recoveryByGoal.getValue(g.id).stage} — le travail difficile ou spécifique est suspendu jusqu'à une exposition réelle compatible. Cette demande ne le contourne pas."
                }
                return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
            }
        }
        if (request.bodyweightOnly && loaded.steps.any { s ->
                s.load.kind != LoadKind.BODYWEIGHT ||
                    pack.exercises.find { it.id == s.exercise }?.equipment.orEmpty().isNotEmpty()
            }
        ) {
            blockers += "Contexte sans matériel : les exercices de cette séance nécessitent un équipement non disponible. Aucune variante « équivalente » n'est inventée à la place."
            return SessionOnDemandProposal(request, null, blockers.distinct(), notices)
        }

        val estimated = Coach.estimateMinutes(loaded)
        if (estimated > budget) {
            notices += "Durée estimée $estimated min : dépassement honnête du budget, à arbitrer par le sportif ; aucun bloc n'est supprimé pour rentrer."
        }

        val served = goals.filter { Coach.serves(pack, loaded, it) }
        recoveryByGoal.values.filter { it.blocksHardWork }.forEach {
            notices += "Objectif ${it.goal.name} · ${it.stage} : le travail difficile ou spécifique reste suspendu ; la séance demandée reste d'intensité modérée et ne contourne rien."
        }
        val reasons = buildList {
            add("Séance construite sur votre demande du jour : ${request.kind.label}" + (request.minutes?.let { ", $it minutes disponibles" } ?: "") + ".")
            addAll(notices)
            add("Le programme de fond et vos objectifs restent inchangés : cette proposition n'est ni une activité réalisée, ni un changement de priorité sportive.")
            add("La séance initialement prévue n'est ni enregistrée comme réalisée, ni marquée manquée : rien à rattraper.")
            served.forEach { g ->
                add("Entretien compatible avec l'objectif ${g.name} : aucune priorité modifiée pour autant.")
            }
            if (loaded.calibration) add("Repères à construire : cette proposition ne prouve aucune capacité actuelle.")
        }

        return SessionOnDemandProposal(
            request,
            SessionOnDemandPlan(loaded, estimated, notices.distinct(), served, reasons.distinct()),
            emptyList(),
            notices.distinct(),
        )
    }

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

    // — construction —

    /** Course à la demande : allure facile des réglages (ou prudente par défaut), volume borné par le budget, jamais dépassé pour « rentabiliser ».
     * Aucune allure spécifique n'est extrapolée : sans repère d'allure, la plage par défaut est dite comme telle. */
    internal fun runTemplate(input: Input, budget: Int): Plan {
        val easy = input.settings.easyPace ?: 480
        val default = input.settings.easyPace == null
        val core = listOf(
            Step("on-demand-run-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0, instruction = "Marcher progressivement, sans charge ajoutée.", purpose = "Élever progressivement l’activité."),
            Step("on-demand-run-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true, instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer chevilles et appuis."),
            Step("on-demand-run-jog", "run", Block.WARMUP, 1, seconds = 300, rest = 0, paceLow = easy + 45, paceHigh = easy + 65, instruction = "Trottiner en gardant une conversation facile.", purpose = "Préparer la course sans fatigue recherchée."),
        )
        val mainSeconds = ((budget - 18) * 60).coerceAtLeast(300)
        val main = listOf(
            Step("on-demand-run-main", "run", Block.MAIN, 1, seconds = mainSeconds, rest = 0, paceLow = easy, paceHigh = easy + 20, instruction = "Rester à l’allure facile ; ralentir si la conversation devient difficile.", purpose = "Volume courant à allure confortable, fondé sur votre budget du jour."),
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

    internal fun strengthTemplate(pack: Pack): Plan? {
        val foundation = pack.templates.firstOrNull { it.id == "foundation" } ?: return null
        val push = pack.templates.firstOrNull { it.id == "push" }
        val pull = pack.templates.firstOrNull { it.id == "pull" }
        val legs = pack.templates.firstOrNull { it.id == "legs" }
        val warmup = foundation.steps.filter { it.block == Block.WARMUP }
        val core = (push ?: foundation).steps.filter { it.block == Block.CORE }
        val cooldown = foundation.steps.filter { it.block == Block.COOLDOWN }
        val mains = listOfNotNull(
            push?.steps?.firstOrNull { it.block == Block.MAIN },
            legs?.steps?.firstOrNull { it.block == Block.MAIN && it.exercise == "squat" },
            pull?.steps?.firstOrNull { it.block == Block.MAIN },
            legs?.steps?.firstOrNull { it.block == Block.MAIN && it.exercise == "bridge" },
        )
        val mobility = foundation.steps.filter { it.block == Block.MOBILITY }
        return Plan(
            id = "on-demand-full-body",
            name = "Full Body à la demande",
            sport = "strength",
            steps = warmup + mains + core + mobility + cooldown,
        )
    }

    /** Substitution douloureuse : remplaçant direct réel ou suppression dite, jamais une variante inventée.
     * Porte sur les blocs de travail (MAIN, CORE, MOBILITY) ; échauffement et retour au calme
     * restent sous couvert de la vérification de sécurité — un conflit y est un refus honnête. */
    internal fun substitutePainfulMains(
        pack: Pack,
        base: Plan,
        activePain: List<Pain>,
        equipment: List<Equipment>,
        now: Long,
        notices: MutableList<String>,
    ): Plan {
        var steps = base.steps
        base.steps.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }.forEach { step ->
            val sub = PlateauResponse.substitution(pack, step, activePain, equipment, now)
            val exercise = pack.exercises.firstOrNull { it.id == step.exercise }
            val painful = activePain.any { p ->
                ("zone" in p.rules && exercise != null && BodyLocation.affects(p.zone, exercise.zones)) || p.redFlag
            }
            when {
                painful && sub != null && sub.loadComparable -> {
                    val replacement = pack.exercises.firstOrNull { it.id == sub.toExercise } ?: return@forEach
                    steps = steps.map { if (it.id == step.id) step.copy(exercise = replacement.id, instruction = replacement.fr + " — " + step.instruction) else it }
                    notices += sub.reason
                }
                painful && sub != null -> {
                    steps = steps.filterNot { it.id == step.id }
                    notices += "${step.exercise} : douleur active sur ${sub.painZones.sorted().joinToString()}. Le remplaçant direct (${sub.toExercise}) exige une charge à reconstruire : l'exercice est retiré plutôt que remplacé par une variante dont la charge serait inventée."
                }
                painful -> {
                    steps = steps.filterNot { it.id == step.id }
                    notices += "${step.exercise} : une douleur active couvre une zone de cet exercice et aucun remplaçant direct sûr n'est établi dans le catalogue. L'exercice est retiré — aucune variante inventée."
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
    ): Plan {
        val available = input.equipment.filter { it.confirmed }
        var steps = base.steps
        base.steps.filter { it.block == Block.MAIN }.forEach { step ->
            val required = pack.exercises.find { it.id == step.exercise }?.equipment.orEmpty()
            val missing = required.filter { id -> available.none { it.id == id } }
            val violatesBodyweightOnly = request.bodyweightOnly && required.isNotEmpty()
            if (missing.isEmpty() && !violatesBodyweightOnly) return@forEach
            steps = steps.filterNot { it.id == step.id }
            notices += when {
                missing.isNotEmpty() -> "${step.exercise} : matériel non confirmé (${missing.joinToString()}). Exercice retiré ; aucune variante « équivalente » ni charge de substitution inventée."
                else -> "${step.exercise} : demande sans matériel du jour. Exercice retiré ; aucune variante inventée."
            }
        }
        return base.copy(steps = steps)
    }

    /** Ajustement au budget : réduction du nombre de séries, jamais la suppression d'un bloc obligatoire. */
    internal fun fitBudget(pack: Pack, base: Plan, budget: Int, notices: MutableList<String>): Plan {
        var plan = base
        var guard = 0
        while (Coach.estimateMinutes(plan) > budget && guard < 16) {
            val mains = plan.steps.filter { it.block == Block.MAIN }.sortedByDescending { it.sets }
            val target = mains.firstOrNull() ?: break
            if (target.sets <= 1) break
            plan = plan.copy(steps = plan.steps.map {
                if (it.id == target.id) it.copy(sets = it.sets - 1) else it
            })
            guard++
        }
        if (guard > 0)
            notices += "Budget de $budget min : nombre de séries réduit pour tenir la durée demandée, sans supprimer échauffement, tronc, mobilité ni retour au calme."
        return plan
    }

    /** Aucune charge n'est présumée : une charge n'est proposée que fondée sur une exposition
     * réalisée comparable ; sans donnée, « poids du corps » + méthode de choix explicite.
     * L'exposition fondatrice est DITE dans l'instruction (date, charge, répétitions) :
     * le sportif voit d'où vient le nombre, il n'est pas déguisé en prédiction. */
    internal fun applyKnownLoads(
        pack: Pack,
        input: Input,
        candidate: Plan,
        now: Long,
        notices: MutableList<String>,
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
            val historical = exposures
                .filter { e -> step.reps != null && e.sets.all { it.reps != null && it.reps!! >= step.reps!! } }
                .maxByOrNull { it.at }
            if (historical == null) {
                notices += "${step.exercise} : aucune exposition réalisée comparable — « poids du corps » et méthode de choix explicite (RIR ${step.rir ?: 3}) ; aucune performance supposée."
                return@map step.copy(
                    load = Load(LoadKind.BODYWEIGHT),
                    instruction = step.instruction + " Charge : poids du corps. Aucune charge n'est présumée faute d'exposition réalisée comparable — choisissez la première charge qui laisse au moins ${step.rir ?: 3} répétition(s) en réserve sur toutes les séries, ou revenez au poids du corps dès que la technique change.",
                )
            }
            val load = historical.key.load
            notices += "${step.exercise} : charge reprise de votre dernière exposition réalisée comparable (${load.label()}${step.reps?.let { r -> " pour $r répétitions et plus" } ?: ""}). Ajustez à la baisse dès que la marge disparaît."
            step.copy(
                load = load,
                instruction = step.instruction + " Charge : ${load.label()}, reprise de votre dernière exposition réalisée comparable — aucune extrapolation.",
            )
        }
        return candidate.copy(steps = steps)
    }
}
