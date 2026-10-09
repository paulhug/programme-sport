package com.programmesport.editorial

import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * Recherche dans la bibliothèque, l'historique et les favoris. Index inversé construit une fois
 * (≈ 10 000 entrées en quelques dizaines de ms), insensible aux accents et à la casse, préfixe sur le
 * dernier mot (recherche pendant la frappe).
 *
 * Syntaxe : mots libres, `"expression exacte"`, et filtres `auteur:`, `perso:`, `oeuvre:`, `univers:`,
 * `cat:`, `ton:`, `langue:`, `type:`, `tag:` (ex. `ton:absurde univers:"star wars" peur`).
 */
class EditorialSearch(private val corpus: EditorialCorpus) {
    data class Hit(val entry: EditorialEntry, val score: Float)

    /** Portée de la recherche. */
    data class Scope(val ids: Set<String>? = null) {
        companion object {
            val ALL = Scope()
            fun history(store: EditorialStore, from: String? = null, until: String? = null) =
                Scope(store.history().filter { (from == null || it.day >= from) && (until == null || it.day <= until) }.map { it.entryId }.toSet())
            fun favorites(store: EditorialStore) = Scope(store.favorites().map { it.entryId }.toSet())
        }
    }

    private enum class Field(val weight: Float) { TEXT(1f), PEOPLE(3f), WORK(3f), UNIVERSE(2.5f), META(2f) }

    private val index: Map<String, List<Pair<Int, Field>>> by lazy {
        val m = HashMap<String, MutableList<Pair<Int, Field>>>()
        corpus.entries.forEachIndexed { i, e ->
            fun add(text: String?, f: Field) = text?.let { tokens(it).toSet().forEach { t -> m.getOrPut(t) { mutableListOf() } += i to f } }
            add(e.textFr, Field.TEXT); add(e.original, Field.TEXT); add(e.contextFr, Field.TEXT)
            add(e.author, Field.PEOPLE); add(e.character, Field.PEOPLE)
            add(e.work?.title, Field.WORK); add(e.source, Field.WORK); add(e.inspiredBy, Field.WORK)
            add(e.universe, Field.UNIVERSE)
            add((e.categories.map { it.labelFr } + e.tones.map { it.labelFr } + e.tags + e.kind.labelFr).joinToString(" "), Field.META)
        }
        m
    }
    private val sortedTokens: List<String> by lazy { index.keys.sorted() }

    // Normalisations mémorisées : les filtres et les expressions exactes relisent les mêmes champs à chaque frappe.
    private val normMemo = ConcurrentHashMap<String, String>()
    private fun n(s: String): String = normMemo.getOrPut(s) { norm(s) }
    private val normText = arrayOfNulls<String>(corpus.size)
    private fun text(i: Int): String = normText[i] ?: corpus.entries[i].let { e -> norm(listOfNotNull(e.textFr, e.original).joinToString(" ")) }.also { normText[i] = it }

    fun search(query: String, scope: Scope = Scope.ALL, limit: Int = 50): List<Hit> {
        val q = parse(query)
        val candidates = corpus.entries.indices.filter { i -> scope.ids == null || corpus.entries[i].id in scope.ids }
        val filtered = candidates.filter { i -> q.filters.all { (key, value) -> matches(corpus.entries[i], key, value) } }
        val phraseOk = filtered.filter { i -> q.phrases.all { ph -> text(i).contains(ph) } }
        if (q.words.isEmpty()) return phraseOk.map { Hit(corpus.entries[it], 1f) }.take(limit)
        val scores = HashMap<Int, Float>()
        q.words.forEachIndexed { wi, w ->
            val last = wi == q.words.lastIndex
            val keys = if (last && w.length >= 2) prefixed(w) else listOf(w)
            val perEntry = HashMap<Int, Float>()
            keys.forEach { k -> index[k]?.forEach { (i, f) -> perEntry[i] = maxOf(perEntry[i] ?: 0f, f.weight * (if (k == w) 1f else 0.8f)) } }
            // Tous les mots doivent être trouvés (ET), le score additionne leurs champs.
            if (wi == 0) perEntry.forEach { (i, s) -> scores[i] = s }
            else scores.keys.retainAll(perEntry.keys).also { perEntry.forEach { (i, s) -> scores.computeIfPresent(i) { _, v -> v + s } } }
        }
        return phraseOk.filter { it in scores }.map { Hit(corpus.entries[it], scores.getValue(it)) }
            .sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.entry.textFr.length }).take(limit)
    }

    private fun prefixed(w: String): List<String> {
        var lo = sortedTokens.binarySearch(w).let { if (it < 0) -it - 1 else it }
        val out = mutableListOf<String>()
        while (lo < sortedTokens.size && sortedTokens[lo].startsWith(w) && out.size < 64) out += sortedTokens[lo++]
        return out
    }

    private fun matches(e: EditorialEntry, key: String, value: String): Boolean {
        fun has(s: String?) = s != null && n(s).contains(value)
        return when (key) {
            "auteur" -> has(e.author)
            "perso", "personnage" -> has(e.character)
            "oeuvre" -> has(e.work?.title) || has(e.inspiredBy)
            "univers" -> has(e.universe)
            "cat", "categorie" -> e.categories.any { has(it.labelFr) || has(it.name) }
            "ton" -> e.tones.any { has(it.labelFr) || has(it.name) }
            "langue" -> n(e.lang) == value
            "type" -> has(e.kind.labelFr) || has(e.kind.name)
            "tag" -> e.tags.any { has(it) }
            else -> true
        }
    }

    private data class Query(val words: List<String>, val phrases: List<String>, val filters: List<Pair<String, String>>)

    private fun parse(query: String): Query {
        val filters = mutableListOf<Pair<String, String>>()
        val phrases = mutableListOf<String>()
        var rest = FILTER.replace(query) { m -> filters += norm(m.groupValues[1]) to norm(m.groupValues[2].ifEmpty { m.groupValues[3] }).trim(); " " }
        rest = PHRASE.replace(rest) { m -> phrases += norm(m.groupValues[1]).trim(); " " }
        return Query(tokens(rest), phrases.filter { it.isNotEmpty() }, filters)
    }

    companion object {
        private val FILTER = Regex("(\\p{L}+):(?:\"([^\"]+)\"|(\\S+))")
        private val PHRASE = Regex("\"([^\"]+)\"")
        private val STOP = setOf("le", "la", "les", "de", "des", "du", "un", "une", "et", "the", "of", "a", "an", "to", "en", "l", "d")

        private val MARKS = Regex("\\p{M}+")
        private val NON_WORD = Regex("[^\\p{L}\\p{N}' ]+")
        private val SPACES = Regex("\\s+")

        fun norm(s: String): String = Normalizer.normalize(s.lowercase().replace("œ", "oe").replace("æ", "ae"), Normalizer.Form.NFD)
            .replace(MARKS, "").replace('’', '\'').replace(NON_WORD, " ").replace(SPACES, " ")

        fun tokens(s: String): List<String> = norm(s).split(' ', '\'').filter { it.length >= 2 && it !in STOP }
    }
}

