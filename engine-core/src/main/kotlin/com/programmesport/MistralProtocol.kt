package com.programmesport

import kotlinx.serialization.json.*

/**
 * D-25 / D-26 — le dialogue avec Mistral (API « chat/completions », réponse progressive SSE), sans réseau :
 * ce fichier construit la requête, lit les fragments et compte le coût. Le transport vit dans l'application.
 *
 * Rien ici ne lit le journal : la conversation reçue est déjà filtrée par [AssistantModelPrivacy].
 */
object MistralProtocol {
    const val ENDPOINT = "https://api.mistral.ai/v1/chat/completions"
    const val HOST = "api.mistral.ai"

    /** Le modèle retenu par D-26. `mistral-large-latest` désignait encore Large 3 au 31/10 : on nomme Large 4. */
    const val DEFAULT_MODEL = "mistral-large-4"

    /** Tarifs publiés (USD par million de jetons, docs.mistral.ai/inference/pricing, 31/10/2026), comptés en micro-euros à parité prudente. */
    data class Price(val inputPerMillion: Double, val outputPerMillion: Double)
    val PRICES = mapOf(
        "mistral-large-4" to Price(0.70, 2.10),
        "mistral-small-latest" to Price(0.15, 0.60),
    )

    /** Ce que la phase de réflexion de Large 4 peut consommer, en plus de la réponse visible (banc du 31/10). */
    const val REASONING_HEADROOM_TOKENS = 1000

    fun requestBody(model: String, conversation: ChatConversation, message: String, maxOutputTokens: Int, stream: Boolean = true): String {
        val messages = buildJsonArray {
            add(buildJsonObject { put("role", "system"); put("content", conversation.preface) })
            for ((user, assistant) in conversation.replay) {
                add(buildJsonObject { put("role", "user"); put("content", user) })
                add(buildJsonObject { put("role", "assistant"); put("content", assistant) })
            }
            val text = if (conversation.correction.isBlank()) message else "${conversation.correction.trim()}\n\n$message"
            add(buildJsonObject { put("role", "user"); put("content", text) })
        }
        return buildJsonObject {
            put("model", model)
            put("messages", messages)
            put("max_tokens", maxOutputTokens + if (model.startsWith("mistral-large-4")) REASONING_HEADROOM_TOKENS else 0)
            put("temperature", 0.6)
            put("stream", stream)
            if (model.startsWith("mistral-large-4")) put("reasoning_effort", "low")
        }.toString()
    }

    /** Un fragment de la réponse progressive. [text] ne contient que le texte visible : la réflexion n'est jamais montrée. */
    data class Event(val text: String = "", val inputTokens: Int? = null, val outputTokens: Int? = null, val done: Boolean = false, val finishReason: String? = null)

    fun parseLine(line: String): Event? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return null
        val payload = trimmed.removePrefix("data:").trim()
        if (payload == "[DONE]") return Event(done = true)
        val obj = runCatching { Json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: return null
        val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
        val delta = choice?.get("delta")?.jsonObject ?: choice?.get("message")?.jsonObject
        val text = delta?.get("content")?.let(::visibleText) ?: ""
        val usage = obj["usage"]?.takeIf { it !is JsonNull }?.jsonObject
        return Event(text = text,
            inputTokens = usage?.get("prompt_tokens")?.jsonPrimitive?.intOrNull,
            outputTokens = usage?.get("completion_tokens")?.jsonPrimitive?.intOrNull,
            finishReason = choice?.get("finish_reason")?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull)
    }

    /** Le contenu peut être une chaîne ou une liste de blocs (`thinking`, `text`) : seuls les blocs texte sont visibles. */
    private fun visibleText(content: JsonElement): String = when (content) {
        is JsonPrimitive -> content.contentOrNull ?: ""
        is JsonArray -> content.joinToString("") { block ->
            val o = block as? JsonObject ?: return@joinToString ""
            if (o["type"]?.jsonPrimitive?.contentOrNull == "text") o["text"]?.jsonPrimitive?.contentOrNull ?: "" else ""
        }
        else -> ""
    }

    /** Coût en micro-euros (1 € = 1 000 000), arrondi vers le haut. */
    fun costMicros(model: String, inputTokens: Int, outputTokens: Int): Long {
        val p = PRICES[model] ?: PRICES.getValue(DEFAULT_MODEL)
        return kotlin.math.ceil(inputTokens * p.inputPerMillion + outputTokens * p.outputPerMillion).toLong()
    }

    /** Plafond réservé AVANT l'envoi : toute l'entrée estimée (3 caractères par jeton, prudent) et toute la sortie permise. */
    fun maximumCostMicros(model: String, requestChars: Int, maxOutputTokens: Int): Long {
        val output = maxOutputTokens + if (model.startsWith("mistral-large-4")) REASONING_HEADROOM_TOKENS else 0
        return costMicros(model, requestChars / 3 + 1, output)
    }
}
