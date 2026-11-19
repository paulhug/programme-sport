package com.programmesport.adaptive

import com.programmesport.ChatConversation
import com.programmesport.LocalChatBackend
import kotlinx.serialization.json.*

/**
 * Le modèle du téléphone (Gemma) choisit un outil par un JSON strict, l'application le valide et l'exécute : une demande
 * d'itinéraire, de lieu ou de météo n'a pas besoin de partir en ligne. Le prompt reste court (catalogue de 4 outils, bien
 * sous la fenêtre de 8 192 jetons) ; un JSON invalide ou un outil inconnu rend null, et la réponse locale habituelle suit.
 */
internal object LocalToolRouter {
    private val CATALOG = """
Tu choisis UN outil pour la demande. Réponds UNIQUEMENT par un objet JSON, sans texte autour :
{"outil": "<nom>", "arguments": {...}}  ou  {"outil": "aucun"}
Outils :
- calculer_itineraire {"depart": lieu ou "ma position", "distance_km"?: nombre, "duree_min"?: nombre, "pratique"?: "course"|"trail"|"marche"|"randonnee"|"velo", "arrivee"?: lieu}
- trouver_lieux {"categorie": "piste"|"stade"|"parc"|"agres"|"foret"|"hebergement"|"point_eau"|"village", "autour_de"?: lieu ou "ma position", "rayon_km"?: nombre}
- preparer_trek {"depart": lieu, "arrivee": lieu, "jours"?: nombre, "pratique"?: "randonnee"|"velo"|"bikepacking"}
- meteo {"lieu": lieu, "jours"?: nombre}
« chez moi », « ici », « près de moi » = "ma position".
""".trim()

    private val ALLOWED = mapOf(
        "calculer_itineraire" to setOf("depart", "distance_km", "duree_min", "pratique", "arrivee"),
        "trouver_lieux" to setOf("categorie", "autour_de", "rayon_km"),
        "preparer_trek" to setOf("depart", "arrivee", "jours", "pratique"),
        "meteo" to setOf("lieu", "jours"),
    )

    fun catalog(): String = CATALOG

    /** La demande ressemble-t-elle à un travail d'outil ? (sinon Gemma converse normalement) */
    fun toolish(text: String): Boolean = com.programmesport.AssistantPlannerPrompt.wantsPublishedRoutes(text) ||
        Regex("(?i)\\bm[ée]t[ée]o\\b|\\bpluie\\b|\\bvent\\b|\\btemp[ée]rature").containsMatchIn(text)

    /** Lit et valide la sortie du modèle : JSON strict, outil connu, arguments connus, chaînes et nombres bornés. */
    fun parse(output: String): LocalPlannerRequests.Call? {
        val start = output.indexOf('{'); val end = output.lastIndexOf('}')
        if (start < 0 || end <= start || end - start > 2_000) return null
        val obj = runCatching { Json.parseToJsonElement(output.substring(start, end + 1)).jsonObject }.getOrNull() ?: return null
        val tool = (obj["outil"] as? JsonPrimitive)?.contentOrNull?.trim() ?: return null
        val allowed = ALLOWED[tool] ?: return null
        val args = (obj["arguments"] as? JsonObject) ?: return null
        val clean = args.filterKeys { it in allowed }.mapNotNull { (k, v) ->
            val p = v as? JsonPrimitive ?: return@mapNotNull null
            if (p.isString) p.content.trim().take(80).takeIf { it.isNotEmpty() }?.let { k to JsonPrimitive(it) }
            else p.doubleOrNull?.takeIf { it.isFinite() && it in 0.0..5_000.0 }?.let { k to JsonPrimitive(it) }
        }.toMap()
        val required = when (tool) { "trouver_lieux" -> "categorie"; "preparer_trek" -> "arrivee"; "meteo" -> "lieu"; else -> "depart" }
        if (required !in clean) return null
        return LocalPlannerRequests.Call(tool, JsonObject(clean))
    }

    suspend fun choose(backend: LocalChatBackend, text: String): LocalPlannerRequests.Call? {
        val reply = runCatching {
            backend.chat(ChatConversation("outil-local", CATALOG, emptyList(), 0, outputTokens = 120), text.take(400)) {}
        }.getOrNull() ?: return null
        return parse(reply.text)
    }
}
