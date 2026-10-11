package com.programmesport.pilot

import com.programmesport.pilot.vendor.StructuredAvailability.WeeklyAvailability
import java.io.File

/**
 * Persistance locale des disponibilités déclarées. Format v2 : "v2\n1=45\n3=60".
 * Format v1 hérité (pilote) : "1:45;3:60" -> migré en lecture. Écriture atomique (tmp + rename).
 * Données corrompues -> Result.Corrupt (jamais d'exception, jamais de budget inventé).
 */
class AvailabilityStore(private val file: File) {
    sealed interface Result {
        data object Missing : Result
        data class Loaded(val availability: WeeklyAvailability, val migratedFromV1: Boolean) : Result
        data class Corrupt(val reason: String) : Result
    }

    fun save(a: WeeklyAvailability) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(buildString {
            append("v2\n")
            a.minutesByDay.toSortedMap().forEach { (d, m) -> append(d).append('=').append(m).append('\n') }
        })
        if (!tmp.renameTo(file)) { file.delete(); check(tmp.renameTo(file)) { "rename failed" } }
    }

    fun load(): Result {
        File(file.parentFile, file.name + ".tmp").delete() // écriture interrompue : l'original fait foi
        if (!file.exists()) return Result.Missing
        val text = runCatching { file.readText() }.getOrElse { return Result.Corrupt("illisible: ${it.javaClass.simpleName}") }
        return try {
            if (text.startsWith("v2\n")) {
                val map = text.lines().drop(1).filter { it.isNotBlank() }.associate { line ->
                    val (d, m) = line.split('=').also { require(it.size == 2) { "ligne invalide" } }
                    d.trim().toInt() to m.trim().toInt()
                }
                Result.Loaded(WeeklyAvailability(map), false)
            } else if (text.isNotBlank() && text.trim().split(';').all { it.matches(Regex("\\d:\\d+")) }) {
                val map = text.trim().split(';').associate { val (d, m) = it.split(':'); d.toInt() to m.toInt() }
                val a = WeeklyAvailability(map); save(a); Result.Loaded(a, true)
            } else Result.Corrupt("format inconnu")
        } catch (e: IllegalArgumentException) {
            Result.Corrupt(e.message ?: "invalide")
        }
    }

    fun delete(): Boolean = !file.exists() || file.delete()
}
