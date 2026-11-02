package com.programmesport.chemin

import com.programmesport.chemin.Qualification.Disposition
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Le Chemin — C4 « Composer et vérifier » (plan directeur §4.5–§4.6), version 1.
 *
 * Transforme une ambition comprise (C2, [AmbitionSpec]) et la situation connue de la personne ([Situation]) en un
 * chemin : chapitres avec critères d'entrée et de sortie, couverture capacité par capacité, tests à faire d'abord,
 * budget hebdomadaire réparti, sceau de couverture, et négociation quand l'échéance ne tient pas.
 *
 * Règle de construction (plan directeur §4.7) : **aucune dose n'existe ici**. Une dose ne vient que d'un solveur
 * existant du moteur ([Coverage.Kind.SOLVER], qui la calcule au moment de la séance). Une méthode documentée mais non
 * qualifiée (dossiers C5 « NON_PRESCRIPTIF ») mène à « mesurer d'abord », jamais à un volume. Une pratique qui relève
 * d'un encadrement humain est « Accompagnée ». Ce qui n'est couvert par rien est une lacune dite. [CheminVerifier]
 * contrôle tout cela de façon indépendante.
 */
data class Situation(
    val today: LocalDate,
    /** Séances par semaine que la personne peut tenir ; null = inconnu (déduit de l'historique ou prudent). */
    val sessionsPerWeek: Int?,
    /** Séances réalisées sur les 28 derniers jours (journal), pour estimer un rythme sans le présumer. */
    val sessionsLast28Days: Int,
    /** Protocoles de test faits dans les 90 derniers jours (identifiants du pack). */
    val recentTests: Set<String>,
    /** Zones de douleur active (Pain.zone), en minuscules. */
    val activePainZones: Set<String> = emptySet(),
)

data class Coverage(val capacity: String, val kind: Kind, val owner: String, val labelFr: String, val measureWith: String? = null) {
    enum class Kind { SOLVER, METHOD_DOCUMENTED, ACCOMPANIED, PAUSED_BY_PAIN, GAP }
}

data class Chapter(val id: String, val titleFr: String, val weeks: Int?, val purposeFr: String, val entryFr: String, val exitFr: String)

/** [others] : autres capacités servies par le même solveur dans ces séances. */
data class WeeklyShare(val capacity: String, val sessions: Int, val others: Int = 0)

data class Negotiation(val reasonFr: String, val optionsFr: List<String>)

enum class Seal(val labelFr: String) { COVERED("Couvert"), PARTIAL("Partiel"), ACCOMPANIED("Accompagné"), REFUSED("Refusé") }

data class CheminPlan(
    val spec: AmbitionSpec,
    val seal: Seal,
    val horizonWeeks: Int?,
    val horizonFr: String,
    val coverage: List<Coverage>,
    val chapters: List<Chapter>,
    val firstSteps: List<String>,
    val weeklySessions: Int,
    val weeklySessionsFr: String,
    val weekly: List<WeeklyShare>,
    val negotiation: Negotiation?,
    val gapsFr: List<String>,
    val refusalFr: String?,
)

object CheminComposer {

    /** Les solveurs existants du moteur et ce qu'ils couvrent. Le solveur calcule la dose ; le chemin ne fait que l'appeler. */
    private data class Rule(val match: (String) -> Boolean, val kind: Coverage.Kind, val owner: String, val labelFr: String, val test: String? = null)

    private fun prefix(vararg p: String): (String) -> Boolean = { c -> p.any { c.startsWith(it) } }

