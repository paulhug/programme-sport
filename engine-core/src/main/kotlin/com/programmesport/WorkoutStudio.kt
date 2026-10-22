package com.programmesport

import java.time.Clock

object WorkoutStudio {
    const val DRAFT = "workout_draft"
    const val TEMPLATE = "workout_template"
    const val CURRENT = "current"
    const val GUIDED_ANCHOR = "studio-guided-part"

    data class Confirmation(val supervisedPool: Boolean = false, val indoorBike: Boolean = false,
        val autonomousSwimmer: Boolean = false, val nonContactCombat: Boolean = false)

    fun anchor(part: WorkoutGuidedPart) = Step(part.stepId, GUIDED_ANCHOR, Block.MAIN, 1,
        seconds = part.minutes * 60, rest = 0, instruction = "Préparer ${part.sport.label} avec le moteur actuel.",
        purpose = "Demande personnelle ; aucune prescription ni réalisation avant préparation.")

    private fun guidedValid(steps: List<Step>, parts: List<WorkoutGuidedPart>, blocks: List<WorkoutBlock>): Boolean =
        parts.size <= 12 && parts.map { it.stepId }.distinct().size == parts.size &&
            parts.sumOf { it.minutes.toLong() } <= 180 &&
            parts.all { p -> p.minutes in 10..180 &&
                p.runKind in RunSessionsOnDemand.Kind.entries.map { it.name } &&
                p.swimFocus in SwimSchool.focuses && (p.poolLengthM?.let { it.isFinite() && it in 5.0..100.0 } != false) &&
                steps.singleOrNull { it.id == p.stepId } == anchor(p) &&
                blocks.none { p.stepId in it.steps } } &&
            steps.filter { it.exercise == GUIDED_ANCHOR }.map { it.id }.toSet() == parts.map { it.stepId }.toSet()

    // The pack classifies swimming and cycling as "cardio", not as separate exercise types.
    // Keep their per-session guided confirmations outside this first editor tranche.
    fun editable(e: Exercise) = e.type !in setOf("run", "walk", "recovery", "swim", "bike") &&
        e.id !in setOf("swim_freestyle", "bike_easy") && "pool" !in e.equipment

    private fun stepsValid(steps: List<Step>): Boolean =
        steps.size <= 100 && steps.map { it.id }.distinct().size == steps.size &&
            steps.all { s ->
                s.id.length in 1..200 && s.exercise.length in 1..200 &&
                    s.sets in 1..20 && s.rest in 0..86400 && s.load.valid() &&
                    s.instruction.length in 1..8000 && s.purpose.length in 1..2000 &&
                    (s.tempo?.length ?: 0) <= 200 && (s.rir == null || s.rir in 0..10) &&
                    listOfNotNull(s.reps?.toDouble(), s.seconds?.toDouble(), s.distanceM)
                        .let { it.isNotEmpty() && it.all { dose -> dose.isFinite() && dose > 0 } } &&
                    s.dependsOn.isEmpty() && s.prepares == null && AdjustmentValidation.valid(s)
            }

    fun valid(t: WorkoutTemplate) = t.version == 1 && t.id.length in 1..200 &&
        t.name.isNotBlank() && t.name.length <= 120 && t.steps.isNotEmpty() && stepsValid(t.steps) &&
        blocksValid(t.steps, t.blocks) && guidedValid(t.steps, t.guided, t.blocks)

    fun valid(d: WorkoutDraft) = d.version == 1 &&
        (d.templateId?.length ?: 0) <= 200 && (d.templateRevision?.length ?: 0) <= 200 &&
        d.name.length <= 120 && d.search.length <= 200 &&
        listOf(d.selected, d.sets, d.reps, d.seconds, d.rest, d.rir, d.tempo, d.loadId, d.kg).all { it.length <= 200 } &&
        (d.editing == null || d.steps.any { it.id == d.editing }) && stepsValid(d.steps) &&
        blocksValid(d.steps, d.blocks) && guidedValid(d.steps, d.guided, d.blocks) &&
        d.guidedMinutes.length <= 200 && d.guidedRunKind.length <= 200 && d.swimFocus in SwimSchool.focuses && d.poolLength.length <= 200 &&
        (d.guidedEditing == null || d.guided.any { it.stepId == d.guidedEditing })

