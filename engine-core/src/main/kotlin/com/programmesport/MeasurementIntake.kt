package com.programmesport

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Une mesure proposée par une source qui n'est pas la personne, et ce qu'il faut en penser
 * avant de l'enregistrer.
 *
 * ## Pourquoi cette couche existe maintenant
 *
 * La demande produit est claire : à terme, photographier un compte rendu Boditrax et en tirer
 * des mesures — **sans jamais rien enregistrer automatiquement**. Le modèle de vision qui
 * lirait l'image n'existe pas encore dans cette application, et faire semblable serait
 * exactement ce que la règle de provenance interdit.
 *
 * Mais la partie qui protège les données n'a **aucun besoin** de la vision. Une valeur lue par
 * un modèle, extraite d'un fichier, saisie en série ou reçue d'un appareil pose le même
 * problème : elle est *plausible* ou elle ne l'est pas, et dans tous les cas elle n'est pas un
 * fait tant que la personne ne l'a pas confirmée. C'est ce qui est écrit ici, et c'est
 * testable sans rien installer.
 *
 * ## Les deux règles que cet objet impose
 *
 * 1. **Rien n'est jamais accepté d'office.** [MeasurementProposal.confirmed] est faux à la
 *    construction et n'existe pas comme argument. Seule l'application, après un geste de la
 *    personne, transforme une proposition en [Observation].
 * 2. **Une valeur invraisemblable n'est pas silencieusement corrigée.** Elle est proposée avec
 *    sa remarque : corriger à la place de quelqu'un, c'est inventer une donnée.
 */
@Serializable
data class MeasurementCandidate(
    val metric: String,
    val value: Double,
    val unit: String,
    val at: Long,
    /** D'où vient la valeur, mot pour mot. Jamais « inconnu » : une source vide est refusée. */
    val sourceLabel: String,
    /**
     * Confiance déclarée par la source, entre 0 et 1, ou `null` si la source n'en produit pas.
     * Une confiance élevée ne dispense **jamais** de la confirmation.
     */
    val confidence: Double? = null,
)

/** Ce qu'une remarque dit : pourquoi cette valeur mérite un regard avant d'être acceptée. */
@Serializable
enum class MeasurementDoubt(val label: String) {
    OUT_OF_RANGE("valeur hors des bornes physiologiques usuelles"),
    UNKNOWN_METRIC("mesure inconnue de l'application"),
    FUTURE_DATE("date postérieure à maintenant"),
    UNIT_MISMATCH("unité différente de celle attendue pour cette mesure"),
    LARGE_JUMP("écart important avec la dernière valeur connue"),
    INCOHERENT_COMPOSITION("composition corporelle incohérente avec le poids"),
    LOW_CONFIDENCE("la source elle-même annonce une lecture peu sûre"),
    MISSING_SOURCE("source non renseignée"),
}

@Serializable
data class MeasurementProposal(
    val candidate: MeasurementCandidate,
    val doubts: List<MeasurementDoubt> = emptyList(),
) {
    /** Vrai quand rien ne cloche. **Ne dispense pas de la confirmation.** */
    val plausible: Boolean get() = doubts.isEmpty()

    /** La phrase lue par la personne au moment de valider. */
    fun sentence(): String = buildString {
        append("${candidate.metric} : ${number(candidate.value)} ${candidate.unit}")
        append(" · source ${candidate.sourceLabel}")
        candidate.confidence?.let { append(" · confiance annoncée ${(it * 100).toInt()} %") }
        if (doubts.isNotEmpty()) {
            append(" — à vérifier : ")
            append(doubts.joinToString(", ") { it.label })
        }
    }
}

object MeasurementIntake {

    /** Bornes physiologiques usuelles, larges à dessein : refuser du plausible serait pire. */
    private val ranges: Map<String, ClosedFloatingPointRange<Double>> = mapOf(
        "weight" to 20.0..400.0,
        "fat" to 1.0..200.0,
        "muscle" to 5.0..150.0,
        "water" to 5.0..150.0,
        "fat_pct" to 1.0..70.0,
        "muscle_pct" to 10.0..70.0,
        "water_pct" to 20.0..80.0,
        "waist" to 30.0..250.0,
        "rhr" to 25.0..150.0,
        "hrv" to 1.0..300.0,
        "sleep" to 0.0..24.0,
        "steps" to 0.0..200_000.0,
        "spo2" to 50.0..100.0,
        // Les mesures de performance du formulaire de saisie. Sans elles, l'application
        // signalerait « mesure inconnue » sur ses propres mesures : une fausse alarme, et une
        // fausse alarme repetee est ce qui fait cesser de lire les vraies.
        "run_5k_seconds" to 600.0..10_800.0,
        "pullup_reps" to 0.0..100.0,
        "pushup_reps" to 0.0..500.0,
        "plank_seconds" to 0.0..7_200.0,
    )

    /** Unité attendue par mesure connue. Une autre unité n'est pas refusée : elle est signalée. */
    private val units: Map<String, String> = mapOf(
        "weight" to "kg", "fat" to "kg", "muscle" to "kg", "water" to "kg",
        "fat_pct" to "%", "muscle_pct" to "%", "water_pct" to "%",
        "waist" to "cm", "rhr" to "bpm", "hrv" to "ms", "sleep" to "h",
        "steps" to "pas", "spo2" to "%",
        "run_5k_seconds" to "s", "pullup_reps" to "répétitions",
        "pushup_reps" to "répétitions", "plank_seconds" to "s",
    )

