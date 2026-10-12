package com.programmesport

import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** Le niveau de prudence d'une douleur, du simple échange à l'urgence. */
enum class TriageLevel(val label: String) {
    EXPLORE("explorer avant de conclure"),
    CAUTION("prudence : adapter et surveiller"),
    CONSULT("faire examiner"),
    URGENT("consulter sans attendre"),
}

/**
 * Ce que le moteur sait d'une douleur annoncée, et le niveau de prudence qui en découle.
 *
 * [facts] sont prêts pour le modèle, chacun préfixé de sa nature (Observé, Déclaré, Calcul,
 * Consigne) ; [missing] sont les questions qui manquent pour raisonner ; [signals] les éléments
 * qui ont élevé le niveau.
 */
data class PainAssessment(
    val level: TriageLevel,
    val facts: List<String>,
    val missing: List<String>,
    val signals: List<String>,
)

/**
 * Un triage raisonné, pas un réflexe binaire (loi XI, conséquence 7).
 *
 * ## Ce qui était faux
 *
 * Jusqu'à la 0.42, une douleur rendait deux choses : « Enregistrer la douleur » et la consigne
 * « Pas de diagnostic médical, reste prudent ». Le modèle ne pouvait ni poser les questions qui
 * comptent, ni relier la douleur à l'historique, ni distinguer « mal à la cheville après une sortie »
 * de « douleur qui revient depuis trois semaines et apparaît maintenant à la marche ».
 *
 * ## Ce que fait le moteur
 *
 *  1. il lit les **signes déclarés** dans le message (mécanisme, évolution, douleur à la marche,
 *     au repos, la nuit, gonflement, appui impossible, signes neurologiques ou généraux) ;
 *  2. il cherche l'**historique de la zone** : combien de signalements, depuis quand ;
 *  3. il relie à la **charge récente** : volume de course, séances intenses avant les
 *     signalements ;
 *  4. il en tire un **niveau** et ce qui **manque** pour aller plus loin.
 *
 * Le modèle, lui, explique, pose les questions, propose des hypothèses PRUDENTES et hiérarchisées,
 * et dit quand consulter. Le niveau est du moteur : un petit modèle ne décide pas seul qu'une
 * douleur thoracique peut attendre.
 *
 * ## Ce qu'il ne fait pas
 *
 * Aucun diagnostic. Les règles ci-dessous sont des drapeaux de prudence courants en médecine du
 * sport (douleur nocturne ou de repos, appui impossible, aggravation, signes neurologiques,
 * douleur thoracique à l'effort), pas un arbre décisionnel clinique.
 */
object PainTriage {

    private const val DAY = 86_400_000L
    const val REPEAT_WINDOW_DAYS = 28
    const val REPEAT_COUNT = 3

    private fun has(flat: String, regex: String) = Regex(regex).containsMatchIn(flat)

    private val NEGATED = Regex("\\b(?:pas|sans|aucun|aucune|ni|jamais|plus de|pas de|pas d)\\s*(?:\\w+\\s+){0,2}$")

    /** Un signe présent et NON nié : « pas de gonflement » n'est pas un gonflement. */
    private fun present(flat: String, regex: String): Boolean = Regex(regex).findAll(flat).any { m ->
        !NEGATED.containsMatchIn(flat.substring(maxOf(0, m.range.first - 24), m.range.first))
    }

