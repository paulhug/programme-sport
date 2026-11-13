package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionSpec
import com.programmesport.chemin.AmbitionText
import com.programmesport.chemin.Magnitude
import com.programmesport.chemin.c4.*
import kotlin.math.floor

/**
 * V1.1 lot 1 — la préparation générale sûre, entre « comprendre » et « méthode spécialisée ».
 *
 * Avant elle, « 140 kg au développé couché », « perdre du poids » ou « brûler des graisses » étaient compris
 * puis laissés « hors champ » avec zéro séance. Elle couvre trois cas, sans jamais refuser :
 *  - **force avec charge** (développé couché, squat, soulevé de terre, développé militaire, rowing) :
 *    sans série enregistrée, une séance de repères à RIR 2-3, charge inconnue et dite comme telle ;
 *    avec des séries enregistrées, 4 × 5 à environ 75 % du maximum estimé, et des paliers vers la cible ;
 *  - **composition corporelle** : force générale + endurance facile, aucune prescription alimentaire ;
 *  - **endurance générale** (cardio sans discipline) : endurance facile + force générale.
 * Les doses viennent des gabarits du catalogue ; rien n'est marqué difficile, la garde passe avant,
 * les restrictions de douleur et le matériel confirmé sont vérifiés par le compositeur.
 */
object V11GeneralMethods {
    const val VERSION = "v11-general-1"
    const val SCOPE = "v11.general"
    private const val AUTHORITY = "docs/V1.1-PLAN-CLAUDE.md §Lot 1 (préparation générale)"
    private const val TEST = "engine-core/src/test/kotlin/com/programmesport/chemin/c5/V11GeneralMethodsTest.kt"
    private const val DAY = 86_400_000L

    /** Exercice de force avec charge : identifiant du catalogue et matériel requis. */
    data class Lift(val exercise: String, val nameFr: String, val equipment: Set<String>)
    private val LIFTS = listOf(
        listOf("""developpe couche""", """\bbench\b""") to Lift("bench", "développé couché", setOf("bar20", "bench")),
        listOf("""developpe militaire""", """strict press""", """overhead press""") to Lift("strict_press", "développé militaire", setOf("bar20")),
        listOf("""souleve de terre""", """deadlift""") to Lift("deadlift", "soulevé de terre", setOf("bar20")),
        listOf("""\bsquat\b""") to Lift("back_squat", "squat arrière", setOf("bar20", "rack")),
        listOf("""rowing(?:\s+a\s+la)?\s+barre""", """tirage(?:\s+a\s+la)?\s+barre""") to Lift("bar_row", "rowing à la barre", setOf("bar20")),
    )
    private val CAPACITIES = setOf("muscle.push_strength", "muscle.squat_strength", "muscle.hinge_strength", "muscle.pull_strength",
        "muscle.strength_endurance", "composition_respiration.body_composition", "energy.aerobic_base", "mechanics.joint_stability", "muscle.core_stability")
    /** Capacités d'appui : couvertes par la séance de force (gainage, échauffement), jamais seules. */
    private val SUPPORT = setOf("mechanics.joint_stability", "muscle.core_stability")

    private val GENERAL_STRENGTH = Regex("""musculation|\bmuscu\b|salle de (sport|muscu)|\bfitness\b|\brenfo""")

    /** Un exercice avec charge nommé dans une phrase : cible et niveau déclaré (« actuellement 60 kg »), en kg. */
    data class LiftGoal(val exercise: String, val targetKg: Double?, val currentKg: Double?)
    private val KG = Regex("""(\d+(?:[.,]\d+)?)\s*(?:kg|kilos?)\b""")
    private val CURRENT = Regex("""(?:actuellement|actuel|aujourd'hui|en ce moment|je fais|je suis a)\D{0,15}(\d+(?:[.,]\d+)?)\s*(?:kg|kilos?)\b""")

