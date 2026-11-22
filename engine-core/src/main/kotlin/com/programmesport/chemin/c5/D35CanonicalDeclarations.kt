package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.Magnitude
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts

/** Closed D35 declarations, read from actual canonical heads. They never become TestResults or capacity scores. */
object D35CanonicalDeclarations {
    const val CONFIGURATION_KIND = "ambition_configuration"
    const val VERSION = "d35-c5-declarations-v1"
    const val HYROX_VERSION = "d35-c5-personal-hyrox-v2"
    const val HYROX = "skill.hybrid_transitions:personal_hyrox_chain"
    const val BRICK = "skill.hybrid_transitions:personal_multisport_brick"
    const val BURPEE = "muscle.strength_endurance:hybrid_station_burpee"
    const val LEARNING = "skill.swimming:supervised_aquatic_learning"
    const val SCHOOL = "skill.swimming:autonomous_supervised_pool"
    private const val AUTHORITY = "docs/le-chemin/DECISION-CLAUDE-C5-V1.md §§1,2 (D-35)"
    private const val TEST = "engine-core/src/test/kotlin/com/programmesport/chemin/c5/D35CanonicalDeclarationsTest.kt"
    private val identityKeys = setOf("declaration_id", "declaration_revision", "declaration_version")
    data class Definition(val capacityId: String, val scopeId: String, val keys: Set<String>, val solverId: String,
        val kind: CanonicalDeclarationKind, val test: String, val seal: PathSeal = PathSeal.BUILT) {
        val metric get() = scopeId.substringAfter(':')
    }
    val definitions = listOf(
        Definition("skill.hybrid_transitions", HYROX, setOf("sequence"), "HyroxPrograms/HyroxChain", CanonicalDeclarationKind.AMBITION_CONFIGURATION, "personalChainUsesHyroxPrograms"),
        Definition("skill.hybrid_transitions", BRICK, setOf("sequence"), "BrickPrograms", CanonicalDeclarationKind.AMBITION_CONFIGURATION, "personalBrickPreservesDeclaredSequence"),
        Definition("muscle.strength_endurance", BURPEE, setOf("repetitions"), "HyroxPrograms", CanonicalDeclarationKind.AMBITION_CONFIGURATION, "burpeeStationPreservesExactRepetitions"),
        Definition("skill.swimming", LEARNING, emptySet(), "AquaticLearning", CanonicalDeclarationKind.AQUATIC_LESSON, "swimSchoolSupervisedScope", PathSeal.ACCOMPANIED),
        Definition("skill.swimming", SCHOOL, setOf("autonomous", "supervised", "pool_length_m", "swim_focus"), "SwimSchool/MultisportOnDemand", CanonicalDeclarationKind.AMBITION_CONFIGURATION, "swimSchoolSupervisedScope", PathSeal.ACCOMPANIED))
    data class Option(val source: SourceRef, val labelFr: String, val selection: CapacitySelection) {
        val kind get() = definitions.single { it.scopeId == selection.scopeId }.kind
        val sourceVersion get() = selection.conditions.getValue("declaration_version").toInt()
        val sourceRequirementId get() = selection.conditions["source_requirement_id"]
    }
    private data class Resolved(val definition: Definition, val entry: Entry, val goal: Goal? = null, val lesson: AquaticLesson? = null)

    fun handles(s: CapacitySelection): Boolean = definitions.any { it.capacityId == s.capacityId && it.scopeId == s.scopeId } ||
        s.scopeId?.contains(":hybrid_station_") == true
    private fun definition(s: CapacitySelection) = definitions.singleOrNull { it.capacityId == s.capacityId && it.scopeId == s.scopeId }
    /** Shape validation for a voluntary profile draft; never a canonical-source admission. */
    fun validDefinitionFields(scopeId: String, fields: Map<String, String>): Boolean {
        val d = definitions.singleOrNull { it.scopeId == scopeId && it.kind == CanonicalDeclarationKind.AMBITION_CONFIGURATION }
            ?: return false
        return fields.keys == d.keys && metadataValid(d, fields)
    }

