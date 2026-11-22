package com.programmesport

/** Les liens d'une réponse : seuls ceux qui figurent dans les sources du tour (résultats web, outils) sont gardés. */
object AssistantLinks {
    private val URL = Regex("https?://[^\\s)\\]>»\"']+")
    const val REMOVED = "(source non vérifiée retirée)"

    fun scrub(text: String, sources: String): String {
        val allowed = URL.findAll(sources).map { it.value.trimEnd('.', ',', ';', ':') }.toSet()
        return URL.replace(text) { m ->
            val url = m.value.trimEnd('.', ',', ';', ':'); val tail = m.value.removePrefix(url)
            if (url in allowed) m.value else REMOVED + tail
        }
    }
}
