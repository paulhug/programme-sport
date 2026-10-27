package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * La recherche que le MODÈLE peut demander lui-même : `chercher_journal(theme, periode)`.
 *
 * ## Pourquoi
 *
 * Le moteur anticipe la recherche d'après la question (analyse, triage, reprise). Mais une
 * conversation va où elle veut : « et en août, j'avais couru combien ? », « est-ce que j'ai déjà eu
 * mal au genou ? ». La loi XI demande que le modèle puisse aller chercher dans l'historique quand
 * il en a besoin, plutôt que d'inventer ou de renoncer.
 *
 * ## Comment, sans rien ouvrir
 *
 * Le moteur prépare à chaque tour une petite **bibliothèque** de résumés, en lecture seule :
 * six thèmes × quatre périodes, chacun daté, sourcé, borné à [MAX_CHARACTERS]. Elle voyage avec la
 * conversation jusqu'au processus d'inférence, où l'outil se contente d'y lire. Le modèle n'a donc
 * ni accès à la base, ni requête libre, ni écriture : il choisit un tiroir parmi vingt-quatre, et
 * ce qu'il en tire devient une référence du garde-fou et apparaît dans « Voir pourquoi ».
 */
object JournalLookup {

    /**
     * L'outil est-il offert au modèle ? **Non depuis la mesure** : au banc 37032056871, Gemma 4 E2B
     * ne l'a appelé à aucun des 64 tours, y compris sur une comparaison construite pour l'y
     * pousser, et sa description coûtait environ 1 s de préparation par conversation (6,8 → 7,8 s
     * sur le CPU de CI). La recherche reste faite par le moteur ([anticipate]). Le mécanisme
     * (bibliothèque transportée, outil en lecture seule, résultats dans le garde-fou et « Voir
     * pourquoi ») est gardé pour un modèle qui saurait s'en servir — à remesurer avant de rallumer.
     */
    const val OFFERED_TO_MODEL = false

    const val TOOL_NAME = "chercher_journal"
    const val MAX_CHARACTERS = 1500
    private const val DAY = 86_400_000L

    val THEMES = listOf("douleurs", "course", "musculation", "mesures", "tests", "seances")
    val PERIODS = linkedMapOf("30j" to 30, "90j" to 90, "1an" to 365, "tout" to null)

    /** La description de l'outil, au format attendu par LiteRT-LM (OpenAPI). */
    val TOOL_DESCRIPTION: String = """{"name":"$TOOL_NAME","description":"Cherche dans le journal de la personne quand la réponse a besoin d'une donnée qui n'est ni dans le profil ni dans les notes : une période passée, un historique, une comparaison. Lecture seule. N'appelle pas cet outil pour une question générale.","parameters":{"type":"object","properties":{"theme":{"type":"string","enum":${THEMES.joinToString(",", "[", "]") { "\"$it\"" }},"description":"Ce qu'il faut chercher."},"periode":{"type":"string","enum":${PERIODS.keys.joinToString(",", "[", "]") { "\"$it\"" }},"description":"La période, en partant d'aujourd'hui."}},"required":["theme","periode"]}}"""

    fun key(theme: String, period: String) = "$theme|$period"

    /**
     * Ce que le MOTEUR cherche de lui-même pour une question sur l'historique : les thèmes que la
     * question nomme, à la période qu'elle désigne. Le modèle garde l'outil pour aller plus loin.
     */
    /** La question nomme-t-elle une période passée (mois, saison, « l'an dernier ») ? */
    fun namesPeriod(text: String): Boolean = Regex(
        "\\b(?:janvier|fevrier|mars|avril|mai|juin|juillet|aout|septembre|octobre|novembre|decembre|ete|printemps|automne|hiver|" +
            "l an dernier|l annee derniere|le mois dernier|derniers mois|il y a \\d+ (?:mois|semaines))\\b",
    ).containsMatchIn(AssistantSignals.flatten(text))

    fun anticipate(text: String): List<Pair<String, String>> {
        val flat = AssistantSignals.flatten(text)
        fun has(r: String) = Regex(r).containsMatchIn(flat)
        val themes = buildList<String> {
            if (has("\\b(?:mal|douleurs?|blesse|blessure|gene|tendinite|genou|cheville|hanche|epaule|dos|mollet|tibia)\\b")) add("douleurs")
            if (has("\\b(?:km|kilometres?|couru|course|courir|sorties?|allure|footing|fractionne)\\b")) add("course")
            if (has("\\b(?:kg|kilos|charges?|developpe|squat|souleve|soulevé|tractions?|muscu|musculation|series?)\\b")) add("musculation")
            if (has("\\b(?:sommeil|dormi|dors|poids|pese|frequence|fc|vfc|hrv|pas|mesures?)\\b")) add("mesures")
            if (has("\\b(?:test|tests|chrono|record|meilleur temps)\\b")) add("tests")
        }.ifEmpty { listOf("seances") }
        val period = when {
            has("\\b(?:deja|jamais|toujours|depuis le debut|mon meilleur|mon record|ma meilleure)\\b") -> "tout"
            has("\\b(?:janvier|fevrier|mars|avril|mai|juin|juillet|aout|septembre|octobre|novembre|decembre|l an dernier|l annee|derniers mois|il y a \\d+ mois|ete|printemps|automne|hiver|saison)\\b") -> "1an"
            has("\\b(?:cette semaine|la semaine derniere|ce mois|30 jours|dernieres semaines)\\b") -> "30j"
            else -> "90j"
        }
        return themes.take(2).map { it to (if (it == "douleurs" || it == "tests") (if (period == "30j") "90j" else "tout") else period) }
    }

