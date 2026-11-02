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

    fun requestBody(model: String, conversation: ChatConversation, message: String, maxOutputTokens: Int, stream: Boolean = true,
                    tools: List<ToolSpec> = emptyList(), extraMessages: JsonArray = JsonArray(emptyList())): String {
        val messages = buildJsonArray {
            add(buildJsonObject { put("role", "system"); put("content", conversation.preface) })
            for ((user, assistant) in conversation.replay) {
                add(buildJsonObject { put("role", "user"); put("content", user) })
                add(buildJsonObject { put("role", "assistant"); put("content", assistant) })
            }
            val text = if (conversation.correction.isBlank()) message else "${conversation.correction.trim()}\n\n$message"
            add(buildJsonObject { put("role", "user"); put("content", text) })
            extraMessages.forEach { add(it) }
        }
        return buildJsonObject {
            put("model", model)
            put("messages", messages)
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray { tools.forEach { t -> add(buildJsonObject {
                    put("type", "function")
                    put("function", buildJsonObject { put("name", t.name); put("description", t.description); put("parameters", t.parameters) })
                }) } })
                put("tool_choice", "auto")
            }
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

    /**
     * D-25 (IA-2) — lit un tour en flux : le texte visible part tout de suite, les appels d'outils s'assemblent
     * (leurs arguments peuvent arriver en morceaux). En fin de tour : [toolCalls] non vide = la personne attend
     * que l'application exécute ces outils, puis on relance avec [assistantMessage] et les résultats.
     */
    class Accumulator {
        private val calls = sortedMapOf<Int, Triple<String, String, StringBuilder>>()
        val text = StringBuilder()
        var inputTokens: Int? = null; var outputTokens: Int? = null; var finishReason: String? = null; var done = false

        /** Rend le texte visible de la ligne (vide sinon). */
        fun feed(line: String): String {
            val trimmed = line.trim()
            if (!trimmed.startsWith("data:")) return ""
            val payload = trimmed.removePrefix("data:").trim()
            if (payload == "[DONE]") { done = true; return "" }
            val obj = runCatching { Json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: return ""
            val event = parseLine(line) ?: return ""
            event.inputTokens?.let { inputTokens = it }; event.outputTokens?.let { outputTokens = it }; event.finishReason?.let { finishReason = it }
            val delta = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.let { it["delta"] ?: it["message"] }?.jsonObject
            delta?.get("tool_calls")?.takeIf { it is JsonArray }?.jsonArray?.forEachIndexed { position, element ->
                val c = element.jsonObject
                val index = c["index"]?.jsonPrimitive?.intOrNull ?: position
                val fn = c["function"]?.jsonObject
                val prev = calls[index]
                val id = c["id"]?.jsonPrimitive?.contentOrNull ?: prev?.first ?: "call_$index"
                val name = fn?.get("name")?.jsonPrimitive?.contentOrNull ?: prev?.second ?: ""
                val args = prev?.third ?: StringBuilder()
                fn?.get("arguments")?.let { a -> args.append(if (a is JsonPrimitive) a.contentOrNull ?: "" else a.toString()) }
                calls[index] = Triple(id, name, args)
            }
            text.append(event.text)
            return event.text
        }

        val toolCalls: List<Triple<String, String, String>> get() = calls.values.map { Triple(it.first, it.second, it.third.toString()) }.filter { it.second.isNotBlank() }

        fun assistantMessage(): JsonObject = buildJsonObject {
            put("role", "assistant"); put("content", text.toString())
            put("tool_calls", buildJsonArray { toolCalls.forEach { (id, name, args) -> add(buildJsonObject {
                put("id", id); put("type", "function")
                put("function", buildJsonObject { put("name", name); put("arguments", args.ifBlank { "{}" }) })
            }) } })
        }

        companion object {
            fun toolResult(id: String, name: String, content: String): JsonObject = buildJsonObject {
                put("role", "tool"); put("tool_call_id", id); put("name", name); put("content", content)
            }
        }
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
