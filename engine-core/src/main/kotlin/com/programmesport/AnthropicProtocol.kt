package com.programmesport

import kotlinx.serialization.json.*

/**
 * D-27 — le dialogue avec l'API Messages d'Anthropic (réponse progressive SSE), sans réseau.
 * Les consignes partent en bloc système marqué « cache » : relues à chaque tour, elles coûtent dix fois moins.
 */
object AnthropicProtocol {
    const val ENDPOINT = "https://api.anthropic.com/v1/messages"
    const val SONNET = "claude-sonnet-5-5"
    const val HAIKU = "claude-haiku-5-5"

    /** Tarifs publiés (USD par million de jetons, platform.claude.com/docs/en/about-claude/pricing, 01/11/2026), comptés en micro-euros à parité prudente. */
    data class Price(val inputPerMillion: Double, val outputPerMillion: Double)
    val PRICES = mapOf(SONNET to Price(2.00, 10.00), HAIKU to Price(0.10, 0.50))
    const val REASONING_HEADROOM_TOKENS = 1000
    const val WEB_SEARCH_TOOL = "web_search_20250305"
    const val MAX_SEARCHES = 3
    /** 10 $ les 1 000 recherches (tarif publié), soit 10 000 micro-euros par recherche à parité prudente. */
    const val SEARCH_MICROS = 10_000L

    fun requestBody(model: String, conversation: ChatConversation, message: String, maxOutputTokens: Int, stream: Boolean = true): String {
        val messages = buildJsonArray {
            for ((user, assistant) in conversation.replay) {
                add(buildJsonObject { put("role", "user"); put("content", user) })
                add(buildJsonObject { put("role", "assistant"); put("content", assistant) })
            }
            val text = if (conversation.correction.isBlank()) message else "${conversation.correction.trim()}\n\n$message"
            add(buildJsonObject { put("role", "user"); put("content", text) })
        }
        return buildJsonObject {
            put("model", model)
            put("system", buildJsonArray { add(buildJsonObject {
                put("type", "text"); put("text", conversation.preface)
                put("cache_control", buildJsonObject { put("type", "ephemeral") })
            }) })
            put("messages", messages)
            put("max_tokens", maxOutputTokens + REASONING_HEADROOM_TOKENS)
            put("stream", stream)
            // Claude 5.5 refuse `temperature` ; raisonnement adaptatif bas, comme au banc du 01/11.
            put("thinking", buildJsonObject { put("type", "adaptive") })
            put("output_config", buildJsonObject { put("effort", "low") })
            // D-25 (IA-3) : information actuelle (météo, actualité, horaires) → recherche web côté Anthropic, 3 au plus.
            if (conversation.webSearch) put("tools", buildJsonArray { add(buildJsonObject {
                put("type", WEB_SEARCH_TOOL); put("name", "web_search"); put("max_uses", MAX_SEARCHES)
            }) })
        }.toString()
    }

    data class Event(val text: String = "", val inputTokens: Int? = null, val cacheRead: Int? = null, val cacheWrite: Int? = null,
                     val outputTokens: Int? = null, val done: Boolean = false, val stopReason: String? = null, val error: String? = null,
                     val searches: Int? = null)

    /** Seules les lignes `data:` comptent ; seul le texte visible (`text_delta`) est montré, jamais la réflexion. */
    fun parseLine(line: String): Event? {
        val t = line.trim()
        if (!t.startsWith("data:")) return null
        val o = runCatching { Json.parseToJsonElement(t.removePrefix("data:").trim()).jsonObject }.getOrNull() ?: return null
        return when (o["type"]?.jsonPrimitive?.contentOrNull) {
            "message_start" -> o["message"]?.jsonObject?.get("usage")?.jsonObject?.let { u ->
                Event(inputTokens = u.int("input_tokens"), cacheRead = u.int("cache_read_input_tokens"), cacheWrite = u.int("cache_creation_input_tokens"), outputTokens = u.int("output_tokens"))
            } ?: Event()
            "content_block_delta" -> o["delta"]?.jsonObject?.let { d ->
                if (d["type"]?.jsonPrimitive?.contentOrNull == "text_delta") Event(text = d["text"]?.jsonPrimitive?.contentOrNull ?: "") else Event()
            } ?: Event()
            "message_delta" -> Event(outputTokens = o["usage"]?.jsonObject?.int("output_tokens"),
                searches = o["usage"]?.jsonObject?.get("server_tool_use")?.takeIf { it !is JsonNull }?.jsonObject?.int("web_search_requests"),
                stopReason = o["delta"]?.jsonObject?.get("stop_reason")?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull)
            "message_stop" -> Event(done = true)
            "error" -> Event(error = o["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: "erreur", done = true)
            else -> Event()
        }
    }
    private fun JsonObject.int(k: String) = this[k]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull

    /** Coût en micro-euros : lecture en cache à 10 % du prix d'entrée, écriture en cache à 125 %. */
    fun costMicros(model: String, input: Int, output: Int, cacheRead: Int = 0, cacheWrite: Int = 0): Long {
        val p = PRICES[model] ?: PRICES.getValue(SONNET)
        return kotlin.math.ceil(input * p.inputPerMillion + cacheRead * p.inputPerMillion * 0.1 + cacheWrite * p.inputPerMillion * 1.25 + output * p.outputPerMillion).toLong()
    }

    fun maximumCostMicros(model: String, requestChars: Int, maxOutputTokens: Int, webSearch: Boolean = false): Long =
        // Avec la recherche, les pages lues entrent dans le contexte : marge large (20 000 jetons) et trois recherches.
        costMicros(model, if (webSearch) 20_000 else 0, maxOutputTokens + REASONING_HEADROOM_TOKENS, cacheWrite = requestChars / 3 + 1) +
            if (webSearch) MAX_SEARCHES * SEARCH_MICROS else 0
}

/**
 * D-27 — qui répond en ligne. Mistral (crédits inclus dans l'abonnement du propriétaire) prend la conversation courante ;
 * Claude Sonnet prend les tours exigeants (santé, plan, analyse, objectif, Chemin), puis Claude Haiku au-delà de 80 % de
 * son plafond. Chaque fournisseur garde son propre plafond ; quand tout est épuisé ou absent, le modèle local répond.
 */
object CloudRouting {
    enum class Provider { MISTRAL, CLAUDE }
    data class Choice(val provider: Provider, val model: String)
    data class Budget(val available: Boolean, val usedFraction: Double)

    fun order(demanding: Boolean, mistral: Budget, claude: Budget): List<Choice> {
        val sonnet = Choice(Provider.CLAUDE, AnthropicProtocol.SONNET)
        val haiku = Choice(Provider.CLAUDE, AnthropicProtocol.HAIKU)
        val large = Choice(Provider.MISTRAL, MistralProtocol.DEFAULT_MODEL)
        val claudeBest = if (claude.usedFraction < 0.8) sonnet else haiku
        val wanted = if (demanding) listOf(claudeBest, large, haiku) else listOf(large, haiku, claudeBest)
        return wanted.distinct().filter { (if (it.provider == Provider.MISTRAL) mistral else claude).available }
    }
}