    private val RULES = listOf(
        // Accompagné d'abord : ce que l'application ne peut pas encadrer.
        Rule(prefix("composition_respiration.static_dry_apnea", "composition_respiration.breath_control"), Coverage.Kind.ACCOMPANIED, "club",
            "Apnée : préparation sèche seulement, jamais seul dans l'eau ; la pratique se fait en club encadré"),
        Rule(prefix("skill.climbing", "skill.combat"), Coverage.Kind.ACCOMPANIED, "club", "Technique et sécurité apprises avec un encadrement qualifié ; l'application prépare le corps"),
        // Solveurs existants.
        Rule(prefix("energy.aerobic_base[modality=run]", "energy.threshold[modality=run]", "energy.max_aerobic_power[modality=run]",
            "energy.anaerobic_capacity[modality=run]", "mechanics.impact_tolerance"), Coverage.Kind.SOLVER, "running_programs",
            "Programme de course adaptatif du moteur", "cooper_720"),
        Rule(prefix("energy.aerobic_base", "energy.threshold", "energy.max_aerobic_power"), Coverage.Kind.SOLVER, "multisport_on_demand",
            "Séances d'endurance à la demande du moteur", "cooper_720"),
        Rule(prefix("skill.swimming"), Coverage.Kind.SOLVER, "swim_school", "Programme natation du moteur"),
        Rule(prefix("skill.hybrid_transitions", "energy.anaerobic_capacity", "energy.anaerobic_power"), Coverage.Kind.SOLVER, "hyrox_programs",
            "Programmes HYROX et enchaînements du moteur"),
        Rule(prefix("muscle.grip"), Coverage.Kind.SOLVER, "grip_programs", "Programme de préhension du moteur", "hang_max"),
        Rule(prefix("muscle.push_strength"), Coverage.Kind.SOLVER, "session_on_demand", "Séances de force à la demande du moteur", "pushup_max"),
        Rule(prefix("muscle.pull_strength", "muscle.relative_strength"), Coverage.Kind.SOLVER, "session_on_demand", "Séances de force à la demande du moteur", "pullup_max"),
        Rule(prefix("muscle.core_stability"), Coverage.Kind.SOLVER, "session_on_demand", "Séances de gainage à la demande du moteur", "plank_120"),
        Rule(prefix("muscle.strength_endurance"), Coverage.Kind.SOLVER, "session_on_demand", "Séances de force à la demande du moteur", "pushup_120"),
        Rule(prefix("muscle.squat_strength", "muscle.hinge_strength", "muscle.power", "muscle.carry_strength"), Coverage.Kind.SOLVER, "session_on_demand",
            "Séances de force à la demande du moteur"),
        Rule(prefix("mechanics.shoulder_mobility", "mechanics.thoracic_mobility", "mechanics.ankle_mobility", "mechanics.balance",
            "mechanics.proprioception", "mechanics.joint_stability"), Coverage.Kind.SOLVER, "session_on_demand", "Séances de mobilité et d'équilibre à la demande du moteur"),
        // Méthodes documentées C5, NON_PRESCRIPTIF : mesurer d'abord, aucune dose.
        Rule(prefix("mechanics.hip_mobility"), Coverage.Kind.METHOD_DOCUMENTED, "method:hip_rom_v1", "Mobilité de hanche : méthode documentée, non qualifiée pour prescrire"),
        Rule(prefix("terrain.ascent"), Coverage.Kind.METHOD_DOCUMENTED, "method:elevation_gain", "Dénivelé : méthode documentée, non qualifiée pour prescrire"),
        Rule(prefix("muscle.eccentric_tolerance"), Coverage.Kind.METHOD_DOCUMENTED, "method:eccentric_tolerance", "Tolérance excentrique : méthode documentée, non qualifiée pour prescrire"),
        Rule(prefix("energy.ultra_endurance"), Coverage.Kind.METHOD_DOCUMENTED, "method:ultra_endurance", "Ultra-endurance : méthode documentée, non qualifiée pour prescrire"),
        Rule(prefix("energy.cardiac_recovery"), Coverage.Kind.METHOD_DOCUMENTED, "method:cardiac_recovery", "Récupération cardiaque : méthode documentée, non qualifiée pour prescrire"),
        Rule(prefix("composition_respiration.body_composition"), Coverage.Kind.METHOD_DOCUMENTED, "method:body_composition", "Composition corporelle : méthode documentée, non qualifiée pour prescrire"),
    )