    /** Read only the selected drawer. Failures stay failures for the capability boundary. */
    fun read(theme:String,period:String,world:AssistantWorld):String {
        require(theme in THEMES && period in PERIODS)
        return summary(theme,period,PERIODS.getValue(period),world,strict=true)
    }

    /** Les vingt-quatre résumés de ce tour. */
    fun library(world: AssistantWorld): Map<String, String> = buildMap {
        THEMES.forEach { theme -> PERIODS.forEach { (period, days) -> put(key(theme, period), summary(theme, period, days, world)) } }
    }

    /**
     * L'exécution de l'outil : lit les paramètres JSON du modèle, rend le résumé demandé, ou une
     * phrase qui dit ce qui est accepté. Jamais d'exception vers le moteur d'inférence.
     */
    fun execute(library: Map<String, String>, paramsJson: String): String {
        val params = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(paramsJson) as kotlinx.serialization.json.JsonObject }.getOrNull()
        fun field(name: String) = (params?.get(name) as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.lowercase()
        val theme = field("theme")?.let { t -> THEMES.firstOrNull { it == t || t.startsWith(it.take(5)) } }
        val period = field("periode") ?: field("period")
        val p = period?.let { q -> PERIODS.keys.firstOrNull { it == q } } ?: "90j"
        if (theme == null) return "Thème inconnu. Thèmes possibles : ${THEMES.joinToString(", ")}."
        return library[key(theme, p)] ?: "Rien de préparé pour ce thème et cette période."
    }

    private fun summary(theme: String, period: String, days: Int?, world: AssistantWorld, strict:Boolean=false): String {
        val now = world.now
        val from = days?.let { now - it * DAY } ?: Long.MIN_VALUE
        val label = when (period) { "30j" -> "30 derniers jours"; "90j" -> "90 derniers jours"; "1an" -> "12 derniers mois"; else -> "tout le journal" }
        val head = "Journal local — $theme, $label (aujourd'hui : ${date(now, world.zone)}) :"
        val body = runCatching {
            when (theme) {
                "douleurs" -> pains(world, from)
                "course" -> runs(world, from, days)
                "musculation" -> strength(world, from)
                "mesures" -> measures(world, from)
                "tests" -> tests(world, from)
                else -> sessions(world, from)
            }
        }.getOrElse { if(strict)throw it else listOf("lecture impossible : ${it.message ?: it.javaClass.simpleName}") }
        val text = if (body.isEmpty()) "$head rien dans le journal pour cette période." else head + "\n" + body.joinToString("\n") { "- $it" }
        return if (text.length <= MAX_CHARACTERS) text else text.take(MAX_CHARACTERS - 20).substringBeforeLast('\n') + "\n- (suite tronquée)"
    }

    private fun pains(world: AssistantWorld, from: Long): List<String> {
        val reports = world.pain.filter { it.at in from..world.now }.sortedByDescending { it.at }
        if (reports.isEmpty()) return emptyList()
        val byZone = reports.groupBy { AssistantIntake.canonicalPainZone(it.zone) }
            .map { (z, r) -> "${(BodyLocation.zones[z] ?: z).lowercase()} : ${r.size} signalement(s), du ${date(r.minOf { it.at }, world.zone)} au ${date(r.maxOf { it.at }, world.zone)}" }
        return byZone + reports.take(12).map { p ->
            "${date(p.at, world.zone)} · ${(BodyLocation.zones[AssistantIntake.canonicalPainZone(p.zone)] ?: p.zone).lowercase()}" +
                (if (p.side != "unknown") " ${p.side}" else "") + (p.intensity?.let { " · $it/10" }.orEmpty()) +
                (if (p.status == "resolved") " · résolue" else "") + (if (p.redFlag) " · signal d'alerte" else "")
        }
    }

    private fun done(world: AssistantWorld, from: Long) =
        world.activities.filter { ActivityFacts.isObserved(it) && it.at in from..world.now }

