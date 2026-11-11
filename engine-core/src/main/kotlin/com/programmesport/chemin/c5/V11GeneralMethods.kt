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
        listOf("""rowing barre""", """tirage barre""") to Lift("bar_row", "rowing à la barre", setOf("bar20")),
    )
    private val CAPACITIES = setOf("muscle.push_strength", "muscle.squat_strength", "muscle.hinge_strength", "muscle.pull_strength",
        "composition_respiration.body_composition", "energy.aerobic_base", "mechanics.joint_stability", "muscle.core_stability")
    /** Capacités d'appui : couvertes par la séance de force (gainage, échauffement), jamais seules. */
    private val SUPPORT = setOf("mechanics.joint_stability", "muscle.core_stability")

    private val GENERAL_STRENGTH = Regex("""musculation|\bmuscu\b|salle de (sport|muscu)|\bfitness\b|\brenfo""")

    private fun lift(phrase: String): Lift? {
        val f = AmbitionText.fold(phrase)
        return LIFTS.firstOrNull { (patterns, _) -> patterns.any { Regex(it).containsMatchIn(f) } }?.second
    }

    /**
     * La sélection par défaut d'une capacité que rien d'autre ne couvre. La course garde son périmètre
     * exact ; une capacité de force sans charge exprimée reste à ses méthodes spécialisées.
     */
    fun defaultSelection(capacity: String, facets: Map<String, String>, spec: AmbitionSpec): CapacitySelection? {
        if (capacity !in CAPACITIES) return null
        val load = spec.target?.kind == Magnitude.Kind.LOAD && spec.target.unit == "kg"
        val kind = when {
            capacity == "composition_respiration.body_composition" -> "body"
            // Endurance générale seulement sans discipline : une pratique nommée garde ses méthodes et son arbitrage.
            capacity == "energy.aerobic_base" && facets.isEmpty() && spec.disciplines.none { it.startsWith("unmapped:") } &&
                (spec.archetypes.isEmpty() || spec.archetypes == listOf("body_recomp")) -> "aerobic"
            (capacity.startsWith("muscle.") || capacity in SUPPORT) && load -> lift(spec.phrase)?.let { "lift:${it.exercise}" }
            // « faire de la muscu », « programme fitness » : force générale, tant qu'aucune cible chiffrée ne demande une méthode exacte.
            (capacity.startsWith("muscle.") || capacity in SUPPORT) && facets.isEmpty() && spec.magnitudes.isEmpty() &&
                spec.archetypes == listOf("strength_general") && GENERAL_STRENGTH.containsMatchIn(AmbitionText.fold(spec.phrase)) -> "strength"
            else -> null
        } ?: return null
        return CapacitySelection(capacity, facets, "$SCOPE:$kind", null, mapOf("kind" to kind))
    }

    fun handles(s: CapacitySelection) = s.scopeId?.startsWith("$SCOPE:") == true

    fun descriptor(s: CapacitySelection): PathMethod? {
        if (!handles(s) || s.capacityId !in CAPACITIES || s.metric != null) return null
        val kind = s.conditions["kind"] ?: return null
        if (s.conditions.keys != setOf("kind") || s.scopeId != "$SCOPE:$kind") return null
        val lift = kind.removePrefix("lift:").takeIf { kind.startsWith("lift:") }?.let { id -> LIFTS.map { it.second }.firstOrNull { it.exercise == id } ?: return null }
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

    /** Meilleur maximum estimé (Epley) sur les séries réellement saisies des 8 dernières semaines. */
    fun estimatedMax(input: Input, exercise: String, now: Long): Pair<Double, List<SourceRef>>? {
        val sets = input.activities.filter { it.at in (now - 56 * DAY)..now && ActivityFacts.isCompleted(it) }.flatMap { a ->
            a.sets.filter { s -> s.exercise == exercise && s.at <= now && s.reps != null && s.reps!! in 1..10 && s.load.kg != null &&
                s.load.kind in setOf(LoadKind.BAR_TOTAL, LoadKind.OBJECT, LoadKind.MACHINE) && s.load.kg!!.isFinite() && s.load.kg!! > 0 }.map { a to it }
        }
        val best = sets.maxByOrNull { (_, s) -> s.load.kg!! * (1 + s.reps!! / 30.0) } ?: return null
        val (a, s) = best
        return s.load.kg!! * (1 + s.reps!! / 30.0) to listOf(SourceRef("activity", a.id, null, a.at), SourceRef("set", s.id, null, s.at))
    }

    private fun round25(kg: Double) = floor(kg / 2.5 + 1e-6) * 2.5

    private fun template(pack: Pack, id: String) = pack.templates.firstOrNull { it.id == id }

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
        val foundation = template(f.pack, "foundation")
        if (!kind.startsWith("lift:")) {
            val ids = when (kind) {
                "body" -> listOf("foundation", "easy_run", "legs")
                "strength" -> listOf("foundation", "legs", "mobility")
                else -> listOf("easy_run", "foundation")
            }
            val plans = ids.mapNotNull { template(f.pack, it) }.filter { plan ->
                plan.id != "easy_run" || input.settings.easyPace != null
            }.map { it.copy(id = "${method.id}-${it.id}", reasons = it.reasons + method.limitsFr.first()) }
            return if (plans.isEmpty()) offer(listOf("Aucun gabarit de séance disponible dans le catalogue."))
            else offer(emptyList(), plans, listOf(methodSource),
                if (input.settings.easyPace == null) listOf("Déclare ton allure facile dans les réglages pour recevoir aussi les sorties d’endurance.") else emptyList())
        }
        val lift = LIFTS.map { it.second }.first { it.exercise == kind.removePrefix("lift:") }
        val missing = lift.equipment.filter { id -> input.equipment.none { it.id == id && it.confirmed } }
        if (missing.isNotEmpty()) {
            val names = missing.map { id -> f.pack.equipment.firstOrNull { it.id == id }?.name ?: id }
            return offer(listOf("Pour le ${lift.nameFr}, confirme d’abord ce matériel dans Matériel : ${names.joinToString(", ")}."))
        }
        val target = r.target?.takeIf { it.kind == Magnitude.Kind.LOAD && it.unit == "kg" }?.value?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
        val estimate = estimatedMax(input, lift.exercise, f.at)
        val warmup = foundation?.steps?.filter { it.block == Block.WARMUP }.orEmpty()
        val cooldown = foundation?.steps?.filter { it.block == Block.COOLDOWN }.orEmpty()
        val core = foundation?.steps?.filter { it.block == Block.CORE }.orEmpty()
        val (main, reasons, measures) = if (estimate == null) Triple(
            Step("v11-${lift.exercise}-repere", lift.exercise, Block.MAIN, 4, 5, load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar20"),
                rest = 150, rir = 3,
                instruction = "Séance de repères : commence barre seule, puis monte par paliers. Garde la charge qui laisse 2 à 3 répétitions en réserve " +
                    "sur une série de 5, et saisis la charge réellement utilisée. Ce n’est pas un test maximal.",
                purpose = "Situer ton niveau actuel au ${lift.nameFr} sans le deviner."),
            listOf("Ton niveau au ${lift.nameFr} n’est pas encore connu : cette séance le situe, la suivante progressera depuis la charge saisie."),
            listOf("Saisis la charge et les répétitions de chaque série : elles fixent la progression."))
        else {
            val (max, _) = estimate
            val work = round25(max * 0.75).coerceAtLeast(20.0)
            val steps = generateSequence(round25(max * 1.05)) { it + 5.0 }.takeWhile { target != null && it < target }.take(4).toList()
            val path = if (target == null) "" else if (max >= target) " Ta cible de ${target.toInt()} kg est atteinte selon ton estimation : la prochaine étape est de la confirmer en séance."
                else " Paliers vers ${target.toInt()} kg : " + (steps.map { "${it.toInt()} kg" } + "${target.toInt()} kg").distinct().joinToString(" → ") + ", un palier toutes les 3 à 4 semaines environ."
            Triple(
                Step("v11-${lift.exercise}-travail", lift.exercise, Block.MAIN, 4, 5, load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar20"),
                    rest = 180, rir = 2,
                    instruction = "Repère indicatif : environ ${work.toInt()} kg au total, barre comprise (75 % de ton maximum estimé à ${max.toInt()} kg). " +
                        "Ajuste pour garder 2 répétitions en réserve, et saisis la charge réellement utilisée.",
                    purpose = "Progression de force au ${lift.nameFr}, depuis tes séries enregistrées."),
                listOf("Maximum estimé à partir de tes séries des 8 dernières semaines : ${max.toInt()} kg (estimation, pas un test).$path"),
                emptyList())
        }
        val plan = Plan("${method.id}-seance", "Force · ${lift.nameFr}", "strength", warmup + main + core + cooldown, reasons,
            calibration = estimate == null)
        val support = template(f.pack, "foundation")
            ?.let { it.copy(id = "${method.id}-${it.id}", reasons = it.reasons + "Équilibre la séance de force principale.") }
        return offer(emptyList(), listOfNotNull(plan, support), listOf(methodSource) + estimate?.second.orEmpty(), measures)
    }
}