    private fun metadataValid(d: Definition, c: Map<String, String>): Boolean = when (d.scopeId) {
        HYROX -> c["sequence"]?.split('→')?.let { phases -> phases.size in 3..16 && phases.all { it in setOf("run", "burpee", "reverse_lunge", "pushup", "step_up", "wall_ball", "kb_swing", "farmer", "sled_push") } && "run" in phases && phases.any { it != "run" } } == true
        BRICK -> c["sequence"] in setOf("bike→run", "swim→bike", "run→bike")
        BURPEE -> c["repetitions"]?.toIntOrNull()?.let { it in 1..10000 } == true
        SCHOOL -> c["autonomous"] == "true" && c["supervised"] == "true" &&
            c["pool_length_m"]?.toDoubleOrNull()?.let { it.isFinite() && it in 5.0..100.0 } == true &&
            c["swim_focus"] in SwimSchool.focuses.keys
        LEARNING -> true
        else -> false
    }
    fun descriptor(s: CapacitySelection): PathMethod? {
        val d = definition(s) ?: return null
        val c = s.conditions
        val keys = identityKeys + d.keys + if (d.kind == CanonicalDeclarationKind.AMBITION_CONFIGURATION) setOf("source_requirement_id") else emptySet()
        if (s.facets.isNotEmpty() || s.metric != d.metric || c.keys != keys ||
            c["declaration_id"].isNullOrBlank() || c["declaration_revision"].isNullOrBlank() ||
            d.kind == CanonicalDeclarationKind.AMBITION_CONFIGURATION && c["source_requirement_id"].isNullOrBlank() ||
            c["declaration_version"] != "1" || !metadataValid(d, c)) return null
        return PathMethod("d35-declared-${d.metric}", if (d.scopeId == HYROX) HYROX_VERSION else VERSION, d.solverId, s, emptySet(), MethodSupport.QUALIFIED_SCOPED,
            listOf("$TEST#${d.test}"), AUTHORITY,
            listOf("Déclaration canonique choisie explicitement, identité et révision exactes ; aucune mesure ni aptitude physiologique déduite.",
                when (d.scopeId) {
                    HYROX -> "Chaîne personnelle seulement ; aucun standard ni équivalence HYROX officiel. L’ordre doit correspondre exactement au vrai solveur."
                    BRICK -> "Séquence personnelle exacte ; aucune moyenne ni transfert de métrique entre disciplines."
                    BURPEE -> "Burpee complet avec saut ; compte exact de répétitions du vrai solveur, aucune conversion depuis une distance."
                    else -> "Plafond ACCOMPAGNÉ, piscine surveillée ; préparation et pédagogie, jamais certification d’autonomie ni record d’apnée."
                }), MethodBasis.CANONICAL_DECLARATION, d.kind)
    }

    private fun heads(f: PathFacts): List<Entry>? = f.journal.entries.takeIf { rows ->
        rows.map { it.kind to it.entity }.distinct().size == rows.size && rows.map { it.id }.distinct().size == rows.size }
    private fun resolve(s: CapacitySelection, f: PathFacts): Resolved? {
        val d = definition(s) ?: return null
        if (descriptor(s) == null) return null
        val kinds = if (d.kind == CanonicalDeclarationKind.AMBITION_CONFIGURATION) setOf("goal", CONFIGURATION_KIND) else setOf(AquaticLearning.KIND)
        // Selection identity predates the metadata kind: a shared entity across kinds is ambiguous, never preferred.
        val e = heads(f)?.singleOrNull { it.kind in kinds && it.entity == s.conditions["declaration_id"] } ?: return null
        if (e.deleted || e.id != s.conditions["declaration_revision"] || e.recorded !in 0..f.at || e.at !in 0..f.at) return null
        return if (d.kind == CanonicalDeclarationKind.AMBITION_CONFIGURATION) {
            val goal = if (e.kind == "goal") runCatching { Codec.json.decodeFromString<Goal>(e.payload) }.getOrNull() ?: return null else null
            val config = if (goal != null) goal.ambitionConfiguration ?: return null
                else runCatching { Codec.json.decodeFromString<AmbitionConfiguration>(e.payload) }.getOrNull() ?: return null
            if (goal == null && runCatching { AmbitionDeclarationDrafts.validate(config, f.pack) }.isFailure) return null
            val choice = config.choices.singleOrNull { it.requirementId == s.conditions["source_requirement_id"] } ?: return null
            val expected = (d.keys.associateWith { s.conditions.getValue(it) } + ("scope_id" to d.scopeId))
            if (goal != null && (goal.id != e.entity || !Coach.active(goal) || goal.modified !in 0..f.at) || !config.validShape() ||
                config.version.toString() != s.conditions["declaration_version"] || config.packVersion != f.pack.version ||
                config.packFingerprint != AmbitionProtocols.packFingerprint(f.pack) || choice.protocolId != null ||
                choice.protocolVersion != null || choice.conditions != expected) return null
            // Adapter-local solver parameter only. This never enters the canonical journal or global Input.goals.
            val solverGoal = goal ?: Goal(e.entity, config.phrase, null, "free", null, "", 1.0,
                null, GoalStatus.ACTIVE, e.at, e.recorded)
            Resolved(d, e, goal = solverGoal)
        } else {
            val lesson = runCatching { Codec.json.decodeFromString<AquaticLesson>(e.payload) }.getOrNull() ?: return null
            if (lesson.id != e.entity || lesson.version.toString() != s.conditions["declaration_version"] ||
                !AquaticLearning.valid(lesson) || !lesson.teacherPlanned || lesson.preparedAt !in 0..f.at) return null
            Resolved(d, e, lesson = lesson)
        }
    }
    fun inputsAdmitted(method: PathMethod, facts: PathFacts): Boolean = descriptor(method.selection) == method && resolve(method.selection, facts) != null