/**
 * Fiche citation : tout ce que l'interface montre en touchant une phrase. Le contexte d'une œuvre
 * protégée reste un résumé de scène ; celui d'un texte du domaine public peut être plus long.
 */
data class QuoteSheet(
    val entry: EditorialEntry,
    val favorite: Boolean,
    val shownOn: List<String>,
) {
    val textFr get() = entry.textFr
    val originalText get() = entry.original
    val attributionFr get() = entry.attributionFr
    val kindFr get() = entry.kind.labelFr
    val reliabilityFr get() = entry.reliability.labelFr
    val translationFr get() = entry.translation?.let { "Traduction : $it" }
    val usageFr get() = entry.usage.labelFr

    /** Texte copié ou partagé : la phrase et son attribution complète, jamais la phrase seule. */
    val shareText: String
        get() = buildString {
            append("« ").append(entry.textFr).append(" »")
            append("\n— ").append(entry.attributionFr)
            entry.original?.let { append("\n").append(it) }
        }

    companion object {
        fun of(entry: EditorialEntry, store: EditorialStore) = QuoteSheet(
            entry, store.favorites().any { it.entryId == entry.id },
            store.history().filter { it.entryId == entry.id }.map { it.day }.sorted(),
        )
    }
}

/** Historique lisible : chaque affichage avec son entrée, trié comme l'écran le demande. */
object EditorialHistory {
    enum class Sort { NEWEST, OLDEST, AUTHOR, WORK }

    /**
     * Une apparition de l'historique. [entry] est null quand l'identifiant n'existe plus dans le
     * corpus (entrée retirée par une mise à jour) : l'apparition reste visible comme « retirée »,
     * jamais remplacée par une autre phrase ni effacée de la liste.
     */
    data class Item(val shown: ShownEntry, val entry: EditorialEntry?) {
        val retired: Boolean get() = entry == null
    }

    /** Un favori ; [entry] null = entrée retirée du corpus, favori conservé tel quel. */
    data class FavoriteItem(val favorite: Favorite, val entry: EditorialEntry?) {
        val retired: Boolean get() = entry == null
    }

    fun items(store: EditorialStore, corpus: EditorialCorpus, sort: Sort = Sort.NEWEST, slot: Slot? = null): List<Item> {
        val items = store.history().filter { slot == null || it.slot == slot }.map { s -> Item(s, corpus[s.entryId]) }
        return when (sort) {
            Sort.NEWEST -> items.sortedWith(compareByDescending<Item> { it.shown.day }.thenBy { it.shown.slot })
            Sort.OLDEST -> items.sortedWith(compareBy<Item> { it.shown.day }.thenBy { it.shown.slot })
            // Les entrées retirées n'ont ni auteur ni œuvre : elles ferment la liste, les plus récentes d'abord.
            Sort.AUTHOR -> items.sortedWith(compareBy<Item> { it.entry?.let { e -> EditorialSearch.norm(e.author ?: e.character ?: LAST) } ?: RETIRED }.thenByDescending { it.shown.day })
            Sort.WORK -> items.sortedWith(compareBy<Item> { it.entry?.let { e -> EditorialSearch.norm(e.work?.title ?: e.universe ?: LAST) } ?: RETIRED }.thenByDescending { it.shown.day })
        }
    }

    /** Favoris, du plus récemment ajouté au plus ancien ; les entrées retirées restent listées. */
    fun favorites(store: EditorialStore, corpus: EditorialCorpus): List<FavoriteItem> =
        store.favorites().sortedByDescending { it.addedAt }.map { FavoriteItem(it, corpus[it.entryId]) }

    private const val LAST = "\uFFFF"
    private const val RETIRED = "\uFFFF\uFFFF"
}
