package com.programmesport.editorial

import kotlinx.serialization.json.Json

/**
 * Corpus éditorial : fichiers JSONL découpés par thème (`resources/editorial/<thème>.jsonl`, liste dans
 * `shards.txt`). Une entrée par ligne : un ajout, une correction ou une suppression se relit en une
 * ligne de diff, et 10 000 entrées tiennent en quelques Mo sans base de données.
 *
 * Le chargement est paresseux et unique ; la validation (identifiants uniques, extraits courts pour les
 * œuvres protégées, provenance cohérente) est faite par [validate] et par les tests.
 */
class EditorialCorpus(val entries: List<EditorialEntry>) {
    private val byId: Map<String, EditorialEntry> = entries.associateBy { it.id }

    operator fun get(id: String): EditorialEntry? = byId[id]
    val size get() = entries.size

    /** Entrées pouvant servir de phrase du jour (tout sauf les titres de semaine exclusifs). */
    val daily: List<EditorialEntry> by lazy { entries.filter { it.daily && it.textFr.length <= MAX_DAILY_CHARS } }
    /** Entrées pouvant servir de titre de semaine. */
    val weekTitles: List<EditorialEntry> by lazy { entries.filter { it.weekTitle } }

    /** Problèmes de qualité du corpus ; vide = publiable. */
    fun validate(): List<String> = buildList {
        val seen = HashSet<String>()
        // Œuvre protégée : quelques répliques, jamais de quoi reconstituer une scène ou une chanson.
        entries.filter { it.usage == Usage.SHORT_EXCERPT && it.work != null }.groupBy { it.work!!.title }.forEach { (title, es) ->
            val song = es.any { it.work!!.medium == Medium.SONG }
            val maxCount = if (song) MAX_EXCERPTS_PER_SONG else MAX_EXCERPTS_PER_WORK
            if (es.size > maxCount) add("$title : ${es.size} extraits d'une même œuvre protégée (au plus $maxCount)")
            val total = es.sumOf { words(it.original ?: it.textFr) }
            if (!song && total > MAX_WORDS_PER_WORK) add("$title : $total mots extraits d'une même œuvre protégée (au plus $MAX_WORDS_PER_WORK)")
            if (song) es.filter { words(it.original ?: it.textFr) > MAX_LYRIC_WORDS }.forEach { add("${it.id} : fragment de chanson trop long (au plus $MAX_LYRIC_WORDS mots)") }
        }
        entries.forEach { e ->
            if (!seen.add(e.id)) add("${e.id} : identifiant en double")
            if (!ID.matches(e.id)) add("${e.id} : identifiant invalide (minuscules, chiffres, tirets)")
            if (e.textFr.isBlank()) add("${e.id} : texte vide")
            if (e.usage == Usage.SHORT_EXCERPT && words(e.original ?: e.textFr) > MAX_EXCERPT_WORDS) add("${e.id} : extrait trop long pour une œuvre protégée")
            if (e.lang != "fr" && e.original == null && e.kind !in setOf(EntryKind.ORIGINAL, EntryKind.FICTIONAL_DIALOGUE)) add("${e.id} : original manquant (langue ${e.lang})")
            if (e.lang != "fr" && e.translation == null) add("${e.id} : traducteur non indiqué")
            when (e.kind) {
                EntryKind.ORIGINAL, EntryKind.FICTIONAL_DIALOGUE -> {
                    if (e.reliability != Reliability.ORIGINAL) add("${e.id} : un texte inventé est ORIGINAL, jamais attribué")
                    if (e.usage != Usage.OWN) add("${e.id} : un texte inventé est OWN")
                    if (e.author != null || e.character != null) add("${e.id} : un texte inventé n'a ni auteur ni personnage réels")
                    if (e.kind == EntryKind.FICTIONAL_DIALOGUE && e.inspiredBy == null) add("${e.id} : dialogue fictif sans inspiration déclarée")
                }
                EntryKind.FICTION_QUOTE -> {
                    if (e.work == null) add("${e.id} : réplique sans œuvre")
                    if (e.character == null) add("${e.id} : réplique sans personnage")
                }
                EntryKind.REAL_QUOTE -> if (e.author == null) add("${e.id} : citation sans auteur")
                EntryKind.SCRIPTURE -> if (e.source == null) add("${e.id} : verset sans référence")
                EntryKind.PROVERB -> {}
            }
            if (e.reliability == Reliability.ORIGINAL && e.kind !in setOf(EntryKind.ORIGINAL, EntryKind.FICTIONAL_DIALOGUE)) add("${e.id} : fiabilité ORIGINAL réservée aux textes inventés")
            if (e.reliability == Reliability.SOURCED && e.source == null && e.work == null) add("${e.id} : « source précise » sans source")
            if (e.categories.isEmpty() || e.tones.isEmpty()) add("${e.id} : catégorie ou ton manquant")
            if (!e.daily && !e.weekTitle) add("${e.id} : ni phrase du jour ni titre de semaine")
            if (e.daily && e.textFr.length > MAX_DAILY_CHARS) add("${e.id} : trop long pour une phrase du jour")
            if (e.weekTitle && words(e.textFr) > MAX_TITLE_WORDS) add("${e.id} : titre de semaine trop long")
            if (e.weekTitle && BANNED_TITLES.any { e.textFr.contains(it, ignoreCase = true) }) add("${e.id} : titre de semaine banni (cliché)")
            if (e.geo != null && !GEO.matches(e.geo)) add("${e.id} : aire d'origine invalide (${e.geo})")
            if (e.year != null && e.year !in -3000..2030) add("${e.id} : année invraisemblable (${e.year})")
        }
    }