    /** Enumerates actual possible sources. Caller must ask which declaration to use; this never picks the first. */
    fun options(r: PathRequirement, f: PathFacts, excludedEntityIds: Set<String> = emptySet()): List<Option> = buildList {
        val entries = heads(f) ?: return@buildList
        definitions.filter { it.capacityId == r.selection.capacityId && r.selection.facets.isEmpty() &&
            (r.selection.scopeId == null || it.scopeId == r.selection.scopeId) }.forEach { d ->
            entries.filter { !it.deleted && it.entity !in excludedEntityIds && it.kind in if (d.kind == CanonicalDeclarationKind.AQUATIC_LESSON) setOf(AquaticLearning.KIND) else setOf("goal", CONFIGURATION_KIND) }.forEach sourceLoop@ { e ->
                val goal = if (e.kind == "goal") runCatching { Codec.json.decodeFromString<Goal>(e.payload) }.getOrNull() else null
                val config = if (e.kind == CONFIGURATION_KIND) runCatching { Codec.json.decodeFromString<AmbitionConfiguration>(e.payload) }.getOrNull()
                    else goal?.ambitionConfiguration
                val choices = if (d.kind == CanonicalDeclarationKind.AMBITION_CONFIGURATION) config?.choices?.filter { it.conditions["scope_id"] == d.scopeId }
                    ?: return@sourceLoop else listOf<AmbitionProtocolChoice?>(null)
                choices.forEach choiceLoop@ { choice ->
                    val fields = choice?.conditions?.filterKeys { it != "scope_id" }?.mapValues { it.value ?: return@choiceLoop }.orEmpty()
                    val identity = mapOf("declaration_id" to e.entity, "declaration_revision" to e.id, "declaration_version" to "1") +
                        if (choice == null) emptyMap() else mapOf("source_requirement_id" to choice.requirementId)
                    val s = CapacitySelection(d.capacityId, emptyMap(), d.scopeId, d.metric, fields + identity)
                    val resolved = resolve(s, f) ?: return@choiceLoop
                    add(Option(SourceRef(e.kind, e.entity, e.id, e.at), resolved.goal?.name ?: AquaticLearning.guides.getValue(resolved.lesson!!.skill).title, s))
                }
            }
        }
    }.sortedWith(compareBy({ it.source.kind }, { it.source.id }, { it.selection.scopeId }))

