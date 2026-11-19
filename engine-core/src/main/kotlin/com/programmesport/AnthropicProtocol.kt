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
    const val MAX_SEARCHES = 2
    const val WEB_INPUT_TOKENS_PER_SEARCH = 40_000
    /** 10 $ les 1 000 recherches (tarif publié), soit 10 000 micro-euros par recherche à parité prudente. */
    const val SEARCH_MICROS = 10_000L

    fun requestBody(model: String, conversation: ChatConversation, message: String, maxOutputTokens: Int, stream: Boolean = true,
                    tools: List<ToolSpec> = emptyList(), extraMessages: JsonArray = JsonArray(emptyList())): String {
        val messages = buildJsonArray {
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
            // D-25 (IA-3) : information actuelle (météo, actualité, horaires) → recherche web côté Anthropic, 2 au plus.
            if (conversation.webSearch || tools.isNotEmpty()) put("tools", buildJsonArray {
                tools.forEach { t -> add(buildJsonObject { put("name", t.name); put("description", t.description); put("input_schema", t.parameters) }) }
                if (conversation.webSearch) add(buildJsonObject { put("type", WEB_SEARCH_TOOL); put("name", "web_search"); put("max_uses", MAX_SEARCHES) })
            })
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
            "message_delta" -> Event(inputTokens = o["usage"]?.jsonObject?.int("input_tokens"),
                cacheRead = o["usage"]?.jsonObject?.int("cache_read_input_tokens"),
                cacheWrite = o["usage"]?.jsonObject?.int("cache_creation_input_tokens"),
                outputTokens = o["usage"]?.jsonObject?.int("output_tokens"),
                searches = o["usage"]?.jsonObject?.get("server_tool_use")?.takeIf { it !is JsonNull }?.jsonObject?.int("web_search_requests"),
                stopReason = o["delta"]?.jsonObject?.get("stop_reason")?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull)
            "message_stop" -> Event(done = true)
            "error" -> Event(error = o["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: "erreur", done = true)
            else -> Event()
        }
    }
    private fun JsonObject.int(k: String) = this[k]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull

    /**
     * D-25 (IA-2) — un tour en flux, reconstruit bloc par bloc. Avec la réflexion active, Anthropic exige qu'on
     * renvoie les blocs `thinking` signés tels quels quand on relance après un appel d'outil : on les garde donc,
     * sans jamais les montrer. Le texte visible part tout de suite.
     */
    class Accumulator {
        private val blocks = sortedMapOf<Int, MutableMap<String, Any?>>()
        val text = StringBuilder()
        var inputTokens = 0; var cacheRead = 0; var cacheWrite = 0; var outputTokens: Int? = null; var searches = 0
        var stopReason: String? = null; var error: String? = null; var done = false
        var inputUsageReported = false; private set
        var finalOutputUsageReported = false; private set

        fun feed(line: String): String {
            val t = line.trim()
            if (!t.startsWith("data:")) return ""
            val o = runCatching { Json.parseToJsonElement(t.removePrefix("data:").trim()).jsonObject }.getOrNull() ?: return ""
            val e = parseLine(line) ?: return ""
            e.inputTokens?.let { inputTokens = it; inputUsageReported = true }; e.cacheRead?.let { cacheRead = it }; e.cacheWrite?.let { cacheWrite = it }
            e.outputTokens?.let { outputTokens = it }; e.stopReason?.let { stopReason = it }; e.searches?.let { searches = it }
            e.error?.let { error = it }; if (e.done) done = true
            if (o["type"]?.jsonPrimitive?.contentOrNull == "message_delta" && e.outputTokens != null) finalOutputUsageReported = true
            val index = o["index"]?.jsonPrimitive?.intOrNull
            when (o["type"]?.jsonPrimitive?.contentOrNull) {
                "content_block_start" -> if (index != null) blocks[index] = o["content_block"]!!.jsonObject.toMutableMap<String, Any?>().also { b ->
                    if (b["type"].str() in setOf("tool_use", "server_tool_use")) b["input_json"] = StringBuilder()
                    if (b["type"].str() == "text") b["text"] = StringBuilder((b["text"] as? JsonPrimitive)?.contentOrNull ?: "")
                    if (b["type"].str() == "thinking") b["thinking"] = StringBuilder((b["thinking"] as? JsonPrimitive)?.contentOrNull ?: "")
                }
                "content_block_delta" -> if (index != null) {
                    val b = blocks[index] ?: return e.text
                    val d = o["delta"]!!.jsonObject
                    when (d["type"]?.jsonPrimitive?.contentOrNull) {
                        "text_delta" -> (b["text"] as? StringBuilder)?.append(d["text"]?.jsonPrimitive?.contentOrNull ?: "")
                        "thinking_delta" -> (b["thinking"] as? StringBuilder)?.append(d["thinking"]?.jsonPrimitive?.contentOrNull ?: "")
                        "signature_delta" -> b["signature"] = d["signature"]
                        "input_json_delta" -> (b["input_json"] as? StringBuilder)?.append(d["partial_json"]?.jsonPrimitive?.contentOrNull ?: "")
                    }
                }
            }
            text.append(e.text)
            return e.text
        }

        private fun Any?.str() = (this as? JsonPrimitive)?.contentOrNull

        /** Les pages réellement renvoyées par la recherche web d'Anthropic : titre et lien (https seulement). */
        val webSources: List<Pair<String, String>> get() = blocks.values.filter { it["type"].str() == "web_search_tool_result" }
            .flatMap { b -> (b["content"] as? JsonArray).orEmpty().mapNotNull { r ->
                val o = r as? JsonObject ?: return@mapNotNull null
                val url = o["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("https://") && it.length <= 500 } ?: return@mapNotNull null
                (o["title"]?.jsonPrimitive?.contentOrNull?.take(160) ?: url) to url
            } }.distinctBy { it.second }

        /** Les appels aux outils de l'application (pas la recherche web, exécutée par Anthropic). */
        val toolUses: List<Triple<String, String, String>> get() = blocks.values.filter { it["type"].str() == "tool_use" }
            .map { Triple(it["id"].str() ?: "", it["name"].str() ?: "", (it["input_json"] as? StringBuilder)?.toString()?.ifBlank { "{}" } ?: "{}") }

        /** Le message assistant à renvoyer tel quel : réflexion signée, texte, appels d'outils, recherches serveur. */
        fun assistantMessage(): JsonObject = buildJsonObject {
            put("role", "assistant")
            put("content", buildJsonArray { blocks.values.forEach { b -> add(buildJsonObject {
                for ((k, v) in b) when {
                    k == "input_json" -> put("input", runCatching { Json.parseToJsonElement((v as StringBuilder).toString().ifBlank { "{}" }) }.getOrElse { JsonObject(emptyMap()) })
                    k == "input" && b.containsKey("input_json") -> Unit
                    k == "citations" -> Unit
                    v is StringBuilder -> put(k, v.toString())
                    v is JsonElement -> put(k, v)
                }
            }) } })
        }

        companion object {
            fun toolResults(results: List<Pair<String, String>>): JsonObject = buildJsonObject {
                put("role", "user")
                put("content", buildJsonArray { results.forEach { (id, content) -> add(buildJsonObject {
                    put("type", "tool_result"); put("tool_use_id", id); put("content", content)
                }) } })
            }
        }
    }

    /** Coût en micro-euros : lecture en cache à 10 % du prix d'entrée, écriture en cache à 125 %. */
    fun costMicros(model: String, input: Int, output: Int, cacheRead: Int = 0, cacheWrite: Int = 0): Long {
        val p = PRICES[model] ?: PRICES.getValue(SONNET)
        return kotlin.math.ceil(input * p.inputPerMillion + cacheRead * p.inputPerMillion * 0.1 + cacheWrite * p.inputPerMillion * 1.25 + output * p.outputPerMillion).toLong()
    }

    /** D-45: count the final UTF-8 request at cache-write price and the actual output cap. */
    fun maximumCostMicros(model: String, requestBody: String): Long {
        val bound = CloudRequestBounds.of(requestBody)
        val dialogue = costMicros(model, 0, bound.outputTokens, cacheWrite = bound.inputTokens)
        val webSearch = (bound.body["tools"] as? JsonArray)?.any {
            (it as? JsonObject)?.get("type")?.jsonPrimitive?.contentOrNull == WEB_SEARCH_TOOL
        } == true
        // The approved web allowance is not a provider-enforced page-size bound.
        val web = if (webSearch) Math.addExact(costMicros(model, MAX_SEARCHES * WEB_INPUT_TOKENS_PER_SEARCH, 0),
            MAX_SEARCHES * SEARCH_MICROS) else 0L
        return Math.addExact(dialogue, web)
    }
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
        // Décision du propriétaire (19/11) : Mistral d'abord, toujours (crédit mensuel inclus dans son abonnement) ;
        // Claude prend le relais si Mistral est indisponible — Sonnet pour une demande exigeante, sinon Haiku.
        val wanted = if (demanding) listOf(large, claudeBest, haiku) else listOf(large, haiku, claudeBest)
        return wanted.distinct().filter { (if (it.provider == Provider.MISTRAL) mistral else claude).available }
    }
}