    private fun runs(world: AssistantWorld, from: Long, days: Int?): List<String> {
        val runs = done(world, from).filter { it.sport == "run" && (it.distanceM ?: 0.0) > 0 }.sortedBy { it.at }
        if (runs.isEmpty()) return emptyList()
        val months = runs.groupBy { month(it.at, world.zone) }.map { (m, list) ->
            val km = list.sumOf { it.distanceM!! } / 1000
            val timed = list.filter { (it.duration ?: 0) > 0 }
            val avgPace = timed.takeIf { it.isNotEmpty() }?.let { t -> (t.sumOf { it.duration!! }.toDouble() / (t.sumOf { it.distanceM!! } / 1000)).roundToInt() }
            val rpe = list.mapNotNull { it.rpe }.takeIf { it.isNotEmpty() }?.average()
            "$m : ${list.size} sortie(s), ${number(Math.round(km * 10) / 10.0)} km" +
                (avgPace?.let { ", allure moyenne ${pace(it)}" }.orEmpty()) +
                (rpe?.let { ", effort moyen ${number(Math.round(it * 10) / 10.0)}/10" }.orEmpty()) +
                ", plus longue ${number(Math.round(list.maxOf { it.distanceM!! } / 100) / 10.0)} km"
        }
        val recent = if (days != null && days <= 30) runs.takeLast(8).reversed().map { r ->
            "${date(r.at, world.zone)} · ${number(Math.round(r.distanceM!! / 100) / 10.0)} km" +
                (r.duration?.takeIf { it > 0 }?.let { " en ${HumanDuration.seconds(it)} · ${pace((it / (r.distanceM!! / 1000)).roundToInt())}" }.orEmpty()) +
                (r.rpe?.let { " · effort ${number(it)}/10" }.orEmpty())
        } else emptyList()
        return months + recent
    }

    private fun strength(world: AssistantWorld, from: Long): List<String> {
        val rows = done(world, from).flatMap { a -> a.sets.filter { it.block != Block.WARMUP }.map { a to it } }
        if (rows.isEmpty()) return emptyList()
        return rows.groupBy { it.second.exercise }.entries.sortedByDescending { it.value.size }.take(8).map { (exercise, list) ->
            val name = world.pack.exercises.firstOrNull { it.id == exercise }?.fr ?: exercise
            val sessions = list.map { it.first.id }.distinct().size
            fun label(s: SetResult) = (if (s.load.kind == LoadKind.BODYWEIGHT) "poids du corps" else s.load.label()) +
                (s.reps?.let { " × $it" }.orEmpty()) + (EffortScale.effort(s.rpe, s.rir)?.let { " · effort ${number(it)}/10" }.orEmpty())
            val best = list.maxWith(compareBy<Pair<Activity, SetResult>> { CapabilityStates.e1rm(it.second) ?: (it.second.reps ?: 0).toDouble() / 1000 }.thenBy { it.second.at })
            val last = list.maxBy { it.second.at }
            "$name : $sessions séance(s) ; meilleure série ${label(best.second)} le ${date(best.second.at, world.zone)} ; " +
                "dernière ${label(last.second)} le ${date(last.second.at, world.zone)}"
        }
    }

    private fun measures(world: AssistantWorld, from: Long): List<String> {
        val obs = world.observations.filter { it.at in from..world.now }
        return obs.groupBy { it.metric to it.unit }.map { (identity, list) ->
            val metric=identity.first
            val sorted = list.sortedBy { it.at }
            val unit = sorted.last().unit
            "${ContextLabels.metric(metric)} : ${list.size} mesure(s), de ${number(sorted.first().value)} $unit (${date(sorted.first().at, world.zone)}) " +
                "à ${number(sorted.last().value)} $unit (${date(sorted.last().at, world.zone)}), moyenne ${number(Math.round(list.map { it.value }.average() * 10) / 10.0)} $unit, " +
                "source ${sorted.last().source.name.take(30)}"
        }
    }

    private fun tests(world: AssistantWorld, from: Long): List<String> =
        world.tests.filter { it.at in from..world.now }.sortedByDescending { it.at }.take(10).map { t ->
            val protocol = world.pack.tests.firstOrNull { it.id == t.protocol }
            "${date(t.at, world.zone)} · ${protocol?.name ?: t.protocol} : ${ContextLabels.amount(t.value, protocol?.unit.orEmpty())}" +
                (if (!t.respected) " · protocole non respecté" else "")
        }

    private fun sessions(world: AssistantWorld, from: Long): List<String> =
        world.activities.filter { it.at in from..world.now }.sortedByDescending { it.at }.take(15).map { a ->
            "${date(a.at, world.zone)} · ${ContextLabels.sport(a.sport)}" +
                (a.duration?.takeIf { it > 0 }?.let { " · ${HumanDuration.seconds(it)}" }.orEmpty()) +
                (a.distanceM?.takeIf { it > 0 }?.let { " · ${number(Math.round(it / 100) / 10.0)} km" }.orEmpty()) +
                (a.rpe?.let { " · effort ${number(it)}/10" }.orEmpty()) +
                (if (a.sets.isNotEmpty()) " · ${a.sets.size} série(s)" else "") +
                (if (a.state == ActivityState.COMPLETED) "" else " · ${ActivityFacts.sentenceFr(a.state)}")
        }

    private fun date(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let { "%02d/%02d/%d".format(it.dayOfMonth, it.monthValue, it.year) }

    private fun month(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let {
        it.month.getDisplayName(TextStyle.FULL, Locale.FRENCH) + " " + it.year
    }
}
