package com.programmesport.experience.search

/**
 * Matériau volatile de la recherche globale. Un catalogue, et au plus une projection personnelle
 * pour la liste de révisions courante. Ce n'est pas un index, ni une copie du journal : rien n'est
 * écrit sur disque. L'appelant sérialise les accès (un verrou suffit).
 *
 * Une lecture personnelle n'est demandée que si le consentement est actif et qu'aucune projection
 * ne correspond encore à ces révisions. Un retrait de consentement pendant la lecture interdit de
 * conserver ou de republier ce résultat.
 */
class SearchMaterialCache(private val librarySource: () -> List<SearchItem>) {
    private var library: List<SearchItem>? = null
    private var personalItems: List<SearchItem>? = null
    private var personalKey: List<String>? = null
    private var generation = 0

    fun revokePersonal() {
        generation++
        personalItems = null
        personalKey = null
    }

    fun current(ticket: Int): Boolean = ticket == generation

    fun catalogue(): List<SearchItem> = library()

    fun start(personalScope: Boolean, revision: List<String>): SearchMaterialStart {
        val lib = library()
        if (!personalScope) {
            revokePersonal()
            return SearchMaterialStart.Ready(lib)
        }
        val cached = personalItems
        if (cached != null && personalKey == revision) return SearchMaterialStart.Ready(combineSearchMaterial(lib, cached))
        return SearchMaterialStart.Read(++generation)
    }

    /** N'enregistre la projection que si aucun retrait de consentement n'a eu lieu depuis [ticket]. */
    fun commit(ticket: Int, revision: List<String>, built: List<SearchItem>): List<SearchItem> {
        val lib = library()
        if (ticket != generation) return lib
        personalItems = built
        personalKey = revision.toList()
        return combineSearchMaterial(lib, built)
    }

    fun items(personalScope: Boolean, revision: List<String>, readPersonal: () -> List<SearchItem>): List<SearchItem> =
        when (val started = start(personalScope, revision)) {
            is SearchMaterialStart.Ready -> started.items
            is SearchMaterialStart.Read -> commit(started.ticket, revision, readPersonal())
        }

    private fun library(): List<SearchItem> = library ?: librarySource().also { library = it }
}

sealed class SearchMaterialStart {
    class Ready(val items: List<SearchItem>) : SearchMaterialStart()
    class Read(val ticket: Int) : SearchMaterialStart()
}

/** Le matériel confirmé remplace la fiche catalogue de même id, sans dupliquer l'entrée. */
fun combineSearchMaterial(library: List<SearchItem>, personal: List<SearchItem>): List<SearchItem> {
    if (personal.isEmpty()) return library
    val equipment = personal.filter { it.kind == SearchKind.EQUIPMENT }.associateBy { it.id }
    val rest = personal.filter { it.kind != SearchKind.EQUIPMENT }
    if (equipment.isEmpty()) return library + rest
    val merged = library.map { item ->
        if (item.kind == SearchKind.EQUIPMENT) equipment[item.id] ?: item else item
    }
    val extra = equipment.values.filter { owned -> library.none { it.kind == SearchKind.EQUIPMENT && it.id == owned.id } }
    return merged + extra + rest
}

/** Empêche un travail annulé de republier par-dessus un travail plus récent. */
class SearchPublishGate {
    private var generation = 0
    fun claim(): Int = synchronized(this) { ++generation }
    fun current(ticket: Int): Boolean = synchronized(this) { ticket == generation }
}
