package com.programmesport.chemin

import com.programmesport.chemin.Magnitude.Kind

/**
 * Lecture des grandeurs et de l'horizon d'une phrase. Règle d'or (plan directeur §4.7, C2 : « 0 chiffre absent de la
 * phrase ») : une grandeur n'existe que si son extrait figure tel quel dans la phrase. Les durées lexicales
 * d’apnée sont normalisées à partir des mots exprimés. Rien n'est déduit d'un format
 * d'événement ici (un marathon ne « fait » pas 42,195 km tant que la phrase ne le dit pas).
 */
internal object AmbitionMagnitudes {
    private const val NUM = """\d+(?:[.,]\d+)?"""
    private val SP = """[\s  ]*"""
    private val I = setOf(RegexOption.IGNORE_CASE)

    private data class Rule(val regex: Regex, val make: (MatchResult) -> Magnitude?)

    private fun n(s: String) = s.replace(',', '.').replace(Regex("[\\s  ]"), "")

    private val rules: List<Rule> = listOf(
        // 3:15:00 · 1:45:00
        Rule(Regex("""\b(\d{1,2}):(\d{2}):(\d{2})\b""")) { m -> Magnitude(Kind.TIME, m.value, "hms", m.value) },
        // 4:30/km (allure)
        Rule(Regex("""\b(\d{1,2}):(\d{2})${SP}/${SP}km\b""", I)) { m -> Magnitude(Kind.PACE, "${m.groupValues[1]}:${m.groupValues[2]}", "min/km", m.value) },
        // 3 h 15 · 1 h 20 · 2h45
        Rule(Regex("""\b(\d{1,2})${SP}h${SP}(\d{2})\b""", I)) { m -> Magnitude(Kind.TIME, "${m.groupValues[1]}:${m.groupValues[2]}:00", "hms", m.value) },
        // 2 h · 10h (durée)
        Rule(Regex("""\b(\d{1,3})${SP}h\b(?!${SP}\d)""", I)) { m -> Magnitude(Kind.DURATION, m.groupValues[1], "h", m.value) },
        // 45 minutes · 15 min · 2 minutes
        Rule(Regex("""\b(\d{1,4})${SP}(?:minutes?|min|mn)\b""", I)) { m -> Magnitude(Kind.DURATION, m.groupValues[1], "min", m.value) },
        // 60 s · 30 secondes · 90 s
        Rule(Regex("""\b(\d{1,4})${SP}(?:secondes?|sec|s)\b""", I)) { m -> Magnitude(Kind.DURATION, m.groupValues[1], "s", m.value) },
        // 1200 m D+ · 600 D+ · 500 m D+
        Rule(Regex("""\b(\d[\d\s  ]{0,6}\d|\d)${SP}(?:m${SP})?d\+""", I)) { m -> Magnitude(Kind.ELEVATION, n(m.groupValues[1]), "m", m.value) },
        // 42,195 km · 10 km · 1,5 km
        Rule(Regex("""\b($NUM)${SP}km\b""", I)) { m -> Magnitude(Kind.DISTANCE, n(m.groupValues[1]), "km", m.value) },
        // 1500 m · 2000 m · 100 m (pas « m D+ », déjà lu)
        Rule(Regex("""\b(\d[\d\s  ]{0,6}\d|\d)${SP}m\b(?!${SP}d\+)""", I)) { m -> Magnitude(Kind.DISTANCE, n(m.groupValues[1]), "m", m.value) },
        // 22,5 kg · 100 kg
        Rule(Regex("""\b($NUM)${SP}kg\b""", I)) { m -> Magnitude(Kind.LOAD, n(m.groupValues[1]), "kg", m.value) },
        // 3x12 · 3×8 · 10×90 s (séries × répétitions)
        Rule(Regex("""\b(\d{1,2})${SP}[x×]${SP}(\d{1,3})\b(?!${SP}(?:km|m|s|sec|min))""", I)) { m -> Magnitude(Kind.SETS, "${m.groupValues[1]}x${m.groupValues[2]}", "sets x reps", m.value) },
        // 5 reps · 100 reps · 8 tractions · 50 thrusters
        Rule(Regex("""\b(\d{1,4})${SP}(?:reps?|répétitions?|repetitions?|tractions?|pompes?|dips?|burpees?|thrusters?|squats?)\b""", I)) { m -> Magnitude(Kind.REPS, m.groupValues[1], "reps", m.value) },
        // 12 % · ±5 %
        Rule(Regex("""(\d{1,3})${SP}%""")) { m -> Magnitude(Kind.PERCENT, m.groupValues[1], "%", m.value) },
        // 28 °C
        Rule(Regex("""\b(\d{1,2})${SP}°${SP}c\b""", I)) { m -> Magnitude(Kind.TEMPERATURE, m.groupValues[1], "°C", m.value) },
        // 8 000 pas
        Rule(Regex("""\b(\d[\d\s  ]{0,6}\d|\d)${SP}pas\b""", I)) { m -> Magnitude(Kind.STEPS, n(m.groupValues[1]), "pas", m.value) },
        // 3×/semaine · 2x/semaine · 3 fois par semaine
        Rule(Regex("""\b(\d)${SP}(?:[x×]${SP}/${SP}|fois${SP}(?:par|/)${SP})(semaine|jour|mois)\b""", I)) { m -> Magnitude(Kind.FREQUENCY, m.groupValues[1], "/${m.groupValues[2].lowercase()}", m.value) },
        // Top 10 · Top 100
        Rule(Regex("""\btop${SP}(\d{1,4})\b""", I)) { m -> Magnitude(Kind.RANK, m.groupValues[1], "rang", m.value) },
        // 6a · 7b+ (cotation d'escalade)
        Rule(Regex("""\b([3-9][abc]\+?)\b""", I)) { m -> Magnitude(Kind.GRADE, m.groupValues[1].lowercase(), "cotation", m.value) },
    )

