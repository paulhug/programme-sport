package com.programmesport.programme

import java.text.Normalizer
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * V1.1 — la fiche de programme : ce que la personne a demandé, en clair, objectif par objectif.
 *
 * « Perdre du poids (84 kg à 78 kg puis 72 kg), améliorer mon cardio, 25 tractions (actuellement 5),
 * 140 au développé couché (60-70 actuellement, pointe à 80 kg), améliorer mon grip, passer de 5:55/km
 * à 5:10-5:05/km, échéance au 30/03/2027 ».
 *
 * Lecture déterministe (hors ligne, sans IA) des formes fréquentes ; chaque objectif garde son point de
 * départ déclaré, sa cible et un avis de réalisme chiffré. Rien n'est inventé : une valeur absente reste absente.
 */
object ProgramSheet {

    enum class Kind { BODY_WEIGHT, LIFT, REPS, PACE, GRIP, CARDIO, TIME, DISTANCE }
    enum class Realism { REALISTIC, AMBITIOUS, UNLIKELY, UNKNOWN }

    data class Goal(val kind: Kind, val labelFr: String, val start: Double? = null, val peak: Double? = null,
        val targets: List<Double> = emptyList(), val unit: String = "", val exercise: String? = null,
        val realism: Realism = Realism.UNKNOWN, val realismFr: String? = null, val milestoneFr: String? = null, val windowSeconds: Int? = null)

    data class Sheet(val goals: List<Goal>, val deadline: LocalDate?, val weeks: Int?) {
        fun summaryFr(): String = buildString {
            append("Ton programme")
            deadline?.let { append(" jusqu'au ${it.dayOfMonth.toString().padStart(2, '0')}/${it.monthValue.toString().padStart(2, '0')}/${it.year}") }
            weeks?.let { append(" ($it semaines)") }
            append(" :")
            goals.forEach { g -> append("\n• ").append(lineFr(g)) }
        }
    }

    fun lineFr(g: Goal): String {
        fun n(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.FRANCE, "%.1f", v)
        fun pace(s: Double) = "${s.toInt() / 60}:${(s.toInt() % 60).toString().padStart(2, '0')}/km"
        fun time(s: Double) = if (s >= 60) "${s.toInt() / 60} min" + (if (s.toInt() % 60 != 0) " ${s.toInt() % 60} s" else "") else "${s.toInt()} s"
        fun dist(m: Double) = if (m >= 1000) n(m / 1000) + " km" else n(m) + " m"
        val fmt: (Double) -> String = when (g.kind) { Kind.PACE -> ::pace; Kind.TIME -> ::time; Kind.DISTANCE -> ::dist
            else -> { v -> n(v) + if (g.unit.isNotEmpty()) " ${g.unit}" else "" } }
        val from = g.start?.let(fmt)
        val to = g.targets.joinToString(" puis ", transform = fmt)
        val base = when {
            from != null && to.isNotEmpty() -> "${g.labelFr} : $from → $to"
            to.isNotEmpty() -> "${g.labelFr} : objectif $to"
            from != null -> "${g.labelFr} : départ $from, à améliorer"
            else -> "${g.labelFr} : à améliorer"
        } + (g.peak?.let { " (pointe ${fmt(it)})" } ?: "")
        return base + (g.windowSeconds?.let { " en ${time(it.toDouble())}" } ?: "") + (g.realismFr?.let { " — $it" } ?: "")
    }