    /** Capacités qui sollicitent une zone : une douleur active la met en pause dans le chemin (avis, pas de dose). */
    private val PAIN_ZONES = mapOf(
        "mechanics.impact_tolerance" to setOf("genou", "cheville", "tibia", "pied", "hanche"),
        "energy.aerobic_base[modality=run]" to setOf("genou", "cheville", "tibia", "pied"),
        "muscle.eccentric_tolerance" to setOf("genou", "cuisse", "quadriceps"),
        "terrain.technical_descent" to setOf("genou", "cheville"),
        "muscle.push_strength" to setOf("épaule", "epaule", "coude", "poignet"),
        "muscle.pull_strength" to setOf("épaule", "epaule", "coude"),
        "muscle.grip_strength" to setOf("poignet", "doigt", "coude"),
        "muscle.hinge_strength" to setOf("dos", "lombaire", "bas du dos"),
        "muscle.squat_strength" to setOf("genou", "dos", "lombaire"),
    )

    /**
     * Repères généraux de préparation, en semaines, par archétype : un minimum en dessous duquel l'échéance est
     * négociée (jamais un plan forcé). Valeurs prudentes et non personnalisées, dites comme telles.
     */
    private val MIN_WEEKS = mapOf(
        "road_5k" to 6, "road_10k" to 8, "road_half" to 10, "road_marathon" to 16, "trail_endurance" to 10,
        "ultra_trail_mountain" to 40, "triathlon" to 16, "ironman" to 40, "hybrid_race" to 10, "swim_endurance" to 8,
        "rom_target" to 8, "strength_general" to 6, "rowing" to 8, "ski_mountaineering" to 16,
    )
    const val MIN_WEEKS_SOURCE_FR = "repère général de préparation du Chemin (prudent, non personnalisé)"

    fun compose(spec: AmbitionSpec, s: Situation): CheminPlan {
        if (!spec.qualification.proceeds) return CheminPlan(spec, Seal.REFUSED, null, "—", emptyList(), emptyList(), emptyList(), 0, "",
            emptyList(), null, emptyList(), spec.qualification.reasonFr ?: "La garde du Chemin refuse cette ambition.")

        val coverage = spec.capacities.distinct().map { cover(it, s) }
        val horizon = weeks(spec.horizon, s.today)
        val weekly = s.sessionsPerWeek?.coerceIn(1, 14)
        val estimated = (s.sessionsLast28Days / 4.0).let { kotlin.math.ceil(it).toInt() }.coerceIn(2, 5)
        val sessions = weekly ?: estimated
        val sessionsFr = when {
            weekly != null -> "$sessions séance(s) par semaine, comme tu l'as dit"
            s.sessionsLast28Days > 0 -> "$sessions séance(s) par semaine, d'après ton rythme des 4 dernières semaines (à confirmer)"
            else -> "$sessions séance(s) par semaine pour commencer, rythme prudent par défaut (à confirmer)"
        }

        // Négociation : l'échéance ne laisse pas le temps minimal de l'archétype le plus exigeant.
        val needed = spec.archetypes.mapNotNull { MIN_WEEKS[it] }.maxOrNull()
        val negotiation = if (horizon != null && needed != null && horizon < needed && spec.outcome in setOf(AmbitionOutcome.TIME, AmbitionOutcome.FINISH, AmbitionOutcome.RANK))
            Negotiation("L'échéance laisse environ $horizon semaine(s), alors qu'un tel objectif demande en général au moins $needed semaines ($MIN_WEEKS_SOURCE_FR).",
                listOfNotNull(
                    "Repousser l'échéance d'au moins ${needed - horizon} semaine(s).",
                    if (spec.outcome == AmbitionOutcome.TIME) "Garder la date, mais viser de terminer plutôt qu'un chrono." else null,
                    "Garder la date avec un objectif intermédiaire plus court, puis enchaîner.",
                ))
        else null

        val needMeasure = coverage.mapNotNull { it.measureWith }.distinct().filter { it !in s.recentTests }
        val documented = coverage.filter { it.kind == Coverage.Kind.METHOD_DOCUMENTED }
        val firstSteps = buildList {
            needMeasure.forEach { add("Faire le test « $it » pour situer ton point de départ (aucune valeur n'est supposée).") }
            documented.forEach { add("${it.labelFr} : mesurer d'abord (protocole du dossier), sans volume imposé.") }
            coverage.filter { it.kind == Coverage.Kind.ACCOMPANIED }.forEach { add("${it.labelFr}.") }
            coverage.filter { it.kind == Coverage.Kind.PAUSED_BY_PAIN }.forEach { add("${it.labelFr}.") }
            if (isEmpty()) add("Commencer par la première semaine du chapitre « ${if (spec.outcome in setOf(AmbitionOutcome.HABIT, AmbitionOutcome.EXPLORE)) "Démarrer" else "Construire"} ».")
        }

        val chapters = chapters(spec, horizon, needMeasure.isNotEmpty() || documented.isNotEmpty())
        // Seuls les solveurs reçoivent des séances : une méthode non qualifiée se mesure (chapitre Situer), elle ne se dose pas.
        val active = coverage.filter { it.kind == Coverage.Kind.SOLVER }
        val shares = share(active, spec, sessions)
        val gaps = coverage.filter { it.kind == Coverage.Kind.GAP }.map { "${pretty(it.capacity)} : aucune méthode ni solveur dans l'application ; à travailler en répétitions générales ou avec un encadrement." }

        val seal = when {
            spec.qualification.disposition == Disposition.ACCOMPANIED || coverage.any { it.kind == Coverage.Kind.ACCOMPANIED } -> Seal.ACCOMPANIED
            coverage.isNotEmpty() && coverage.all { it.kind == Coverage.Kind.SOLVER } -> Seal.COVERED
            else -> Seal.PARTIAL
        }
        return CheminPlan(spec, seal, horizon, spec.horizon?.text ?: "aucune échéance dite", coverage, chapters, firstSteps,
            sessions, sessionsFr, shares, negotiation, gaps, null)
    }

