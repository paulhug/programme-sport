package com.programmesport.editorial

import java.time.LocalDate

/**
 * Aperçu lisible d'une période simulée (phrases du jour et titres de semaine), pour relire le
 * ton du corpus d'un coup d'œil. `tools/v2/harness.sh run com.programmesport.editorial.EditorialPreviewKt [jours] [graine]`.
 */
fun main(args: Array<String>) {
    val days = args.getOrNull(0)?.toInt() ?: 28
    val salt = args.getOrNull(1)?.toLong() ?: 0L
    val corpus = EditorialCorpus.default
    val store = InMemoryEditorialStore()
    val daily = DailySelector(corpus, salt = salt)
    val weeks = WeekTitleSelector(corpus, salt)
    val start = LocalDate.of(2027, 1, 4)
    println("Corpus : ${corpus.size} entrées, ${corpus.daily.size} phrases du jour possibles, ${corpus.weekTitles.size} titres de semaine")
    for (i in 0 until days) {
        val day = start.plusDays(i.toLong())
        if (i % 7 == 0) println("\n== ${DailySelector.isoWeek(day)} — ${weeks.show(day, store).textFr}")
        val e = daily.show(day, store)
        println("$day  « ${e.textFr} »\n            — ${e.attributionFr}")
    }
}

/** Répartition sur un an, comparée à celle du corpus : vérifie qu'aucun registre n'est sur- ou sous-tiré. */
object EditorialStats {
    @JvmStatic
    fun main(args: Array<String>) {
        val corpus = EditorialCorpus.default
        val salts = (args.getOrNull(0)?.toLong() ?: 0L)..(args.getOrNull(1)?.toLong() ?: 9L)
        val picks = salts.flatMap { salt ->
            val store = InMemoryEditorialStore()
            val s = DailySelector(corpus, salt = salt)
            (0 until 365).map { s.show(LocalDate.of(2027, 1, 4).plusDays(it.toLong()), store) }
        }
        fun <K> table(name: String, key: (EditorialEntry) -> K) {
            val inCorpus = corpus.daily.groupingBy(key).eachCount()
            val drawn = picks.groupingBy(key).eachCount()
            println("\n$name (corpus % → tirages %)")
            inCorpus.entries.sortedByDescending { it.value }.forEach { (k, n) ->
                println("  %-22s %5.1f → %5.1f".format(k, 100f * n / corpus.daily.size, 100f * (drawn[k] ?: 0) / picks.size))
            }
        }
        table("Nature") { it.kind }
        table("Ton principal") { it.tones.first() }
        table("Fiabilité") { it.reliability }
    }
}
