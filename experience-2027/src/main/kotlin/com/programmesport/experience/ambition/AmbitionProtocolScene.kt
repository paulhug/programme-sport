package com.programmesport.experience.ambition

import com.programmesport.AmbitionDeclarationReference
import com.programmesport.AmbitionProtocolChoice
import com.programmesport.Pack
import com.programmesport.TestProtocol
import com.programmesport.chemin.c6.AmbitionProtocolQuestion
import com.programmesport.chemin.c6.AmbitionConfigurationForm
import com.programmesport.chemin.c5.D38LoadedMethods

/** Presentation of the runtime-qualified inventory supplied by AmbitionProtocols, never a method registry. */
data class AmbitionConditionValueScene(val value: String, val labelFr: String)
data class AmbitionConditionFieldScene(val key: String, val labelFr: String,
    val options: List<AmbitionConditionValueScene>)
data class AmbitionProtocolOptionScene(val protocol: TestProtocol,
    val fields: List<AmbitionConditionFieldScene>, val whyFr: String, val consequenceFr: String,
    val labelFr: String? = null, val measureLabelFr: String? = "Le mesurer plutôt")
data class AmbitionDeclarationOptionScene(val reference: AmbitionDeclarationReference, val labelFr: String,
    val detailFr: String, val recordedAtFr: String)

data class AmbitionConfigurationBindingScene(val key: String, val labelFr: String, val conditions: Map<String, String>)
data class AmbitionConfigurationFormScene(val scope: String, val labelFr: String,
    val fields: List<AmbitionConditionFieldScene>, val requiredKeys: Set<String>,
    val bindingOptions: List<AmbitionConfigurationBindingScene> = emptyList(), val bindingRequired: Boolean = false,
    val unknownsFr: String = "Une durée d'épreuve non renseignée reste inconnue. Aucune date ni fatigue n'est choisie à ta place.")
data class AmbitionProtocolQuestionScene(val requirementId: String, val titleFr: String,
    val options: List<AmbitionProtocolOptionScene>, val selected: AmbitionProtocolChoice?,
    val whyFr: String, val consequenceFr: String, val declarations: List<AmbitionDeclarationOptionScene> = emptyList(),
    val declarationSupported: Boolean = false, val configurationForm: AmbitionConfigurationFormScene? = null,
    val configurationForms: List<AmbitionConfigurationFormScene> = listOfNotNull(configurationForm))
data class AmbitionClarificationScene(val questions: List<AmbitionProtocolQuestionScene>,
    val moreQuestions: Boolean = false, val selections: List<AmbitionProtocolQuestionScene> = emptyList(),
    /** Inventory for a person's ongoing edit, before the three visible-question limit. Never rendered wholesale. */
    val editableQuestions: List<AmbitionProtocolQuestionScene> = emptyList()) {
    val writes: Boolean get() = false
}