    private fun fold(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .replace('’', '\'')
    private fun num(s: String) = s.replace(',', '.').toDoubleOrNull()

    private val DATE = Regex("""(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})""")
    private val PACE = Regex("""(\d{1,2})[:,.h'](\d{2})\s*(?:/|min/|min\s*/|par\s*)?\s*km""")
    private val RUN_IN = Regex("""\b(?:courir|course)\b\D{0,20}?(\d+(?:[.,]\d+)?)\s*km\s+en\s+(?:(\d{1,2})\s*h\s*(\d{1,2})?|(\d{1,3})\s*min(?:utes?)?\b)""")
    private val BENCH_VARIANT_NAME = Regex("""developpe\w* couch|\bbench press\b""")

    /** Legacy phrase interpretation, used before a canonical Goal exists. */
    fun parse(phrase: String, today: LocalDate, catalog: List<com.programmesport.Exercise> = emptyList()): Sheet =
        parseWithCalendar(phrase,today,catalog,citedDeadlines(phrase).firstOrNull { it.isAfter(today) })

    /** The effective Goal fields are authoritative, including a deliberately absent deadline. */
    fun read(effectiveGoal: com.programmesport.Goal, today: LocalDate,
        catalog: List<com.programmesport.Exercise> = emptyList(), zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Sheet =
        parseWithCalendar(effectiveGoal.name,today,catalog,
            effectiveGoal.deadline?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() })

    /** Explicit written dates only. No relative horizon or timestamp is invented. */
    fun citedDeadlines(phrase: String): List<LocalDate> = DATE.findAll(fold(phrase)).mapNotNull { m -> runCatching {
        LocalDate.of(m.groupValues[3].toInt(),m.groupValues[2].toInt(),m.groupValues[1].toInt())
    }.getOrNull() }.distinct().toList()

    private fun parseWithCalendar(phrase: String, today: LocalDate, catalog: List<com.programmesport.Exercise>,
        deadline: LocalDate?): Sheet {
        val f = fold(com.programmesport.ExplicitNumericCorrections.read(phrase).effectiveText)
        val weeks = deadline?.let { ChronoUnit.DAYS.between(today, it).toInt() / 7 }
        val clauses = f.split(Regex("""[;\n]|\.(?!\d)|,(?=\s*(?:ameliorer|faire|passer|perdre|soulever|courir|atteindre|gagner|\d+\s*tractions))|\s+et\s+(?=(?:ameliorer|faire|passer|perdre|soulever|courir|atteindre|gagner)\b)"""))
            .flatMap { splitComposed(it, catalog) }
            .map { it.trim() }.filter { it.isNotEmpty() }
        val goals = mutableListOf<Goal>()
        for (c in clauses) {
            val before = goals.size
            // Une proposition peut porter plusieurs objectifs (« améliorer mon grip et passer de 5:55 à 5:05/km »).
            run {
                if (Regex("""perdre du poids|maigrir|\bpoids\b|perdre \d+ ?kg|stabiliser""").containsMatchIn(c) && !Regex("""couch|squat|souleve""").containsMatchIn(c)) {
                    val kgs = Regex("""(\d{2,3}(?:[.,]\d)?)\s*kg""").findAll(c).mapNotNull { num(it.groupValues[1]) }.filter { it in 30.0..300.0 }.toList()
                    // « atteindre 72 kg » names a target: the starting weight stays unknown until it is measured.
                    if (kgs.size == 1 && Regex("""atteindre|arriver a|descendre a|viser|objectif|revenir a""").containsMatchIn(c))
                        goals += Goal(Kind.BODY_WEIGHT, "Poids", null, null, kgs, "kg")
                    else if (kgs.isNotEmpty()) goals += weight(kgs.first(), kgs.drop(1), weeks)
                    else goals += Goal(Kind.BODY_WEIGHT, "Poids", unit = "kg")
                }
                if (Regex("""developpe\w* couch|\bbench\b|souleve\w* de terre|deadlift|\bsquat\b|developpe\w* militaire|strict press|overhead press|rowing\s+(?:a\s+la\s+)?barre|tirage\s+(?:a\s+la\s+)?barre""").containsMatchIn(c)) {
                    val (exercise, label) = when {
                        "couch" in c || "bench" in c -> {
                            // The catalogue variant supplies identity only, never a load or level.
                            // Keep the historical generic/barbell label when no specific variant is known.
                            val named = CatalogMatch.find(c, catalog)?.takeIf { e ->
                                e.type == "strength" && (listOf(e.fr) + e.aliases).any {
                                    BENCH_VARIANT_NAME.containsMatchIn(fold(it))
                                }
                            }
                            if (named != null && named.id != "bench") named.id to named.fr
                            else "bench" to "Développé couché"
                        }
                        "terre" in c || "deadlift" in c -> "deadlift" to "Soulevé de terre"
                        "militaire" in c || "strict press" in c || "overhead press" in c -> "strict_press" to "Développé militaire"
                        "rowing" in c || "tirage" in c -> "bar_row" to "Rowing barre"
                        else -> "back_squat" to "Squat"
                    }
                    goals += lift(exercise, label, c, weeks)
                }
                if (Regex("""tractions?|pompes?|dips""").containsMatchIn(c)) {
                    val (exercise, label) = when {
                        Regex("traction").containsMatchIn(c) -> "pullup" to "Tractions"
                        Regex("pompe").containsMatchIn(c) -> "pushup" to "Pompes"
                        else -> "dips" to "Dips"
                    }
                    val target = Regex("""(\d{1,3})\s*(?:tractions?|pompes?|dips)""").find(c)?.groupValues?.get(1)?.let(::num)
                    val current = Regex("""(?:actuellement|actuel|aujourd'hui|en ce moment|j'en (?:suis|fais)|je suis|depart(?:\s+a)?|de base)\D{0,20}(\d{1,3})(?!\d|[.,:]\d|\s*(?:kg|kilos?|km|m\b|min|s\b|sec|h\b|/))""")
                        .find(c)?.groupValues?.get(1)?.let(::num)
                    // « tractions : actuellement 3, objectif 15 » : la cible est l'autre nombre.
                    val anyTarget = target ?: Regex("""(?<![\d.,:])(\d{1,3})(?![\d.,:]|\s*(?:kg|km|min|s\b|/))""").findAll(c)
                        .mapNotNull { num(it.groupValues[1]) }.firstOrNull { it != current }
                    // « passer de 5 tractions à 25 », « de 5 à 25 tractions » : la fourchette prime sur l'ordre des nombres.
                    val range = Regex("""\bde\s+(\d{1,3})\s*(?:[a-z]+\s+)?(?:a|jusqu'a|vers)\s+(\d{1,3})\b""").find(c)
                    if (range != null) goals += reps(exercise, label, num(range.groupValues[1]), num(range.groupValues[2]), weeks)
                    else goals += reps(exercise, label, current, anyTarget, weeks)
                    val window = Regex("""\ben\s+(\d{1,3})\s*(min(?:utes?)?|s(?:ec(?:ondes?)?)?)\b""").find(c)?.let {
                        it.groupValues[1].toIntOrNull()?.let { n -> if(it.groupValues[2].startsWith("min")) n * 60 else n }
                    }?.takeIf { it > 0 }
                    if(window != null) goals[goals.lastIndex] = goals.last().copy(windowSeconds=window,
                        realism=Realism.UNKNOWN,realismFr=null,milestoneFr=null)
                }
                if (Regex("""perdre du gras|composition corporelle|reduire.*masse grasse""").containsMatchIn(c) && goals.drop(before).none { it.kind == Kind.BODY_WEIGHT })
                    goals += Goal(Kind.BODY_WEIGHT, "Composition corporelle · repère à choisir")
                if (Regex("""\bgrip\b|prehension|poigne""").containsMatchIn(c)) goals += Goal(Kind.GRIP, "Grip (préhension)", exercise = "dead_hang")
                // « 5:10-5:05/km » : la première borne d'un intervalle porte aussi « /km ».
                val cp = c.replace(Regex("""(\d{1,2}[:,.h']\d{2})\s*-\s*(\d{1,2}[:,.h']\d{2})\s*(/\s*km|min\s*/\s*km)"""), "$1/km - $2/km")
                if (PACE.containsMatchIn(cp)) {
                    val paces = PACE.findAll(cp).map { it.groupValues[1].toInt() * 60.0 + it.groupValues[2].toInt() }.filter { it in 150.0..900.0 }.toList()
                    if (paces.isNotEmpty()) goals += pace(paces.first(), paces.drop(1), weeks)
                }
                // « courir 10 km en 45 minutes » : une allure cible (temps / distance), sans départ déclaré.
                else RUN_IN.find(c)?.let { m ->
                    val km = num(m.groupValues[1])
                    val seconds = (m.groupValues[2].toIntOrNull() ?: 0) * 3600 + (m.groupValues[3].toIntOrNull() ?: 0) * 60 +
                        (m.groupValues[4].toIntOrNull() ?: 0) * 60
                    val target = if (km != null && km > 0 && seconds > 0) Math.round(seconds / km).toDouble() else null
                    if (target != null && target in 150.0..900.0) goals += Goal(Kind.PACE, "Allure de course", targets = listOf(target), exercise = "run")
                }
                if (Regex("""cardio|endurance|souffle""").containsMatchIn(c)) goals += Goal(Kind.CARDIO, "Cardio")
            }
            // Toute autre proposition : un exercice du catalogue et ses grandeurs, quelle que soit l'écriture.
            // Même quand la proposition portait déjà un objectif (« perdre du poids et faire 30 burpees »).
            if (catalog.isNotEmpty() && goals.drop(before).none { it.exercise != null })
                generic(c, catalog, weeks)?.takeIf { g ->
                    !(g.exercise in setOf("run", "walk") && goals.drop(before).any { it.kind == Kind.PACE }) }?.let { goals += it }
        }
        // Optional creation answers are appended to the original phrase. Retain its targets and
        // attach a subsequent explicit departure only to the same axis. Conflicting supplemental
        // departures remain unknown; a later target is never treated as a level already reached.
        val combined = goals.groupBy { it.kind to it.exercise }.values.map { readings ->
            val first = readings.first()
            if (first.start != null) first else {
                val declared = readings.drop(1).filter { it.targets.isEmpty() }.mapNotNull { it.start }.distinct()
                first.copy(start = declared.singleOrNull())
            }
        }
        return Sheet(combined, deadline, weeks)
    }

    /** A coordination between named exercises starts a new goal, not a shared numeric context. */
    private fun splitComposed(clause: String, catalog: List<com.programmesport.Exercise>): List<String> {
        fun exercise(text: String): Boolean = CatalogMatch.find(text,catalog) != null ||
            Regex("""developpe\w* couch|\bbench\b|souleve\w* de terre|deadlift|\bsquat\b|developpe\w* militaire|strict press|overhead press|rowing\s+(?:a\s+la\s+)?barre|tirage\s+(?:a\s+la\s+)?barre|tractions?|pompes?|\bdips\b|\bgrip\b|prehension|poigne""")
                .containsMatchIn(text)
        val parts=mutableListOf<String>()
        var start=0
        for(separator in Regex("""\s+(?:et|ainsi que)\s+|,\s+""").findAll(clause)) {
            val depth=clause.take(separator.range.first).count { it=='(' } -
                clause.take(separator.range.first).count { it==')' }
            if(depth>0) continue
            val left=clause.substring(start,separator.range.first)
            val right=clause.substring(separator.range.last+1)
            if(exercise(left) && exercise(right)) {
                parts+=left
                start=separator.range.last+1
            }
        }
        return parts+clause.substring(start)
    }

    private val START = Regex("""actuellement|actuel|aujourd'hui|en ce moment|j'en (?:suis|fais)|je (?:fais|suis|tiens|cours|nage|rame|porte)|depart|de base""")
    private val PEAK = Regex("""record|pointe|max(?:imum)?|deja (?:fait|tenu|couru|reussi)|mon meilleur""")

    /** Une grandeur dite pour un exercice quelconque : départ, pointe et cible repérés par leurs mots, pas par leur ordre seul. */
    private fun generic(c: String, catalog: List<com.programmesport.Exercise>, weeks: Int?): Goal? {
        val e = CatalogMatch.find(c, catalog) ?: return null
        val label = CatalogMatch.shortName(e)
        data class V(val value: Double, val at: Int)
        val kg = Regex("""(\d+(?:[.,]\d+)?)\s*(?:kg|kilos?)\b""").findAll(c).mapNotNull { m -> num(m.groupValues[1])?.let { V(it, m.range.first) } }.toList()
        val time = Regex("""(\d+(?:[.,]\d+)?)\s*(min(?:utes?)?|s|sec(?:ondes?)?|h|heures?)\b(?!\s*/)""").findAll(c).mapNotNull { m ->
            num(m.groupValues[1])?.let { v -> V(v * when { m.groupValues[2].startsWith("h") -> 3600.0; m.groupValues[2].startsWith("min") -> 60.0; else -> 1.0 }, m.range.first) } }.toList()
        val dist = Regex("""(\d+(?:[.,]\d+)?)\s*(km|m|metres?)\b(?!\s*/)""").findAll(c).mapNotNull { m ->
            num(m.groupValues[1])?.let { v -> V(if (m.groupValues[2] == "km") v * 1000 else v, m.range.first) } }.toList()
        val bare = Regex("""(?<![\d.,:])(\d{1,3})(?![\d.,:]|\s*(?:kg|kilos?|km|m\b|min|s\b|sec|h\b|/|%))""").findAll(c)
            .mapNotNull { m -> num(m.groupValues[1])?.let { V(it, m.range.first) } }.toList()
        val (kind, values, unit) = when {
            kg.isNotEmpty() -> Triple(Kind.LIFT, kg, "kg")
            time.isNotEmpty() && e.type in setOf("core", "mobility") -> Triple(Kind.TIME, time, "s")
            dist.isNotEmpty() -> Triple(Kind.DISTANCE, dist, "m")
            time.isNotEmpty() -> Triple(Kind.TIME, time, "s")
            bare.isNotEmpty() -> Triple(Kind.REPS, bare, "")
            else -> return Goal(Kind.REPS, label, exercise = e.id)
        }
        val starts = START.findAll(c).map { it.range.last }.toList()
        val peaks = PEAK.findAll(c).map { it.range.last }.toList()
        // Un marqueur (« actuellement », « record ») ne porte que sur le premier nombre qui le suit.
        fun near(v: V, marks: List<Int>) = marks.any { m -> values.firstOrNull { it.at > m }?.let { it == v && v.at - m <= 25 } == true }
        val range = Regex("""\bde\s+(\d+(?:[.,]\d+)?)[^\d]{0,12}?\s+(?:a|à|vers)\s+(\d+(?:[.,]\d+)?)""").find(c)
        var start = values.firstOrNull { near(it, starts) }?.value
        val peak = values.firstOrNull { near(it, peaks) }?.value
        var target = values.firstOrNull { it.value != start && it.value != peak && !near(it, starts) && !near(it, peaks) }?.value
        if (range != null && start == null) { start = num(range.groupValues[1]); target = num(range.groupValues[2]) ?: target }
        val g = Goal(kind, label, start, peak, listOfNotNull(target), if (kind == Kind.REPS) "" else unit, e.id)
        return if (kind == Kind.LIFT) g.copy(realism = lift(e.id, label, c, weeks).realism, realismFr = lift(e.id, label, c, weeks).realismFr) else g
    }

    private fun weight(start: Double, targets: List<Double>, weeks: Int?): Goal {
        val first = targets.firstOrNull()
        val (realism, text) = if (first == null || weeks == null || weeks <= 0) Realism.UNKNOWN to null else {
            val rate = (start - first) / weeks
            when {
                rate <= 0.0 -> Realism.UNKNOWN to null
                rate <= 0.75 -> Realism.REALISTIC to "rythme sain (${"%.1f".format(java.util.Locale.FRANCE, rate)} kg/semaine)"
                rate <= 1.0 -> Realism.AMBITIOUS to "rythme soutenu (${"%.1f".format(java.util.Locale.FRANCE, rate)} kg/semaine), à surveiller"
                else -> Realism.UNLIKELY to "trop rapide pour l'échéance ; vise plutôt ${"%.0f".format(start - 0.75 * weeks)} kg à cette date"
            }
        }
        val second = targets.getOrNull(1)?.let { t -> if (weeks != null && first != null && (start - t) / weeks > 0.75)
            " ; ${t.toInt()} kg viendra après l'échéance, en continuant au même rythme" else null }
        return Goal(Kind.BODY_WEIGHT, "Poids", start, null, targets, "kg", realism = realism, realismFr = listOfNotNull(text, second?.trim(' ', ';')).joinToString(" ; ").ifEmpty { null })
    }

    private fun lift(exercise: String, label: String, clause: String, weeks: Int?): Goal {
        val kilograms = """\d{2,3}(?:[.,]\d+)?"""
        val range = Regex("""\bde\s+($kilograms)\s*(?:kg|kilos?)?\s+(?:[a-z]+\s+){0,3}?(?:a|jusqu'a|vers)\s+($kilograms)\b""").find(clause)
        val kgs = Regex("""($kilograms)(?:\s*-\s*($kilograms))?\s*(?:kg|kilos?)?""").findAll(clause).toList()
        val currentMatch = Regex("""($kilograms)(?:\s*-\s*($kilograms))?\s*(?:kg)?\s*(?:actuellement|actuel)|(?:actuellement|actuel|aujourd'hui|je (?:fais|souleve)|je suis a|j'en suis a|en ce moment|depart(?:\s+a)?|de base)\D{0,15}($kilograms)(?:\s*-\s*($kilograms))?""").find(clause)
        val current = currentMatch?.groupValues?.drop(1)?.filter { it.isNotEmpty() }?.mapNotNull(::num)?.maxOrNull()
            ?: range?.groupValues?.get(1)?.let(::num)
        val peakMatch = Regex("""(?:pointe|record|max(?:imum)?|pic)\D{0,10}($kilograms)""").find(clause)
        val peak = peakMatch?.groupValues?.get(1)?.let(::num)
        val used = setOfNotNull(currentMatch?.range, peakMatch?.range, range?.range)
        val target = range?.groupValues?.get(2)?.let(::num)
            ?: kgs.firstOrNull { m -> used.none { r -> m.range.first in r } }?.groupValues?.get(1)?.let(::num)
        // Une charge déjà soulevée (« j'ai fait 3 × 100 ») est un acquis : elle revient plus vite qu'une force nouvelle.
        val past = Regex("""(?:deja|fait|passe|souleve|reussi|tenu)\D{0,20}(?:\d\s*(?:x|fois|×|reps?|repetitions?)\s*(?:a\s*)?)?($kilograms)\s*(?:kg)?""").findAll(clause)
            .mapNotNull { num(it.groupValues[1]) }.filter { it != target }.maxOrNull()
        val known = listOfNotNull(peak, past).maxOrNull()
        val reference = known ?: current
        var realism = Realism.UNKNOWN; var text: String? = null; var milestone: String? = null
        if (reference != null && target != null && weeks != null && weeks > 0) {
            fun five(v: Double) = (Math.floor(v / 5.0) * 5.0).toInt()
            // Retour vers l'acquis : environ 6 semaines depuis la charge de reprise ; puis ~1,5 %/semaine, borné.
            val regain = if (known != null && current != null && current < known) minOf(weeks, 6) else 0
            val reachable = (reference * (1 + 0.015 * (weeks - regain))).coerceAtMost(reference * 1.4)
            val steps = listOfNotNull(known?.takeIf { regain > 0 }?.let { "${five(it)} kg vers la semaine $regain" },
                "${five(reachable)} kg à l'échéance si la progression tient").joinToString(", ")
            when {
                target <= reachable -> { realism = Realism.REALISTIC; text = "atteignable : $steps" }
                target <= reachable * 1.15 -> { realism = Realism.AMBITIOUS; text = "ambitieux : $steps" }
                else -> { realism = Realism.AMBITIOUS; text = "très ambitieux pour cette échéance, possible plus tard avec de la régularité. Paliers : $steps ; " +
                    "le rythme réel de tes séances ajustera la suite vers ${target.toInt()} kg"
                    milestone = "${five(reachable)} kg à l'échéance" }
            }
        }
        return Goal(Kind.LIFT, label, current, peak, listOfNotNull(target), "kg", exercise, realism, text, milestone)
    }

    private fun reps(exercise: String, label: String, current: Double?, target: Double?, weeks: Int?): Goal {
        var realism = Realism.UNKNOWN; var text: String? = null
        if (current != null && target != null && weeks != null && weeks > 0) {
            val reachable = current + weeks * 0.75 // environ 3 répétitions par mois
            when {
                target <= reachable -> { realism = Realism.REALISTIC; text = "atteignable" }
                target <= reachable * 1.3 -> { realism = Realism.AMBITIOUS; text = "ambitieux" }
                else -> { realism = Realism.UNLIKELY; text = "très ambitieux ; palier réaliste vers ${reachable.toInt()} d'ici l'échéance" }
            }
        }
        return Goal(Kind.REPS, label, current, null, listOfNotNull(target), "", exercise, realism, text)
    }

    private fun pace(start: Double, targets: List<Double>, weeks: Int?): Goal {
        val best = targets.minOrNull()
        var realism = Realism.UNKNOWN; var text: String? = null
        if (best != null && weeks != null && weeks > 0 && start > best) {
            val gainPerWeek = (start - best) / weeks
            when {
                gainPerWeek <= 2.5 -> { realism = Realism.REALISTIC; text = "atteignable avec de la régularité" }
                gainPerWeek <= 4.0 -> { realism = Realism.AMBITIOUS; text = "ambitieux" }
                else -> { realism = Realism.UNLIKELY; text = "très ambitieux pour l'échéance" }
            }
        }
        return Goal(Kind.PACE, "Allure de course", start, null, targets.sortedDescending(), "", "run", realism, text)
    }
}