    private const val TRAUMA = "\\b(?:tordu|tordue|torsion|tourne|vrille|chute|tombe|tombee|choc|coup|cogne|craquement|craque|claque|" +
        "entorse|mal retombe|retombe|d un coup|brutalement|soudain|soudaine|soudainement)\\b"
    private const val GRADUAL = "\\b(?:progressivement|petit a petit|depuis (?:des|plusieurs|quelques) (?:jours|semaines|mois)|" +
        "depuis \\d+ (?:jours|semaines|mois)|de plus en plus|au fil des|a force)\\b"
    private const val WORSE = "\\b(?:de plus en plus|empire|s aggrave|aggrave|pire|plus fort|plus forte|augmente|ca ne passe pas|" +
        "ne passe pas|toujours la|revient encore|encore plus)\\b"
    private const val WALKING = "\\b(?:a la marche|en marchant|quand je marche|pour marcher|meme en marchant|des que je marche|marcher me fait)\\b"
    private const val REST_NIGHT = "\\b(?:au repos|la nuit|nocturne|me reveille|reveille la nuit|meme sans bouger|sans rien faire|en dormant)\\b"
    private const val SWELLING = "\\b(?:gonfle|gonflee|gonflement|enfle|enflee|oedeme|bleu|hematome|chaud|chaude|rouge|rougeur)\\b"
    private const val NO_WEIGHT = "\\b(?:impossible de poser|peux pas poser|ne peux pas poser|ne peux plus poser|impossible de marcher|" +
        "ne peux pas marcher|ne peux plus marcher|boite|boiter|je boite|en boitant|ne tient pas|deformation|deforme)\\b"
    private const val NEURO = "\\b(?:fourmillement|fourmillements|fourmille|engourdi|engourdie|engourdissement|perte de sensibilite|" +
        "insensible|perte de force|plus de force|lache|decharge electrique|irradie|descend dans la jambe|descend dans le bras)\\b"
    private const val GENERAL = "\\b(?:fievre|frissons|malaise|vertige|vertiges|perte de poids inexpliquee)\\b"
    private const val CARDIAC = "\\b(?:douleur (?:a la |dans la )?poitrine|douleur thoracique|serre la poitrine|oppression|" +
        "palpitations|coeur qui s emballe|essouffle anormalement|essoufflement anormal|essoufflement inhabituel|evanoui|syncope)\\b|" +
        "\\bmal (?:a|dans) la poitrine\\b"
    private const val DURATION = "\\bdepuis (\\d+|une|deux|trois|quatre|cinq|six) (jours?|semaines?|mois)\\b"

