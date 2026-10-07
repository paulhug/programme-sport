package com.programmesport.anatomy

import java.text.Normalizer

/**
 * Texte français → endroits du corps. Il LOCALISE, il n'interprète pas : « pas mal au genou »
 * trouve le genou (la négation reste l'affaire du triage de Work, `PainTriage`), et aucun mot
 * d'affection n'est reconnu comme synonyme d'un endroit.
 *
 * Correspondance la plus longue d'abord (« haut du dos » avant « dos »), pluriels simples
 * tolérés, côté cherché dans la même proposition (« mollet gauche et genou droit »).
 */
class AnatomyLexicon(private val taxonomy: AnatomyTaxonomy) {
    data class Match(
        val text: String,
        /** Plusieurs candidats = ambigu (« dos » : haut ou bas ?) ; à faire préciser, jamais choisi au hasard. */
        val candidates: List<StructureId>,
        /** Vide : côté non dit. */
        val sides: Set<BodySide>,
    ) {
        val ambiguous get() = candidates.size > 1
    }

    data class Result(val matches: List<Match>, val selection: AnatomySelection, val needsClarification: List<Match>) {
        override fun toString() = "Lexicon.Result(${matches.size} correspondances)"
    }

    private val phrases: Map<List<String>, List<StructureId>> = buildMap<List<String>, MutableList<StructureId>> {
        taxonomy.structures.forEach { s ->
            (s.synonymsFr + s.labelFr.lowercase()).forEach { phrase ->
                val tokens = tokens(phrase)
                if (tokens.isNotEmpty()) getOrPut(tokens) { mutableListOf() }.let { if (s.id !in it) it += s.id }
            }
        }
    }.mapValues { (_, ids) -> preferMostGeneral(ids) }
    private val longest = phrases.keys.maxOf { it.size }

    fun resolve(text: String): Result {
        val toks = tokens(text)
        val matches = mutableListOf<Match>()
        var i = 0
        while (i < toks.size) {
            val len = (minOf(longest, toks.size - i) downTo 1).firstOrNull { phrases.containsKey(toks.subList(i, i + it)) }
            if (len == null) {
                i++
                continue
            }
            matches += Match(toks.subList(i, i + len).joinToString(" "), phrases.getValue(toks.subList(i, i + len)), sidesAround(toks, i, i + len))
            i += len
        }
        val certain = mutableListOf<BodySite>()
        val unclear = mutableListOf<Match>()
        matches.forEach { m ->
            val id = m.candidates.singleOrNull()
            val s = id?.let { taxonomy[it] }
            when {
                s == null -> unclear += m
                !s.paired -> certain += BodySite(s.id, BodySide.MIDLINE)
                m.sides.isEmpty() -> unclear += m
                else -> m.sides.forEach { certain += BodySite(s.id, it) }
            }
        }
        return Result(matches, AnatomySelection.of(taxonomy, *certain.distinct().take(AnatomySelection.MAX_SITES).toTypedArray()), unclear)
    }

    /** Un même mot pour une région et ses structures (« mollet ») désigne la région. */
    private fun preferMostGeneral(ids: List<StructureId>): List<StructureId> {
        val regions = ids.filter { it.kind == StructureKind.REGION }
        return if (regions.isNotEmpty()) regions else ids
    }

    private fun sidesAround(toks: List<String>, start: Int, end: Int): Set<BodySide> {
        fun scan(range: IntProgression): Set<BodySide> {
            for (k in range) {
                val t = toks[k]
                if (t in CLAUSE_BREAKS) return emptySet()
                when (t) {
                    "gauche" -> return setOf(BodySide.LEFT)
                    "droit", "droite" -> return setOf(BodySide.RIGHT)
                    "deu" -> return setOf(BodySide.LEFT, BodySide.RIGHT) // « deux », singularisé
                }
            }
            return emptySet()
        }
        val after = scan(end until minOf(toks.size, end + 4))
        return after.ifEmpty { scan((start - 1) downTo maxOf(0, start - 3)) }
    }

    companion object {
        private val CLAUSE_BREAKS = setOf("et", "mais", "puis", "ou", "avec", "car", "quand", "alors")

        /** Minuscules, sans accents, apostrophes et traits d'union séparés, pluriels simples ramenés au singulier. */
        fun tokens(text: String): List<String> =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .split(Regex("[^a-z0-9]+"))
                .filter { it.isNotEmpty() }
                .map { singular(it) }

        private fun singular(t: String): String = when {
            t.length > 4 && t.endsWith("aux") -> t.dropLast(3) + "al"
            t.length > 3 && (t.endsWith("s") || t.endsWith("x")) && !t.endsWith("ss") -> t.dropLast(1)
            else -> t
        }
    }
}
