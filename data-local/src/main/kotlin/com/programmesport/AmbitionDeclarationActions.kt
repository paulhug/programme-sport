package com.programmesport

import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.encodeToString

/** Prepared source metadata only. No Goal, measurement, held path or permission is stored. */
class AmbitionDeclarationReview internal constructor(
    val entity: String,
    internal val previous: EventRow?,
    configuration: AmbitionConfiguration?,
    internal val guards: Map<String, String>,
    internal val issuedAt: Long,
    pack: Pack,
) {
    internal val afterPayload = configuration?.let { Codec.json.encodeToString(it) }
    internal val packFingerprint = AmbitionProtocols.packFingerprint(pack)
    val configurationBefore: AmbitionConfiguration? get() = previous?.let { Codec.json.decodeFromString(it.payload) }
    val configurationAfter: AmbitionConfiguration? get() = afterPayload?.let { Codec.json.decodeFromString(it) }
    val capability = "configure_ambition"
    val objectFr get() = (configurationAfter ?: configurationBefore)!!.phrase
    val before get() = configurationBefore?.let { describe(it) } ?: "Aucune déclaration enregistrée."
    val after get() = configurationAfter?.let { describe(it) } ?: "Supprimer cette déclaration ; ses références devront être relues."
    val keptFr = "Les ambitions, les mesures et les séances restent inchangées. Cette déclaration n’est pas sélectionnée automatiquement."
    val provenance = "Conditions déclarées par vous, sans mesure ni aptitude déduite."
    fun changes(@Suppress("UNUSED_PARAMETER") zone: ZoneId) = buildList {
        add(ActionFieldChange("Déclaration", before, after))
        if (configurationBefore != null && configurationAfter != null &&
            configurationBefore!!.packFingerprint != configurationAfter!!.packFingerprint)
            add(ActionFieldChange("Conditions de préparation", "À relire après le changement du catalogue", "Relues dans le catalogue actuel"))
        add(ActionFieldChange("Ambitions, mesures et séances", "inchangées", "inchangées"))
    }
    private fun describe(config: AmbitionConfiguration): String {
        val fields = config.choices.single().conditions
        val kind = when (fields["scope_id"]) {
            D35CanonicalDeclarations.HYROX -> "Enchaînement personnel HYROX"
            D35CanonicalDeclarations.BRICK -> "Enchaînement multisport personnel"
            D35CanonicalDeclarations.BURPEE -> "Station de burpees"
            D35CanonicalDeclarations.SCHOOL -> "Pratique en piscine surveillée"
            else -> "Déclaration à relire"
        }
        val labels = mapOf("sequence" to "Ordre déclaré", "repetitions" to "Répétitions déclarées",
            "autonomous" to "Autonomie déclarée", "supervised" to "Surveillance déclarée",
            "pool_length_m" to "Longueur du bassin en mètres", "swim_focus" to "Pratique déclarée")
        val values = mapOf("bike" to "vélo", "run" to "course", "swim" to "natation", "true" to "oui",
            "burpee" to "burpees", "reverse_lunge" to "fentes arrière", "pushup" to "pompes",
            "step_up" to "montées de marche", "wall_ball" to "wall-ball", "kb_swing" to "balancements de kettlebell",
            "farmer" to "marche du fermier", "sled_push" to "poussée de traîneau") + SwimSchool.focuses
        return config.phrase + " · " + kind + " · " + fields.filterKeys { it != "scope_id" }.entries.joinToString(" ; ") {
            val value = it.value.orEmpty().split('→').joinToString(" puis ") { part -> values[part] ?: part }
            "${labels[it.key] ?: "Condition déclarée"} : $value"
        }
    }
    val request = GatewayRequest(if (configuration == null) AssistantOperation.DELETE else AssistantOperation.WRITE_LOCAL, AssistantGateway.digest(
        Codec.json.encodeToString(listOf(UUID.randomUUID().toString(), entity, previous?.id.orEmpty(),
            previous?.payload.orEmpty(), afterPayload.orEmpty(), packFingerprint, issuedAt.toString(),
            Codec.json.encodeToString(guards.entries.sortedBy { it.key }.map { listOf(it.key, it.value) })))
            .toByteArray(Charsets.UTF_8)), DataSensitivity.PERSONAL)
}
