package com.programmesport.chemin.c6

import com.programmesport.AmbitionConfiguration
import com.programmesport.AmbitionProtocolChoice
import com.programmesport.Pack
import com.programmesport.chemin.c5.D35CanonicalDeclarations

/** Form validation only. A draft is neither a canonical source nor an admitted method. */
object AmbitionDeclarationDrafts {
    /** Separate metadata identity; never a Goal or a test. Admission is owned by the D35 adapter. */
    const val SOURCE_KIND = D35CanonicalDeclarations.CONFIGURATION_KIND
    fun configure(label: String, scopeId: String, fields: Map<String, String>, pack: Pack,
        sourceRequirementId: String = "declaration"): AmbitionConfiguration {
        require(D35CanonicalDeclarations.validDefinitionFields(scopeId, fields)) {
            "Renseignez exactement les conditions de cette déclaration."
        }
        return AmbitionConfiguration(label, pack.version, AmbitionProtocols.packFingerprint(pack),
            listOf(AmbitionProtocolChoice(sourceRequirementId, conditions = fields.toMap() + ("scope_id" to scopeId))))
            .also { validate(it, pack) }
    }

    fun validate(configuration: AmbitionConfiguration, pack: Pack) {
        require(configuration.validShape()) { "Déclaration invalide." }
        require(configuration.packVersion == pack.version &&
            configuration.packFingerprint == AmbitionProtocols.packFingerprint(pack)) {
            "Le catalogue a changé : relisez les conditions déclarées."
        }
        require(configuration.choices.size == 1) { "Confirmez une seule déclaration à la fois." }
        val choice = configuration.choices.single()
        require(choice.protocolId == null && choice.protocolVersion == null && choice.declarationRef == null) {
            "Une déclaration décrit vos conditions ; elle ne désigne ni test ni autre source."
        }
        val scope = requireNotNull(choice.conditions["scope_id"]) { "Choisissez le type de déclaration." }
        val fields = choice.conditions.filterKeys { it != "scope_id" }.mapValues { (_, value) ->
            requireNotNull(value) { "Ces conditions doivent être renseignées avant confirmation." }
        }
        require(D35CanonicalDeclarations.validDefinitionFields(scope, fields)) {
            "Ces conditions ne correspondent pas au périmètre déclaré."
        }
    }
}
