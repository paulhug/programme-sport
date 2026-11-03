package com.programmesport

import kotlinx.serialization.json.*

/** D-45: count the complete transmitted UTF-8 body and each message envelope, never character statistics. */
internal object CloudRequestBounds {
    data class Bound(val inputTokens: Int, val outputTokens: Int, val body: JsonObject)
    fun of(requestBody: String): Bound {
        val body = Json.parseToJsonElement(requestBody).jsonObject
        val messages = body.getValue("messages").jsonArray.size + if (body["system"] != null) 1 else 0
        val input = Math.addExact(requestBody.toByteArray(Charsets.UTF_8).size.toLong(), Math.multiplyExact(messages.toLong(), 64L))
        val output = body.getValue("max_tokens").jsonPrimitive.int
        require(output >= 0)
        return Bound(Math.toIntExact(input), output, body)
    }
}
