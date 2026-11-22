package com.programmesport.osmdata

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Faits lus dans la base locale « Données détaillées » (lecture seule, données OpenStreetMap publiques) : horaires, surface,
 * éclairage, difficulté. Les trois petites interfaces ci-dessous sont PROVISOIRES : elles se branchent sur les moteurs de
 * Mistral (OsmOpeningHours.isOpen, OsmPathSurface.unpaved, HikingDifficultyFr) dès que ceux-ci sont dans la branche de base.
 */

/**
 * TODO(Claude) : remplacer par `OsmOpeningHours.isOpen` (Mistral, lot 3) dès qu'il est dans claude/sharp-knuth-ox64hf.
 * Rend true / false, ou null quand les horaires ne sont pas lisibles : on ne dit jamais « ouvert » sans l'avoir lu.
 */
fun interface OpeningHoursChecker {
    fun isOpen(openingHours: String, at: ZonedDateTime): Boolean?

    companion object {
        val DEFAULT: OpeningHoursChecker = BasicOpeningHours
    }
}

/**
 * Sous-ensemble volontairement étroit de la syntaxe OSM : « 24/7 » et des règles « Mo-Fr 08:00-18:00,19:00-21:00; Sa 09:00-12:00 »
 * (jours seuls ou plages, créneaux simples ou de nuit, « off »). Tout le reste (mois, jours fériés, lever/coucher du soleil,
 * semaines) donne null. Une règle plus loin dans la liste remplace les précédentes pour les jours qu'elle nomme, comme en OSM.
 */
internal object BasicOpeningHours : OpeningHoursChecker {
    private val DAYS = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

    override fun isOpen(openingHours: String, at: ZonedDateTime): Boolean? {
        val raw = openingHours.trim()
        if (raw.isEmpty() || raw.length > 400) return null
        if (raw.equals("24/7", ignoreCase = true)) return true
        // day index -> créneaux (début, fin) en minutes ; une règle plus tardive remplace les jours qu'elle nomme.
        val byDay = HashMap<Int, List<Pair<Int, Int>>>()
        for (part in raw.split(';')) {
            val rule = part.trim()
            if (rule.isEmpty()) continue
            val m = Regex("""^([A-Za-z,\- ]+?)\s+(off|\d{1,2}:\d{2}\s*-\s*\d{1,2}:\d{2}(?:\s*,\s*\d{1,2}:\d{2}\s*-\s*\d{1,2}:\d{2})*)$""").find(rule)
                ?: return null
            val days = parseDays(m.groupValues[1]) ?: return null
            val slots = if (m.groupValues[2].equals("off", ignoreCase = true)) emptyList()
            else m.groupValues[2].split(',').map { slot ->
                val (a, b) = slot.trim().split('-').map { parseTime(it.trim()) ?: return null }
                a to b
            }
            days.forEach { byDay[it] = slots }
        }
        if (byDay.isEmpty()) return null
        val day = at.dayOfWeek.value - 1
        val minute = at.hour * 60 + at.minute
        fun open(slots: List<Pair<Int, Int>>?, previousDay: Boolean): Boolean = slots.orEmpty().any { (a, b) ->
            if (b > a) !previousDay && minute >= a && minute < b          // créneau dans la journée
            else if (previousDay) minute < b                              // suite d'un créneau de nuit commencé la veille
            else minute >= a                                              // début d'un créneau de nuit
        }
        return open(byDay[day], false) || open(byDay[(day + 6) % 7], true)
    }

    private fun parseTime(t: String): Int? {
        val p = t.split(':'); if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null; val m = p[1].toIntOrNull() ?: return null
        return if (h in 0..24 && m in 0..59) h * 60 + m else null
    }

    private fun parseDays(s: String): List<Int>? {
        val out = ArrayList<Int>()
        for (item in s.split(',')) {
            val t = item.trim()
            if (t.contains('-')) {
                val (a, b) = t.split('-').map { DAYS.indexOf(it.trim()) }.takeIf { it.size == 2 } ?: return null
                if (a < 0 || b < 0) return null
                var i = a; out += i; while (i != b) { i = (i + 1) % 7; out += i }
            } else { val i = DAYS.indexOf(t); if (i < 0) return null; out += i }
        }
        return out.distinct().takeIf { it.isNotEmpty() }
    }
}

/**
 * TODO(Claude) : remplacer par `OsmPathSurface.unpaved` (Mistral, lot 3). Vrai si le revêtement OSM est non revêtu
 * (sans bitume), faux s'il est revêtu, null s'il n'est pas renseigné ou pas classé.
 */
fun interface PathSurfaceClassifier {
    fun unpaved(surface: String?): Boolean?

    companion object {
        val DEFAULT: PathSurfaceClassifier = PathSurfaceClassifier { surface ->
            val s = surface?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return@PathSurfaceClassifier null
            when {
                s in UNPAVED -> true
                s in PAVED -> false
                else -> null
            }
        }
        private val UNPAVED = setOf("unpaved", "gravel", "fine_gravel", "compacted", "dirt", "earth", "ground", "grass", "sand", "mud", "pebblestone",
            "rock", "woodchips", "grass_paver", "snow", "ice")
        private val PAVED = setOf("paved", "asphalt", "concrete", "concrete:plates", "concrete:lanes", "paving_stones", "sett", "cobblestone",
            "metal", "wood", "unhewn_cobblestone", "bricks", "tartan", "rubber")
    }
}

/**
 * TODO(Claude) : remplacer par `HikingDifficultyFr` (Mistral). Le libellé français d'une échelle SAC (sac_scale OSM) ; null
 * si la valeur n'est pas une échelle connue.
 */
fun interface HikingDifficulty {
    fun labelFr(sacScale: String?): String?

    companion object {
        val DEFAULT: HikingDifficulty = HikingDifficulty { v ->
            when (v?.trim()?.lowercase()) {
                "hiking" -> "Randonnée (T1) : sentier facile"
                "mountain_hiking" -> "Randonnée en montagne (T2) : sentier à pente raide possible"
                "demanding_mountain_hiking" -> "Randonnée en montagne exigeante (T3) : passages exposés, mains parfois"
                "alpine_hiking" -> "Randonnée alpine (T4) : terrain exposé, souvent sans sentier"
                "demanding_alpine_hiking" -> "Randonnée alpine exigeante (T5) : escalade facile, expérience nécessaire"
                "difficult_alpine_hiking" -> "Randonnée alpine difficile (T6) : réservé aux alpinistes"
                else -> null
            }
        }
    }
}

/** Ce que la base locale sait d'un lieu : horaires, accès, frais, surface. Rien d'inventé : un champ absent reste null. */
data class LocalPlaceFacts(val name: String?, val kind: String, val openingHours: String?, val access: String?, val fee: String?,
    val surface: String?, val lit: String?)

/** Ce que la base locale sait d'un chemin : type, surface, difficulté (échelle SAC), éclairage, nom. */
data class LocalPathFacts(val highway: String?, val surface: String?, val sacScale: String?, val lit: String?, val name: String?)

data class LocalFacts(val place: LocalPlaceFacts?, val path: LocalPathFacts?) {
    val isEmpty get() = place == null && path == null
}

/**
 * Le revêtement et l'éclairage d'un tracé, mesurés sur la base locale. [unpavedShare] et [litShare] se comptent sur les points
 * dont la donnée est connue ; [knownShare] dit quelle part du tracé a une surface connue : en dessous, le chiffre est fragile.
 */
data class RouteSurfaceReading(val unpavedShare: Double?, val litShare: Double?, val matchedShare: Double, val knownSurfaceShare: Double)
