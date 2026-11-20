package com.programmesport.regional

import com.programmesport.MapBounds
import java.io.File

/**
 * Module de relief installé, relu depuis son archive publiée (auto-descriptive : l'emprise et les
 * zooms viennent de l'en-tête PMTiles, jamais du nom de fichier).
 */
data class InstalledDem(
    val slug: String,
    val west: Double, val south: Double, val east: Double, val north: Double,
    val minZoom: Int, val maxZoom: Int,
    val file: File,
) {
    fun bounds() = MapBounds(west, south, east, north)
    override fun toString() = "InstalledDem($slug)"
}

/**
 * Fonction pure de branchement carte : renvoie l'URL locale « pmtiles://… » du premier module
 * couvrant toute la vue, sinon null (la vue doit tenir entièrement dans l'emprise installée ;
 * une couverture partielle ne remplace pas le réseau). Aucune lecture disque ici.
 */
fun demSourceFor(viewport: MapBounds, installed: List<InstalledDem>): String? {
    if (!viewport.valid()) return null
    return installed.firstOrNull { it.bounds().contains(viewport) }
        ?.let { "pmtiles://" + it.file.absolutePath }
}