    /** V1.1 : une ambition composée (« 140 kg au développé couché ; 25 tractions ; perdre du gras ») garde chaque charge. */
    fun liftGoals(phrase: String, catalog: List<Exercise> = emptyList()): List<LiftGoal> {
        // V1.1 : tout exercice avec charge du catalogue, lu par la fiche de programme ; la liste fixe reste le repli hors catalogue.
        val parsed = com.programmesport.programme.ProgramSheet.parse(phrase, java.time.LocalDate.now(), catalog).goals
            .filter { it.kind == com.programmesport.programme.ProgramSheet.Kind.LIFT && it.exercise != null }
            .map { LiftGoal(it.exercise!!, it.targets.firstOrNull(), it.start ?: it.peak) }.distinctBy { it.exercise }
        return parsed.takeIf { catalog.isNotEmpty() || it.isNotEmpty() } ?: fixedLiftGoals(phrase)
    }
    private fun fixedLiftGoals(phrase: String): List<LiftGoal> = AmbitionText.fold(phrase).split(Regex("""[;\n]|\.(?!\d)|,(?!\d)""")).mapNotNull { clause ->
        val lift = LIFTS.firstOrNull { (patterns, _) -> patterns.any { Regex(it).containsMatchIn(clause) } }?.second ?: return@mapNotNull null
        val current = CURRENT.find(clause)
        val target = KG.findAll(clause).firstOrNull { m -> current == null || m.range.first !in current.range }
        fun kg(v: String?) = v?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..500.0 }
        LiftGoal(lift.exercise, kg(target?.groupValues?.get(1)), kg(current?.groupValues?.get(1)))
    }.distinctBy { it.exercise }

    /** Tractions, pompes, grip nommés dans la phrase : cible et niveau déclaré en répétitions. */
    data class BodyGoal(val exercise: String, val target: Int?, val current: Int?, val seconds: Boolean = false, val windowSeconds: Int? = null)
    private val BODY = listOf("pullup" to Regex("""tractions?|pull-?ups?"""), "pushup" to Regex("""pompes?|push-?ups?"""),
        "dead_hang" to Regex("""\bgrip\b|prehension|suspension|poigne"""))

    fun bodyGoals(phrase: String, catalog: List<Exercise> = emptyList()): List<BodyGoal> {
        val parsed = com.programmesport.programme.ProgramSheet.parse(phrase, java.time.LocalDate.now(), catalog).goals.mapNotNull { g ->
            when (g.kind) {
                com.programmesport.programme.ProgramSheet.Kind.REPS -> g.exercise?.let { BodyGoal(it, g.targets.firstOrNull()?.toInt(), g.start?.toInt(), windowSeconds=g.windowSeconds) }
                com.programmesport.programme.ProgramSheet.Kind.TIME -> g.exercise?.let { BodyGoal(it, g.targets.firstOrNull()?.toInt(), g.start?.toInt(), seconds = true) }
                com.programmesport.programme.ProgramSheet.Kind.GRIP -> BodyGoal("dead_hang", null, null, seconds = true)
                else -> null
            }
        }.filter { it.exercise != "run" }.distinctBy { it.exercise }
        return parsed.takeIf { catalog.isNotEmpty() || it.isNotEmpty() } ?: fixedBodyGoals(phrase)
    }
    private fun fixedBodyGoals(phrase: String): List<BodyGoal> = AmbitionText.fold(phrase).split(Regex("""[;\n]|\.(?!\d)""")).flatMap { clause ->
        BODY.filter { (_, re) -> re.containsMatchIn(clause) }.map { (exercise, re) ->
            val target = Regex("""(\d{1,3})\s*(?:${re.pattern})""").find(clause)?.groupValues?.get(1)?.toIntOrNull()
            val current = Regex("""(?:actuellement|actuel|aujourd'hui|en ce moment)\D{0,15}(\d{1,3})""").find(clause)?.groupValues?.get(1)?.toIntOrNull()
            BodyGoal(exercise, target?.takeIf { it in 1..500 }, current?.takeIf { it in 0..500 })
        }
    }.distinctBy { it.exercise }

    private val ID = Regex("[a-z0-9_]{2,60}")
    private fun encodeBody(goals: List<BodyGoal>) = goals.joinToString(";") { "${it.exercise}:${it.target ?: ""}:${it.current ?: ""}:${if (it.seconds) "s" else "r"}" + (it.windowSeconds?.let { w -> ":$w" } ?: "") }
    private fun decodeBody(raw: String?): List<BodyGoal>? = raw?.split(';')?.map { item ->
        val parts = item.split(':')
        if (parts.size !in 3..5 || !ID.matches(parts[0]) || parts.getOrNull(3)?.let { it !in setOf("s", "r") } == true) return null
        val goal = BodyGoal(parts[0], parts[1].ifEmpty { null }?.let { it.toIntOrNull() ?: return null }, parts[2].ifEmpty { null }?.let { it.toIntOrNull() ?: return null },
            parts.getOrNull(3) == "s", parts.getOrNull(4)?.ifEmpty { null }?.let { it.toIntOrNull() ?: return null })
        if(goal.windowSeconds?.let { it !in 1..86400 || goal.seconds } == true) return null
        if(goal.target?.let { it<=0 } == true || goal.current?.let { it<0 } == true) return null
        goal
    }

    private fun encode(goals: List<LiftGoal>) = goals.joinToString(";") { g ->
        "${g.exercise}:${g.targetKg?.let(::fmt).orEmpty()}:${g.currentKg?.let(::fmt).orEmpty()}" }
    private fun fmt(v: Double) = if (v.isFinite()) java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString() else v.toString()
    private fun decode(raw: String?): List<LiftGoal>? = raw?.split(';')?.map { item ->
        val parts = item.split(':')
        if (parts.size != 3 || !ID.matches(parts[0])) return null
        val goal = LiftGoal(parts[0], parts[1].ifEmpty { null }?.toDoubleOrNull() ?: if (parts[1].isEmpty()) null else return null,
            parts[2].ifEmpty { null }?.toDoubleOrNull() ?: if (parts[2].isEmpty()) null else return null)
        if(goal.targetKg?.let { !it.isFinite() || it<=0 } == true || goal.currentKg?.let { !it.isFinite() || it<0 } == true) return null
        goal
    }

    private fun lift(phrase: String): Lift? {
        val f = AmbitionText.fold(phrase)
        return LIFTS.firstOrNull { (patterns, _) -> patterns.any { Regex(it).containsMatchIn(f) } }?.second
    }

    /**
     * La sélection par défaut d'une capacité que rien d'autre ne couvre. La course garde son périmètre
     * exact ; une capacité de force sans charge exprimée reste à ses méthodes spécialisées.
     */
    fun defaultSelection(capacity: String, facets: Map<String, String>, spec: AmbitionSpec, catalog: List<Exercise> = emptyList()): CapacitySelection? {
        if (capacity !in CAPACITIES) return null
        val lifted = liftGoals(spec.phrase, catalog)
        val load = spec.target?.kind == Magnitude.Kind.LOAD && spec.target.unit == "kg" || lifted.isNotEmpty()
        val exercises = lifted.isNotEmpty() || bodyGoals(spec.phrase, catalog).isNotEmpty()
        val kind = when {
            capacity == "composition_respiration.body_composition" -> "body"
            // Endurance générale seulement sans discipline : une pratique nommée garde ses méthodes et son arbitrage.
            capacity == "energy.aerobic_base" && facets.isEmpty() && spec.disciplines.none { it.startsWith("unmapped:") } &&
                (spec.archetypes.isEmpty() || spec.archetypes == listOf("body_recomp")) -> "aerobic"
            // Composition programmes already compose their named force exercises in the body
            // method. Reuse that exact method/plan identity for the explicit companion need.
            capacity.startsWith("muscle.") && "body_recomp" in spec.archetypes &&
                GENERAL_STRENGTH.containsMatchIn(AmbitionText.fold(spec.phrase)) && exercises -> "body"
            // A general programme with a named bodyweight target can start from declared/recorded sets.
            // A standalone exact protocol choice keeps its existing specialised path.
            capacity in setOf("muscle.strength_endurance", "muscle.pull_strength") &&
                GENERAL_STRENGTH.containsMatchIn(AmbitionText.fold(spec.phrase)) && bodyGoals(spec.phrase, catalog).isNotEmpty() &&
                (facets.isEmpty() || facets == mapOf("pattern" to "vertical") && bodyGoals(spec.phrase, catalog).any { it.exercise == "pullup" }) -> "strength"
            (capacity.startsWith("muscle.") || capacity in SUPPORT) && load -> (lifted.firstOrNull()?.exercise ?: lift(spec.phrase)?.exercise)?.let { "lift:$it" }
            // « faire de la muscu », « programme fitness » : force générale, tant qu'aucune cible chiffrée ne demande une méthode exacte.
            (capacity.startsWith("muscle.") || capacity in SUPPORT) && facets.isEmpty() && spec.archetypes == listOf("strength_general") &&
                // Un exercice chiffré seul garde son choix de protocole ; un programme général demandé (« musculation ») prend tout.
                (spec.magnitudes.isEmpty() || exercises) && GENERAL_STRENGTH.containsMatchIn(AmbitionText.fold(spec.phrase)) -> "strength"
            else -> null
        } ?: return null
        // Les charges nommées dans la phrase rejoignent une seule exigence (force ou composition), jamais l'endurance :
        // une séance de développé couché n'est pas proposée deux fois.
        val lifts = if (kind == "aerobic") emptyList() else liftGoals(spec.phrase, catalog)
        val body = if (kind == "aerobic") emptyList() else bodyGoals(spec.phrase, catalog)
        // L'allure déclarée (« je cours à 5:55/km ») donne l'allure facile quand les réglages n'en ont pas.
        val paceGoal = if (kind != "aerobic") null else com.programmesport.programme.ProgramSheet.parse(spec.phrase, java.time.LocalDate.now())
            .goals.firstOrNull { it.kind == com.programmesport.programme.ProgramSheet.Kind.PACE }
        val pace = paceGoal?.start?.toInt()
        val paceTarget = paceGoal?.targets?.minOrNull()?.toInt()?.takeIf { pace != null && it < pace }
        val level = com.programmesport.programme.ProgramReferences.experience(spec.phrase)
            .takeIf { it in setOf(com.programmesport.programme.ProgramReferences.Experience.BEGINNER, com.programmesport.programme.ProgramReferences.Experience.LONG_BREAK) }
        return CapacitySelection(capacity, facets, "$SCOPE:$kind", null, mapOf("kind" to kind) +
            (if (level == null || kind == "aerobic") emptyMap() else mapOf("level" to level.name)) +
            (if (pace == null) emptyMap() else mapOf("pace" to pace.toString())) +
            (if (paceTarget == null) emptyMap() else mapOf("paceTarget" to paceTarget.toString())) +
            (if (lifts.isEmpty()) emptyMap() else mapOf("lifts" to encode(lifts))) +
            (if (body.isEmpty() || kind == "aerobic") emptyMap() else mapOf("upper" to encodeBody(body))))
    }

    fun handles(s: CapacitySelection) = s.scopeId?.startsWith("$SCOPE:") == true

    fun descriptor(s: CapacitySelection): PathMethod? {
        if (!handles(s) || s.capacityId !in CAPACITIES || s.metric != null) return null
        val kind = s.conditions["kind"] ?: return null
        if ("kind" !in s.conditions || !setOf("kind", "lifts", "upper", "pace", "paceTarget", "level").containsAll(s.conditions.keys) || s.scopeId != "$SCOPE:$kind") return null
        if ("lifts" in s.conditions && decode(s.conditions["lifts"]).isNullOrEmpty()) return null
        if ("upper" in s.conditions && decodeBody(s.conditions["upper"]).isNullOrEmpty()) return null
        if (s.conditions["level"]?.let { it !in setOf("BEGINNER", "LONG_BREAK") } == true) return null
        if ("paceTarget" in s.conditions && s.conditions["paceTarget"]?.toIntOrNull()?.takeIf { it in 150..900 } == null) return null
        if ("pace" in s.conditions && s.conditions["pace"]?.toIntOrNull()?.takeIf { it in 150..900 } == null) return null
        val lift = kind.removePrefix("lift:").takeIf { kind.startsWith("lift:") }?.let { id -> if (ID.matches(id)) id else return null }
        if (lift == null && kind !in setOf("body", "aerobic", "strength")) return null
        return PathMethod("v11-general-${kind.replace(':', '-')}", VERSION, if (lift != null) "V11GeneralMethods.lift" else "Engine.templates", s,
            emptySet(), MethodSupport.QUALIFIED_SCOPED, listOf(TEST), AUTHORITY,
            when {
                lift != null -> listOf("Préparation générale de force : charge inconnue tant qu'aucune série n'est enregistrée ; jamais de test maximal.",
                    "La progression vient des séries réellement saisies : environ 75 % du maximum estimé, 4 × 5, 2 répétitions en réserve.")
                kind == "strength" -> listOf("Force générale : séances du catalogue (corps entier, jambes, mobilité), dose prudente, sans charge devinée.")
                kind == "body" -> listOf("Composition corporelle : force générale et endurance facile, sans prescription alimentaire chiffrée.",
                    "Un rythme prudent reste autour de 0,5 à 1 kg par semaine au plus.")
                else -> listOf("Endurance générale : séances faciles du catalogue, sans allure imposée.")
            }, basis = MethodBasis.CANONICAL_DECLARATION)
    }

    fun inputsAdmitted(method: PathMethod, facts: PathFacts): Boolean = descriptor(method.selection) == method

    /** Maximum estimé des séries de travail récentes dans la dernière convention de charge. */
    fun estimatedMax(input: Input, exercise: String, now: Long): Pair<Double, List<SourceRef>>? {
        val sets = input.activities.filter { it.at in (now - 56 * DAY)..now && ActivityFacts.isCompleted(it) }.flatMap { a ->
            a.sets.filter { s -> s.exercise == exercise && s.at in maxOf(a.at, now - 56 * DAY)..now &&
                s.block in setOf(Block.MAIN, Block.CORE) && s.techniqueOk != false && s.reps != null && s.reps!! in 1..10 &&
                s.load.valid() && s.load.kg != null && s.load.kind in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE) &&
                s.load.kg!!.isFinite() && s.load.kg!! > 0 }.map { a to it }
        }
        val finite = sets.filter { (_,s) -> (s.load.kg!!*(1+s.reps!!/30.0)).isFinite() }
        val latest = finite.maxByOrNull { it.second.at }?.second ?: return null
        val comparable = finite.filter { (_, s) -> s.load.copy(kg = latest.load.kg) == latest.load && s.perSide == latest.perSide }
        val best = comparable.maxByOrNull { (_, s) -> s.load.kg!! * (1 + s.reps!! / 30.0) } ?: return null
        val (a, s) = best
        return s.load.kg!! * (1 + s.reps!! / 30.0) to listOf(SourceRef("activity", a.id, null, a.at), SourceRef("set", s.id, null, s.at))
    }

    private fun round25(kg: Double) = floor(kg / 2.5 + 1e-6) * 2.5

    private fun template(pack: Pack, id: String) = pack.templates.firstOrNull { it.id == id }

    private class LiftPlan(val plan: Plan?, val sources: List<SourceRef>, val measures: List<String>, val blocker: String?)

    /** La séance d'un exercice avec charge : repères si le niveau est inconnu, sinon 4 × 5 à ~75 % et des paliers vers la cible. */
    private fun liftPlan(goal: LiftGoal, f: PathFacts, methodId: String, cautious: Boolean = false): LiftPlan {
        val known = f.pack.exercises.firstOrNull { it.id == goal.exercise }
            ?: return LiftPlan(null, emptyList(), emptyList(), "Exercice « ${goal.exercise} » absent du catalogue : séance non préparée.")
        val lift = Lift(known.id, com.programmesport.programme.CatalogMatch.shortName(known).lowercase(), known.equipment.toSet())
        // Le matériel qui porte la charge : la barre, les haltères, la machine… jamais le banc ou le rack.
        val loadEquipment = known.equipment.firstOrNull { it !in setOf("bench", "rack", "box", "mat") } ?: "bar20"
        val input = f.journal.input
        val missing = lift.equipment.filter { id -> input.equipment.none { it.id == id && it.confirmed } }
        if (missing.isNotEmpty()) {
            val names = missing.map { id -> f.pack.equipment.firstOrNull { it.id == id }?.name ?: id }
            return LiftPlan(null, emptyList(), emptyList(), "Pour le ${lift.nameFr}, confirme d’abord ce matériel dans Matériel : ${names.joinToString(", ")}.")
        }
        val foundation = template(f.pack, "foundation")
        val gear = input.equipment.singleOrNull { it.id == loadEquipment && it.confirmed && it.valid() }
            ?: return LiftPlan(null, emptyList(), emptyList(), "Matériel de charge à relire avant de préparer le ${lift.nameFr}.")
        val numeric = gear.kind in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE)
        // Historical kilograms remain historical when equipment or its convention changes.
        // Removing a palette value does not erase an old result in the SAME convention.
        val historical = estimatedMax(input, lift.exercise, f.at)
        val comparable = input.activities.map { activity -> activity.copy(sets = activity.sets.filter { row ->
            row.load.equipment == gear.id && row.load.kind == gear.kind &&
                (gear.kind != LoadKind.BAR_TOTAL || row.load.tare == gear.tare)
        }) }
        val recorded = if(numeric) estimatedMax(input.copy(activities = comparable), lift.exercise, f.at) else null
        val changedConvention = historical != null && recorded == null
        val unit = when(gear.kind) {
            LoadKind.PAIR -> "kg par main"
            LoadKind.BAR_TOTAL -> "kg au total, barre comprise"
            LoadKind.MACHINE -> "kg affichés sur la machine"
            else -> "kg"
        }
        // An old declared level has no new equipment convention attached to it.
        val max = if(!numeric || changedConvention) null else recorded?.first ?: goal.currentKg?.takeIf { it.isFinite() && it>0 }
        val origin = if (recorded != null) "estimé à partir de tes séries des 8 dernières semaines" else "déclaré dans ton ambition"
        val target = goal.targetKg?.takeIf { it.isFinite() && it>0 }
        val warmup = foundation?.steps?.filter { it.block == Block.WARMUP }.orEmpty()
        val cooldown = foundation?.steps?.filter { it.block == Block.COOLDOWN }.orEmpty()
        val core = foundation?.steps?.filter { it.block == Block.CORE }.orEmpty()
        val share = if (cautious && recorded == null) 0.65 else 0.75
        val available = max?.let { maximum -> gear.values.filter { kg -> kg.isFinite() && kg>0 && kg<=maximum*share &&
            gear.allows(Load(gear.kind,kg,gear.id,tare=if(gear.kind==LoadKind.BAR_TOTAL)gear.tare else null)) }.maxOrNull() }
        val noWorkPalette = max != null && gear.values.isNotEmpty() && available == null
        val (main, reasons, measures) = if (max == null || noWorkPalette) Triple(
            Step("v11-${lift.exercise}-repere", lift.exercise, Block.MAIN, 4, 5, load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = loadEquipment),
                rest = 150, rir = 3,
                instruction = "Séance de repères : commence léger, puis monte par paliers. Garde la charge qui laisse 2 à 3 répétitions en réserve " +
                    "sur une série de 5, et saisis la charge réellement utilisée. Ce n’est pas un test maximal.",
                purpose = "Situer ton niveau actuel au ${lift.nameFr} sans le deviner."),
            listOf(if(noWorkPalette) "Aucun palier du matériel courant ne correspond au repère sous-maximal : une charge facile doit être choisie explicitement, sans imposer un palier plus lourd."
                else "Ton niveau au ${lift.nameFr} n’est pas encore connu : cette séance le situe, la suivante progressera depuis la charge saisie."),
            listOf("Saisis la charge et les répétitions de chaque série : elles fixent la progression.") +
                if(changedConvention || !numeric) listOf("La convention du matériel courant ne permet pas de reprendre l’ancien repère chiffré : mesure une charge facile dans cette convention avant de préparer la suite.") else emptyList())
        else {
            // Débutant ou longue pause : 65 % les premières semaines, le temps que la technique revienne.
            val theoretical = if (max * share < 2.5) max * share else round25(max * share)
            val work = available ?: theoretical
            val palette = when {
                available != null -> "Palier confirmé dans ton matériel. "
                gear.values.isNotEmpty() -> "Aucun palier confirmé ne tient dans ce repère : choisis une charge facile disponible pour mesurer le geste, sans reprendre ce chiffre comme charge imposée. "
                else -> "Paliers du matériel inconnus : ce repère est théorique, aucune disponibilité ni charge à utiliser n’est déduite. Choisis explicitement une charge facile autorisée par ton matériel. "
            }
            val steps = generateSequence(round25(max * 1.05)) { it + 5.0 }.takeWhile { target != null && it < target }
                .filter { it>max && it>0 }.take(4).toList()
            val path = if (target == null) "" else if (max >= target)
                " Ta cible de ${fmt(target)} $unit est atteinte selon ce repère : la prochaine étape est de la confirmer en séance."
                else " Cible déclarée : ${fmt(target)} $unit." +
                    (if(steps.isEmpty()) "" else " Repères intermédiaires indicatifs : " + steps.joinToString(" → ") { "${fmt(it)} $unit" } + ".") +
                    " Les séries réellement enregistrées déterminent les paliers suivants ; aucun calendrier n'est garanti."
            Triple(
                Step("v11-${lift.exercise}-travail", lift.exercise, Block.MAIN, 4, 5, load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = loadEquipment),
                    rest = 180, rir = 2,
                    instruction = (if(available!=null) "Repère indicatif : environ ${fmt(work)} $unit (palier au plus égal à ${(share * 100).toInt()} % de ton maximum $origin, ${fmt(max)} $unit). "
                        else "Repère théorique : environ ${fmt(work)} $unit (${(share * 100).toInt()} % de ton maximum $origin, ${fmt(max)} $unit). ") +
                        palette + "Ajuste pour garder 2 répétitions en réserve, et saisis la charge réellement utilisée.",
                    purpose = "Progression de force au ${lift.nameFr}."),
                listOf("Maximum $origin : ${fmt(max)} $unit (repère, pas un test).$path"),
                emptyList())
        }
        val plan = Plan("$methodId-${lift.exercise}", "Force · ${lift.nameFr}", "strength", warmup + main + core + cooldown, reasons,
            calibration = max == null || noWorkPalette)
        return LiftPlan(plan, recorded?.second.orEmpty(), measures, null)
    }

    /** Exercices au poids du corps ou en durée de l'ambition : environ 60 % du niveau déclaré, jamais à l'échec ; repères si inconnu. */
    private fun upperPlan(goals: List<BodyGoal>, f: PathFacts, methodId: String): Pair<Plan?, List<String>> {
        val input = f.journal.input
        val notes = mutableListOf<String>()
        val names = mutableListOf<String>()
        val steps = goals.mapNotNull { g ->
            val e = f.pack.exercises.firstOrNull { it.id == g.exercise } ?: return@mapNotNull null
            val name = com.programmesport.programme.CatalogMatch.shortName(e)
            val missing = e.equipment.filter { id -> input.equipment.none { it.id == id && it.confirmed } }
            if (missing.isNotEmpty()) {
                notes += "Pour « $name », confirme d’abord ce matériel dans Matériel : " +
                    missing.joinToString(", ") { id -> f.pack.equipment.firstOrNull { it.id == id }?.name ?: id } + "."
                return@mapNotNull null
            }
            if(g.windowSeconds != null) {
                names += name.lowercase()
                return@mapNotNull Step("v11-${e.id}",e.id,Block.MAIN,1,seconds=g.windowSeconds,rest=120,rir=3,
                    instruction="Pendant ${g.windowSeconds} s, alterne petites séries propres et pauses incluses ; garde 3 répétitions en réserve. Note le total réellement effectué, sans chercher l’échec." +
                        (g.target?.let { " Cible à terme : $it répétitions dans cette même fenêtre, pas une dose imposée aujourd’hui." } ?: ""),
                    purpose="Mesurer la densité de répétitions dans la condition demandée.")
            }
            val work = ExerciseProgress.exposures(input.activities.filter { ActivityFacts.isCompleted(it) },g.exercise,f.at)
                .lastOrNull { it.at in (f.at-56*DAY)..f.at && it.key.load.kind==LoadKind.BODYWEIGHT && it.target?.let { t ->
                    t.block==Block.MAIN && t.sets>0 && (if(g.seconds) t.seconds!=null else t.reps!=null) &&
                    it.sets.size==t.sets && it.sets.map { r -> r.ordinal }.toSet()==(1..t.sets).toSet() }==true &&
                    it.sets.all { r -> r.techniqueOk!=false && (if(g.seconds) (r.seconds?:0)>0 else (r.reps?:0)>0) } }
            val knownWorkDose = work?.let { exposure -> minOf(if(g.seconds) exposure.target!!.seconds!! else exposure.target!!.reps!!,
                exposure.sets.minOf { if(g.seconds) it.seconds!! else it.reps!! }) }
            val recorded = input.activities.filter { it.at in (f.at - 56 * DAY)..f.at && ActivityFacts.isCompleted(it) }
                .flatMap { a -> a.sets.filter { st -> st.exercise == g.exercise && st.at in maxOf(a.at, f.at - 56 * DAY)..f.at &&
                    st.block == Block.MAIN && st.load.kind == LoadKind.BODYWEIGHT && st.techniqueOk != false &&
                    (if (g.seconds) (st.seconds ?: 0) > 0 else (st.reps ?: 0) > 0) } }
                .maxByOrNull { it.at }
            // An isolated high set does not replace a completed working prescription. A newer
            // weaker observation still takes the existing conservative measurement path.
            val recordedLevel=recorded?.let { if(g.seconds) it.seconds else it.reps }
            val workDose=knownWorkDose?.takeIf { recordedLevel==null || recordedLevel>=it }
            val maintained=if(workDose!=null) work?.target else null
            val level = workDose ?: recordedLevel ?: g.current
            if (workDose == null && level != null && level <= 1) {
                notes += "Pour « $name », ton repère ne permet pas encore une dose sous-maximale entière : commence par une variante accessible et mesure-la avant de prescrire cet exercice."
                return@mapNotNull null
            }
            val origin = if (recorded != null) "enregistré" else "déclaré"
            names += name.lowercase()
            if (g.seconds) {
                val seconds = workDose ?: level?.let { (it * 0.6).toInt().coerceIn(1, 600) }
                Step("v11-${e.id}", e.id, Block.MAIN, maintained?.sets ?: 3, seconds = seconds ?: 20,
                    rest = maxOf(90,maintained?.rest ?: 90), rir = maxOf(2,maintained?.rir ?: 2),
                    tempo=maintained?.tempo,perSide=maintained?.perSide ?: false,
                    instruction = (if (seconds == null) "Tiens proprement et arrête avant de perdre la position ; note la durée tenue."
                        else if(workDose != null) "Dose de travail réellement tenue conservée, position propre." else "Environ 60 % de ton repère de durée $origin, position propre.") + (g.target?.let { " Cible : $it s." } ?: ""),
                    purpose = "Endurance de maintien, sans aller à l’échec.")
            } else {
                val reps = workDose ?: level?.let { (it * 0.6).toInt().coerceIn(1, 40) }
                Step("v11-${e.id}", e.id, Block.MAIN, maintained?.sets ?: 4,
                    reps ?: (if (e.id == "pullup" || "traction" in e.fr.lowercase()) 2 else 8),
                    rest = maxOf(120,maintained?.rest ?: 120), rir = if(reps==null) 3 else maxOf(2,maintained?.rir ?: 2),
                    tempo=maintained?.tempo,perSide=maintained?.perSide ?: false,
                    instruction = (if (reps == null) "Séries que tu tiens proprement, 2 à 3 répétitions en réserve ; note ce que tu as fait."
                        else if(workDose != null) "Dose de travail réellement tenue conservée, jamais à l’échec." else "Environ 60 % de ton niveau $origin ($level), jamais à l’échec.") + (g.target?.let { " Cible : $it." } ?: ""),
                    purpose = "Volume sous-maximal, la base la plus sûre pour progresser.")
            }
        }
        if (steps.isEmpty()) return null to notes
        val foundation = template(f.pack, "foundation")
        val plan = Plan("$methodId-poids-du-corps", "Poids du corps · " + names.joinToString(", "), "strength",
            foundation?.steps?.filter { it.block == Block.WARMUP }.orEmpty() + steps + foundation?.steps?.filter { it.block == Block.COOLDOWN }.orEmpty(),
            listOf("Exercices de ton ambition : volume sous-maximal ; la dose suit ce que tu enregistres."),
            calibration = steps.any { it.rir == 3 })
        return plan to notes
    }

    fun evaluate(r: PathRequirement, f: PathFacts): MethodOffer {
        val method = descriptor(r.selection)
        fun offer(blockers: List<String>, plans: List<Plan> = emptyList(), sources: List<SourceRef> = emptyList(),
            measures: List<String> = emptyList()) = MethodOffer(setOf(r.id), method,
            if (method == null) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT, plans, null, sources, blockers, measures)
        if (method == null) return offer(listOf("Préparation générale : périmètre non reconnu."))
        if (!f.understandingConfirmed) return offer(listOf("Confirme d’abord ce que j’ai compris."))
        val input = f.journal.input
        if (input.declined || input.live || input.sessions.any { it.finished == null })
            return offer(listOf("Repos choisi ou séance en cours : aucune nouvelle séance à préparer."))
        val kind = r.selection.conditions.getValue("kind")
        val methodSource = SourceRef("method", method.id, VERSION, null)
        val declared = decode(r.selection.conditions["lifts"]).orEmpty()
        val requirementTarget = r.target?.takeIf { it.kind == Magnitude.Kind.LOAD && it.unit == "kg" }?.value?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
        val lifts = if (kind.startsWith("lift:")) {
            val id = kind.removePrefix("lift:")
            val known = declared.firstOrNull { it.exercise == id }
            listOf(LiftGoal(id, requirementTarget ?: known?.targetKg, known?.currentKg)) + declared.filter { it.exercise != id }
        } else declared
        val built = lifts.map { liftPlan(it, f, method.id, cautious = r.selection.conditions["level"] != null) }
        val blockers = built.mapNotNull { it.blocker }
        val upperGoals = decodeBody(r.selection.conditions["upper"])
        val upper = upperGoals?.let { upperPlan(it, f, method.id) }
        val upperDose = upper?.first?.steps.orEmpty().filter { it.block == Block.MAIN }.associateBy { it.exercise }
        val unavailableBody = upperGoals.orEmpty().map { it.exercise }.toSet() - upperDose.keys
        val templatePlans = when (kind) {
            "body" -> listOf("foundation", "easy_run", "legs")
            "strength" -> listOf("foundation", "legs", "mobility")
            "aerobic" -> listOf("easy_run", "mobility")
            else -> listOf("foundation")
        }.mapNotNull { template(f.pack, it) }.mapNotNull { original ->
            // A general template must not override a named exercise's known safe dose.
            if (original.steps.any { it.block in setOf(Block.MAIN, Block.CORE) && it.exercise in unavailableBody })
                return@mapNotNull null
            // A timed repetition protocol belongs to its dedicated window; shortening a generic
            // template to another duration would change the requested comparison condition.
            val windowExercises = upperGoals.orEmpty().filter { it.windowSeconds != null }.map { it.exercise }.toSet()
            if(original.steps.any { it.block in setOf(Block.MAIN,Block.CORE) && it.exercise in windowExercises })
                return@mapNotNull null
            val plan = original.copy(steps = original.steps.map { st ->
                val allowed = upperDose[st.exercise]
                if (allowed == null || st.block !in setOf(Block.MAIN, Block.CORE)) st
                else st.copy(sets = minOf(st.sets, allowed.sets),
                    reps = allowed.reps?.let { minOf(st.reps ?: it, it) },
                    seconds = allowed.seconds?.let { minOf(st.seconds ?: it, it) },
                    distanceM = allowed.distanceM?.let { minOf(st.distanceM ?: it, it) },
                    rest = maxOf(st.rest, allowed.rest), rir = maxOf(st.rir ?: 0, allowed.rir ?: 0),
                    instruction = st.instruction + " " + allowed.instruction, adjustment = null, suggestion = null)
            })
            if (plan.id != "easy_run" || input.settings.easyPace != null) return@mapNotNull plan
            val declared = r.selection.conditions["pace"]?.toIntOrNull()
            // The named on-demand engine already uses 480 s/km as a transparent prudent default.
            // It is a starting window to adjust, never a measured level or a specific target pace.
            val low = declared?.plus(45) ?: 480
            val high = declared?.plus(75) ?: 500
            plan.copy(calibration = declared == null, steps = plan.steps.map { st -> if (st.exercise == "run") st.copy(paceLow = low, paceHigh = high,
                instruction = st.instruction + if (declared != null)
                    " Allure facile tirée de ton allure déclarée : tu dois pouvoir parler en courant."
                else " Plage prudente par défaut du moteur, aucun niveau supposé : ralentis ou marche pour pouvoir parler. Note la durée et la distance réellement faites.",
                presentation = StepPresentation(st.exercise, st.block, "Course facile", StepPaceReference(
                    if (declared == null) StepPaceOrigin.DEFAULT_PRUDENT_PACE else StepPaceOrigin.DECLARED_EASY_PACE,
                    null, low, high))) else st })
        }
            .map { it.copy(id = "${method.id}-${it.id}", reasons = it.reasons + method.limitsFr.first()) }
        // V1.1 : objectif d'allure — une séance d'allure spécifique, au-dessus de l'allure actuelle sans viser la cible d'emblée.
        val tempo = run {
            val now = r.selection.conditions["pace"]?.toIntOrNull(); val goal = r.selection.conditions["paceTarget"]?.toIntOrNull()
            val run = template(f.pack, "easy_run")
            if (now == null || goal == null || run == null) null else {
                val work = maxOf(goal, now - 15)
                val warm = run.steps.filter { it.block == Block.WARMUP }; val cool = run.steps.filter { it.block == Block.COOLDOWN }
                val easy = now + 45
                Plan("${method.id}-allure", "Course · allure spécifique", "run",
                    warm.map { st -> if (st.exercise == "run") st.copy(paceLow = easy, paceHigh = easy + 30) else st } +
                    Step("v11-allure", "run", Block.MAIN, 4, seconds = 360, rest = 120, paceLow = work, paceHigh = work + 10,
                        instruction = "4 × 6 min à ${work / 60}:${(work % 60).toString().padStart(2, '0')}/km environ, 2 min de trot entre les blocs. " +
                            "L'allure progressera vers ${goal / 60}:${(goal % 60).toString().padStart(2, '0')}/km au fil des semaines.",
                        purpose = "Rapprocher l'allure confortable de l'allure visée.") +
                    cool.map { st -> if (st.exercise == "run") st.copy(paceLow = easy, paceHigh = easy + 30) else st },
                    listOf("Séance d'allure : 15 s/km plus vite que l'allure actuelle, jamais directement à la cible."))
            }
        }
        val plans = built.mapNotNull { it.plan } + listOfNotNull(upper?.first, tempo) + templatePlans
        if (plans.isEmpty()) return offer(blockers.ifEmpty { listOf("Aucun gabarit de séance disponible dans le catalogue.") })
        // Un matériel non confirmé est dit en mesure, sans bloquer les autres séances.
        val measures = built.flatMap { it.measures } + blockers + upper?.second.orEmpty() +
            if (kind == "aerobic" && input.settings.easyPace == null && r.selection.conditions["pace"] == null) listOf("Une sortie de repères est proposée avec une plage prudente par défaut : note la durée et la distance, puis déclare ton allure confortable pour personnaliser les suivantes.") else emptyList()
        return offer(emptyList(), plans, listOf(methodSource) + built.flatMap { it.sources }, measures.distinct())
    }
}