    fun evaluate(r: PathRequirement, f: PathFacts): MethodOffer {
        val method = descriptor(r.selection)
        fun refused(reason: String, uncovered: Boolean = false): MethodOffer = MethodOffer(setOf(r.id),
            if (uncovered) null else method, if (method == null || uncovered) PathSeal.OUT_OF_SCOPE else definition(r.selection)!!.seal,
            emptyList(), null, emptyList(), listOf(reason), emptyList())
        if (method == null) return refused("Ce périmètre ou cette déclaration ne possède pas de raccord exact qualifié. Les stations exigeant une distance, le rameur, le sled pull et les fentes marchées ne sont pas produits par l’API actuelle ; SkiErg absent.")
        val resolved = resolve(r.selection, f) ?: return refused("Choisir une déclaration canonique courante exacte ; révision supprimée, altérée, ambiguë, ancien pack ou déclaration incomplète non admis.", true)
        if (!f.understandingConfirmed || f.journal.input.live || f.journal.input.declined || f.journal.input.sessions.any { it.finished == null })
            return refused("Compréhension à confirmer, repos choisi ou séance en cours : aucune prescription.")
        val d = resolved.definition
        val source = SourceRef(resolved.entry.kind, resolved.entry.entity, resolved.entry.id, resolved.entry.at)
        if (r.target != null && !(d.scopeId == BURPEE && r.target.kind == Magnitude.Kind.REPS && r.target.unit == "répétitions" &&
                r.target.value.toDoubleOrNull() == r.selection.conditions.getValue("repetitions").toDouble()))
            return refused("La cible ne correspond pas à cette déclaration ; aucune grandeur n’est convertie.", true)
        if (resolved.lesson != null) {
            val guide = AquaticLearning.guides.getValue(resolved.lesson.skill)
            return MethodOffer(setOf(r.id), method, PathSeal.ACCOMPANIED, emptyList(), null, listOf(source), emptyList(),
                listOf(guide.instruction, AquaticLearning.SAFETY), listOf("Revoir le repère pédagogique et l’accompagnement prévus ; aucune compétence n’est certifiée."))
        }
        val goal = resolved.goal!!
        val input = f.journal.input.copy(goals = listOf(goal))
        val budget = input.settings.coachMaxMinutes?.takeIf { it > 0 } ?: return refused("Déclare le temps disponible ; aucun budget ni volume n’est déduit.")
        val c = r.selection.conditions
        var blockers: List<String> = emptyList()
        val plan = when (d.scopeId) {
            HYROX, BURPEE -> {
                val report = HyroxPrograms.build(f.pack, input, f.at, goal.id,
                    sequence = if (d.scopeId == HYROX) c.getValue("sequence").split('→') else null)
                blockers = report.blockers
                report.plan?.takeIf { p ->
                    if (d.scopeId == HYROX) HyroxChain.of(p).phases.mapNotNull { it.exerciseId }.joinToString("→") == c["sequence"]
                    else p.steps.filter { it.block == Block.MAIN && it.exercise == "burpee" }.let { steps ->
                        steps.isNotEmpty() && steps.all { it.reps != null && !it.perSide && it.load.kind == LoadKind.BODYWEIGHT } &&
                            steps.sumOf { it.reps!! * it.sets } == c.getValue("repetitions").toInt()
                    }
                }
            }
            BRICK -> {
                val report = BrickPrograms.build(f.pack, input, f.at, goal.id, BrickPrograms.Kind.CUSTOM, c.getValue("sequence").split('→'))
                blockers = report.blockers
                report.plan
            }
            SCHOOL -> {
                val report = MultisportOnDemand.build(f.pack, input, f.at, SessionKind.SWIM, budget)
                blockers = report.blockers
                report.plan?.let { p -> runCatching { SwimSchool.prepare(p,
                    WorkoutGuidedPart("canonical-declaration", WorkoutGuidedSport.SWIM, budget,
                        swimFocus = c.getValue("swim_focus"), poolLengthM = c.getValue("pool_length_m").toDouble()), f.pack, autonomous = true) }.getOrNull() }
            }
            else -> null
        }
        if (plan == null) return refused(blockers.joinToString(" ; ").ifBlank { "Le vrai solveur ne produit pas exactement la chaîne, la station ou le repère déclaré ; aucune dose ni phase n’est inventée." })
        if (Coach.estimateMinutes(plan) > budget) return refused("Le plan entier du solveur dépasse le budget déclaré ; aucun bloc n’est retiré ou réduit.")
        val activities = input.activities.filter { ActivityFacts.isObserved(it) && it.at <= f.at }
        val sources = listOf(source) + activities.map { a -> SourceRef("activity", a.id,
            f.journal.entries.singleOrNull { it.kind == "activity" && it.entity == a.id && !it.deleted }?.id, a.at) }
        return MethodOffer(setOf(r.id), method, d.seal, listOf(plan), goal, sources, emptyList(),
            if (d.seal == PathSeal.ACCOMPANIED) listOf(AquaticLearning.SAFETY) else emptyList(),
            listOf("Conserver la déclaration choisie, l’ordre des phases et les conditions réelles ; recomposer après tout changement."))
    }
}
