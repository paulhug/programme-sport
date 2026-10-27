package com.programmesport.experience.chapters

import com.programmesport.Session
import com.programmesport.experience.body.BodyLayer
import com.programmesport.experience.body.BodySpan
import com.programmesport.experience.body.BodyWindow
import com.programmesport.experience.body.DigitalBody
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineEvent
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * P10 — LE COUP D'ŒIL. Ce que l'écran d'accueil du téléphone montre de Programme Sport, hors de l'application : la
 * séance en cours et son avancement, sinon la prochaine intention du planning ; le corps des 7 derniers jours ; la
 * semaine. Un écran d'accueil est visible de tous : **aucune douleur, aucune mesure de santé, aucune note** n'y figure,
 * et le widget le dit dans sa description. Le rendu Android (widget, notification) est un contrat pour Codex ; ce modèle
 * en est la source unique.
 */
data class GlanceLive(val sessionId: String, val titleFr: String, val currentFr: String?, val done: Int, val planned: Int, val progressFr: String)

data class GlanceNext(val titleFr: String, val whenFr: String, val natureFr: String, val sourceFr: String)

data class GlanceSnapshot(
    val live: GlanceLive?,
    val next: GlanceNext?,
    /** Régions les plus sollicitées sur 7 jours : estimation. */
    val body: List<String>,
    val highlights: Map<String, Float>,
    val weekFr: String,
    val weekCount: Int,
    /** La page de chapitre du mois en cours, en une ligne. */
    val chapterFr: String,
    val privacyFr: String,
    val descriptionFr: String,
)

object Glance {
    private val FR = Locale.FRENCH
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", FR)
    private val HM = DateTimeFormatter.ofPattern("HH:mm", FR)
    const val PRIVACY_FR = "Visible sur l'écran d'accueil : ni douleur, ni mesure de santé, ni note."

    fun snapshot(w: SelfWorld, live: Session?): GlanceSnapshot {
        val today = w.today
        val l = live?.takeIf { it.finished == null }?.let { s ->
            val planned = s.plan.steps.filter { it.id !in s.retired }.sumOf { it.sets }.coerceAtLeast(s.actual.size)
            val current = s.plan.steps.firstOrNull { it.id == s.current }?.let { w.exerciseFr(it.exercise) }
            GlanceLive(s.id, s.plan.name, current, s.actual.size, planned, "${s.actual.size} série${if (s.actual.size > 1) "s" else ""} sur $planned")
        }
        val next = w.future.filter { it.nature == Nature.PLANNED || it.nature == Nature.PROPOSED }.filter { !it.day.isBefore(today) && it.at >= w.now - 3_600_000 }
            .minByOrNull { it.at }?.let { e -> GlanceNext(e.titleFr, whenFr(e, today, w), e.nature.labelFr, e.sourceFr) }
        val scene = DigitalBody.scene(w, BodyLayer.LOAD, BodyWindow.ending(BodySpan.WEEK, today, DigitalBody.firstDay(w)), false)
        val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val week = w.facts.count { !w.day(it.at).isBefore(weekStart) }
        val weekFr = when (week) { 0 -> "Aucune activité cette semaine"; 1 -> "1 activité cette semaine"; else -> "$week activités cette semaine" }
        val m = YearMonth.from(today)
        val inMonth = w.facts.count { YearMonth.from(w.day(it.at)) == m }
        val chapterFr = "${Chapters.monthFr(m)} · " + if (inMonth == 0) "page encore blanche" else "$inMonth activité${if (inMonth > 1) "s" else ""}"
        val body = scene.readings.take(3).map { it.nameFr }
        val desc = buildList {
            l?.let { add("Séance en cours : ${it.titleFr}, ${it.progressFr}") }
            if (l == null) add(next?.let { "Prochaine : ${it.titleFr}, ${it.whenFr} (${it.natureFr.lowercase()})" } ?: "Aucune séance prévue")
            add(weekFr)
            if (body.isNotEmpty()) add("Sollicitation estimée sur 7 jours : ${body.joinToString(", ")}")
        }.joinToString(". ") + "."
        return GlanceSnapshot(l, next, body, scene.highlights, weekFr, week, chapterFr, PRIVACY_FR, desc)
    }

    private fun whenFr(e: TimelineEvent, today: LocalDate, w: SelfWorld): String {
        val hm = HM.format(Instant.ofEpochMilli(e.at).atZone(w.zone))
        return when (e.day) {
            today -> "aujourd'hui à $hm"
            today.plusDays(1) -> "demain à $hm"
            else -> DAY.format(e.day) + " à $hm"
        }
    }
}
