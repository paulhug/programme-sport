package com.programmesport.adaptive

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Le connecteur Santé « mesures » : texte fidèle aux faits de HealthFacts, accords exigés, aucune valeur inventée. */
class HealthFactsToolTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val window = HealthFacts.Window.lastDays(7, LocalDate.of(2026, 9, 30))
    private fun <T> ok(data: T) = HealthFacts.Read(window, zone, data, false, null, null, "Limites.")
    private fun <T> refused() = HealthFacts.Read<T>(window, zone, null, true, "Période trop dense.", "Essaie 7 jours.", "Limites.")
    private fun night(id: String, wake: String, provided: Long?, window: Long?, sources: Int = 1) = HealthFacts.SleepNight(id,
        Instant.parse(wake).minusSeconds(8 * 3600), Instant.parse(wake), window?.let(::BigDecimal), provided?.let(::BigDecimal),
        provided?.let { "Montre" }, null, null, null, null, null, emptyList(), (1..sources).map { "Source $it" }, sources, emptyList())

    @Test fun sleepKeepsProvidedDurationAndWindowApart() {
        val text = HealthFactsText.sleep(ok(listOf(night("n2", "2026-09-30T06:30:00Z", 27720, 29400, sources = 2),
            night("n1", "2026-09-29T06:30:00Z", null, 28800))), zone)
        assertTrue(text, text.contains("durée de sommeil fournie 7 h 42 (Montre)"))
        assertTrue(text, text.contains("fenêtre coucher-réveil 8 h 10 (ce n'est pas le temps dormi)"))
        assertTrue(text, text.contains("durée de sommeil non fournie par la source"))
        assertTrue(text, text.contains("vue par 2 sources, non fusionnées"))
        assertFalse("une seule durée fournie : pas de moyenne", text.contains("Moyenne"))
    }

    @Test fun stepsAreNeverAddedAcrossSourcesAndUnsafeTotalsAreNotShown() {
        val day = LocalDate.of(2026, 9, 27)
        val text = HealthFactsText.steps(ok(listOf(
            HealthFacts.StepsSeries("Montre", "w", listOf(HealthFacts.StepsDay(day, "count", 4, BigDecimal(8123), emptyList(), true)), "count"),
            HealthFacts.StepsSeries("Téléphone", "p", listOf(HealthFacts.StepsDay(day, "count", 3, null, listOf("OVERLAP"), true)), "count"))))
        assertTrue(text, text.contains("8123 pas reçus"))
        assertTrue(text, text.contains("total non calculable (OVERLAP)"))
        assertFalse("jamais une somme des deux sources", text.contains("Total") || text.contains("total des sources"))
    }

    @Test fun weightSaysTheChangeOfOneSeriesAndTheExclusions() {
        val m = { at: String, v: String -> HealthFacts.WeightMeasure(Instant.parse(at), BigDecimal(v), "kg", "Balance", "b", "r-$at", null) }
        val w = HealthFacts.WeightFacts(listOf(m("2026-09-24T07:00:00Z", "72.4"), m("2026-09-30T07:00:00Z", "71.8")),
            listOf(HealthFacts.ExcludedSeries("b", "kg", 1)), m("2026-09-30T07:00:00Z", "71.8"), BigDecimal("-0.6"), "kg",
            listOf(LocalDate.of(2026, 9, 24), LocalDate.of(2026, 9, 30)))
        val text = HealthFactsText.weight(ok(w), zone)
        assertTrue(text, text.contains("Dernière mesure : 71,8 kg"))
        assertTrue(text, text.contains("Évolution sur la période, même source : -0,6 kg"))
        assertTrue(text, text.contains("1 mesure(s) écartée(s) par toi"))
    }

    @Test fun aRefusedWindowGivesNoValueAndConsentIsCheckedAtEachRead() = runBlocking {
        val text = HealthFactsText.sleep(refused(), zone)
        assertTrue(text.startsWith("Lecture refusée") && text.contains("Essaie 7 jours"))
        var opened = false
        val denied = HealthFactsTool(open = { opened = true; error("ne doit pas s'ouvrir") }, permitted = { false })
            .run(kotlinx.serialization.json.Json.parseToJsonElement("""{"mesure":"sommeil"}""") as kotlinx.serialization.json.JsonObject)
        assertTrue(denied.text.startsWith("Accès Santé de l'Assistant ou consentement Santé en ligne désactivé"))
        assertFalse("l'archive n'est pas ouverte sans accord", opened)
    }

    @Test fun malformedExplicitEndDatesNeverReadAnUnrequestedPeriod() = runBlocking {
        for (end in listOf("2026-02-30", "demain", "", "   ", "2026-09-31", "2026-10-01")) {
            var opened = false
            val output = HealthFactsTool(open = { opened = true; error("UNEXPECTED_ARCHIVE") },
                permitted = { true }, zone = zone, today = { LocalDate.of(2026, 9, 30) })
                .run(kotlinx.serialization.json.buildJsonObject {
                    put("mesure", kotlinx.serialization.json.JsonPrimitive("poids"))
                    put("periode", kotlinx.serialization.json.JsonPrimitive("dates"))
                    put("du", kotlinx.serialization.json.JsonPrimitive("2026-09-24"))
                    put("au", kotlinx.serialization.json.JsonPrimitive(end))
                })
            assertFalse("invalid explicit end '$end' must not open the archive", opened)
            assertTrue(output.text, output.text.startsWith("Dates attendues"))
        }
    }

    @Test fun anOmittedEndDateStillMeansToday() = runBlocking {
        var opened = false
        val output = HealthFactsTool(open = { opened = true; error("SYNTHETIC_ARCHIVE_UNAVAILABLE") },
            permitted = { true }, zone = zone, today = { LocalDate.of(2026, 9, 30) })
            .run(kotlinx.serialization.json.Json.parseToJsonElement(
                """{"mesure":"poids","periode":"dates","du":"2026-09-24"}""") as kotlinx.serialization.json.JsonObject)
        assertTrue(opened)
        assertTrue(output.text, output.text.startsWith("Archive Santé illisible"))
    }
}
