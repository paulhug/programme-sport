package com.programmesport

import com.programmesport.outing.*
import java.time.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class OutdoorTimezoneTest {
    private class Memory : OutingPersistence {
        val data = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { data.getOrPut(id) { mutableListOf() }.add(line) }
        override fun lines(id: String) = data[id]?.toList().orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
        override fun importAbsent(id: String, lines: List<String>) { check(id !in data); data[id] = lines.toMutableList() }
    }
    private fun fixture(): Pair<OutingStore, String> {
        val oracle = Codec.json.parseToJsonElement(requireNotNull(javaClass.getResource("/outdoor-timezone/legacy-fingerprint.json")).readText()).jsonObject
        val meta = oracle.getValue("metadata").jsonObject
        val id = meta.getValue("id").jsonPrimitive.content
        val memory = Memory()
        // Frame historique sans nouveau champ ; aucun passage par le nouveau sérialiseur à la création.
        memory.append(id, "{\"metadata\":$meta}")
        oracle.getValue("marks").jsonArray.forEach { memory.append(id, "{\"mark\":$it}") }
        return OutingStore(memory) to oracle.getValue("fingerprint").jsonPrimitive.content
    }
    private fun fingerprint(s: OutingStore, id: String) = OutdoorJournal.sourceFingerprint(requireNotNull(s.metadata(id)), s.readJournal(id), s.readMarks(id))
    @Test fun legacyPreimageAndAssociationFingerprintStayExactWithoutRewritingFrames() {
        val (s, expected) = fixture(); val id = s.ids().single(); val before = s.portableFrames(id)
        assertNull(s.metadata(id)!!.departureZone)
        assertEquals(expected, fingerprint(s, id))
        val link = OutdoorActivityLink(id,"outdoor:$id","outdoor-$id",expected,1792445460000,true)
        assertEquals(link.fingerprint, OutdoorJournal.publication(s,id,false,1792445460000).fingerprint)
        assertEquals(before, s.portableFrames(id))
    }
    @Test fun legacyEncryptedBackupRestoresSameFramesAndFingerprintAndIsIdempotent() {
        val (s, expected) = fixture(); val id = s.ids().single(); val before = s.portableFrames(id)
        val password = "SYNTHETIC long timezone phrase".toCharArray()
        try {
            val bytes = OutdoorTraceBackup.export(s,id,password)
            val verified = OutdoorTraceBackup.inspect(bytes,password)
            assertEquals(expected, verified.fingerprint)
            val target = OutingStore(Memory()); assertTrue(verified.restoreTo(target)); assertFalse(verified.restoreTo(target))
            assertEquals(before,target.portableFrames(id)); assertEquals(expected,fingerprint(target,id))
            assertNull(target.metadata(id)!!.departureZone)
        } finally { password.fill('\u0000') }
    }
    @Test fun knownZoneParticipatesInFingerprintAndSurvivesEncryptedRestore() {
        val (legacy, oldFingerprint) = fixture(); val id = legacy.ids().single()
        val target = OutingStore(Memory()); target.create(legacy.metadata(id)!!.copy(departureZone="Europe/Paris"))
        legacy.readMarks(id).forEach { target.appendMark(id,it) }
        val known = fingerprint(target,id); assertNotEquals(oldFingerprint,known)
        val password = "SYNTHETIC long timezone phrase".toCharArray()
        try {
            val verified = OutdoorTraceBackup.inspect(OutdoorTraceBackup.export(target,id,password),password)
            val restored = OutingStore(Memory()); verified.restoreTo(restored)
            assertEquals(known,verified.fingerprint); assertEquals(known,fingerprint(restored,id))
            assertEquals("Europe/Paris",restored.metadata(id)!!.departureZone)
            val a = OutdoorJournal.publication(restored,id,false,1792445460000).raw.activity
            assertEquals("Europe/Paris",a.zone); assertEquals(Origin.IMPORTED,a.fieldSources["zone"]!!.origin)
            assertFalse(OutdoorJournal.publication(restored,id,false,1792445460000).qualified)
        } finally { password.fill('\u0000') }
    }
    @Test fun fusionRetainsKnownUtcAndExplicitTimestampCorrectionProvenance() {
        val source=Source(Origin.MEASURED,"Outdoor GPS","outdoor:synthetic",1000)
        val zone=Source(Origin.IMPORTED,"Fuseau déclaré par l’appareil au départ","outdoor:synthetic",1000)
        val manual=Source(Origin.MANUAL,"correction manuelle",at=2000)
        val a=Activity("outdoor-synthetic","run",1000,"UTC",sources=listOf(source),fieldSources=mapOf("zone" to zone,"at" to manual))
        val merged=ActivityFusion.merge(listOf(RawActivityObservation("outdoor:synthetic",a,receivedAt=2000)))
        assertEquals(a.zone,merged.zone);assertEquals(a.at,merged.at)
        assertEquals(zone,merged.fieldSources["zone"]);assertEquals(manual,merged.fieldSources["at"])
        assertFalse(ActivityCivilTime.historicalOutdoor(merged))
    }
    @Test fun invalidZoneCannotBeWrittenOrRestoredAsCapturedContext() {
        val (s, _) = fixture(); val meta = s.metadata(s.ids().single())!!
        assertTrue(runCatching { OutingStore(Memory()).create(meta.copy(departureZone="Mars/Invented")) }.isFailure)
        val lines=s.portableFrames(meta.id).toMutableList()
        lines[0]="{\"metadata\":"+Codec.json.encodeToString(meta.copy(departureZone="Mars/Invented"))+"}"
        assertTrue(runCatching {s.validatePortable(meta.id,lines)}.isFailure)
    }
    @Test fun noteCorrectionPreservesCapturedZoneMeasuredFieldsAndQuality() {
        val source=Source(Origin.MEASURED,OutdoorJournal.INCOMPLETE_SOURCE,"outdoor:synthetic",1000)
        val old=Activity("outdoor-synthetic","run",1000,"Europe/Paris",duration=90,distanceM=123.45,
            sources=listOf(source),activeDuration=60,effortContinuity=EffortContinuity.DATA_GAPS,
            state=ActivityState.PARTIAL,reviewState=ReviewState.TO_REVIEW,rawObservationIds=setOf("outdoor:synthetic"),
            fieldSources=mapOf("zone" to Source(Origin.IMPORTED,"Fuseau déclaré par l’appareil au départ","outdoor:synthetic",1000)))
        val manual=Source(Origin.MANUAL,"correction manuelle",at=2000)
        val corrected=ActivityFormCorrection.apply(old,old.copy(notes="Note synthétique",sources=old.sources+manual),setOf("notes"))
        assertEquals(old.copy(notes="Note synthétique",sources=old.sources+manual,fieldSources=old.fieldSources+("notes" to manual),corrected=true),corrected)
        assertFalse(ActivityFacts.isTrainingInput(corrected))
    }
}
