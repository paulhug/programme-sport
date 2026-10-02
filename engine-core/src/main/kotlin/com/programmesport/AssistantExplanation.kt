package com.programmesport

/**
 * « Voir pourquoi », rangé par nature (loi XI, conséquence 10) : ce qui est observé dans le
 * journal, ce que l'application a calculé ou cherché, ce qui n'est qu'une lecture, ce qui reste
 * incertain, ce qui manque.
 *
 * Les lignes adressées au modèle lui-même (« Consigne », « Pertinence », boutons) ne sont pas
 * des raisons : elles n'apparaissent pas. Un fait d'un format plus ancien, sans préfixe, est rangé
 * sous « Calculé par l'application », qui était son sens.
 */
object AssistantExplanation {

    data class Group(val title: String, val lines: List<String>)

    private val ORDER = listOf(
        "Ce que dit ton journal" to listOf("Observé", "Déclaré", "Compris"),
        "Calculé par l'application" to listOf("Calcul", "Recalibrage en cours"),
        "Recherché dans ton journal" to listOf("Recherche"),
        "Définitions" to listOf("Référence"),
        "Interprétation" to listOf("Interprétation", "Hypothèse", "À remarquer si c'est utile à ta réponse"),
        "Incertain" to listOf("Incertitude"),
        "Ce qui manque" to listOf("Non disponible", "À demander", "À préciser"),
        "Base de la réponse précédente" to listOf("Base de la réponse précédente"),
    )
    private val HIDDEN = listOf("Consigne", "Pertinence", "Boutons sous ta réponse")

    fun group(facts: List<String>): List<Group> {
        val buckets = linkedMapOf<String, MutableList<String>>()
        ORDER.forEach { (title, _) -> buckets[title] = mutableListOf() }
        facts.forEach { fact ->
            if (HIDDEN.any { fact.startsWith(it) }) return@forEach
            val (title, prefix) = ORDER.firstNotNullOfOrNull { (title, prefixes) ->
                prefixes.firstOrNull { fact.startsWith(it) }?.let { title to it }
            } ?: ("Calculé par l'application" to "")
            val text = if (prefix.isEmpty()) fact else fact.removePrefix(prefix).trimStart(' ', '—', ':').trim()
            buckets.getValue(title) += text.replaceFirstChar { it.uppercase() }
        }
        return buckets.filterValues { it.isNotEmpty() }.map { (title, lines) -> Group(title, lines) }
    }
}
