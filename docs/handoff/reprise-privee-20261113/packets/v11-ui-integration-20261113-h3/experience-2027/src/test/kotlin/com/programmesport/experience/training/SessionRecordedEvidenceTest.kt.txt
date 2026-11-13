package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SessionRecordedEvidenceTest {
    @Test fun barTotalAndItsRecordedTareKeepTheirExactIndependentValuesWithoutChangingTheDomainLabel() {
        val load = Load(LoadKind.BAR_TOTAL, 50.0625, "bar", 20.125)
        val before = load.label()
        assertEquals("50,0625 kg au total, barre comprise ; tare enregistrée : 20,125 kg", SessionRecordedEvidence.loadFr(load))
        assertEquals(before, load.label())
        assertEquals("50,06 kg au total, barre comprise", before)
        assertEquals(50.0625, load.kg!!, 0.0); assertEquals(20.125, load.tare!!, 0.0)
        assertFalse(SessionRecordedEvidence.loadFr(load).contains("29,9375")) // No total-minus-tare conversion.
    }

    @Test fun pairFractionsRemainPerHandWithoutTurningIntoATotalOrLosingTheExistingConventionWording() {
        val pair = Load(LoadKind.PAIR, 12.0625, "pair")
        assertEquals("2 × 12,0625 kg (12,0625 kg/main)", SessionRecordedEvidence.loadFr(pair))
        assertFalse(SessionRecordedEvidence.loadFr(pair).contains("24,125"))
        assertEquals("2 × 12,5 kg (12,5 kg/main)", SessionRecordedEvidence.loadFr(pair.copy(kg = 12.5)))
        assertNull(pair.tare)
    }

    @Test fun machineObjectAndAddedWeightsStayInTheirOwnConventionsAndZeroIsOnlyAnExplicitValue() {
        val expected = mapOf(LoadKind.MACHINE to "7,03125 kg affichés sur la machine", LoadKind.OBJECT to "7,03125 kg",
            LoadKind.ADDED_UNKNOWN_TARE to "7,03125 kg ajoutés · tare inconnue", LoadKind.BODYWEIGHT_PLUS to "poids du corps + 7,03125 kg")
        for ((kind, text) in expected) {
            val load = Load(kind, 7.03125, "gear")
            assertEquals(text, SessionRecordedEvidence.loadFr(load))
            assertNull(load.tare)
        }
        assertEquals("0 kg ajoutés · tare inconnue", SessionRecordedEvidence.loadFr(Load(LoadKind.ADDED_UNKNOWN_TARE, 0.0, "gear")))
        val absent = SessionRecordedEvidence.loadFr(Load(LoadKind.ADDED_UNKNOWN_TARE, equipment = "gear"))
        assertTrue(absent.contains("inconnu")); assertFalse(absent.contains("0 kg"))
    }

    @Test fun bodyweightBandsAndUnknownEquipmentNeverAcquireKilogramsOrAnInventedTare() {
        val band = Load(LoadKind.BAND, equipment = "bands", band = "Rouge 12,0625 / marque déclarée")
        assertEquals("élastique Rouge 12,0625 / marque déclarée", SessionRecordedEvidence.loadFr(band))
        assertFalse(SessionRecordedEvidence.loadFr(band).contains("kg"))
        assertEquals("poids du corps", SessionRecordedEvidence.loadFr(Load(LoadKind.BODYWEIGHT)))
        val unknown = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar")
        assertEquals(unknown.label(), SessionRecordedEvidence.loadFr(unknown))
        assertFalse(SessionRecordedEvidence.loadFr(unknown).contains("0 kg"))
        assertFalse(SessionRecordedEvidence.loadFr(unknown).contains("tare enregistrée"))
        assertNull(unknown.kg); assertNull(unknown.tare)
    }

    @Test fun factsFormattingPreservesTheCanonicalResultIdentityPrecisionAndUnknownDimensionsAcrossSerialization() {
        val result = SetResult("record", "step", "bench", Block.MAIN, 2, 1800000000000,
            Load(LoadKind.PAIR, 12.0625, "pair"), reps = 5, rpe = 7.125, perSide = true)
        val original = Codec.json.encodeToString(SetResult.serializer(), result)
        assertEquals("2 × 12,0625 kg (12,0625 kg/main)", SessionRecordedEvidence.loadFr(result.load))
        assertEquals("7,125", recordedNumberFr(result.rpe!!))
        assertNull(result.rir); assertNull(result.seconds); assertNull(result.realRest); assertNull(result.distanceM)
        assertTrue(result.perSide)
        assertEquals(original, Codec.json.encodeToString(SetResult.serializer(), result))
        assertEquals(result, Codec.json.decodeFromString(SetResult.serializer(), original))
    }
}
