package com.programmesport

/**
 * IA-6 — une recherche globale formulée comme une question (« quand ai-je couru plus de 20 km ? ») est proposée à
 * l'Assistant, qui lit le journal par ses connecteurs. Un mot-clé (« traction ») reste une recherche ordinaire.
 */
object SearchQuestion {
    private val OPENERS = Regex("""^(quand|combien|quel|quelle|quels|quelles|o[uù]|comment|pourquoi|est-ce|ai-je|suis-je|dois-je|mes|ma|mon|montre|montre-moi|liste|r[ée]sume|compare|explique|donne-moi|qu'est-ce)\b""")

    fun isQuestion(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.length < 8 || q.split(Regex("""\s+""")).size < 3) return false
        return q.endsWith("?") || OPENERS.containsMatchIn(q)
    }
}
