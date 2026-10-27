package com.programmesport

/**
 * L'arithmétique de la course, répondue exactement — par le moteur, jamais par le modèle.
 *
 * ## Pourquoi cette classe existe
 *
 * Deux des questions que la recette impose à l'Assistant sont purement arithmétiques :
 *
 *  · « Si je cours 5 km en 30 min, quelle est mon allure ? »
 *  · « Combien de temps pour 15 km à 4:33/km ? »
 *
 * Rien dans l'application ne les traitait. [FollowUpQueries] ne répond qu'à une question posée
 * **sur un objectif existant** (« combien de temps pour atteindre cet objectif »), et le reste
 * partait au modèle. Or c'est exactement ce qu'il ne faut pas faire : 15 km à 4:33/km font
 * 1 h 08 min 15 s, et un petit modèle de langage qui pose cette multiplication se trompe d'une
 * façon qu'aucun garde-fou de ce projet ne rattrape — parce qu'une phrase fausse est une phrase
 * bien formée.
 *
 * La répartition que ce produit s'est donnée est explicite : **le moteur déterministe reste la
 * source de vérité pour les calculs, le modèle sert à comprendre et à expliquer.** Cette classe
 * est la part « calcul » de cette phrase pour la famille de questions la plus courante qu'on
 * puisse poser à une application de course à pied.
 *
 * ## Comment le résultat est utilisé
 *
 * Deux usages, et la différence compte.
 *
 *  · **Le modèle est là** : le chiffre est joint à la requête comme un fait vérifié. Le modèle
 *    n'a plus à calculer, il a à expliquer — et la phrase qu'il rend porte le bon nombre.
 *  · **Le modèle n'est pas là, ou n'a pas abouti** : la phrase calculée est la réponse. Elle
 *    est juste, et c'est déjà une réponse utile plutôt qu'un aveu.
 *
 * ## Ce qu'elle refuse de faire
 *
 * Prédire. Elle convertit entre distance, durée et allure ; elle ne dit pas combien de temps
 * d'entraînement il faudrait pour tenir cette allure. Ce serait inventer une probabilité de
 * réussite, ce que les invariants de ce produit interdisent.
 *
 * Et elle refuse de deviner : il faut deux grandeurs et une question. Une phrase comme « j'ai
 * couru 5 km en 30 min » est une déclaration — elle appartient à l'extraction, pas ici.
 */
object PaceQuestions {

    enum class Conversion { PACE, DURATION, DISTANCE }

    data class Answer(val kind: Conversion, val sentence: String, val distanceM:Double?=null, val durationSeconds:Double?=null, val paceSecondsPerKm:Double?=null)

    /** Ce que la phrase demande. Sans marque d'interrogation, on ne répond pas. */
    private val asksPace = Regex(
        "quelle?\\s+(?:est\\s+)?(?:mon|ma|l['’]|la\\s+)?\\s*(?:allure|vitesse|rythme)|" +
            "[àa]\\s+quelle\\s+allure|allure\\s*\\?",
        RegexOption.IGNORE_CASE,
    )
    private val asksDuration = Regex(
        "combien\\s+de\\s+temps|quel\\s+(?:sera(?:it)?\\s+)?(?:mon\\s+)?(?:temps|chrono)|" +
            "en\\s+combien",
        RegexOption.IGNORE_CASE,
    )
    private val asksDistance = Regex(
        "quelle\\s+distance|combien\\s+de\\s+(?:km|kilom[èe]tres?)|jusqu['’]o[ùu]",
        RegexOption.IGNORE_CASE,
    )

