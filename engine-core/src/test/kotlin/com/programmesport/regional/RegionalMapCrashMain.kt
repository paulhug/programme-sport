package com.programmesport.regional

import java.io.File

/** Processus séparé : `halt` ne exécute pas le rattrapage du processus qui publie. */
class RegionalMapCrashMain {
    companion object {
        @JvmStatic fun main(args: Array<String>) {
            val root = File(args[0])
            val mode = args[1]
            val card = RegionalAtlas.Card(
                slug = "it-sample",
                titleFr = "Essai",
                west = 6.96,
                south = 45.79,
                east = 6.99,
                north = 45.82,
                license = "ODbL-1.0",
                attribution = "© contributeurs OpenStreetMap",
                dataDate = "2026-10-15T20:21:10Z",
                methodFr = "Géométrie d'essai, sans serveur de tuiles.",
            )
            val store = RegionalMapStore(root)
            store.publish(File(root, "first.pmtiles").readBytes(), card)
            MoveGate.crash = when (mode) {
                "halt-aside" -> MoveGate.CrashPoint.AFTER_BOTH_ASIDE
                "halt-new-file" -> MoveGate.CrashPoint.AFTER_NEW_FILE
                else -> error(mode)
            }
            store.publish(File(root, "second.pmtiles").readBytes(), card)
        }
    }
}