    /** Au-delà, un écart avec la dernière valeur mérite un regard — jamais un refus. */
    private val jumpThresholds: Map<String, Double> = mapOf(
        "weight" to 5.0, "fat" to 5.0, "muscle" to 5.0, "water" to 5.0,
        "fat_pct" to 5.0, "muscle_pct" to 5.0, "water_pct" to 5.0, "waist" to 10.0,
    )

    const val LOW_CONFIDENCE = 0.7

    /**
     * Vrai quand la valeur ressemble à une saisie **en cours**, pas à une valeur finie.
     *
     * Une saisie se tape de gauche à droite : « 7 » puis « 78 ». Tout préfixe d'un nombre
     * positif est donc plus petit que le nombre final, et sous le minimum plausible. Signaler
     * une remarque à ce moment-là la fait clignoter à chaque frappe — et une remarque qui
     * clignote est une remarque qu'on cesse de lire, y compris quand elle a raison.
     *
     * Dans l'autre sens, aucun préfixe ne peut dépasser le maximum : une valeur trop grande
     * est toujours une valeur finie, et mérite sa remarque immédiatement.
     */
    fun looksIncomplete(metric: String, value: Double): Boolean {
        val range = ranges[metric] ?: return false
        return value.isFinite() && value < range.start
    }

    /**
     * Examine une valeur proposée. Ne l'enregistre pas, ne la corrige pas, ne la refuse pas :
     * la décision appartient à la personne, et c'est tout l'objet de cette couche.
     *
     * @param known les mesures déjà au journal, pour comparer à la dernière valeur connue.
     */
    fun examine(
        candidate: MeasurementCandidate,
        known: List<Observation> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): MeasurementProposal {
        val doubts = mutableListOf<MeasurementDoubt>()
        if (candidate.sourceLabel.isBlank()) doubts += MeasurementDoubt.MISSING_SOURCE
        if (candidate.at > now + 60_000) doubts += MeasurementDoubt.FUTURE_DATE
        val range = ranges[candidate.metric]
        if (range == null) doubts += MeasurementDoubt.UNKNOWN_METRIC
        else if (!candidate.value.isFinite() || candidate.value !in range)
            doubts += MeasurementDoubt.OUT_OF_RANGE
        units[candidate.metric]?.let {
            if (it != candidate.unit) doubts += MeasurementDoubt.UNIT_MISMATCH
        }
        candidate.confidence?.let {
            if (it < LOW_CONFIDENCE) doubts += MeasurementDoubt.LOW_CONFIDENCE
        }
        val previous = known
            .filter { it.metric == candidate.metric && it.unit == candidate.unit && it.at <= candidate.at }
            .maxByOrNull { it.at }
        val threshold = jumpThresholds[candidate.metric]
        if (previous != null && threshold != null && abs(candidate.value - previous.value) > threshold)
            doubts += MeasurementDoubt.LARGE_JUMP
        return MeasurementProposal(candidate, doubts.distinct())
    }

    /**
     * Examine un relevé complet — le cas Boditrax : plusieurs valeurs lues d'un coup.
     *
     * La cohérence entre elles est vérifiée ici et pas dans [examine], parce qu'elle ne se voit
     * qu'à plusieurs : une masse grasse de 30 kg est plausible, sauf à côté d'un poids de
     * 60 kg et d'une masse musculaire de 40 kg.
     */
    fun examineAll(
        candidates: List<MeasurementCandidate>,
        known: List<Observation> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): List<MeasurementProposal> {
        val examined = candidates.map { examine(it, known, now) }
        val weight = candidates.firstOrNull { it.metric == "weight" && it.unit == "kg" }?.value
            ?: return examined
        val parts = candidates.filter { it.metric in setOf("fat", "muscle", "water") && it.unit == "kg" }
        if (parts.isEmpty()) return examined
        // La somme des compartiments ne peut pas dépasser le poids, à une tolérance près :
        // l'eau corporelle est comptée à l'intérieur du muscle par certains appareils, donc
        // la somme brute peut légitimement s'en approcher — pas le dépasser franchement.
        val incoherent = parts.sumOf { it.value } > weight * 1.05
        if (!incoherent) return examined
        val suspect = parts.map { it.metric }.toSet() + "weight"
        return examined.map {
            if (it.candidate.metric in suspect && MeasurementDoubt.INCOHERENT_COMPOSITION !in it.doubts)
                it.copy(doubts = it.doubts + MeasurementDoubt.INCOHERENT_COMPOSITION)
            else it
        }
    }

    /**
     * Transforme une proposition **confirmée** en mesure du journal.
     *
     * Le paramètre `confirmedByUser` n'a pas de valeur par défaut, délibérément : un appelant
     * ne peut pas l'oublier. Et l'origine est [Origin.ESTIMATED] quand la valeur vient d'une
     * lecture automatique — une donnée inconnue ne devient jamais une mesure connue.
     */
    fun accept(
        proposal: MeasurementProposal,
        confirmedByUser: Boolean,
        id: String,
        zone: String,
        automatic: Boolean = true,
    ): Observation? {
        if (!confirmedByUser) return null
        val candidate = proposal.candidate
        return Observation(
            id = id,
            metric = candidate.metric,
            value = candidate.value,
            unit = candidate.unit,
            at = candidate.at,
            zone = zone,
            source = Source(
                origin = if (automatic) Origin.ESTIMATED else Origin.MANUAL,
                name = candidate.sourceLabel + if (automatic) " · lecture automatique confirmée" else "",
                at = candidate.at,
            ),
            context = proposal.doubts.takeIf { it.isNotEmpty() }
                ?.joinToString(", ") { it.label },
        )
    }
}