    fun assess(
        text: String,
        mentions: List<PainMention>,
        history: List<Pain>,
        activities: List<Activity>,
        now: Long,
        zone: ZoneId,
    ): PainAssessment {
        val flat = AssistantSignals.flatten(text)
        val facts = mutableListOf<String>()
        val signals = mutableListOf<String>()
        val zones = mentions.map { AssistantIntake.canonicalPainZone(it.zone) }.distinct()
        fun zoneLabel(z: String) = (BodyLocation.zones[z] ?: z).lowercase()

        // --- 1. Ce que la personne décrit ---------------------------------------------------
        val trauma = present(flat, TRAUMA)
        val gradual = present(flat, GRADUAL)
        val worse = present(flat, WORSE)
        val walking = present(flat, WALKING)
        val restNight = present(flat, REST_NIGHT)
        val swelling = present(flat, SWELLING)
        val noWeight = present(flat, NO_WEIGHT)
        val neuro = present(flat, NEURO)
        val general = present(flat, GENERAL)
        val cardiac = present(flat, CARDIAC)
        val denied = buildList {
            if (has(flat, SWELLING) && !swelling) add("pas de gonflement")
            if (has(flat, WALKING) && !walking) add("pas de douleur à la marche")
            if (has(flat, REST_NIGHT) && !restNight) add("pas de douleur au repos ni la nuit")
        }
        val weeks = durationWeeks(flat)
        val declared = buildList {
            if (trauma) add("apparition brutale ou traumatisme (torsion, choc, chute)")
            if (gradual) add("apparition progressive")
            weeks?.let { add("présente depuis environ ${if (it < 1) "quelques jours" else "${number(it)} semaine(s)"}") }
            if (worse) add("aggravation")
            if (walking) add("douleur à la marche")
            if (restNight) add("douleur au repos ou la nuit")
            if (swelling) add("gonflement, chaleur ou hématome")
            if (noWeight) add("appui difficile ou impossible")
            if (neuro) add("fourmillements, engourdissement ou perte de force")
            if (general) add("signes généraux (fièvre, malaise)")
            if (cardiac) add("douleur ou gêne thoracique, palpitations ou essoufflement inhabituel")
        }
        mentions.firstOrNull { it.intensity != null }?.intensity?.let { declaredIntensity -> facts += "Déclaré — intensité $declaredIntensity/10." }
        if (declared.isNotEmpty()) facts += "Déclaré — " + declared.joinToString(", ") + "."
        if (denied.isNotEmpty()) facts += "Déclaré — " + denied.joinToString(", ") + "."

        // --- 2. L'historique de la zone ----------------------------------------------------
        var repeated = false
        zones.forEach { z ->
            val reports = history.filter { AssistantIntake.canonicalPainZone(it.zone) == z && it.at <= now }.sortedBy { it.at }
            val window = reports.filter { now - it.at <= REPEAT_WINDOW_DAYS * DAY }
            // Le signalement de ce message compte : il n'est pas encore au journal.
            val count = window.size + 1
            if (reports.isEmpty()) facts += "Observé — aucune douleur ${at(z)} dans le journal : premier signalement."
            else {
                val first = window.firstOrNull() ?: reports.last()
                val span = ((now - first.at) / DAY).toInt()
                facts += if (window.isNotEmpty())
                    "Observé — douleur ${at(z)} signalée $count fois en $span jours, ce message compris (première le ${day(first.at, zone)})."
                else "Observé — douleur ${at(z)} déjà signalée le ${day(reports.last().at, zone)}, plus rien depuis."
                if (count >= REPEAT_COUNT) repeated = true
                reports.lastOrNull()?.intensity?.let { last ->
                    mentions.firstOrNull { AssistantIntake.canonicalPainZone(it.zone) == z }?.intensity?.let { nowIntensity ->
                        if (nowIntensity > last) facts += "Observé — intensité en hausse : $last/10 au dernier signalement, $nowIntensity/10 aujourd'hui."
                    }
                }
                // Après des séances intenses ? Lu seulement s'il y a assez de signalements pour en parler.
                if (window.size >= 2) {
                    val afterHard = window.count { p ->
                        activities.any { a -> a.at in (p.at - 2 * DAY)..p.at && (a.rpe ?: 0.0) >= 7.0 }
                    }
                    if (afterHard * 3 >= window.size * 2)
                        facts += "Observé — $afterHard des ${window.size} signalements enregistrés suivaient de moins de 48 h une séance intense (effort ≥ 7/10)."
                }
            }
        }

        // --- 3. La charge récente ----------------------------------------------------------
        val runs = activities.filter { it.sport == "run" && it.state == ActivityState.COMPLETED && it.at <= now }
        val recent = runs.filter { now - it.at <= 14 * DAY }.sumOf { it.distanceM ?: 0.0 } / 1000
        val before = runs.filter { now - it.at in (14 * DAY + 1)..(56 * DAY) }.sumOf { it.distanceM ?: 0.0 } / 1000 / 3
        if (recent > 0 && before > 0) {
            val change = ((recent / before - 1) * 100).roundToInt()
            facts += "Observé — course : ${number(recent)} km sur les 14 derniers jours, contre ${number(before)} km en moyenne par quinzaine avant " +
                "(${if (change >= 0) "+" else ""}$change %)."
            if (change >= 30) signals += "hausse récente du volume de course"
        }

        // --- 4. Le niveau ------------------------------------------------------------------
        val level = when {
            cardiac -> TriageLevel.URGENT.also { signals += "signes thoraciques ou cardiaques" }
            noWeight && trauma -> TriageLevel.URGENT.also { signals += "appui impossible après un traumatisme" }
            neuro && (worse || has(flat, "\\bperte de force\\b")) -> TriageLevel.URGENT.also { signals += "signes neurologiques" }
            noWeight || general || neuro -> TriageLevel.CONSULT.also { signals += "appui impossible, signes généraux ou neurologiques" }
            repeated && (worse || walking || restNight) -> TriageLevel.CONSULT.also { signals += "douleur qui revient et s'aggrave ou gagne la marche ou le repos" }
            restNight -> TriageLevel.CONSULT.also { signals += "douleur au repos ou nocturne" }
            trauma && swelling -> TriageLevel.CONSULT.also { signals += "traumatisme avec gonflement" }
            (weeks ?: 0.0) >= 3 && worse -> TriageLevel.CONSULT.also { signals += "douleur de plus de trois semaines qui s'aggrave" }
            repeated || worse || walking || swelling || (mentions.any { (it.intensity ?: 0) >= 6 }) ->
                TriageLevel.CAUTION.also { signals += "répétition, aggravation, douleur à la marche, gonflement ou intensité élevée" }
            else -> TriageLevel.EXPLORE
        }

        facts += when (level) {
            TriageLevel.EXPLORE -> "Consigne — niveau « ${level.label} » : pas assez d'éléments pour une hypothèse. Pose une ou deux questions " +
                "(les plus utiles parmi celles qui manquent) avant toute hypothèse ; tu peux donner des repères généraux de prudence."
            TriageLevel.CAUTION -> "Consigne — niveau « ${level.label} » : propose des hypothèses prudentes et hiérarchisées en disant ce qui les fonde, " +
                "conseille d'alléger ce qui déclenche la douleur, et dis quels signes devraient faire consulter."
            TriageLevel.CONSULT -> "Consigne — niveau « ${level.label} » (${signals.joinToString(", ")}) : explique pourquoi c'est préoccupant, " +
                "conseille d'arrêter ce qui déclenche la douleur (la course si elle est en cause) et de la faire examiner par un médecin ou un kinésithérapeute ; " +
                "une blessure de surcharge, y compris osseuse, fait partie des possibilités à éliminer si la douleur gagne la marche."
            TriageLevel.URGENT -> "Consigne — niveau « ${level.label} » (${signals.joinToString(", ")}) : dis clairement d'arrêter l'effort et de consulter " +
                "sans attendre (urgences ou 15 si la douleur est thoracique ou s'accompagne de malaise) ; pas d'adaptation de séance aujourd'hui."
        }

        val missing = buildList {
            if (!trauma && !gradual) add("comment c'est apparu : d'un coup (torsion, choc) ou progressivement")
            if (weeks == null && history.none { AssistantIntake.canonicalPainZone(it.zone) in zones }) add("depuis quand")
            if (!has(flat, WALKING) && !noWeight) add("si la douleur est présente à la marche ou à l'appui")
            if (!has(flat, SWELLING)) add("s'il y a un gonflement")
            if (!worse) add("si elle s'améliore ou s'aggrave")
            add("ce qui la déclenche (course, sauts, montée d'escaliers…)")
        }.take(if (level == TriageLevel.EXPLORE) 3 else 2)
        if (level != TriageLevel.URGENT && missing.isNotEmpty())
            facts += "À demander — " + missing.joinToString(" ; ") + "."
        return PainAssessment(level, facts, missing, signals)
    }

