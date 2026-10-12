package com.programmesport.experience.search

import java.text.Normalizer

/**
 * Recherche globale 2027 (recette Galaxy 0.46, WC-G46-SEARCH-01) : « traction » doit retrouver les
 * exercices, le matériel, les séances types, les programmes, les objectifs, les séances faites,
 * les activités, les parcours, le lexique — pas seulement des destinations de l'application.
 *
 * Ce moteur ne lit aucune donnée : l'hôte fournit des [SearchItem] déjà lisibles dans son contexte
 * (bibliothèque publique, et objets personnels seulement si [SearchScope.personal]). Il classe,
 * regroupe et explique ; il n'invente aucun résultat ni synonyme. Aucune mesure de santé, aucune
 * conversation n'est jamais un [SearchItem].
 */
enum class SearchKind(val groupFr: String, val oneFr: String, val personal: Boolean, internal val order: Int) {
    EXERCISE("Exercices", "Exercice", false, 0),
    EQUIPMENT("Matériel", "Matériel", false, 1),
    TEMPLATE("Séances types", "Séance type", false, 2),
    PROGRAM("Mes programmes", "Programme", true, 3),
    GOAL("Mes objectifs", "Objectif", true, 4),
    SESSION("Mes séances guidées", "Séance", true, 5),
    ACTIVITY("Mes activités", "Activité", true, 6),
    ROUTE("Mes parcours", "Parcours", true, 7),
    DEFINITION("Lexique", "Définition", false, 8),
    FEATURE("Fonctions", "Fonction", false, 9),
}

/**
 * Un objet cherchable. [titleFr] est le nom affiché ; [aliases] les autres noms réels (anglais,
 * variantes du catalogue) ; [body] du texte qui peut répondre à la question (définition,
 * description) mais compte moins que le nom. [at] : date de l'objet personnel (récence).
 */
data class SearchItem(
    val kind: SearchKind,
    val id: String,
    val titleFr: String,
    val subtitleFr: String,
    val aliases: List<String> = emptyList(),
    val body: List<String> = emptyList(),
    val at: Long? = null,
)

data class SearchScope(val personal: Boolean = true, val kinds: Set<SearchKind> = SearchKind.entries.toSet())

/** Un résultat, avec la raison lisible quand ce n'est pas le nom affiché qui a répondu. */
data class SearchHit(val item: SearchItem, val score: Int, val whyFr: String?, val highlight: IntRange?)

data class SearchGroup(val kind: SearchKind, val titleFr: String, val hits: List<SearchHit>, val hidden: Int)

data class SearchScene(
    val query: String,
    val groups: List<SearchGroup>,
    val total: Int,
    /** « 12 résultats » / « Aucun résultat pour « tractoin » » : annoncé à TalkBack. */
    val summaryFr: String,
    /** Ce que la recherche ne regarde pas, dit honnêtement. */
    val scopeFr: String,
    /** Correction proposée quand rien ne correspond exactement mais qu'un nom est proche. */
    val didYouMeanFr: String?,
)

object GlobalSearch {
    private val stop = setOf("de", "du", "des", "la", "le", "les", "a", "au", "aux", "en", "et", "un", "une", "avec", "sur", "pour", "d", "l", "the", "of")

    private val marks = Regex("\\p{M}+")
    private val apostrophes = Regex("[’'`´]")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /** Minuscules, sans accents, apostrophes et ponctuation en espaces. */
    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(marks, "")
            .replace(apostrophes, " ").replace(separators, " ").trim()

    /** Mots significatifs ; pluriel simple ramené au singulier (« tractions » → « traction »). */
    fun tokens(s: String): List<String> = normalize(s).split(' ').filter { it.isNotEmpty() && it !in stop }.map(::singular)

    private fun singular(t: String) = if (t.length > 3 && (t.endsWith('s') || t.endsWith('x')) && !t.endsWith("ss")) t.dropLast(1) else t

    /** Distance d'édition bornée (transposition comprise) : tolère « coucher » pour « couché », « tractoin ». */
    internal fun close(a: String, b: String): Boolean {
        if (a == b) return true
        val max = when { a.length >= 8 -> 2; a.length >= 4 -> 1; else -> 0 }
        if (max == 0 || kotlin.math.abs(a.length - b.length) > max) return false
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
        return d[a.length][b.length] <= max
    }

    private enum class Where { TITLE, ALIAS, BODY }

    /** Score d'un mot de la requête dans un champ : exact > début de mot > proche. 0 = absent. */
    private fun tokenScore(q: String, words: List<String>, where: Where): Int {
        val (exact, prefix, near) = when (where) { Where.TITLE -> Triple(10, 7, 4); Where.ALIAS -> Triple(8, 6, 3); Where.BODY -> Triple(3, 2, 0) }
        var best = 0
        for (w in words) {
            best = maxOf(best, when {
                w == q -> exact
                q.length >= 2 && w.startsWith(q) && where != Where.BODY -> prefix
                q.length >= 3 && w.startsWith(q) -> prefix
                near > 0 && q.length >= 4 && (close(q, w) || (w.length > q.length && close(q, w.take(q.length)))) -> near
                else -> 0
            })
            if (best == exact) break
        }
        return best
    }