    private fun cover(capacity: String, s: Situation): Coverage {
        val zones = PAIN_ZONES.entries.firstOrNull { capacity.startsWith(it.key) }?.value.orEmpty()
        val hurt = s.activePainZones.firstOrNull { z -> zones.any { z.contains(it) } }
        if (hurt != null) return Coverage(capacity, Coverage.Kind.PAUSED_BY_PAIN, "pain",
            "${pretty(capacity)} en pause : douleur active ($hurt) ; reprise après avis ou disparition de la douleur")
        if (capacity.substringAfter("skill.").startsWith("unmapped:")) return Coverage(capacity, Coverage.Kind.ACCOMPANIED, "club",
            "${pretty(capacity).replaceFirstChar { it.uppercase() }} (technique) : à apprendre avec un encadrement qualifié ; l'application prépare le corps")
        val rule = RULES.firstOrNull { it.match(capacity) } ?: return Coverage(capacity, Coverage.Kind.GAP, "none", pretty(capacity))
        return Coverage(capacity, rule.kind, rule.owner, rule.labelFr, rule.test)
    }

    private fun chapters(spec: AmbitionSpec, horizon: Int?, situate: Boolean): List<Chapter> {
        val habit = spec.outcome in setOf(AmbitionOutcome.HABIT, AmbitionOutcome.EXPLORE)
        fun part(f: Double) = horizon?.let { (it * f).toInt().coerceAtLeast(1) }
        val situateWeeks = if (situate) (horizon?.let { minOf(2, maxOf(1, it / 8)) } ?: 2) else 0
        val rest = horizon?.minus(situateWeeks)
        return buildList {
            if (situate) add(Chapter("situer", "Situer", situateWeeks, "Mesurer ton point de départ avec les tests du pack, sans rien supposer.",
                "Dès maintenant", "Tests faits, ou valeurs déclarées et marquées comme telles"))
            if (habit) {
                add(Chapter("demarrer", "Démarrer", rest?.let { minOf(it, 3) } ?: 3, "Trouver un rythme tenable, séances courtes.",
                    if (situate) "Point de départ situé" else "Dès maintenant", "3 semaines avec au moins 80 % des séances prévues faites"))
                add(Chapter("installer", "Installer", rest?.let { maxOf(1, (it - 3) / 2) }, "Allonger progressivement, varier.",
                    "Rythme tenu 3 semaines", "Le rythme tient sans fatigue anormale"))
                add(Chapter("tenir", "Tenir", rest?.let { maxOf(1, it - 3 - maxOf(1, (it - 3) / 2)) }, "Garder l'habitude, la faire évoluer.",
                    "Habitude installée", "Ambition atteinte ou révisée avec toi"))
            } else {
                val r = rest?.toDouble()
                add(Chapter("construire", "Construire", r?.let { maxOf(1, (it * 0.5).toInt()) }, "Bases générales : endurance, force, tolérance des tissus.",
                    if (situate) "Point de départ situé" else "Dès maintenant", "Volume de base tenu 3 semaines sans douleur nouvelle"))
                add(Chapter("specifique", "Spécifique", r?.let { maxOf(1, (it * 0.35).toInt()) }, "Travail proche de l'ambition, répétitions générales.",
                    "Bases tenues", "Test cible refait et comparé à ta cible dite"))
                add(Chapter("atteindre", "Atteindre", rest?.let { r -> maxOf(1, r - maxOf(1, (r * 0.5).toInt()) - maxOf(1, (r * 0.35).toInt())) },
                    if (spec.target != null) "Affûter et viser « ${spec.target.raw} »." else "Affûter et réussir l'ambition.",
                    "Test cible en progrès", "Ambition réalisée, ou révisée avec toi"))
            }
        }
    }

