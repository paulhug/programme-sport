package com.programmesport

/**
 * Livre avoirdupois internationale : 1 lb = 0,45359237 kg, exactement.
 * L'unité dite reste l'unité d'origine. La valeur en kilogrammes est le produit, jamais un remplacement.
 */
object LoadUnits {
    const val POUND_TO_KILOGRAM = 0.45359237

    fun poundsToKilograms(pounds: Double): Double = pounds * POUND_TO_KILOGRAM
}

/**
 * Interpréteur local d'un texte déjà reconnu. Pas d'audio, pas de réseau, pas d'écriture.
 * Les nombres sont ceux du texte. Une unité non dite est signalée, pas devinée en silence.
 * Une livre dite est convertie avec [LoadUnits.POUND_TO_KILOGRAM] et reste en livres dans `load` et `unit`.
 * Toute proposition reste à confirmer avant une commande P4.
 */
object LoadUtteranceParser {
    fun parse(text: String, currentExerciseId: String? = null): LoadUtterance {
        val raw = text.trim()
        val ambiguities = mutableListOf<String>()
        if (raw.isEmpty()) {
            return utterance(raw, null, null, null, currentExerciseId, listOf("UNPARSED"))
        }
        val normalized = normalize(raw)
        val bodyweight = normalized.contains("poids du corps") || normalized.contains("bodyweight")
        val unit = when {
            bodyweight -> "bodyweight"
            Regex("""\b(livres?|lbs?|pounds?)\b""").containsMatchIn(normalized) -> "lb"
            Regex("""\b(kg|kilos?)\b""").containsMatchIn(normalized) -> "kg"
            else -> null
        }
        if (unit == "lb") ambiguities += "UNIT_LB"
        val numbers = numbersIn(normalized)
        var reps: Int? = null
        var load: Double? = null
        val explicitReps = Regex("""(\d+(?:\.\d+)?)\s*(?:repetitions|repetition|reps|rep)\b""").find(normalized)
        val explicitLoad = Regex("""(\d+(?:\.\d+)?)\s*(?:kg|kilos?|livres?|lbs?|pounds?)\b""").find(normalized)
        when {
            bodyweight -> {
                reps = (explicitReps?.groupValues?.get(1) ?: numbers.firstOrNull()?.toString())?.toDoubleOrNull()?.toInt()
                load = null
                if (reps == null) ambiguities += "REPS_ABSENT"
            }
            explicitReps != null && explicitLoad != null -> {
                reps = explicitReps.groupValues[1].toDouble().toInt()
                load = explicitLoad.groupValues[1].toDouble()
            }
            numbers.size >= 2 && Regex("""\b(a|x)\b""").containsMatchIn(normalized) -> {
                val first = numbers[0]
                val second = numbers[1]
                val smallLarge = (first <= 30 && second >= 40) || (second <= 30 && first >= 40)
                if (first <= 30 && second <= 30) {
                    ambiguities += "REP_RANGE"
                } else if (smallLarge) {
                    reps = minOf(first, second).toInt()
                    load = maxOf(first, second)
                    if (first > second) ambiguities += "ORDER_REVERSED"
                    if (unit == null) ambiguities += "DEFAULT_UNIT_KG"
                } else {
                    reps = first.toInt()
                    load = second
                    ambiguities += "AMBIGUOUS_ORDER"
                    if (unit == null) ambiguities += "DEFAULT_UNIT_KG"
                }
            }
            numbers.size == 1 && unit != null && !bodyweight -> {
                load = numbers[0]
                ambiguities += "REPS_ABSENT"
            }
            numbers.size == 1 -> {
                load = numbers[0]
                ambiguities += "REPS_ABSENT"
                ambiguities += "DEFAULT_UNIT_KG"
            }
            else -> ambiguities += "UNPARSED"
        }
        val resolvedUnit = when {
            bodyweight -> "bodyweight"
            unit != null -> unit
            load != null -> "kg"
            else -> null
        }
        if (currentExerciseId.isNullOrBlank()) ambiguities += "NO_CURRENT_EXERCISE"
        if (ambiguities.isEmpty()) ambiguities += "CONFIRM_BEFORE_WRITE"
        return utterance(raw, reps, load, resolvedUnit, currentExerciseId?.takeIf { it.isNotBlank() }, ambiguities.distinct())
    }

    private fun utterance(
        raw: String,
        reps: Int?,
        load: Double?,
        unit: String?,
        exerciseId: String?,
        ambiguities: List<String>,
    ): LoadUtterance {
        val kilograms = when (unit) {
            "kg" -> load
            "lb" -> load?.let(LoadUnits::poundsToKilograms)
            else -> null
        }
        val noted = ambiguities.distinct().toMutableList()
        if (unit == "lb" && kilograms != null && "CONVERTED_FROM_LB" !in noted) noted += "CONVERTED_FROM_LB"
        return LoadUtterance(
            raw = raw,
            reps = reps,
            load = load,
            unit = unit,
            kilograms = kilograms,
            exerciseId = exerciseId,
            ambiguities = noted,
            confirmationRequired = true,
            writes = false,
            networked = false,
            figures = listOfNotNull(
                reps?.let { UsedValue("reps", it.toDouble(), "repetitions", exerciseId, EpistemicNature.MEASUREMENT) },
                load?.let { UsedValue("load", it, unit ?: "absent", exerciseId, EpistemicNature.MEASUREMENT) },
                if (unit == "lb") UsedValue("pound_to_kilogram", LoadUnits.POUND_TO_KILOGRAM, "kg/lb", "DOCUMENTED_FACTOR", EpistemicNature.DECLARATION) else null,
                if (unit == "lb") UsedValue("kilograms", kilograms, "kg", "LB_TO_KG", EpistemicNature.DEDUCTION) else null,
            ),
        )
    }