    companion object {
        const val MAX_DAILY_CHARS = 420
        /** Extrait d'une œuvre protégée : une réplique, jamais une scène. */
        const val MAX_EXCERPT_WORDS = 45
        const val MAX_TITLE_WORDS = 8
        /** Par œuvre protégée (film, série, jeu, livre récent) : nombre d'extraits et total de mots. */
        const val MAX_EXCERPTS_PER_WORK = 15
        const val MAX_WORDS_PER_WORK = 400
        /** Paroles de chanson protégée : un fragment par chanson, très court. */
        const val MAX_EXCERPTS_PER_SONG = 1
        const val MAX_LYRIC_WORDS = 15
        /** Formules usées que les titres de semaine ne reprennent jamais. */
        val BANNED_TITLES = listOf("Rise. Grind", "Grind. Conquer", "Conquer. Repeat", "No pain no gain", "Beast mode")
        private val ID = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
        private val GEO = Regex("^[A-Z]{2}$")
        private fun words(s: String) = s.split(Regex("\\s+")).count { it.isNotBlank() }

        private val json = Json { ignoreUnknownKeys = false }

        fun parseLines(text: String): List<EditorialEntry> = text.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("//") }
            .mapIndexed { i, line -> runCatching { json.decodeFromString(EditorialEntry.serializer(), line) }.getOrElse { e -> throw IllegalArgumentException("ligne ${i + 1} : ${e.message}", e) } }
            .toList()

        /** Corpus embarqué (chargé une fois, hors fil principal côté Android). */
        val default: EditorialCorpus by lazy {
            val shards = resource("/editorial/shards.txt").lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            EditorialCorpus(shards.flatMap { shard -> runCatching { parseLines(resource("/editorial/$shard")) }.getOrElse { throw IllegalStateException("$shard : ${it.message}", it) } })
        }

        private fun resource(path: String) = requireNotNull(EditorialCorpus::class.java.getResourceAsStream(path)) { "Ressource absente : $path" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
    }
}

/**
 * Persistance de l'historique et des favoris. Work l'implémente dans le journal chiffré (SQLCipher) ;
 * [InMemoryEditorialStore] sert aux tests et aux aperçus. Seuls des identifiants et des dates sont
 * stockés : le texte vient du corpus.
 */
interface EditorialStore {
    fun history(): List<ShownEntry>
    fun record(shown: ShownEntry)
    fun favorites(): List<Favorite>
    fun setFavorite(entryId: String, on: Boolean, at: String)
}

class InMemoryEditorialStore : EditorialStore {
    private val shown = mutableListOf<ShownEntry>()
    private val favs = linkedMapOf<String, Favorite>()
    override fun history(): List<ShownEntry> = shown.toList()
    override fun record(shown: ShownEntry) {
        // Idempotent : rouvrir l'application le même jour ne double pas l'historique.
        if (this.shown.none { it.day == shown.day && it.slot == shown.slot }) this.shown += shown
    }
    override fun favorites(): List<Favorite> = favs.values.toList()
    override fun setFavorite(entryId: String, on: Boolean, at: String) {
        if (on) favs.putIfAbsent(entryId, Favorite(entryId, at)) else favs.remove(entryId)
    }
}