    fun read(phrase: String): List<Magnitude> {
        val taken = mutableListOf<IntRange>()
        val out = mutableListOf<Pair<Int, Magnitude>>()
        for (rule in rules) for (m in rule.regex.findAll(phrase)) {
            if (taken.any { it.first <= m.range.last && m.range.first <= it.last }) continue
            val mag = rule.make(m) ?: continue
            taken += m.range; out += m.range.first to mag
        }
        if (Regex("""\bapnee\b""").containsMatchIn(AmbitionText.fold(phrase))) {
            val lexical = listOf(
                Regex("""\bune\s+minute\s+trente\b(?![-\s]+(?:et|un|deux|trois|quatre|cinq|six|sept|huit|neuf|millisecondes?|\d)\b)""", I) to ("90" to "s"),
                Regex("""\bune\s+minute\b(?!\s+(?:dix|quinze|vingt|trente|quarante|cinquante|et|\d))""", I) to ("1" to "min")
            )
            for ((regex, value) in lexical) for (m in regex.findAll(phrase)) {
                if (taken.any { it.first <= m.range.last && m.range.first <= it.last }) continue
                taken += m.range
                out += m.range.first to Magnitude(Kind.DURATION, value.first, value.second, m.value)
            }
        }
        return out.sortedBy { it.first }.map { it.second }
    }

    private val horizons: List<Pair<Regex, Horizon.Kind>> = listOf(
        Regex("""l['’]an prochain|l['’]année prochaine""", I) to Horizon.Kind.DURATION,
        Regex("""dans${SP}(?:\d+|un|une|deux|trois|quatre|six|dix-huit)${SP}(?:ans?|mois|semaines?|saisons?)""", I) to Horizon.Kind.DURATION,
        Regex("""en${SP}\d+${SP}(?:semaines?|mois|jours)""", I) to Horizon.Kind.DURATION,
        Regex("""(?:cet|cette|ce|l['’])${SP}(?:été|hiver|automne|printemps|saison)(?:${SP}d['’]avant)?""", I) to Horizon.Kind.SEASON,
        Regex("""la même saison""", I) to Horizon.Kind.SEASON,
        Regex("""pendant${SP}(?:\d+|un|une|deux|trois|quatre|six|douze)${SP}(?:mois|semaines?|jours)""", I) to Horizon.Kind.PERIOD,
        Regex("""\b(?:\d+|quatre|trois|deux)${SP}semaines${SP}de${SP}régularité""", I) to Horizon.Kind.PERIOD,
    )

    fun horizon(phrase: String): Horizon? = horizons.firstNotNullOfOrNull { (r, k) -> r.find(phrase)?.let { Horizon(it.value, k) } }
}
