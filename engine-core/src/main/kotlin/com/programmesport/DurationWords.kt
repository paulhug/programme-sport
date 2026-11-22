package com.programmesport

import java.text.Normalizer
import java.util.Locale

/**
 * La durée d'une séance telle qu'une personne l'écrit, en minutes (D-24, défaut vu en recette :
 * « un programme de 90 min » devenu 90 s ou 15 min). Une seule lecture pour tout le moteur.
 *
 * Reconnaît : « 90 min », « 90min », « 45 minutes », « 1h30 », « 1 h 30 », « 1h », « 2 heures »,
 * « 1 heure 30 », « 1h et demie », « une heure et demie », « une demi-heure », « trois quarts d'heure »,
 * « une heure », « vingt minutes », « cent quatre-vingts minutes », « deux heures trente ».
 * Nombres explicites de 0 à 999, chiffres ou mots ; accents, traits d'union et apostrophes normalisés.
 * Une allure par kilomètre reste une allure, jamais une durée de séance.
 */
object DurationWords {
    private val WORD_NUM = buildMap {
        val small = listOf("zero", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf",
            "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize", "dix sept", "dix huit", "dix neuf")
        fun underHundred(n: Int): String = when {
            n < 20 -> small[n]
            n < 70 -> listOf("", "", "vingt", "trente", "quarante", "cinquante", "soixante")[n / 10] +
                if (n % 10 == 0) "" else if (n % 10 == 1) " et un" else " " + small[n % 10]
            n < 80 -> "soixante" + if (n == 71) " et onze" else " " + small[n - 60]
            else -> "quatre vingt" + if (n == 80) "" else " " + small[n - 80]
        }
        fun add(text: String, n: Int) {
            put(text,n)
            put(text.replace(" et ", " "),n)
            if (text.endsWith("un")) {
                put(text.removeSuffix("un")+"une",n)
                put(text.replace(" et ", " ").removeSuffix("un")+"une",n)
            }
        }
        for (n in 0..999) {
            val text = if (n < 100) underHundred(n)
                else (if(n/100==1) "cent" else small[n/100]+" cent") +
                    if(n%100==0) "" else " "+underHundred(n%100)
            add(text,n)
            if(n>=200 && n%100==0) put(text+"s",n)
            if(n>=100 && n%100==80) put(text+"s",n)
        }
        put("quatre vingts",80)
        put("cent quatre vingts",180)
        for ((ten,word) in listOf(70 to "septante",80 to "huitante",80 to "octante",90 to "nonante"))
            for (unit in 0..9) add(word + if(unit==0) "" else if(unit==1) " et un" else " " + small[unit],ten+unit)
    }
    private val NUMBER_WORD = "zero|une?|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|onze|douze|treize|quatorze|quinze|seize|vingts?|trente|quarante|cinquante|soixante|septante|huitante|octante|nonante|cents?|mille|millions?|milliards?"
    private val WRITTEN_NUMBER = Regex("\\b(?:$NUMBER_WORD)\\b(?:[ -]+(?:et[ -]+)?(?:$NUMBER_WORD)\\b)*")
    private val HM = Regex("""\b(\d{1,2})\s*h(?:eures?)?\s*(?:et\s*)?(\d{1,2})(?:\s*(?:min|mn|minutes?))?\b(?!\s*(?:km|kilometres?|m\b|metres?\b|/|par\s+(?:km|kilometres?)))""")
    private val H_HALF = Regex("""\b(\d{1,2})\s*(?:h|heures?)\s*(?:et\s*)?demie?\b""")
    private val H_QUARTER = Regex("""\b(\d{1,2})\s*(?:h|heures?)\s*(et|moins)\s*(?:1|un|le)?\s*quart\b""")
    private val H = Regex("""\b(\d{1,2})\s*(?:h|heures?)\b(?!\s*(?:et\s*)?\d)""")
    private val MIN = Regex("""\b(\d{1,3})\s*(?:min|mn|minutes?)\b(?!\s*(?:/\s*|par\s+)(?:km|kilometres?))""")
    private val HALF_HOUR = Regex("\\bdemi[- ]?heure\\b")
    private val THREE_QUARTERS = Regex("\\btrois quarts? d.?\\s?heure\\b")
    private val QUARTER = Regex("\\bun quart d.?\\s?heure\\b")

    fun minutes(flat: String): Int? {
        val folded = Normalizer.normalize(flat.lowercase(Locale.ROOT),Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace('’', '\'').replace(Regex("[\\p{Pd}\\u2212]"), "-").replace(Regex("\\s+"), " ")
        // A maximal number phrase is replaced only as a whole: unsupported "mille vingt"
        // cannot silently become the suffix "vingt minutes".
        val numeric = WRITTEN_NUMBER.replace(folded) {
            WORD_NUM[it.value.replace('-', ' ').replace(Regex(" +"), " ")]?.toString() ?: it.value
        }
        // A dash before a number survives number-word normalization; it is never silently made positive.
        val negative = Regex("""(?:-|\bmoins\s+(?:de\s+)?)(?:\s*\d{1,3})\s*(?:(?:min|mn|minutes?)\b|h(?:eures?)?(?=\d|\b))""")
        if(negative.containsMatchIn(numeric)) return null
        HM.find(numeric)?.let {
            val tail=numeric.substring(it.range.last+1)
            if(Regex("""^\s*(?:(?:min|mn|minutes?)\s*)?(?:/|par\s+)\s*(?:km|kilometres?)\b""").containsMatchIn(tail)) return null
            return if(it.groupValues[2].toInt() in 0..59) it.groupValues[1].toInt()*60+it.groupValues[2].toInt() else null
        }
        H_HALF.find(numeric)?.let { return it.groupValues[1].toInt()*60+30 }
        H_QUARTER.find(numeric)?.let { return it.groupValues[1].toInt()*60 + if(it.groupValues[2]=="moins") -15 else 15 }
        if(Regex("""(?:-|\bmoins\s+)(?:1|un|le)?\s*quart\b""").containsMatchIn(numeric)) return null
        MIN.find(numeric)?.let { return it.groupValues[1].toInt() }
        if (THREE_QUARTERS.containsMatchIn(folded)) return 45
        if (HALF_HOUR.containsMatchIn(folded)) return 30
        if (QUARTER.containsMatchIn(folded)) return 15
        H.find(numeric)?.let { return it.groupValues[1].toInt()*60 }
        return null
    }
}