    /**
     * « 4:33/km », « 6 min/km », « 4 min 33 au km », « 5:10 par kilomètre », et la façon dont les
     * coureurs l'écrivent dans un message : « 4'33 du kilo », « 4’33″ le km ».
     */
    private val pace = Regex(
        "(\\d{1,2})\\s*(?:[:.'’′]|\\s*min(?:ute)?s?\\s*)\\s*(\\d{2})?\\s*(?:''|\"|″|s\\b|sec(?:onde)?s?)?\\s*" +
            "(?:/|par|au|du|le)\\s*(?:k(?:ilo)?m(?:[èe]tre)?s?|kilos?)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** « 5 km », « 10,5 km », « 1500 m », « 15 bornes », « marathon », « semi ». */
    private val distance = Regex(
        "(\\d{1,3}(?:[.,]\\d{1,3})?)\\s*(km|kilom[èe]tres?|bornes?|m|m[èe]tres?)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val marathon = Regex("\\bmarathon\\b", RegexOption.IGNORE_CASE)
    private val halfMarathon = Regex("\\bsemi(?:[- ]marathon)?\\b", RegexOption.IGNORE_CASE)

    /** « 30 min », « 1h45 », « 1 h 45 min », « 1:08:15 », « 40 minutes ». */
    private val hms = Regex("(\\d{1,2}):(\\d{2}):(\\d{2})")
    private val hoursMinutes = Regex("(\\d{1,2})\\s*h(?:eures?)?\\s*(\\d{1,2})?", RegexOption.IGNORE_CASE)
    private val minutesOnly = Regex("(\\d{1,3})\\s*min(?:ute)?s?\\b", RegexOption.IGNORE_CASE)

    private const val MIN_PACE_SECONDS = 120.0
    private const val MAX_PACE_SECONDS = 1800.0
    private const val MIN_DISTANCE_M = 100.0
    private const val MAX_DISTANCE_M = 200_000.0
    private const val MIN_DURATION_S = 30.0
    private const val MAX_DURATION_S = 24 * 3600.0

    /**
     * La réponse exacte, ou `null` si la phrase ne pose pas une de ces trois questions avec de
     * quoi y répondre. `null` n'est pas un échec : c'est le cas normal d'une conversation.
     */
    fun resolve(text: String): Answer? {
        // L'allure d'abord : « 4:33/km » contient un motif de durée, et le lire comme une durée
        // ferait répondre à côté. On retire donc ce qui a été compris avant de chercher la suite.
        val paceMatch = pace.find(text)
        val paceSeconds = paceMatch?.let { seconds(it.groupValues[1], it.groupValues[2]) }
            ?.takeIf { it in MIN_PACE_SECONDS..MAX_PACE_SECONDS }
        val withoutPace = if (paceSeconds != null && paceMatch != null)
            text.removeRange(paceMatch.range) else text

        val distanceMatch = distance.find(withoutPace)
        val distanceM = when {
            distanceMatch != null -> metres(distanceMatch.groupValues[1], distanceMatch.groupValues[2])
            halfMarathon.containsMatchIn(withoutPace) -> 21_097.5
            marathon.containsMatchIn(withoutPace) -> 42_195.0
            else -> null
        }?.takeIf { it in MIN_DISTANCE_M..MAX_DISTANCE_M }
        val withoutDistance = if (distanceMatch != null && distanceM != null)
            withoutPace.removeRange(distanceMatch.range) else withoutPace

        val durationS = duration(withoutDistance)?.takeIf { it in MIN_DURATION_S..MAX_DURATION_S }

        return when {
            asksPace.containsMatchIn(text) && distanceM != null && durationS != null ->
                Answer(Conversion.PACE, paceSentence(distanceM, durationS),distanceM,durationS,durationS/(distanceM/1000))
            asksDuration.containsMatchIn(text) && distanceM != null && paceSeconds != null ->
                Answer(Conversion.DURATION, durationSentence(distanceM, paceSeconds),distanceM,distanceM/1000*paceSeconds,paceSeconds)
            asksDistance.containsMatchIn(text) && durationS != null && paceSeconds != null ->
                Answer(Conversion.DISTANCE, distanceSentence(durationS, paceSeconds),durationS/paceSeconds*1000,durationS,paceSeconds)
            else -> null
        }
    }

    private fun seconds(minutes: String, secondsPart: String): Double? {
        val m = minutes.toIntOrNull() ?: return null
        val s = if (secondsPart.isEmpty()) 0 else secondsPart.toIntOrNull() ?: return null
        if (s !in 0..59) return null
        return (m * 60 + s).toDouble()
    }

    private fun metres(value: String, unit: String): Double? {
        val amount = value.replace(',', '.').toDoubleOrNull() ?: return null
        val u = unit.lowercase()
        return if (u.startsWith("k") || u.startsWith("b")) amount * 1000 else amount
    }

    private fun duration(text: String): Double? {
        hms.find(text)?.let { m ->
            val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt(); val s = m.groupValues[3].toInt()
            if (mi < 60 && s < 60) return (h * 3600 + mi * 60 + s).toDouble()
        }
        hoursMinutes.find(text)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return@let
            val mi = m.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            if (h in 0..23 && mi in 0..59) return (h * 3600 + mi * 60).toDouble()
        }
        minutesOnly.find(text)?.let { m ->
            val mi = m.groupValues[1].toIntOrNull() ?: return@let
            return (mi * 60).toDouble()
        }
        return null
    }

    private fun paceSentence(distanceM: Double, durationS: Double): String {
        val perKm = durationS / (distanceM / 1000.0)
        val kmh = (distanceM / 1000.0) / (durationS / 3600.0)
        return "${km(distanceM)} en ${exact(durationS)}, " +
            "c'est une allure de ${RunningGoals.paceLabel(perKm)}, soit ${oneDecimal(kmh)} km/h."
    }

    private fun durationSentence(distanceM: Double, paceSeconds: Double): String {
        val total = (distanceM / 1000.0) * paceSeconds
        return "${km(distanceM)} à ${RunningGoals.paceLabel(paceSeconds)} demandent ${exact(total)}."
    }

    private fun distanceSentence(durationS: Double, paceSeconds: Double): String {
        val metres = (durationS / paceSeconds) * 1000.0
        return "En ${exact(durationS)} à ${RunningGoals.paceLabel(paceSeconds)}, " +
            "tu couvres ${km(metres)}."
    }

    /**
     * Une durée calculée, à la seconde près.
     *
     * [RunningGoals.durationLabel] arrondit à la minute, ce qui convient pour situer une
     * performance dans une liste : 15 km à 4:33/km y deviennent « 1 h 8 min ». Mais la question
     * posée ici est « combien de temps exactement », et rendre 1 h 8 min quand la réponse est
     * 1 h 08 min 15 s, c'est perdre précisément ce pour quoi on a écarté le modèle du calcul.
     * Deux formats pour deux usages, plutôt qu'un format élargi qui changerait tous les écrans.
     */
    private fun exact(totalSeconds: Double): String {
        val rounded = Math.round(totalSeconds).toInt().coerceAtLeast(0)
        val h = rounded / 3600
        val m = (rounded % 3600) / 60
        val s = rounded % 60
        return buildString {
            if (h > 0) {
                append("$h h ")
                append(m.toString().padStart(2, '0')).append(" min")
                if (s > 0) append(" ").append(s.toString().padStart(2, '0')).append(" s")
            } else if (m > 0) {
                append("$m min")
                if (s > 0) append(" ").append(s.toString().padStart(2, '0')).append(" s")
            } else {
                append("$s s")
            }
        }
    }

    private fun km(distanceM: Double): String {
        val value = java.math.BigDecimal.valueOf(distanceM / 1000)
            .setScale(3, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString().replace('.', ',')
        return "$value km"
    }

    private fun oneDecimal(value: Double): String =
        java.math.BigDecimal.valueOf(value).setScale(1, java.math.RoundingMode.HALF_UP)
            .toPlainString().replace('.', ',')
}