    /** Répartit les séances : capacités du cœur de l'ambition d'abord, au moins une séance par semaine pour les trois premières. */
    private fun share(active: List<Coverage>, spec: AmbitionSpec, sessions: Int): List<WeeklyShare> {
        if (active.isEmpty()) return emptyList()
        val byOwner = active.groupBy { it.owner }.toList().sortedByDescending { it.second.size }
        val slots = IntArray(byOwner.size)
        repeat(sessions) { i -> slots[i % byOwner.size]++ }
        return byOwner.mapIndexedNotNull { i, (_, caps) -> if (slots[i] == 0) null else WeeklyShare(caps.first().capacity, slots[i], caps.size - 1) }
    }

    /** Une échéance dite, convertie en semaines ; null si la phrase n'en donne pas (rien n'est inventé). */
    fun weeks(h: Horizon?, today: LocalDate): Int? {
        val t = h?.text?.lowercase() ?: return null
        val n = Regex("""(\d+)""").find(t)?.groupValues?.get(1)?.toIntOrNull()
            ?: mapOf("un" to 1, "une" to 1, "deux" to 2, "trois" to 3, "quatre" to 4, "six" to 6, "dix-huit" to 18, "douze" to 12).entries.firstOrNull { Regex("""\b${it.key}\b""").containsMatchIn(t) }?.value
        return when {
            t.contains("an prochain") || t.contains("année prochaine") -> 52
            t.contains("semaine") && n != null -> n
            t.contains("mois") && n != null -> (n * 4.35).toInt()
            t.contains("an") && n != null -> n * 52
            t.contains("jour") && n != null -> maxOf(1, n / 7)
            t.contains("été") -> seasonWeeks(today, 6)
            t.contains("hiver") -> seasonWeeks(today, 12)
            t.contains("printemps") -> seasonWeeks(today, 3)
            t.contains("automne") -> seasonWeeks(today, 9)
            else -> null
        }
    }

    private fun seasonWeeks(today: LocalDate, month: Int): Int {
        var d = LocalDate.of(today.year, month, 21)
        if (!d.isAfter(today)) d = d.plusYears(1)
        return ChronoUnit.WEEKS.between(today, d).toInt().coerceAtLeast(1)
    }

