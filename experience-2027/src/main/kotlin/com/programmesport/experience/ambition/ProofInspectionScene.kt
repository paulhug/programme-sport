package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.experience.journal.SportNames
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Read-only source fields. No capacity score, historical best, new test or correction is inferred. */
data class ProofInspectionField(val labelFr: String, val valueFr: String)
data class ProofInspectionContent(val titleFr: String, val fields: List<ProofInspectionField>)
data class ProofInspectionScene(val titleFr: String, val statusFr: String, val noticeFr: String,
    val fields: List<ProofInspectionField>, val canOpenCurrent: Boolean, val exactCitation: Boolean) {
    val writes: Boolean get() = false
    override fun toString() = "ProofInspectionScene(REDACTED)"
}

object ProofInspectionScenes {
    fun content(reference: SourceRef, entry: Entry, pack: Pack): ProofInspectionContent {
        val fields = mutableListOf<ProofInspectionField>()
        fun field(label: String, value: String?) { if (value != null) fields += ProofInspectionField(label, value) }
        fun stamp(at: Long) = runCatching { Instant.ofEpochMilli(at).atZone(ZoneId.of(entry.zone))
            .format(DateTimeFormatter.ofPattern("d MMMM uuuu 'à' HH:mm:ss VV", Locale.FRENCH)) }
            .getOrElse { Instant.ofEpochMilli(at).toString() }
        fun number(n: Double) = if (n.isFinite()) BigDecimal.valueOf(n).stripTrailingZeros().toPlainString() else "Valeur non interprétable"
        fun set(result: SetResult) {
            val exercise = pack.exercises.firstOrNull { it.id == result.exercise }
            field("Série ${result.ordinal}", exercise?.fr ?: result.exercise)
            field("Date de réalisation", stamp(result.at))
            field("Charge enregistrée", result.load.label())
            field("Répétitions", result.reps?.toString())
            field("Durée enregistrée", result.seconds?.let { "$it s" })
            field("Distance enregistrée", result.distanceM?.let { "${number(it)} m" })
            field("Repos réellement enregistré", result.realRest?.let { "$it s" })
            field("Effort déclaré", result.rpe?.let { "${number(it)} / 10" })
        }
        val title = when (reference.kind) {
            "test" -> {
                val result = Codec.json.decodeFromString(TestResult.serializer(), entry.payload)
                val protocol = pack.tests.firstOrNull { it.id == result.protocol && it.version == result.version }
                field("Valeur enregistrée", "${number(result.value)} ${protocol?.unit ?: "(unité absente de cette version du catalogue)"}")
                field("Date de mesure", stamp(result.at))
                field("Protocole", protocol?.name ?: result.protocol)
                field("Version du protocole", result.version)
                field("Contexte enregistré", result.context ?: "Non renseigné")
                field("Description des conditions", result.conditions?.description ?: "Non renseignée")
                field("Échauffement déclaré", if (result.warmupDone) "Effectué" else "Non effectué")
                field("Protocole déclaré respecté", if (result.respected) "Oui" else "Non")
                field("Écarts déclarés", result.deviations.takeIf { it.isNotEmpty() }?.joinToString(" ; ") ?: "Aucun écart déclaré")
                field("Durée enregistrée", result.seconds?.let { "${number(it)} s" })
                field("Distance enregistrée", result.distanceM?.let { "${number(it)} m" })
                field("Effort déclaré", result.rpe?.let { "${number(it)} / 10" })
                protocol?.name ?: "Résultat de test enregistré"
            }
            "observation" -> {
                val observation = Codec.json.decodeFromString(Observation.serializer(), entry.payload)
                field("Valeur enregistrée", "${number(observation.value)} ${observation.unit}")
                field("Grandeur enregistrée", observation.metric)
                field("Date de mesure", stamp(observation.at))
                field("Source déclarée", observation.source.name)
                field("Contexte enregistré", observation.context ?: "Non renseigné")
                "Observation enregistrée"
            }
            "activity", "set" -> {
                val activity = Codec.json.decodeFromString(Activity.serializer(), entry.payload)
                if (reference.kind == "set") {
                    set(activity.sets.single { it.id == reference.id })
                    "Série enregistrée"
                } else {
                    field("État enregistré", ActivityFacts.sentenceFr(activity.state))
                    field("Discipline", SportNames.fr(activity.sport))
                    field("Date de l’activité", stamp(activity.at))
                    field("Durée enregistrée", activity.duration?.let { "$it s" } ?: "Inconnue")
                    field("Distance enregistrée", activity.distanceM?.let { "${number(it)} m" } ?: "Inconnue")
                    field("Effort déclaré", activity.rpe?.let { "${number(it)} / 10" })
                    activity.sources.forEach { field("Source déclarée", it.name) }
                    activity.sets.forEach(::set)
                    "Activité enregistrée"
                }
            }
            else -> "Source enregistrée"
        }
        field("Enregistrement de cette version", stamp(entry.recorded))
        return ProofInspectionContent(title, fields)
    }
}