object AmbitionProtocolScenes {
    /** The canonical catalogue establishes usefulness/admission. Only exact current pack protocols are rendered. */
    fun read(pack: Pack, atelier: AmbitionAtelierScene, questions: List<AmbitionProtocolQuestion>, requestedEdit: Boolean = false): AmbitionClarificationScene {
        if (!atelier.understanding.confirmed || atelier.refusal != null) return AmbitionClarificationScene(emptyList())
        val names = atelier.demands.rows.associate { it.id to it.labelFr }
        val rows = questions.distinctBy { it.requirement.id }.mapNotNull { question ->
            if (question.whyFr.isBlank() || question.consequenceFr.isBlank()) return@mapNotNull null
            val options = question.options.mapNotNull option@{ option ->
                val protocol = pack.tests.singleOrNull { it.id == option.protocol.id && it.version == option.protocol.version }
                    ?.takeIf { it == option.protocol } ?: return@option null
                AmbitionProtocolOptionScene(protocol, option.conditionKeys.sorted().map { key ->
                    AmbitionConditionFieldScene(key, when (key) {
                        "description" -> "Conditions exactes du test enregistré"
                        "variant" -> "Variante de pompes utilisée"; "amplitude" -> "Amplitude et repère utilisés"
                        "margin" -> "Marge conservée, avec tes mots"
                        "grip_category" -> "Largeur de prise déclarée"; "strict" -> "Traction stricte"; "kipping" -> "Avec élan"
                        "slope_percent" -> "Pente descendante en % (plus de 0, au plus 10)"; "technical" -> "Descente technique"
                        "grip" -> "Type de prise exact"; "load" -> "Charge du protocole"; "terrain" -> "Terrain demandé"
                        "side" -> "Côté demandé"; "surface" -> "Sol pour comparer"; "segment_id" -> "Segment de montée"; "modality" -> "Marche ou course"
                        else -> "Condition du protocole"
                    }, option.conditionOptions[key].orEmpty().map { value -> AmbitionConditionValueScene(value, when (value) {
                        "pushup" -> "Pompes au sol, sans lest"; "catalogue" -> "Amplitude de la fiche des pompes au sol"
                        "road" -> "Route"; "flat" -> "Terrain plat"; "bodyweight" -> "Poids du corps"
                        "narrow" -> "Prise serrée"; "shoulder" -> "Largeur des épaules"; "wider" -> "Prise plus large"
                        "true" -> "Oui"; "false" -> "Non"; "track" -> "Piste"; "trail" -> "Sentier"; "treadmill" -> "Tapis"
                        "left" -> "Gauche"; "right" -> "Droit"; "walk" -> "Marche"; "run" -> "Course"; else -> value
                    }) })
                }, option.whyFr, option.consequenceFr, option.labelFr, option.measureLabelFr)
            }
            val declarations = question.declarations.map { source -> AmbitionDeclarationOptionScene(source.reference, source.labelFr,
                source.detailFr, source.recordedAt?.let { at -> "Enregistrée le " +
                    java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy à HH:mm").withZone(java.time.ZoneOffset.UTC)
                        .format(java.time.Instant.ofEpochMilli(at)) + " UTC" } ?: "Date de version non disponible") }
            val legacyForm = question.configurationScope?.let { scope -> AmbitionConfigurationFormScene(scope,
                "Préparer les sorties longues ultra", question.configurationFields.sorted().map { key ->
                    AmbitionConditionFieldScene(key, when (key) {
                        "cycle_start" -> "Lundi de début du cycle (AAAA-MM-JJ)"
                        "fatigue_week" -> "Lundi de la semaine de fatigue déclarée (AAAA-MM-JJ)"
                        "fatigue_previous_week" -> "Fatigue forte la semaine précédente"
                        "fatigue_current_week" -> "Fatigue forte cette semaine"
                        "race_distance_m" -> "Distance de l'épreuve en mètres"
                        "race_duration_hours" -> "Durée prévue de l'épreuve en heures, si tu la connais"
                        else -> "Condition déclarée"
                    }, question.configurationOptions[key].orEmpty().map { value ->
                        AmbitionConditionValueScene(value, if (value == "true") "Oui" else "Non")
                    })
                }, question.configurationFields - "race_duration_hours") }
            val forms = question.configurationAlternatives.map(::configurationForm).ifEmpty { listOfNotNull(legacyForm) }
            val form = forms.singleOrNull { it.scope == question.selected?.conditions?.get("scope_id") } ?: forms.singleOrNull()
            if (options.isEmpty() && !question.declarationSupported && forms.isEmpty()) null else question to AmbitionProtocolQuestionScene(question.requirement.id,
                names[question.requirement.id] ?: "Capacité à préciser", options, question.selected, question.whyFr,
                question.consequenceFr, declarations, question.declarationSupported, form, forms)
        }
        val available = rows.filter { requestedEdit || it.first.needsClarification }.map { it.second }
        val selections = if (requestedEdit) emptyList() else rows
            .filter { !it.first.needsClarification && it.first.selected != null }.map { it.second }
        return AmbitionClarificationScene(available.take(3), available.size > 3, selections, rows.map { it.second })
    }

    private fun configurationForm(form: AmbitionConfigurationForm): AmbitionConfigurationFormScene = AmbitionConfigurationFormScene(
        form.scope, when (form.scope) {
            D38LoadedMethods.WALK_SCOPE -> "Préparer une marche avec sac"
            D38LoadedMethods.KIT_SCOPE -> "Porter le sac de course dans une sortie facile"
            else -> "Préciser cette préparation"
        }, form.fields.map { key -> AmbitionConditionFieldScene(key, when (key) {
            "carried_kg" -> if (form.scope == D38LoadedMethods.KIT_SCOPE) "Poids de ton sac de course (3 kg au plus)." else "Poids réel de ton sac en kg"
            "terrain" -> "Terrain : plat ou vallonné ?"
            "change" -> "Que veux-tu préparer cette semaine ?"
            "duration_minutes" -> "Combien de temps as-tu ? (en minutes)"
            "for_civil_day" -> "Jour de la sortie (AAAA-MM-JJ)"
            "heat" -> "Fera-t-il très chaud ce jour-là ?"
            else -> "Condition déclarée"
        }, form.conditionOptions[key].orEmpty().map { value -> AmbitionConditionValueScene(value, when (value) {
            "FLAT" -> "Plat"; "HILLY" -> "Vallonné"
            "INITIAL" -> "Commencer"; "MAINTAIN" -> "Garder la même dose"
            "LOAD" -> "Augmenter le poids"; "DURATION" -> "Augmenter la durée"
            "STRONG" -> "Oui"; "NOT_STRONG" -> "Non"; "UNKNOWN" -> "Je ne sais pas"
            else -> "À préciser"
        }) }) }, form.requiredKeys,
        form.bindingOptions.map { AmbitionConfigurationBindingScene(it.key, it.labelFr, it.conditions) }, form.bindingRequired,
        if (form.scope == D38LoadedMethods.WALK_SCOPE)
            "Poids ou durée non renseignés : inconnus. Sans durée choisie, seule une durée déjà marchée peut servir de point de départ. 2 h au plus, préparation comprise."
        else "Poids non renseigné : inconnu. La date d'échéance vient de cette ambition ; si elle a changé, relis-la. La sortie garde sa durée et son intensité.")
}
