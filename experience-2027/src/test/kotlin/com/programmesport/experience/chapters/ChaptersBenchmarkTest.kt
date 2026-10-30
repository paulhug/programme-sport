package com.programmesport.experience.chapters

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.ZoneId
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * P10 C-18 — Banc comparatif avant/après sur une même JVM, mêmes mondes déterministes, mesures entrelacées
 * (une mesure oracle puis une mesure optimisée, répétées). Aucun seuil temporel en CI : les nombres sont imprimés
 * pour les preuves de réception ; seule l'égalité structurelle livre contre livre est exigée, redondante avec
 * ChaptersEquivalenceTest mais gratuite ici puisqu'elle protège le banc lui-même.
 *
 * L'oracle ([ReferenceChapters]) est l'algorithme d'origine (commit 21e629f) : son coût EST le « avant ».
 */
class ChaptersBenchmarkTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 27)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun ts(d: LocalDate, h: Int, m: Int) = d.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private fun src(t: Long) = listOf(Source(Origin.MEASURED, "Programme Sport", at = t))

    /** Monde dense déterministe : n activités réparties sur cinq ans, une séance close de trois séries tous les 5 faits. */
    private fun denseWorld(n: Int): SelfWorld {
        val rnd = Random(n.toLong())
        val first = LocalDate.of(2021, 10, 27)
        val span = 1826L // cinq ans jusqu'à « aujourd'hui »
        val acts = mutableListOf<Activity>()
        val sessions = mutableListOf<Session>()
        val sports = listOf("run", "walk", "bike", "swim", "strength")
        for (i in 0 until n) {
            val day = first.plusDays(((i.toLong() * span / n + rnd.nextInt(2)) % span))
            val t = ts(day, rnd.nextInt(19) + 5, rnd.nextInt(60))
            val sport = sports[rnd.nextInt(sports.size)]
            val id = "a-$i"
            if (sport == "strength") {
                val sets = (1..3).map { SetResult("$id-s$it", "st", "back_squat", Block.MAIN, it, t + it * 90_000L, Load(LoadKind.BAR_TOTAL, 40.0 + rnd.nextInt(50)), reps = 5) }
                val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
                sessions += Session(id, plan, t, null, actual = sets, finished = t + 1_500_000L)
                acts += Activity(id, sport, t, zone.id, 1500, sources = src(t), sets = sets)
            } else {
                acts += Activity(id, sport, t, zone.id, 1800 + rnd.nextInt(1800).toLong(), (2.0 + rnd.nextInt(80) / 2.0) * 1000, sources = src(t))
            }
        }
        return SelfWorld(acts.toList(), sessions.toList(), now = now, zone = zone, anatomy = AnatomyV2.default.exercises)
    }

    private fun measure(repeats: Int, body: () -> Unit): List<Long> =
        (1..repeats).map { val t = System.nanoTime(); body(); (System.nanoTime() - t) / 1_000_000 }

    @Test fun comparativeBenchmarkOracleVersusOptimized() {
        val scales = listOf(
            "36 activités / 5 ans" to denseWorld(36),
            "2 000 activités / 5 ans (≈400 séances closes)" to denseWorld(2000),
            "10 000 activités / 5 ans (≈2 000 séances closes)" to denseWorld(10000),
        )
        val lines = mutableListOf<String>()
        lines += "Chapters C-18 — banc comparatif avant/après (même JVM=${System.getProperty("java.version")}, " +
            "${System.getProperty("os.name")}/${System.getProperty("os.arch")}) ; oracle = algorithme d'origine 21e629f ; mesures entrelacées, médiane retenue."
        for ((label, w) in scales) {
            val facts = w.facts.size
            val sets = w.sessions.sumOf { it.actual.size }
            val chapters = Chapters.book(w).years.sumOf { 1 + it.months.size }
            // Échauffement commun (JIT) puis mesures entrelacées : oracle d'abord, optimisé ensuite.
            ReferenceChapters.book(w); Chapters.book(w)
            val repeats = if (facts >= 9000) 3 else 5
            val refMs = mutableListOf<Long>(); val newMs = mutableListOf<Long>()
            repeat(repeats) {
                refMs += measure(1) { ReferenceChapters.book(w) }[0]
                newMs += measure(1) { Chapters.book(w) }[0]
            }
            assertEquals("le livre reste identique à l'oracle ($label)", ReferenceChapters.book(w), Chapters.book(w))
            val r = refMs.sorted()[refMs.size / 2]
            val n = newMs.sorted()[newMs.size / 2]
            lines += "Chapters C-18 — $label : faits=$facts, séries=$sets, chapitres=$chapters ; " +
                "AVANT (oracle) médiane ${r} ms [${refMs.joinToString("/")}] ; APRÈS médiane ${n} ms [${newMs.joinToString("/")}] ; ×${"%.1f".format(if (n > 0) r.toDouble() / n else 0.0)}"
        }
        println(lines.joinToString("\n"))
    }
}
