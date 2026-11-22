package com.programmesport

import kotlinx.serialization.json.*

/**
 * Recherche web de Mistral (API Conversations, outil web_search), appelée à part et avant le tour normal : l'API de chat
 * ne la porte pas avec nos outils de fonction. Format vérifié le 19/11 (HTTP 200 en ~5 s) : les pages citées arrivent en
 * blocs tool_reference (titre, lien), la facture dans usage (prompt, completion, connector_tokens, connectors.web_search).
 */
object MistralWebSearch {
    const val ENDPOINT = "https://api.mistral.ai/v1/conversations"
    const val MODEL = "mistral-medium-latest"
    const val OUTPUT_TOKENS = 500
    /** Plafond de lecture du connecteur pour une recherche, observé à ~4 800 jetons : réservé large. */
    const val MAX_INPUT_TOKENS = 12_000
    /** Frais d'une recherche web, en micro-unités du budget : réservé à part, par appel compté. */
    const val FEE_MICROS = 30_000L

    data class Result(val text: String, val sources: List<Pair<String, String>>, val inputTokens: Int, val outputTokens: Int, val searches: Int)

    fun requestBody(query: String): String = buildJsonObject {
        put("model", MODEL)
        put("inputs", "Cherche sur le web des parcours ou lieux publiés (sites officiels, offices de tourisme, Visorando, AllTrails, Strava, " +
            "fédérations) pour cette demande et liste au plus quatre pages utiles avec leur titre : " + query.take(600))
        put("tools", buildJsonArray { add(buildJsonObject { put("type", "web_search") }) })
        put("completion_args", buildJsonObject { put("max_tokens", OUTPUT_TOKENS) })
        put("stream", false); put("store", false)
    }.toString()

    fun maximumCostMicros(): Long = Math.addExact(MistralProtocol.costMicros(MODEL, MAX_INPUT_TOKENS, OUTPUT_TOKENS), FEE_MICROS)

    fun costMicros(r: Result): Long = Math.addExact(MistralProtocol.costMicros(MODEL, r.inputTokens, r.outputTokens),
        Math.multiplyExact(FEE_MICROS, r.searches.coerceAtLeast(1).toLong()))

    fun parse(raw: String): Result {
        InputLimits.json(raw, 1_000_000)
        val root = Json.parseToJsonElement(raw).jsonObject
        val text = StringBuilder(); val sources = mutableListOf<Pair<String, String>>()
        root["outputs"]?.jsonArray.orEmpty().map { it.jsonObject }.filter { it["type"]?.jsonPrimitive?.contentOrNull == "message.output" }.forEach { out ->
            when (val c = out["content"]) {
                is JsonPrimitive -> text.append(c.contentOrNull.orEmpty())
                is JsonArray -> c.map { it.jsonObject }.forEach { part ->
                    when (part["type"]?.jsonPrimitive?.contentOrNull) {
                        "text" -> text.append(part["text"]?.jsonPrimitive?.contentOrNull.orEmpty())
                        "tool_reference" -> part["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("https://") && it.length <= 500 }?.let { url ->
                            sources += (part["title"]?.jsonPrimitive?.contentOrNull?.take(160)?.ifBlank { null } ?: url) to url }
                    }
                }
                else -> Unit
            }
        }
        val usage = root["usage"]?.jsonObject
        fun n(k: String) = usage?.get(k)?.jsonPrimitive?.intOrNull ?: 0
        val searches = usage?.get("connectors")?.jsonObject?.get("web_search")?.jsonPrimitive?.intOrNull ?: 0
        require(usage != null) { "Usage absent : coût non vérifiable." }
        return Result(text.toString().take(4_000), sources.distinctBy { it.second }.take(8), Math.addExact(n("prompt_tokens"), n("connector_tokens")), n("completion_tokens"), searches)
    }
}