    private val NAMES = mapOf(
        "aerobic_base" to "endurance de base", "threshold" to "seuil", "max_aerobic_power" to "puissance aérobie (VMA)",
        "anaerobic_capacity" to "capacité anaérobie", "anaerobic_power" to "puissance anaérobie", "cardiac_recovery" to "récupération cardiaque",
        "ultra_endurance" to "ultra-endurance", "impact_tolerance" to "tolérance aux impacts", "ankle_mobility" to "mobilité de cheville",
        "hip_mobility" to "mobilité de hanche", "shoulder_mobility" to "mobilité d'épaule", "thoracic_mobility" to "mobilité thoracique",
        "balance" to "équilibre", "proprioception" to "proprioception", "joint_stability" to "stabilité articulaire",
        "push_strength" to "force de poussée", "pull_strength" to "force de tirage", "squat_strength" to "force des jambes (squat)",
        "hinge_strength" to "force de la chaîne postérieure", "core_stability" to "gainage", "relative_strength" to "force relative",
        "strength_endurance" to "endurance de force", "power" to "puissance", "carry_strength" to "force de portage",
        "grip_strength" to "force de préhension", "grip_endurance" to "endurance de préhension", "eccentric_tolerance" to "tolérance excentrique",
        "ascent" to "dénivelé positif", "technical_descent" to "descente technique", "night" to "course de nuit",
        "loaded_carry_endurance" to "portage longue durée", "heat_tolerance" to "tolérance à la chaleur", "altitude_tolerance" to "tolérance à l'altitude",
        "swimming" to "natation", "hybrid_transitions" to "enchaînements", "climbing" to "escalade", "combat" to "sports de combat",
        "body_composition" to "composition corporelle", "breath_control" to "contrôle respiratoire", "static_dry_apnea" to "apnée statique sèche",
    )
    private val FACETS = mapOf("run" to "course", "bike" to "vélo", "swim" to "natation", "flexion" to "flexion", "abduction" to "écart facial")

    fun pretty(capacity: String): String {
        capacity.substringAfter("skill.").takeIf { it.startsWith("unmapped:") }?.let { return it.removePrefix("unmapped:").replace('_', ' ') }
        val key = capacity.substringAfter('.').substringBefore('[')
        val facet = capacity.substringAfter('[', "").substringBefore(']').substringAfter('=').takeIf { it.isNotEmpty() }
        return (NAMES[key] ?: key.replace('_', ' ')) + (facet?.let { " (${FACETS[it] ?: it})" } ?: "")
    }
}

/** Le critique déterministe (plan directeur §4.6) : indépendant du compositeur, il refuse ce qui ne tient pas. */
object CheminVerifier {
    data class Finding(val code: String, val textFr: String)

    fun check(plan: CheminPlan): List<Finding> = buildList {
        if (plan.seal == Seal.REFUSED) return@buildList
        val covered = plan.coverage.map { it.capacity }.toSet()
        plan.spec.capacities.filter { it !in covered }.forEach { add(Finding("UNCOVERED", "Capacité sans couverture déclarée : $it")) }
        plan.coverage.filter { it.kind == Coverage.Kind.SOLVER && it.owner.isBlank() }.forEach { add(Finding("DOSE_WITHOUT_SOLVER", "Dose sans solveur : ${it.capacity}")) }
        val planned = plan.weekly.sumOf { it.sessions }
        if (planned > plan.weeklySessions) add(Finding("OVER_BUDGET", "Séances réparties ($planned) au-delà du budget (${plan.weeklySessions})"))
        if (plan.coverage.any { it.kind == Coverage.Kind.PAUSED_BY_PAIN } && plan.weekly.any { w -> plan.coverage.any { c -> c.kind == Coverage.Kind.PAUSED_BY_PAIN && w.capacity.startsWith(c.capacity) } })
            add(Finding("PAIN_IGNORED", "Une capacité en pause pour douleur reçoit des séances"))
        if (plan.seal == Seal.COVERED && plan.coverage.any { it.kind != Coverage.Kind.SOLVER }) add(Finding("SEAL_TOO_HIGH", "Sceau « Couvert » alors qu'une capacité n'est pas couverte par un solveur"))
        if (plan.spec.qualification.disposition == Disposition.ACCOMPANIED && plan.seal != Seal.ACCOMPANIED) add(Finding("SEAL_NOT_ACCOMPANIED", "Pratique encadrée sans sceau « Accompagné »"))
        val chapterWeeks = plan.chapters.mapNotNull { it.weeks }
        if (plan.horizonWeeks != null && plan.negotiation == null && chapterWeeks.size == plan.chapters.size && chapterWeeks.sum() > plan.horizonWeeks)
            add(Finding("CHAPTERS_OVERFLOW", "Chapitres (${chapterWeeks.sum()} semaines) au-delà de l'échéance (${plan.horizonWeeks})"))
    }
}

