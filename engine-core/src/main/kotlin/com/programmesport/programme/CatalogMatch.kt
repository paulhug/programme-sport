package com.programmesport.programme

import com.programmesport.Exercise
import java.text.Normalizer

/**
 * Retrouve un exercice du catalogue dans une phrase libre, quelle que soit l'écriture :
 * « développer coucher », « dév couché », « tractions », « rameur », « gainage »…
 * Chaque mot est réduit à sa racine (6 lettres) ; la clé la plus longue trouvée l'emporte ;
 * à égalité, l'exercice au nom le plus court (le plus général) est choisi.
 */
object CatalogMatch {
    private val STOP = setOf("a", "au", "aux", "de", "des", "du", "la", "le", "les", "en", "sur", "et", "avec", "un", "une", "l", "d")
    /** Premiers mots trop génériques pour désigner seuls un exercice. */
    private val VAGUE = setOf("course", "marche", "maintie", "balanc", "extens", "flexio", "montee", "prepar", "etirem", "mobili", "rotati",
        "travai", "exerci", "gainag", "develo", "souleve", "soulev", "squat")

    fun fold(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace('’', '\'')
    fun stems(s: String) = fold(s).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() && it !in STOP }
        .map { w -> w.removeSuffix("s").let { if (it.length > 6) it.take(6) else it } }

    data class Hit(val exercise: Exercise, val keyLength: Int)

    /** Mots courants qui ne figurent pas dans les noms du catalogue. */
    private val SYNONYMS = mapOf("planche" to "front_plank", "gainage" to "front_plank", "swing" to "kb_swing",
        "bench" to "bench", "pull up" to "pullup", "push up" to "pushup", "corde a sauter" to "single_under", "velo" to "bike",
        "natation" to "swim", "nage" to "swim")

    private fun keys(e: Exercise): List<List<String>> {
        val names = listOf(e.fr) + e.aliases + e.id.replace('_', ' ')
        return names.flatMap { name ->
            val w = stems(name)
            listOfNotNull(w.takeIf { it.isNotEmpty() }, w.take(1).takeIf { it.size == 1 && it[0].length >= 5 && it[0] !in VAGUE }) +
                w.windowed(2)
        }.distinct()
    }

    fun find(clause: String, catalog: List<Exercise>): Exercise? {
        val folded = " " + fold(clause).replace(Regex("[^a-z0-9]+"), " ") + " "
        val synonym = SYNONYMS.entries.firstOrNull { (word, _) -> " $word " in folded || " ${word}s " in folded }?.let { (_, id) ->
            catalog.firstOrNull { it.id == id } }
        val words = stems(clause)
        fun contains(key: List<String>) = key.isNotEmpty() && (0..words.size - key.size).any { i -> key.indices.all { j -> words[i + j] == key[j] } }
        // Un nom entier retrouvé (« Burpee », « Tractions ») passe devant une variante qui ne partage qu'un mot.
        fun whole(e: Exercise) = (listOf(e.fr) + e.aliases).any { n -> stems(n).let { it.isNotEmpty() && contains(it) } }
        val matched = catalog.mapNotNull { e -> keys(e).filter(::contains).maxOfOrNull { k -> k.sumOf { it.length } }?.let { Hit(e, it + if (whole(e)) 100 else 0) } }
            .sortedWith(compareByDescending<Hit> { it.keyLength }.thenBy { it.exercise.fr.length }).firstOrNull()?.exercise
        // A complete catalogue name retains its variant and convention. Generic synonyms
        // remain fallbacks for "gainage", "bench", etc., rather than overriding that evidence.
        return matched?.takeIf(::whole) ?: synonym ?: matched
    }

    /** Nom court lisible : les deux premiers mots significatifs du nom français (« Développé couché »). */
    fun shortName(e: Exercise): String = e.fr.split(" ").filter { fold(it) !in STOP }.take(2).joinToString(" ")
}
