package com.programmesport.editorial.citation

import kotlin.random.Random

/**
 * Tirage culturel aléatoire, avec cycle et assouplissement.
 *
 * `draw` n'accepte aucun contexte sportif : pas d'exercice, de sport, de performance,
 * d'humeur ni de date. Cette classe n'est pas appelée par [com.programmesport.editorial.DailySelector],
 * qui infléchit encore le corpus embarqué selon l'effort du jour. Le branchement à l'écran
 * attend la conclusion de Mistral Audit sur `grok/citation-engine-2027` `5f205d2`.
 *
 * Assouplissement, dès qu'un niveau ne donne aucun candidat :
 * 0 grappe, auteur, œuvre, franchise et thème ;
 * 1 sans thème ; 2 sans franchise ; 3 sans œuvre ; 4 sans auteur ;
 * 5 sans grappe, tant que la fiche n'a pas été montrée ;
 * 6 le cycle est épuisé : un nouveau cycle s'ouvre.
 *
 * Une métadonnée absente n'est pas une clef commune. Les graines de [Random] ne reproduisent
 * pas celles de `random.Random` en Python.
 */
class NoEligibleCitation(message: String) : Exception(message)

data class CitationDraw(
    val citation: Citation,
    val relaxation: Int,
    val newCycle: Boolean,
)

class CitationEngine(
    records: Iterable<*>,
    private val store: CitationHistoryStore = MemoryCitationHistory(),
    private val random: Random = Random.Default,
) {
    private var history: CitationHistoryState = store.load()
    private var byId: LinkedHashMap<String, Citation> = linkedMapOf()
    private var eligible: List<Citation> = emptyList()

    init {
        replaceCatalog(records, persist = false)
    }

    fun replaceCatalog(records: Iterable<*>, persist: Boolean = true) {
        val next = LinkedHashMap<String, Citation>()
        for (record in records) {
            val citation = when (record) {
                is Citation -> record
                is Map<*, *> -> Citation.fromRecord(record)
                else -> continue
            }
            if (citation.id.isEmpty()) continue
            next.putIfAbsent(citation.id, citation)
        }
        byId = next
        eligible = next.values.filter(::isEligible)
        if (persist) store.save(history)
    }

    val eligibleIds: List<String> get() = eligible.map { it.id }

    val cycleShown: List<String> get() = history.cycleShown.toList()

    fun draw(): CitationDraw {
        if (eligible.isEmpty()) throw NoEligibleCitation("aucune citation éligible")
        val eligibleIds = eligible.map { it.id }.toSet()
        var newCycle = false
        var unseen = eligible.filter { it.id !in history.cycleShown.toSet() }
        if (unseen.isEmpty()) {
            startCycle()
            newCycle = true
            unseen = eligible.toList()
        }
        val (chosen, level) = pick(unseen)
        history.cycleShown.add(chosen.id)
        history.cycleShown = history.cycleShown
            .filter { it in eligibleIds || it == chosen.id }
            .toMutableList()
        store.save(history)
        return CitationDraw(chosen, level, newCycle)
    }

    private fun startCycle() {
        val tail = (history.carry + history.cycleShown).takeLast(CARRY_SIZE)
        history = CitationHistoryState(mutableListOf(), tail.toMutableList())
        store.save(history)
    }

    private fun pick(unseen: List<Citation>): Pair<Citation, Int> {
        val recent = history.carry + history.cycleShown
        val shownClusters = recent.mapNotNull { id -> byId[id]?.clusterId?.let(::foldKey) }.toSet()
        val steps = listOf(
            setOf("theme", "franchise", "work", "author", "cluster"),
            setOf("franchise", "work", "author", "cluster"),
            setOf("work", "author", "cluster"),
            setOf("author", "cluster"),
            setOf("cluster"),
            emptySet(),
        )
        for ((level, active) in steps.withIndex()) {
            val pool = unseen.filter { accepts(it, active, recent, shownClusters) }
            if (pool.isNotEmpty()) return pool[random.nextInt(pool.size)] to level
        }
        return unseen[random.nextInt(unseen.size)] to 6
    }

    private fun accepts(
        item: Citation,
        active: Set<String>,
        recent: List<String>,
        shownClusters: Set<String>,
    ): Boolean {
        if ("cluster" in active) {
            val cluster = foldKey(item.clusterId)
            if (cluster != null && cluster in shownClusters) return false
        }
        if ("author" in active && conflicts(item.author, recent, AUTHOR_GAP, "author")) return false
        if ("work" in active && conflicts(item.work, recent, WORK_GAP, "work")) return false
        if ("franchise" in active && conflicts(item.franchise, recent, FRANCHISE_GAP, "franchise")) return false
        if ("theme" in active && conflicts(item.themeKey, recent, THEME_GAP, "theme")) return false
        return true
    }

    private fun conflicts(value: String?, recent: List<String>, window: Int, field: String): Boolean {
        val key = foldKey(value) ?: return false
        for (citedId in recent.takeLast(window)) {
            val previous = byId[citedId] ?: continue
            val previousKey = if (field == "theme") foldKey(previous.themeKey) else foldKey(fieldOf(previous, field))
            if (previousKey == key) return true
        }
        return false
    }

    private fun fieldOf(citation: Citation, field: String): String? = when (field) {
        "author" -> citation.author
        "work" -> citation.work
        "franchise" -> citation.franchise
        else -> null
    }

    private companion object {
        const val AUTHOR_GAP = 3
        const val WORK_GAP = 3
        const val THEME_GAP = 2
        const val FRANCHISE_GAP = 3
        const val CARRY_SIZE = 3
    }
}