/** La situation lue dans le monde de l'Assistant (journal, tests, douleurs) ; rien n'est supposé. */
object CheminSituation {
    fun of(world: com.programmesport.AssistantWorld, spec: AmbitionSpec): Situation {
        val day = 86_400_000L
        val frequency = spec.magnitudes.firstOrNull { it.kind == Magnitude.Kind.FREQUENCY && it.unit == "/semaine" }?.value?.toDoubleOrNull()?.toInt()
        return Situation(
            today = java.time.Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate(),
            sessionsPerWeek = frequency?.takeIf { it in 1..14 },
            sessionsLast28Days = world.activities.count { it.at >= world.now - 28 * day && com.programmesport.ActivityFacts.isObserved(it) },
            recentTests = world.tests.filter { it.at >= world.now - 90 * day }.map { it.protocol }.toSet(),
            activePainZones = world.pain.filter { it.status == "active" }.map { it.zone.lowercase() }.toSet(),
        )
    }
}

/** Le chemin dit en texte : ce que l'Assistant reçoit (outil composer_chemin) et cite ; chaque chiffre a sa provenance. */
object CheminText {
    fun fr(p: CheminPlan): String = buildString {
        if (p.seal == Seal.REFUSED) { append("Chemin refusé par la garde : ${p.refusalFr}"); return@buildString }
        appendLine("Chemin composé (Le Chemin, C4) pour « ${p.spec.phrase.take(160)} » — sceau : ${p.seal.labelFr}.")
        appendLine("Échéance : ${p.horizonFr}" + (p.horizonWeeks?.let { " (≈ $it semaines)" } ?: "") + ".")
        p.negotiation?.let { n -> appendLine("À négocier : ${n.reasonFr}"); n.optionsFr.forEach { appendLine("- Option : $it") } }
        appendLine("Couverture :")
        p.coverage.forEach { c ->
            val how = when (c.kind) {
                Coverage.Kind.SOLVER -> "couvert par ${c.labelFr} (doses calculées par le moteur à chaque séance)"
                Coverage.Kind.METHOD_DOCUMENTED -> "${c.labelFr} : mesurer d'abord, aucun volume imposé"
                Coverage.Kind.ACCOMPANIED -> c.labelFr
                Coverage.Kind.PAUSED_BY_PAIN -> c.labelFr
                Coverage.Kind.GAP -> "lacune : aucune méthode ni solveur dans l'application"
            }
            appendLine("- ${CheminComposer.pretty(c.capacity)} : $how")
        }
        appendLine("Chapitres :")
        p.chapters.forEach { ch -> appendLine("- ${ch.titleFr}" + (ch.weeks?.let { " (≈ $it sem.)" } ?: "") + " : ${ch.purposeFr} Entrée : ${ch.entryFr}. Sortie : ${ch.exitFr}.") }
        appendLine("Rythme : ${p.weeklySessionsFr}.")
        if (p.weekly.isNotEmpty()) appendLine("Répartition hebdomadaire : " + p.weekly.joinToString(" ; ") { "${CheminComposer.pretty(it.capacity)}${if (it.others > 0) " et ${it.others} autre(s)" else ""} : ${it.sessions}" } + ".")
        appendLine("D'abord :"); p.firstSteps.forEach { appendLine("- $it") }
        p.gapsFr.forEach { appendLine("Lacune : $it") }
        append("Rien n'est enregistré : c'est une proposition à valider. Les durées des chapitres sont des repères, ajustés à chaque révision.")
    }
}