    private class Scored(val score: Int, val why: String?, val highlight: IntRange?)

    private fun score(query: List<String>, whole: String, item: SearchItem): Scored? {
        val title = tokens(item.titleFr)
        val aliases = item.aliases.map { it to tokens(it) }
        val body = item.body.flatMap(::tokens)
        var total = 0
        var viaAlias: String? = null
        var viaBody = false
        var near = false
        for (q in query) {
            val t = tokenScore(q, title, Where.TITLE)
            val a = aliases.maxOfOrNull { (raw, words) -> tokenScore(q, words, Where.ALIAS).also { if (it > t && it > 0 && viaAlias == null) viaAlias = raw } } ?: 0
            val b = if (maxOf(t, a) == 0) tokenScore(q, body, Where.BODY) else 0
            val s = maxOf(t, a, b)
            if (s == 0) return null
            if (b > 0) viaBody = true
            // Le meilleur appariement de ce mot n'est qu'une orthographe proche (titre 4, autre nom 3).
            if ((s == t && t == 4) || (b == 0 && s == a && a == 3 && t < 3)) near = true
            total += s
        }
        val normTitle = normalize(item.titleFr)
        if (normTitle == whole) total += 30 else if (normTitle.startsWith(whole)) total += 15
        if (item.aliases.any { normalize(it) == whole }) total += 20
        val why = when {
            viaAlias != null && normTitle != whole -> "aussi appelé « ${viaAlias} »"
            viaBody -> "dans la description"
            near -> "orthographe proche"
            else -> null
        }
        val start = normTitle.indexOf(whole)
        // Les longueurs de la forme normalisée et du titre coïncident pour l'alphabet latin (accents retirés un à un).
        val highlight = if (start >= 0 && normTitle.length == item.titleFr.length) start until (start + whole.length) else null
        return Scored(total, why, highlight)
    }

    /** Shared matching and editorial scores; compatibility callers must not implement another matcher. */
    fun hits(query: String, items: List<SearchItem>, scope: SearchScope = SearchScope(), checkActive: () -> Unit = {}): List<SearchHit> {
        val q = tokens(query)
        if (q.isEmpty()) return emptyList()
        val whole = normalize(query)
        checkActive()
        return items.asSequence().onEachIndexed { index, _ -> if (index % 64 == 0) checkActive() }
            .filter { it.kind in scope.kinds && (scope.personal || !it.kind.personal) }
            .mapNotNull { item -> score(q, whole, item)?.let { SearchHit(item, it.score, it.why, it.highlight) } }.toList()
    }

    /** [expanded] : groupes ouverts en entier par l'utilisateur (« Voir les 12 exercices »), bornés à 100. */
    fun scene(query: String, items: List<SearchItem>, scope: SearchScope = SearchScope(), perGroup: Int = 5,
              expanded: Set<SearchKind> = emptySet(), checkActive: () -> Unit = {}): SearchScene {
        val q = tokens(query)
        val whole = normalize(query)
        val scopeFr = if (scope.personal) "Bibliothèque et vos données d'entraînement, sur ce téléphone. Les mesures de santé et les conversations ne sont jamais parcourues."
            else "Bibliothèque seulement. Vos objectifs, séances, activités et parcours ne sont pas parcourus."
        if (q.isEmpty()) return SearchScene(query, emptyList(), 0, "Tapez un exercice, un matériel, un objectif, une fonction…", scopeFr, null)
        val hits = hits(query, items, scope, checkActive)
        val groups = hits.groupBy { it.item.kind }.map { (kind, list) ->
            val sorted = list.sortedWith(compareByDescending<SearchHit> { it.score }.thenByDescending { it.item.at ?: 0L }.thenBy { it.item.titleFr.length }.thenBy { it.item.titleFr })
            val shown = if (kind in expanded) 100 else perGroup
            SearchGroup(kind, kind.groupFr, sorted.take(shown), (sorted.size - shown).coerceAtLeast(0))
        }.sortedWith(compareByDescending<SearchGroup> { it.hits.first().score }.thenBy { it.kind.order })
        val total = hits.size
        val didYouMean = if (groups.isNotEmpty() && groups.all { g -> g.hits.all { it.whyFr == "orthographe proche" } })
            groups.first().hits.first().item.titleFr else null
        val summary = when (total) {
            0 -> "Aucun résultat pour « ${query.trim()} »"
            1 -> "1 résultat"
            else -> "$total résultats"
        }
        return SearchScene(query, groups, total, summary, scopeFr, didYouMean)
    }
}
