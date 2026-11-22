package com.programmesport.adaptive

import com.programmesport.ExternalTool
import com.programmesport.ToolOutput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Ce que fait l'Assistant pendant ses outils, montré dans la bulle d'attente (« Je cherche des pistes autour de toi… »),
 * et la ligne de temps du tour (outil, durée, issue), ajoutée à son diagnostic. Mémoire vive, un tour à la fois.
 */
internal object AssistantToolProgress {
    private val state = MutableStateFlow<String?>(null)
    val current: StateFlow<String?> get() = state
    private val lines = mutableListOf<String>()

    fun show(text: String?) { state.value = text }
    @Synchronized fun begin() { lines.clear(); state.value = null }
    @Synchronized fun record(line: String) { if (lines.size < 20) lines += line }
    @Synchronized fun timeline(): List<String> = lines.toList()
    fun end() { state.value = null }

    fun labelFr(name: String, args: JsonObject): String {
        fun s(k: String) = (args[k] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
        val around = s("depart") ?: s("autour_de")
        val where = around?.let { if (RouteComposition.meansHere(it) || it == "chez moi") " autour de toi" else " depuis $it" } ?: ""
        return when (name) {
            "calculer_itineraire" -> "Je calcule des parcours$where…"
            "trouver_lieux" -> "Je cherche ${when (s("categorie")) { "piste" -> "des pistes"; "stade" -> "des stades"; "parc" -> "des parcs"
                "agres" -> "des agrès"; "foret" -> "des forêts"; "hebergement" -> "des hébergements"; "point_eau" -> "des points d'eau"
                "village" -> "des villages"; else -> "des lieux" }}${where.replace(" depuis ", " autour de ")}…"
            "preparer_trek" -> "Je prépare le trek étape par étape…"
            "parcours_balises" -> "Je cherche les parcours balisés$where…"
            "preparer_sortie" -> "Je prépare la sortie : lumière, météo, eau…"
            "meteo", "lire_meteo" -> "Je lis la météo…"
            else -> "Je consulte l'application…"
        }
    }

    /** Un connecteur de l'application, avec sa progression et sa durée. */
    fun wrap(inner: ExternalTool, onResult: (String, JsonObject, ToolOutput) -> Unit = { _, _, _ -> }): ExternalTool = object : ExternalTool {
        override val spec = inner.spec
        override fun requiresHealthAccess(arguments: JsonObject) = inner.requiresHealthAccess(arguments)
        override suspend fun run(arguments: JsonObject): ToolOutput {
            show(labelFr(spec.name, arguments))
            val started = System.nanoTime()
            var outcome = "échec"
            try {
                return inner.run(arguments).also { outcome = if (it.routes.isNotEmpty()) "${it.routes.size} résultat(s)" else "réponse"; onResult(spec.name, arguments, it) }
            } catch (c: kotlinx.coroutines.CancellationException) { outcome = "annulé"; throw c }
            finally {
                record("${spec.name} · ${(System.nanoTime() - started) / 1_000_000} ms · $outcome")
                show(null)
            }
        }
    }
}