    private fun normalize(text: String): String {
        var value = text.lowercase()
            .replace('’', '\'')
            .replace("à", " a ")
            .replace("×", " x ")
            .replace(Regex("\\s+"), " ")
            .trim()
        value = value.replace(Regex("""(\d+)\s+et\s+demi"""), "$1.5")
        value = replaceNumberWords(value)
        value = value.replace(Regex("""(\d+)\s+et\s+demi"""), "$1.5")
        return value
    }

    private fun numbersIn(text: String): List<Double> =
        Regex("""\d+(?:\.\d+)?""").findAll(text).map { it.value.toDouble() }.toList()

    private fun replaceNumberWords(text: String): String {
        val tokens = text.split(" ")
        val out = mutableListOf<String>()
        var index = 0
        while (index < tokens.size) {
            val parsed = readNumber(tokens, index)
            if (parsed == null) {
                out += tokens[index]
                index += 1
            } else {
                out += if (parsed.first % 1.0 == 0.0) parsed.first.toInt().toString() else parsed.first.toString()
                index = parsed.second
            }
        }
        return out.joinToString(" ")
    }

    private fun readNumber(tokens: List<String>, start: Int): Pair<Double, Int>? {
        val folded = parseToken(tokens[start])
        if (folded != null) {
            if (folded.second) return folded.first.toDouble() to start + 1
            return compound(tokens, start + 1, folded.first)
        }
        return null
    }

    /** Valeur, et vrai si le token est déjà complet (pas de suffixe à lire). */
    private fun parseToken(token: String): Pair<Int, Boolean>? {
        UNITS[token]?.let { return it to true }
        TENS[token]?.let { return it to false }
        val parts = token.split('-').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        var index = 0
        var base = 0
        if (parts[0] == "quatre" && index + 1 < parts.size && parts[1].startsWith("vingt")) {
            base = 80
            index = 2
            if (index >= parts.size) return base to true
        } else if (parts[0] == "soixante" && index + 1 < parts.size && parts[1] == "dix") {
            base = 70
            index = 2
        } else if (TENS.containsKey(parts[0])) {
            base = TENS.getValue(parts[0])
            index = 1
            if (index >= parts.size) return base to false
        } else {
            return null
        }
        if (index < parts.size && parts[index] == "et") index += 1
        if (index >= parts.size) return base to true
        val rest = parts.subList(index, parts.size).joinToString("-")
        val extra = UNITS[rest] ?: TEENS[rest] ?: return null
        val added = if ((base == 70 || base == 90) && extra >= 10) extra - 10 else extra
        return (base + added) to true
    }

    private fun compound(tokens: List<String>, index: Int, base: Int): Pair<Double, Int> {
        if (index >= tokens.size) return base.toDouble() to index
        val next = tokens[index]
        if (next == "et" && index + 1 < tokens.size) {
            val unit = UNITS[tokens[index + 1]]
            if (unit != null && unit < 10) return (base + unit).toDouble() to index + 2
        }
        val unit = UNITS[next]
        if (unit != null && unit < 10) return (base + unit).toDouble() to index + 1
        return base.toDouble() to index
    }

    private val UNITS = mapOf(
        "zero" to 0, "zéro" to 0, "un" to 1, "une" to 1, "deux" to 2, "trois" to 3, "quatre" to 4,
        "cinq" to 5, "six" to 6, "sept" to 7, "huit" to 8, "neuf" to 9, "dix" to 10, "onze" to 11,
        "douze" to 12, "treize" to 13, "quatorze" to 14, "quinze" to 15, "seize" to 16,
    )
    private val TEENS = mapOf(
        "dix" to 10, "onze" to 11, "douze" to 12, "treize" to 13, "quatorze" to 14, "quinze" to 15, "seize" to 16,
        "dix-sept" to 17, "dix-huit" to 18, "dix-neuf" to 19,
    )
    private val TENS = mapOf(
        "vingt" to 20, "trente" to 30, "quarante" to 40, "cinquante" to 50, "soixante" to 60,
    )
}

data class LoadUtterance(
    val raw: String,
    val reps: Int?,
    val load: Double?,
    val unit: String?,
    val kilograms: Double?,
    val exerciseId: String?,
    val ambiguities: List<String>,
    val confirmationRequired: Boolean,
    val writes: Boolean,
    val networked: Boolean,
    val figures: List<UsedValue>,
)
