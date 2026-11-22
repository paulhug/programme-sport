package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SetResultPhraseExtendedTest {
    private fun strength(load: Load = Load(LoadKind.BAR_TOTAL, 40.0, "SYNTHETIC-bar", 20.0)) = SetDraft.seed(
        Step("SYNTHETIC-phrase-step", "bench", Block.MAIN, 3, reps = 10, rest = 90, load = load,
            instruction = "Consigne synthétique", purpose = "Test de saisie explicite"), 2, null)
    private fun endurance() = SetDraft.seed(Step("SYNTHETIC-run-step", "run_easy", Block.MAIN, 2,
        seconds = 300, distanceM = 1000.0, rest = 60, instruction = "", purpose = "Test synthétique"), 1, null)

    @Test fun explicitEffortAndRestArePreservedAsFactsOnlyInThePreparedResult() {
        val source = strength().copy(originId = "SYNTHETIC-correction", originAt = 1234, perSide = true,
            technique = false, context = "light")
        val next = requireNotNull(SetResultPhrase.preview(source, "8 à 60 kg, RPE 7,5, repos 90 s"))
        assertEquals(source.copy(reps = 8, load = source.load.copy(kg = 60.0), rpe = 7.5, realRest = 90), next)
        assertNull(source.rpe); assertNull(source.realRest)
        val result = requireNotNull(next.build("SYNTHETIC-new-id-must-not-win", 9999))
        assertEquals(source.originId, result.id); assertEquals(source.originAt, result.at)
        assertEquals(source.stepId, result.step); assertEquals(source.ordinal, result.ordinal)
        assertEquals(7.5, result.rpe!!, 0.0); assertNull(result.rir); assertEquals(90, result.realRest)
        assertTrue(result.perSide); assertEquals(false, result.techniqueOk); assertEquals("light", result.context)
        assertEquals(source.load.copy(kg = 60.0), result.load)
        assertEquals(source.targetLoad, next.targetLoad); assertEquals(source.targetReps, next.targetReps)
    }

    @Test fun gymNotationsReadTheSameFactsAsTheLongForm() {
        val source = strength()
        val long = requireNotNull(SetResultPhrase.preview(source, "8 à 60 kg, RPE 8"))
        for (text in listOf("8 x 60, RPE 8", "8x60 kg, RPE 8", "8 × 60 @8", "8 reps x 60 kg @ 8")) assertEquals(text, long, SetResultPhrase.preview(source, text))
        assertNull("@ alone never adds a load", SetResultPhrase.preview(source, "8 @ 60 kg"))
        assertNull("A bare @ number is not a set", SetResultPhrase.preview(source, "@8"))
        assertNull("Body weight words never change a barbell load", SetResultPhrase.preview(source, "8 au poids du corps"))
        val body = strength(Load(LoadKind.BODYWEIGHT, null, null, null))
        val reps = SetResultPhrase.preview(body, "12 au poids du corps")
        if (reps != null) { assertEquals(12, reps.reps); assertEquals(body.load, reps.load) }
        assertEquals(SetResultPhrase.preview(body, "12 répétitions"), reps)
        assertEquals(reps, SetResultPhrase.preview(body, "12 reps PDC"))
    }

    @Test fun explicitRirReplacesThePreviousScaleWithoutConvertingItsNumber() {
        val source = strength().copy(rpe = 7.5, realRest = 105)
        val next = requireNotNull(SetResultPhrase.preview(source, "8 répétitions, RIR 3"))
        assertEquals(3, next.rir); assertNull(next.rpe); assertEquals(105, next.realRest)
        assertEquals(source.load, next.load)
        val unchangedEffort = requireNotNull(SetResultPhrase.preview(source, "8 à 60"))
        assertEquals(7.5, unchangedEffort.rpe!!, 0.0); assertNull(unchangedEffort.rir)
        assertEquals(105, unchangedEffort.realRest)
    }

    @Test fun durationDistanceAndRestUseOnlyExplicitUnitsAndExactConversions() {
        val source = endurance()
        val next = requireNotNull(SetResultPhrase.preview(source,
            "durée 1,5 min, distance 0,25 km, RPE 7,25, repos 1,5 min"))
        assertEquals(source.copy(seconds = 90, distanceM = 250.0, rpe = 7.25, realRest = 90), next)
        assertNull(next.reps); assertNull(next.rir); assertEquals(source.load, next.load)
        assertEquals(300, next.targetSeconds); assertEquals(1000.0, next.targetDistanceM!!, 0.0)
        val small = requireNotNull(SetResultPhrase.preview(source, "distance 0,5 m, durée 2 s, repos 0 s"))
        assertEquals(0.5, small.distanceM!!, 0.0); assertEquals(2, small.seconds); assertEquals(0, small.realRest)
        assertNull(small.rpe)
    }

    @Test fun absentMeasuresRemainUnknownIncludingWhenACorrectionHadAPrescribedDuration() {
        val source = endurance().copy(seconds = null, originId = "SYNTHETIC-existing", originAt = 100,
            distanceM = 75.5, technique = null, realRest = null)
        val next = requireNotNull(SetResultPhrase.preview(source, "distance 80 m, RPE 0"))
        assertNull(next.seconds); assertNull(next.reps); assertNull(next.realRest); assertNull(next.technique)
        assertEquals(0.0, next.rpe!!, 0.0); assertNull(next.rir)
        assertEquals(source.load, next.load)
        assertNull(source.rpe)
        val review = SetResultPhrase.reviewFr(next)
        assertTrue(review.any { it.contains("Durée effectuée") && it.contains("inconnue") })
        assertTrue(review.any { it.contains("Repos") && it.contains("inconnu") })
        assertTrue(review.any { it.contains("RPE : 0") && it.contains("RIR : inconnu") })
    }

    @Test fun bandsBodyweightAndEveryKnownLoadConventionStayDistinct() {
        for (load in listOf(Load(LoadKind.BODYWEIGHT), Load(LoadKind.BAND, equipment = "SYNTHETIC-band", band = "rouge"))) {
            val source = strength(load).copy(perSide = true)
            val next = requireNotNull(SetResultPhrase.preview(source, "8 répétitions, RIR 2, repos 60 s"))
            assertEquals(load, next.load); assertTrue(next.perSide)
            assertNull(SetResultPhrase.preview(source, "8 à 60 kg, RPE 7"))
        }
        for (kind in listOf(LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE, LoadKind.BODYWEIGHT_PLUS, LoadKind.ADDED_UNKNOWN_TARE)) {
            val source = strength(Load(kind, 40.0, "SYNTHETIC-equipment"))
            val next = requireNotNull(SetResultPhrase.preview(source, "8 à 12,5 kg, RPE 7,5, repos 60 s"))
            assertEquals(source.load.copy(kg = 12.5), next.load)
            assertEquals(source.load.kind, next.load.kind)
            assertNull(next.load.tare)
        }
        val unknown = strength(Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "SYNTHETIC-unknown"))
        assertNull(SetResultPhrase.preview(unknown, "8 répétitions, RPE 7"))
    }

    @Test fun ambiguityDuplicateFieldsInvalidNumbersAndUnitMismatchesRefuseTheWholePhrase() {
        val source = strength()
        val bad = listOf(
            "8 à 60 kg, RPE 7,5, RIR 2", "8 à 60 kg, RPE 7,5, RPE 7,5",
            "8 à 60 kg, repos 90 s, repos 90 s", "8 à 60 kg, RIR 2,5", "8 à 60 kg, RIR 11",
            "8 à 60 kg, RPE -1", "8 à 60 kg, RPE 11", "8 à 60 kg, RPE NaN",
            "8 à 60 kg, repos -1 s", "8 à 60 kg, repos 90", "8 à 60 kg, repos 0,5 s",
            "8 à 60 kg, repos 90000 s", "8 à 60 kg, repos 90 kg", "8 à 60 kg, durée 30 s",
            "8 à 60 kg, distance 30 m", "8 à 60 kg, 7,5", "8 à 60 kg, RPE 7,5 et repos 90 s",
            "8 à 60 kg, inconnu 3", "8 à 60 livres, RPE 7", "8 à 60 kg par main, RPE 7",
            "0 à 60 kg, RPE 7", "1000 à 60 kg, RPE 7", "8 à 10 kg, RPE 7", "8 à 60,, RPE 7",
            "8 à 60 kg, RPE 7, repos 60 s puis 9 répétitions", "8 à 60 kg,", "x".repeat(301))
        for (text in bad) assertNull(text, SetResultPhrase.preview(source, text))
        assertEquals(10, source.reps); assertEquals(40.0, source.load.kg!!, 0.0)
        assertNull(source.realRest); assertNull(source.rpe)
        for (text in listOf("durée 1,001 min", "durée 0 s", "durée 90000 s", "distance 0 m", "distance 10 miles",
            "durée 60 s, durée 60 s", "distance 100 m, distance 100 m", "durée 60 s, RIR 2"))
            assertNull(text, SetResultPhrase.preview(endurance(), text))
        for (block in listOf(Block.WARMUP, Block.COOLDOWN)) {
            assertNull(SetResultPhrase.preview(source.copy(block = block), "8 à 60 kg, RPE 7"))
            assertNull(SetResultPhrase.preview(source.copy(block = block), "8 répétitions, RIR 2"))
        }
    }

    @Test fun reviewShowsEveryPreparedValueAndDoesNotTreatPrescribedRestAsRealRest() {
        val source = strength().copy(perSide = true, technique = false, context = "pain")
        val next = requireNotNull(SetResultPhrase.preview(source, "8 à 60 kg, RPE 7,5, repos 90 s"))
        val text = SetResultPhrase.reviewFr(next).joinToString("\n")
        assertTrue(text.contains("Série 2")); assertTrue(text.contains("par côté")); assertTrue(text.contains("Répétitions : 8"))
        assertTrue(text.contains("Durée effectuée : inconnue")); assertTrue(text.contains("Distance effectuée : inconnue"))
        assertTrue(text.contains("60 kg") && text.contains("barre comprise"))
        assertTrue(text.contains("RPE : 7,5") && text.contains("RIR : inconnu"))
        assertTrue(text.contains("Repos réellement effectué") && !text.substringAfter("Repos").substringBefore('\n').contains("inconnu"))
        assertTrue(text.contains("dégradée déclarée") && text.contains("pain"))
        val legacy = requireNotNull(SetResultPhrase.preview(strength(), "8 à 60"))
        assertTrue(SetResultPhrase.reviewFr(legacy).any { it.contains("Repos") && it.contains("inconnu") })
    }

    @Test fun previewNeverRoundsAnAcceptedFractionIntoADifferentFact() {
        val next = requireNotNull(SetResultPhrase.preview(strength(), "8 à 60,125 kg, RPE 7,255, repos 1,5 min"))
        assertEquals(60.125, next.load.kg!!, 0.0)
        assertEquals(7.255, next.rpe!!, 0.0)
        val review = SetResultPhrase.reviewFr(next).joinToString("\n")
        assertTrue(review.contains("60,125 kg")); assertTrue(review.contains("RPE : 7,255"))
        assertFalse(review.contains("60,13 kg")); assertFalse(review.contains("RPE : 7,26"))
        assertTrue(next.summaryFr.contains("60,125 kg")); assertTrue(next.summaryFr.contains("RPE 7,255"))
        assertEquals(90, next.realRest)
        assertEquals(7.255, next.build("SYNTHETIC-fraction", 10)!!.rpe!!, 0.0)
    }

}