    fun blocksValid(steps: List<Step>, blocks: List<WorkoutBlock>): Boolean {
        if (blocks.size > 100 || blocks.map { it.id }.distinct().size != blocks.size) return false
        val ids = steps.map { it.id }
        val members = blocks.flatMap { it.steps }
        if (members.distinct().size != members.size) return false
        return blocks.all { b ->
            val positions = b.steps.map(ids::indexOf)
            val selected = steps.filter { it.id in b.steps }
            b.id.length in 1..200 && b.name.isNotBlank() && b.name.length <= 80 &&
                b.betweenSeconds in 0..3600 && b.afterSeconds in 0..3600 &&
                b.steps.size in 1..100 && positions.all { it >= 0 } &&
                positions == (positions.first() until positions.first() + positions.size).toList() &&
                (b.mode != WorkoutBlockMode.SUPERSET ||
                    (selected.size in 2..6 && selected.map { it.sets }.distinct().size == 1 &&
                        selected.map { it.block }.distinct().size == 1))
        } && expandedSize(steps, blocks) <= 190 // room for canonical warm-up/cooldown, live editing bound is 200
    }

    private fun expandedSize(steps: List<Step>, blocks: List<WorkoutBlock>): Int =
        steps.sumOf { s -> if (blocks.any { it.mode == WorkoutBlockMode.SUPERSET && s.id in it.steps }) s.sets else 1 }

    fun expand(steps: List<Step>, blocks: List<WorkoutBlock>, names: (String) -> String = { it }): List<Step> {
        require(blocksValid(steps, blocks)) { "Vérifiez l’ordre des blocs, les séries identiques du superset et la limite de 190 étapes." }
        val byId = steps.associateBy { it.id }
        return steps.flatMap { step ->
            val block = blocks.firstOrNull { step.id in it.steps }
            when {
                block == null || block.mode == WorkoutBlockMode.SEQUENTIAL -> listOf(step)
                step.id != block.steps.first() -> emptyList()
                else -> (1..step.sets).flatMap { round ->
                    block.steps.mapIndexed { index, id ->
                        val member = byId.getValue(id)
                        member.copy(
                            id = java.util.UUID.nameUUIDFromBytes("${block.id}:$id:$round".toByteArray(Charsets.UTF_8)).toString(),
                            sets = 1,
                            rest = if (index == block.steps.lastIndex) block.afterSeconds else block.betweenSeconds,
                            instruction = "${block.name} · passage $round sur ${step.sets}. ${member.instruction}",
                            presentation = StepPresentation(member.exercise, member.block, "${names(member.exercise)} · ${block.name} · passage $round sur ${step.sets}"),
                        )
                    }
                }
            }
        }
    }

    /** Moving one member moves its whole block; never silently breaks an interleaving. */
    fun move(steps: List<Step>, blocks: List<WorkoutBlock>, id: String, direction: Int): List<Step> {
        require(direction == -1 || direction == 1)
        val units = steps.filter { s -> blocks.none { s.id in it.steps.drop(1) } }.map { s ->
            blocks.firstOrNull { s.id == it.steps.first() }?.steps ?: listOf(s.id)
        }.toMutableList()
        val from = units.indexOfFirst { id in it }
        val to = from + direction
        if (from < 0 || to !in units.indices) return steps
        val old = units[from]; units[from] = units[to]; units[to] = old
        val byId = steps.associateBy { it.id }
        return units.flatten().map(byId::getValue)
    }

    fun withoutStep(blocks: List<WorkoutBlock>, id: String): List<WorkoutBlock> =
        blocks.map { it.copy(steps = it.steps - id) }.filter {
            it.steps.size >= if (it.mode == WorkoutBlockMode.SUPERSET) 2 else 1
        }

    fun template(d: WorkoutDraft, id: String): WorkoutTemplate =
        WorkoutTemplate(id, d.name.trim(), d.calibration, d.steps, blocks = d.blocks, guided = d.guided).also {
            require(valid(it)) { "Nommez la séance et ajoutez au moins un exercice valide." }
        }

