package com.programmesport.physiology

import com.programmesport.Activity
import com.programmesport.ActivityCivilTime
import com.programmesport.Codec
import com.programmesport.Entry
import com.programmesport.Journal
import com.programmesport.Observation
import java.time.ZoneId

/**
 * Traduction du journal réel de l'application (types de `domain-model` et
 * `engine-core`) en entrées du jumeau — **lecture seule** (PROMPT-GLM-2 §3).
 *
 * Règles de la mission 1, reprises à l'identique :
 * - une séance réalisée (terminée ou partielle) compte ; planifiée, proposée,
 *   en cours, annulée ou abandonnée ne compte pas ;
 * - durée = durée d'effort mesurée si la source l'atteste, sinon durée déclarée ;
 * - effort ressenti = le RPE déclaré de la séance (jamais déduit des séries) ;
 * - la moyenne des mesures d'un matin et la nuit principale sont appliquées par
 *   le moteur (METHODES.md §3), pas par l'adaptateur.
 *
 * Conventions du journal réel, vérifiées dans le code :
 * - le jour civil d'une activité suit [ActivityCivilTime] (sorties Outdoor
 *   historiques sans fuseau connu : fuseau d'affichage fourni) ;
 * - les mesures Santé du journal V1 s'appellent `rhr` (bpm) et `hrv` (ms),
 *   ancrées à l'instant de la mesure ;
 * - le sommeil du journal V1 est un **agrégat journalier découpé à minuit**
 *   (`sleep`, heures) : une nuit complète indexée par son réveil n'en est pas
 *   reconstruisible de façon sûre — il est ignoré et listé, jamais deviné ;
 * - les résultats de tests (`test`) sont des scores : la séance de test
 *   enregistrée porte déjà la charge quand elle existe ; le score ne se traduit
 *   pas — ignoré et listé.
 */
data class JournalTranslation(
    val inputs: PhysiologyInputs,
    /** Familles de données ignorées, une ligne chacune, pour les « données manquantes ». */
    val ignored: List<String>,
)

object JournalAdapter {

    /** Séances d'entraînement et sorties déjà décodées → entrées du jumeau. */
    fun fromActivities(activities: List<Activity>, displayZone: ZoneId): List<SessionLogInput> =
        activities
            .sortedWith(compareBy({ it.at }, { it.id }))
            .map { activity ->
                SessionLogInput(
                    id = activity.id,
                    day = ActivityCivilTime.day(activity, displayZone),
                    durationSeconds = activity.activeDuration ?: activity.duration,
                    rpe = activity.rpe,
                    status = activity.state,
                )
            }

    /**
     * Mesures Santé du journal V1 déjà décodées → FC au repos, VFC et pas du jumeau.
     * Les mesures d'un même matin tombent le même jour civil : le moteur en fait
     * la moyenne. Le sommeil agrégé (`sleep`, h) n'est pas traduit : voir le
     * commentaire de classe. L'heure locale de mesure est conservée quand
     * l'instant la donne (qualité de donnée, METHODES.md §7).
     */
    fun fromObservations(observations: List<Observation>): JournalHealth {
        val resting = mutableListOf<RestingHrInput>()
        val hrv = mutableListOf<HrvInput>()
        val steps = mutableListOf<StepsInput>()
        var sleepAggregates = 0
        for (o in observations.sortedWith(compareBy({ it.at }, { it.id }))) {
            val zoned = java.time.Instant.ofEpochMilli(o.at).atZone(ZoneId.of(o.zone))
            val day = zoned.toLocalDate()
            when (o.metric) {
                "rhr" -> if (o.unit == "bpm") resting += RestingHrInput(day, o.value, zoned.hour)
                "hrv" -> if (o.unit == "ms") hrv += HrvInput(day, o.value, zoned.hour)
                "steps" -> if (o.unit == "count") steps += StepsInput(day, o.value)
                "sleep" -> if (o.unit == "h") sleepAggregates++
            }
        }
        return JournalHealth(resting, hrv, steps, sleepAggregates)
    }

    /** Traduction des seules mesures Santé exploitables du journal V1. */
    data class JournalHealth(
        val restingHeartRates: List<RestingHrInput>,
        val hrv: List<HrvInput>,
        val steps: List<StepsInput>,
        /** Nombre d'agrégats de sommeil ignorés (découpe à minuit, nuit non reconstruisible). */
        val ignoredSleepAggregates: Int,
    )

    /**
     * Journal brut (entrées) → entrées du jumeau. Seules les têtes courantes non
     * supprimées comptent ([Journal.visible], la règle de révision du journal) ;
     * une entrée illisible de ce format est ignorée et listée.
     */
    fun fromJournal(entries: List<Entry>, displayZone: ZoneId): JournalTranslation {
        val sessions = mutableListOf<SessionLogInput>()
        val resting = mutableListOf<RestingHrInput>()
        val hrv = mutableListOf<HrvInput>()
        val steps = mutableListOf<StepsInput>()
        var sleepAggregates = 0
        var tests = 0
        val unreadable = mutableListOf<String>()

        for (entry in Journal.visible(entries)) {
            when (entry.kind) {
                "activity" -> decode(entry, unreadable) { payload ->
                    sessions += fromActivities(listOf(Codec.json.decodeFromString<Activity>(payload)), displayZone)
                }
                "observation" -> decode(entry, unreadable) { payload ->
                    val health = fromObservations(listOf(Codec.json.decodeFromString<Observation>(payload)))
                    resting += health.restingHeartRates
                    hrv += health.hrv
                    steps += health.steps
                    sleepAggregates += health.ignoredSleepAggregates
                }
                "test" -> decode(entry, unreadable) { tests++ }
            }
        }

        val ignored = buildList {
            if (sleepAggregates > 0) {
                val s = if (sleepAggregates > 1) "s" else ""
                add(
                    "Sommeil du journal : $sleepAggregates agrégat$s quotidien$s découpé$s à minuit ; " +
                        "une nuit complète n'est pas reconstruisible de façon sûre — ignoré$s, jamais deviné.",
                )
            }
            if (tests > 0) {
                add(
                    "${French.accord(tests, "résultat de test", "résultats de tests")} : le score ne se traduit pas en charge " +
                        "(la séance de test enregistrée porte déjà la charge quand elle existe).",
                )
            }
            unreadable.forEach { add(it) }
        }
        return JournalTranslation(PhysiologyInputs(sessions, emptyList(), resting, hrv, steps), ignored)
    }

    private inline fun decode(entry: Entry, unreadable: MutableList<String>, block: (String) -> Unit) {
        try {
            block(entry.payload)
        } catch (_: Exception) {
            unreadable += "Entrée ${entry.kind} « ${entry.entity} » : illisible pour ce moteur — ignorée."
        }
    }
}
