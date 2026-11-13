package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

/** A conversational correction replaces a proposal, never applies it. Saved actions retain exact lineage. */
internal object AssistantProposalCorrections {
    const val PREFIX = "v11-proposal-correction:"
    data class Payload(val sourceId: String, val sourceFingerprint: String, val prompt: String, val binding: String)
    data class Correction(val source: AssistantTurn?, val resolution: AssistantIntentResolution, val prompt: String? = null)
    private fun flat(text: String) = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[’']"), " ")
        .replace(Regex("(?<!\\d),|,(?!\\d)"), " ").replace(Regex("\\s+"), " ").trim()
    fun candidate(text: String) = Regex("^(?:non|plutot|finalement|seulement|garde|corrige)\\b").containsMatchIn(flat(text))
    fun fingerprint(turn: AssistantTurn) = AssistantGateway.digest(Codec.json.encodeToString(turn.copy(actions = emptyList())).toByteArray())
    private fun unavailable(message: String) = AssistantIntentResolution(null, "$message Aucune modification n’est enregistrée.")

    fun decode(target: String?): Payload? {
        if (target?.startsWith(PREFIX) != true || target.length > 3500) return null
        return runCatching {
            val json = Json.parseToJsonElement(target.removePrefix(PREFIX)).jsonObject
            require(json.keys == setOf("source", "fingerprint", "prompt", "binding"))
            fun value(key: String) = requireNotNull((json[key] as? JsonPrimitive)?.contentOrNull)
            Payload(value("source"), value("fingerprint"), value("prompt"), value("binding"))
        }.getOrNull()
    }

    private fun proposal(turn: AssistantTurn, world: AssistantWorld, rows: List<Entry>): AssistantIntentResolution? {
        val action = turn.actions.singleOrNull { it.kind == AssistantActions.REVIEW } ?: return null
        val corrected = decode(action.target)
        val structured = AssistantStructuredActions.decode(action.target)
        val resolved = when {
            corrected != null -> replay(corrected, turn, world, rows)
            structured != null -> AssistantStructuredActions.resolve(structured.arguments, turn.userText, world, turn.selectedContext)
            action.target?.startsWith("v11-intent:") == true -> AssistantIntentOrchestrator.resolve(turn.userText, world, turn.selectedContext)
            else -> null
        }
        val binding = corrected?.binding ?: structured?.binding ?: action.target
        return resolved?.takeIf { it.actionBinding() == binding }
    }

    fun resolve(text: String, world: AssistantWorld, selected: AssistantContextSelection?, previous: List<AssistantTurn>,
        rows: List<Entry> = emptyList()): Correction? {
        if (!candidate(text) || AssistantHealthRequests.safetyQuestion(text)) return null
        val source = previous.lastOrNull()
        if (source == null || source.confirmed || source.selectedContext != selected || source.actions.none { it.kind == AssistantActions.REVIEW } ||
            source.actions.any { it.kind !in AssistantActions.kinds || it.kind == AssistantActions.REST_TODAY })
            return Correction(null, unavailable("Précise la proposition non confirmée à corriger dans ce même contexte."))
        val old = proposal(source, world, rows)?.intent
            ?: return Correction(source, unavailable("Cette proposition ne correspond plus à ses sources actuelles. Demande une nouvelle proposition complète."))
        // A new explicit command replaces the review too; it never borrows the old action's values.
        val clauses = AssistantRequestModes.clauses(text)
        val explicit = if (clauses.size > 1) AssistantActionSequences.resolve(text, world, selected)
            else if (AssistantRequestModes.kind(text) == AssistantRequestModes.Kind.INSTRUCTION)
                AssistantIntentOrchestrator.resolve(text, world, selected) else null
        if (explicit?.intent != null) return Correction(source, explicit.copy(
            explanation = "L’ancienne proposition est retirée. " + explicit.explanation), text)
        val body = flat(text).replace(Regex("^(?:(?:non|plutot|finalement|seulement|garde|corrige|mais)\\s*)+"), "").trim()
        val prompt: String? = when (old) {
            is AssistantExecutableIntent.GoalTarget, is AssistantExecutableIntent.CompositeTarget -> {
                // A correction contributes one absolute quantity; no baseline, window or delta is inferred.
                val quantity = Regex("^(?:a\\s+)?(\\d+(?:[.,]\\d+)?)\\s*(kg|g|kilos?|kilogrammes?|grammes?|reps?|repetitions?|m|km|metres?|kilometres?|s|secondes?|min|minutes?)?[.!]?$", RegexOption.IGNORE_CASE)
                    .matchEntire(body)
                if (quantity == null || Regex("[-−]\\s*\\d").containsMatchIn(text)) null else {
                    val value = quantity.groupValues[1] + " " + quantity.groupValues[2]
                    when (old) {
                        is AssistantExecutableIntent.GoalTarget -> "Modifie ma cible à $value pour ${old.expected.id}"
                        is AssistantExecutableIntent.CompositeTarget -> {
                            val selectedGoal = old.selection.goal
                            val from = if (selectedGoal.targets.size > 1)
                                " de ${selectedGoal.targets[old.selection.targetIndex]} ${selectedGoal.unit}" else ""
                            "Modifie ma cible ${selectedGoal.labelFr}$from à $value pour ${old.expected.id}"
                        }
                        else -> null
                    }
                }
            }
            is AssistantExecutableIntent.ActivityMove -> {
                val proposed = Instant.ofEpochMilli(old.at).atZone(world.zone)
                val date = Regex("\\b(?:apres demain|demain|aujourd hui|lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche|\\d{4}-\\d{2}-\\d{2}|\\d{1,2}/\\d{1,2}/\\d{4})\\b")
                val time = Regex("\\b\\d{1,2}\\s*h(?:\\s*\\d{2})?\\b|\\b\\d{1,2}:\\d{2}\\b")
                val dates = date.findAll(body).toList()
                val times = time.findAll(body).toList()
                val remainder = body.replace(date, " ").replace(time, " ").replace(Regex("\\b(?:a|au|le)\\b|[.!]"), " ").trim()
                if (dates.size > 1 || times.size > 1 || dates.isEmpty() && times.isEmpty() || remainder.isNotBlank() ||
                    times.isEmpty() && (proposed.second != 0 || proposed.nano != 0)) null
                else "Déplace cette séance ${dates.singleOrNull()?.value ?: proposed.toLocalDate()} à " +
                    (times.singleOrNull()?.value ?: "${proposed.hour} h ${proposed.minute.toString().padStart(2, '0')}") + " pour ${old.expected.id}"
            }
            is AssistantExecutableIntent.LiveBudget -> {
                val minutes = DurationWords.minutes(text)
                val allowedWords = "zero|une?|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|onze|douze|treize|quatorze|quinze|seize|vingts?|trente|quarante|cinquante|soixante|septante|huitante|octante|nonante|cents?|mille|h|heures?|min|mn|minutes?|et|moins|quart|quarts|demi|demie|restantes?|reste|restant|au|total|en|tout|depuis|son|le|debut|duree|a|partir|de|maintenant|pour|la|suite"
                val remainder = body.replace(Regex("\\d+(?:[.,]\\d+)?"), " ")
                    .replace(Regex("\\b(?:$allowedWords)\\b"), " ").replace(Regex("[.! -]"), "").trim()
                val repeated = Regex("(?<!\\p{L})(?:min|mn|minutes?)\\b").findAll(body).count() > 1 ||
                    Regex("(?<!\\p{L})(?:h|heures?)(?=\\d|\\b)").findAll(body).count() > 1
                if (minutes == null || remainder.isNotBlank() || repeated) null else {
                    val remaining = Regex("\\b(?:restantes?|reste|restant|pour la suite|a partir de maintenant)\\b").containsMatchIn(body)
                    val total = Regex("\\b(?:au total|en tout|depuis le debut|duree totale)\\b").containsMatchIn(body)
                    if (remaining && total) null else "Raccourcis la séance en cours à $minutes minutes" +
                        when { remaining -> " restantes, à partir de maintenant."; total -> " au total, depuis son début."; else -> "." }
                }
            }
            is AssistantExecutableIntent.RestToday -> return Correction(source,
                unavailable("Le repos proposé concerne aujourd’hui. Je ne peux pas déplacer cette décision vers une autre journée ; précise une action dans le planning. L’ancienne proposition de repos est retirée."))
            else -> null
        }
        if (prompt == null) return Correction(source,
            unavailable("Précise une seule nouvelle cible avec son unité, une date/heure de déplacement, ou un budget total/restant. L’ancienne proposition est retirée."))
        val resolved = AssistantIntentOrchestrator.resolve(prompt, world, source.selectedContext)
            ?: unavailable("Cette correction demande une précision avant une nouvelle proposition.")
        return Correction(source, resolved.copy(explanation = "L’ancienne proposition est retirée. " + resolved.explanation), prompt)
    }

    fun action(correction: Correction): AssistantAction? {
        val source = correction.source ?: return null
        val prompt = correction.prompt ?: return null
        val binding = correction.resolution.actionBinding() ?: return null
        val payload = PREFIX + buildJsonObject {
            put("source", source.id); put("fingerprint", fingerprint(source)); put("prompt", prompt); put("binding", binding)
        }
        return payload.takeIf { it.length <= 3500 }?.let {
            AssistantAction(AssistantActions.REVIEW, correction.resolution.label ?: "Vérifier la proposition révisée", it)
        }
    }

    fun replay(payload: Payload, turn: AssistantTurn, world: AssistantWorld, rows: List<Entry>): AssistantIntentResolution? {
        val source = rows.singleOrNull { it.kind == "assistant_turn" && it.entity == payload.sourceId && !it.deleted }
            ?.let { runCatching { Codec.json.decodeFromString<AssistantTurn>(it.payload) }.getOrNull() } ?: return null
        if (source.conversation != turn.conversation || source.confirmed || source.selectedContext != turn.selectedContext ||
            source.actions.any { it.kind in setOf(AssistantActions.REVIEW, AssistantActions.ASK) } || fingerprint(source) != payload.sourceFingerprint) return null
        return AssistantIntentOrchestrator.resolve(payload.prompt, world, turn.selectedContext)
            ?.takeIf { it.actionBinding() == payload.binding }
    }
}
