package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CanonicalActivityProvenanceTest {
    private val now=1800000000000L
    private fun source(origin:Origin=Origin.MANUAL,domain:SourceDataDomain?=null,id:String?=null)=Source(origin,"Libellé sans autorité",id,now-1000,domain)
    private fun activity()=Activity("manual-activity","strength",now-1000,"Europe/Paris",sources=listOf(source()),
        sets=listOf(SetResult("set","step","pullup",Block.MAIN,1,now-500,Load(LoadKind.BODYWEIGHT),reps=6,rir=3,techniqueOk=true)))
    private fun entry(a:Activity)=Entry("activity-head",a.id,"activity",a.at,now,"Europe/Paris",Codec.json.encodeToString(a))
    private fun raw(a:Activity,id:String="manual:${a.id}",transport:String="manual") : Entry {
        val observation=RawActivityObservation(id,a,application="Programme Sport",receivedAt=now)
        return Entry("raw-head-$id",id,"raw_activity",now,now,"Europe/Paris",Codec.json.encodeToString(observation),source=transport,sourceId=id)
    }
    @Test fun exactManualTransportIsPublicWithoutChangingCanonicalEvidence() {
        val original=activity();val proof=raw(original);val canonical=original.copy(rawObservationIds=setOf(proof.entity))
        assertTrue(AssistantModelPrivacy.containsHealth(canonical)) // legacy conservative classifier has no journal evidence
        val entries=listOf(entry(canonical),proof);val reading=CanonicalActivityProvenance.fromCurrent(entries).read(canonical)
        assertTrue(reading.shareableWithoutHealth)
        assertEquals(setOf("activity-head",proof.id),reading.proofs.mapNotNull {it.revision}.toSet())
        val copy=reading.modelCopy(false)!!
        assertTrue(copy.rawObservationIds.isEmpty());assertFalse(AssistantModelPrivacy.containsHealth(copy))
        assertEquals(original.sets,copy.sets);assertEquals(setOf(proof.entity),canonical.rawObservationIds)
        assertEquals(canonical,Codec.json.decodeFromString<Activity>(entries.first().payload))
        assertSame(canonical,reading.modelCopy(true))
        val context=CanonicalActivityProvenance.fromCurrent(entries)
        assertEquals(listOf(copy),context.modelActivities(context.modelActivities(listOf(canonical),false),false))
        assertTrue(context.modelActivities(listOf(copy.copy(sets=emptyList())),false).isEmpty())
    }
    @Test fun explicitManualCorrectionsKeepTheSameProvedIdentityWithoutBorrowingAnotherActivity() {
        val original=activity();val proof=raw(original)
        val correction=original.copy(at=now-2000,corrected=true,sets=original.sets.map {it.copy(reps=4)},rawObservationIds=setOf(proof.entity))
        assertTrue(CanonicalActivityProvenance.fromCurrent(listOf(entry(correction),proof)).read(correction).shareableWithoutHealth)
        val alien=correction.copy(id="other")
        assertFalse(CanonicalActivityProvenance.fromCurrent(listOf(entry(alien),proof)).read(alien).shareableWithoutHealth)
    }
    @Test fun absentDeletedMalformedOrMismatchedRawProofRemainsPrivate() {
        val original=activity();val proof=raw(original);val canonical=original.copy(rawObservationIds=setOf(proof.entity))
        val variants=listOf(emptyList(),listOf(proof.copy(deleted=true,payload="null")),listOf(proof.copy(sourceId="another")),
            listOf(proof.copy(entity="other")),listOf(proof.copy(payload="{}")),listOf(proof.copy(at=now-1)),
            listOf(raw(original.copy(rawObservationIds=setOf("nested")))))
        for(rows in variants) {
            val r=CanonicalActivityProvenance.fromCurrent(listOf(entry(canonical))+rows).read(canonical)
            assertFalse(r.shareableWithoutHealth);assertNull(r.modelCopy(false))
        }
        val unknown=canonical.copy(rawObservationIds=canonical.rawObservationIds+"missing")
        assertNull(CanonicalActivityProvenance.fromCurrent(listOf(entry(unknown),proof)).read(unknown).modelCopy(false))
    }
    @Test fun healthAndUnknownImportCannotBeMadePublicByLabelsOrAManualHead() {
        val original=activity();val proof=raw(original);val canonical=original.copy(rawObservationIds=setOf(proof.entity))
        for(src in listOf(source(Origin.IMPORTED),source(domain=SourceDataDomain.HEALTH))) {
            val health=canonical.copy(sources=canonical.sources+src)
            val r=CanonicalActivityProvenance.fromCurrent(listOf(entry(health),proof)).read(health)
            assertFalse(r.shareableWithoutHealth);assertNull(r.modelCopy(false));assertEquals(health,r.modelCopy(true))
        }
        val healthTransport=entry(canonical).copy(source=HealthImport.SOURCE)
        assertEquals(CanonicalActivityProvenance.Classification.HEALTH,
            CanonicalActivityProvenance.fromCurrent(listOf(healthTransport,proof)).read(canonical).classification)
        val healthRaw=raw(original.copy(sources=listOf(source(domain=SourceDataDomain.HEALTH))))
        assertEquals(CanonicalActivityProvenance.Classification.HEALTH,
            CanonicalActivityProvenance.fromCurrent(listOf(entry(canonical),healthRaw)).read(canonical).classification)
    }
    @Test fun legacyVoluntaryFileNeedsItsExactTransportAndHealthAlwaysWins() {
        val id="tcx:synthetic:0"
        val file=activity().copy(sources=listOf(source(Origin.IMPORTED,id=id)))
        val proof=raw(file,id,"tcx");val canonical=file.copy(rawObservationIds=setOf(id))
        val r=CanonicalActivityProvenance.fromCurrent(listOf(entry(canonical),proof)).read(canonical)
        assertTrue(r.shareableWithoutHealth)
        assertEquals(SourceDataDomain.USER_FILE,r.modelCopy(false)!!.sources.single().dataDomain)
        val unknownOrigin=canonical.copy(sources=canonical.sources+source(Origin.MEASURED,id=id))
        assertNull(CanonicalActivityProvenance.fromCurrent(listOf(entry(unknownOrigin),proof)).read(unknownOrigin).modelCopy(false))
        val mixed=canonical.copy(fieldSources=mapOf("rpe" to source(domain=SourceDataDomain.HEALTH)))
        assertNull(CanonicalActivityProvenance.fromCurrent(listOf(entry(mixed),proof)).read(mixed).modelCopy(false))
        val unknown=canonical.copy(rawObservationIds=setOf(id,"unknown"))
        assertNull(CanonicalActivityProvenance.fromCurrent(listOf(entry(unknown),proof)).read(unknown).modelCopy(false))
    }
    @Test fun staleCanonicalPayloadAndDuplicateHeadsNeverGrantPublicAccess() {
        val a=activity();val e=entry(a)
        assertNull(CanonicalActivityProvenance.fromCurrent(listOf(e)).read(a.copy(duration=120)).modelCopy(false))
        assertNull(CanonicalActivityProvenance.fromCurrent(listOf(e,e.copy(id="duplicate"))).read(a).modelCopy(false))
        assertNull(CanonicalActivityProvenance.fromCurrent(listOf(e.copy(deleted=true,payload="null"))).read(a).modelCopy(false))
        assertTrue(CanonicalActivityProvenance.fromCurrent(listOf(e)).read(a).shareableWithoutHealth)
    }
}