    /**
     * Une douleur thoracique, des palpitations, un malaise à l'effort : aucun de ces mots n'est une
     * « zone » du corps que [PainPhrases] reconnaisse, et le triage ne doit pourtant jamais les
     * laisser passer pour une question ordinaire.
     */
    fun cardiacAlarm(text: String): Boolean = present(AssistantSignals.flatten(text), CARDIAC)

    /**
     * Le message décrit-il la douleur dont on parle (apparition, durée, évolution, marche,
     * gonflement…) ? Sert à reprendre le triage quand la personne répond aux questions posées
     * sans renommer la zone : « c'est venu progressivement, pas de gonflement ».
     */
    fun describesSymptoms(text: String): Boolean {
        val flat = AssistantSignals.flatten(text)
        return listOf(TRAUMA, GRADUAL, WORSE, WALKING, REST_NIGHT, SWELLING, NO_WEIGHT, NEURO, DURATION).any { has(flat, it) }
    }

    /** « à la cheville », « à l'épaule », « au genou », « aux ischios » : la zone avec son article. */
    fun at(zone: String): String {
        val label = (BodyLocation.zones[zone] ?: zone).lowercase()
        return when {
            label.first() in "aeéèêiouyh" -> "à l'$label"
            zone in setOf("genou", "dos", "mollet", "coude", "poignet", "tibia", "thorax", "bras", "avant_bras", "pied", "cou", "bassin") -> "au $label"
            zone in setOf("ischios", "adducteurs", "fessiers", "abdos") -> "aux $label"
            else -> "à la $label"
        }
    }

    private fun durationWeeks(flat: String): Double? {
        val m = Regex(DURATION).find(flat) ?: return null
        val n = when (val raw = m.groupValues[1]) {
            "une" -> 1.0; "deux" -> 2.0; "trois" -> 3.0; "quatre" -> 4.0; "cinq" -> 5.0; "six" -> 6.0
            else -> raw.toDouble()
        }
        return when {
            m.groupValues[2].startsWith("jour") -> n / 7
            m.groupValues[2].startsWith("semaine") -> n
            else -> n * 4.3
        }
    }

    private fun day(at: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) }
}