    /** Reuses ordinary prescription planning, warm-up, recovery and safety rules. */
    fun prepare(t: WorkoutTemplate, pack: Pack, input: Input, now: Long,
        tests: List<TestResult> = emptyList(), confirmation: Confirmation = Confirmation()): Plan {
        require(valid(t)) { "Ce modèle doit être corrigé avant utilisation." }
        require(t.steps.all { it.exercise == GUIDED_ANCHOR || pack.exercises.any { e -> e.id == it.exercise } }) {
            "Un mouvement est absent du catalogue. Remplacez-le par une fiche connue ; aucune technique ni prescription n’est inventée."
        }
        // Swimming/cycling require their separate, per-session confirmations. Do not bypass them.
        require(t.steps.all { step ->
            step.exercise == GUIDED_ANCHOR || pack.exercises.any { it.id == step.exercise && editable(it) }
        }) { "Utilisez la préparation guidée pour cette discipline." }
        require(t.guided.none { it.sport == WorkoutGuidedSport.SWIM } || confirmation.supervisedPool) {
            "Confirmez la piscine surveillée pour cette séance uniquement."
        }
        require(t.guided.none { it.sport == WorkoutGuidedSport.BIKE } || confirmation.indoorBike) {
            "Confirmez le vélo d’intérieur pour cette séance uniquement."
        }
        require(t.guided.none { it.sport == WorkoutGuidedSport.RUN } || input.settings.easyPace != null) {
            "Renseignez une allure facile personnelle admissible avant de préparer la course ; aucune allure par défaut n’est imposée."
        }
        CombatTraining.check(t.steps, confirmation.nonContactCombat)
        require(t.guided.size <= 1 || t.guided.filter { it.sport == WorkoutGuidedSport.RUN }.all { it.runKind == "EASY" }) {
            "Dans un enchaînement, la course reste facile. Préparez les allures spécifiques dans une séance de course seule."
        }
        fun generated(part: WorkoutGuidedPart, minutes: Int = part.minutes): Plan {
            val kind = SessionKind.entries.first { it.sport == part.sport.sport }
            val proposal = SessionOnDemand.propose(pack, input, now, SessionOnDemandRequest(kind, minutes,
                at = now, runKind = if (kind == SessionKind.RUN) RunSessionsOnDemand.Kind.valueOf(part.runKind) else null), tests)
            val base = requireNotNull(proposal.plan?.plan?.takeIf { proposal.acceptable() }) {
                proposal.blockers.joinToString(" ; ").ifBlank { "Cette discipline n’est pas disponible actuellement." }
            }
            return if (kind == SessionKind.SWIM) SwimSchool.prepare(base, part, pack, confirmation.autonomousSwimmer) else base
        }
        val generatedPlans = t.guided.associate { it.stepId to generated(it) }
        // Repeating short requests must not bypass the same discipline's ordinary volume ceiling.
        t.guided.groupBy { it.sport }.values.filter { it.size > 1 }.forEach { parts ->
            val cap = generated(parts.first(), parts.sumOf { it.minutes })
            fun work(plan: Plan) = plan.steps.filter { it.block == Block.MAIN }.sumOf { (it.seconds ?: 0).toLong() * it.sets }
            require(parts.sumOf { work(generatedPlans.getValue(it.stepId)) } <= work(cap)) {
                "Les phases répétées dépassent le volume actuellement admissible en ${parts.first().sport.label}. Réduisez leur durée."
            }
        }
        val expanded = expand(t.steps, t.blocks) { id -> pack.exercises.firstOrNull { it.id == id }?.fr ?: id }.flatMap { step ->
            val source = generatedPlans[step.id]
            if (source == null) listOf(step) else {
                val ids = source.steps.associate { it.id to java.util.UUID.nameUUIDFromBytes("${step.id}:${source.steps.indexOf(it)}".toByteArray()).toString() }
                source.steps.map { it.copy(id = ids.getValue(it.id),
                    dependsOn = it.dependsOn.map(ids::getValue).toSet(), prepares = it.prepares?.let(ids::getValue)) }
            }
        }
        val foundation = pack.templates.first { it.id == "foundation" }
        val before = if (expanded.firstOrNull()?.block == Block.WARMUP) emptyList()
            else foundation.steps.filter { it.block == Block.WARMUP }
        val after = if (expanded.lastOrNull()?.block == Block.COOLDOWN) emptyList()
            else foundation.steps.filter { it.block == Block.COOLDOWN }
        val disciplines = expanded.filter { it.block == Block.MAIN }.map { MultisportJournal.disciplineOf(pack, it) }.distinct()
        require(disciplines.none { input.settings.availability[it]?.let { status -> status != "active" } == true }) {
            "Une des disciplines du modèle est actuellement en pause ou indisponible."
        }
        val sport = if (disciplines.size == 1) disciplines.single().takeIf { it in MultisportContract.DISCIPLINES } ?: "strength" else "multisport"
        val full = before + expanded + after
        CombatTraining.check(full, confirmation.nonContactCombat)
        require(full.size <= 200) { "La séance préparée dépasse 200 étapes. Réduisez les passages ou séparez les séances." }
        val plan = Plan("custom-studio-${t.id}", t.name, sport, full,
            calibration = t.calibration)
        val rec = Engine(pack.copy(templates = listOf(plan)), Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
            .recommend(input, preserveRunPrescriptions = true)
        return requireNotNull(rec.plans.find { it.id == plan.id }) {
            rec.excluded[plan.id]?.joinToString(" ; ") ?: rec.message
        }
    }
}
