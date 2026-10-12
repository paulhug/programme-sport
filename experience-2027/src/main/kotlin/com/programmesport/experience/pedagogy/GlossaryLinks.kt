package com.programmesport.experience.pedagogy

import com.programmesport.GlossaryTerm
import java.text.Normalizer

/**
 * Les mots du lexique présents dans une fiche ou une séance, pour les ouvrir sur place : on lit la définition sans
 * quitter ce que l'on fait. Repérage par le terme lui-même (chacune de ses parties « A / B »), sans accents ni casse,
 * au pluriel simple, entre deux limites de mot. Les alias servent la recherche : ils ne sont pas cherchés dans un
 * texte, où des mots courts ou anglais produiraient des faux amis.
 */
object GlossaryLinks {
    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().replace('’', '\'')

    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<Regex>>()

    private fun patterns(t: GlossaryTerm): List<Regex> = cache.getOrPut(t.id) {
        t.term.split(" / ").map { it.trim() }.filter { it.length >= 2 }.map { part ->
            Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(normalize(part)) + "(?:s|x)?(?![\\p{L}\\p{N}])")
        }
    }

    /**
     * Termes cités dans [texts], dans l'ordre de leur première apparition ; [linked] (identifiants que le lexique
     * rattache à l'exercice) passent devant, même absents du texte. Au plus [limit].
     */
    fun find(texts: List<String>, glossary: List<GlossaryTerm>, linked: List<String> = emptyList(), limit: Int = 12): List<GlossaryTerm> {
        val text = normalize(texts.joinToString("\n"))
        val cited = glossary.mapNotNull { t -> patterns(t).mapNotNull { it.find(text)?.range?.first }.minOrNull()?.let { t to it } }
            .sortedBy { it.second }.map { it.first }
        val first = linked.mapNotNull { id -> glossary.firstOrNull { it.id == id } }
        return (first + cited).distinctBy { it.id }.take(limit)
    }

    /** Termes que le lexique rattache explicitement à un exercice. */
    fun linkedTo(exerciseId: String, glossary: List<GlossaryTerm>): List<String> = glossary.filter { exerciseId in it.exercises }.map { it.id }
}
