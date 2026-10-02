package com.programmesport.healtharchive.samsung

import com.programmesport.healtharchive.*
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.request.*
import java.time.*
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC scripted transport; real SDK builders and encrypted JVM staging, no service IPC. */
class SamsungSdkReaderTest {
    private val at=SamsungFixtures.at
    private val window=SamsungWindow.Instants(at,at.plusSeconds(3600))
    private fun start(stream:String)=ArchiveCursor(stream,"TEST-generation",null)
    private fun store():EncryptedArchiveJournal {
        val key=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey()
        return EncryptedArchiveJournal(Files.createTempDirectory("TEST-samsung-").toFile(),"TEST-archive"){key}
    }
    @Test fun allSnapshotAndChangesBuildersUseActualSdk() {
        val t=SyntheticSamsungTransport()
        SamsungRecordType.entries.forEach { type ->
            val w=if(type==SamsungRecordType.ENERGY_SCORE) SamsungWindow.Days(LocalDate.of(2026,10,1),LocalDate.of(2026,10,2)) else window
            val reader=SamsungSnapshotReader(t,type,w)
            assertNotNull(reader.request(start(reader.stream)))
            assertNotNull(type.changesBuilder())
        }
    }
    @Test fun everyAggregateBuilderCanBuild() {
        val days=SamsungWindow.Days(LocalDate.of(2026,10,1),LocalDate.of(2026,10,2))
        assertEquals(20,SamsungAggregateKind.entries.size)
        SamsungAggregateKind.entries.forEach { assertNotNull(it.request(days,null));assertNotNull(it.request(days,"TEST-next")) }
    }
    @Test fun revokedPermissionPreventsRead() {
        val t=SyntheticSamsungTransport();t.permission={emptySet()}
        val r=SamsungSnapshotReader(t,SamsungRecordType.HEART_RATE,window)
        assertThrows(IllegalStateException::class.java){runBlocking{r.page(start(r.stream))}}
        assertEquals(0,t.reads)
    }
    @Test fun revocationDuringReadNeverPersistsItsPayload() {
        val t=SyntheticSamsungTransport();val archive=store()
        t.records={t.permission={emptySet()};SamsungPage(listOf(SamsungFixtures.point()),null)}
        val r=SamsungSnapshotReader(t,SamsungRecordType.HEART_RATE,window)
        assertThrows(IllegalStateException::class.java){runBlocking{ArchiveIngestion(r,archive).collect(start(r.stream))}}
        assertNull(archive.cursor(r.stream))
    }
    @Test fun paginationAndInterruptionResumeFromDurableCursor() = runBlocking {
        val t=SyntheticSamsungTransport();var attempts=0
        t.records={attempts++;if(attempts==2)error("TEST-INTERRUPTED")
            SamsungPage(listOf(SamsungFixtures.point("TEST-$attempts")),if(attempts==1)"TEST-next" else null)}
        val r=SamsungSnapshotReader(t,SamsungRecordType.HEART_RATE,window);val archive=store()
        assertThrows(IllegalStateException::class.java){runBlocking{ArchiveIngestion(r,archive).collect(start(r.stream))}}
        assertEquals(1L,archive.cursor(r.stream)!!.page)
        assertTrue(ArchiveIngestion(r,archive).collect(start(r.stream)).complete)
        val pages=mutableListOf<ArchiveBatch>();archive.replay{pages+=it}
        assertEquals(2,pages.size);assertEquals("TEST-next",pages.last().before.token)
    }
    @Test fun repeatedProviderTokenFailsWithoutSecondCommit() {
        val t=SyntheticSamsungTransport();t.records={SamsungPage(emptyList(),"TEST-repeat")}
        val r=SamsungSnapshotReader(t,SamsungRecordType.HEART_RATE,window);val archive=store()
        assertThrows(IllegalArgumentException::class.java){runBlocking{ArchiveIngestion(r,archive).collect(start(r.stream))}}
        assertEquals(1L,archive.cursor(r.stream)!!.page)
    }
    @Test fun changesOfSameUidRetainOrderAndSourceTimes() = runBlocking {
        val t=SyntheticSamsungTransport();var n=0
        t.changes={n++;SamsungPage(listOf(SamsungFixtures.change(n==2,at.plusSeconds(n.toLong()))),if(n<3)"TEST-$n" else null)}
        val r=SamsungChangesReader(t,SamsungRecordType.SLEEP,window){SamsungFixtures.imported};val archive=store()
        assertTrue(ArchiveIngestion(r,archive).collect(start(r.stream)).complete)
        val pages=mutableListOf<ArchiveBatch>();archive.replay{pages+=it}
        assertEquals(3,pages.size);assertEquals(1,pages[0].upserts.size);assertEquals(1,pages[1].deletions.size);assertEquals(1,pages[2].upserts.size)
        assertEquals(at.plusSeconds(2).toString(),pages[1].deletions.single().sourceDeletedAt)
        assertEquals(SamsungFixtures.imported.toString(),pages[1].deletions.single().detectedAt)
        assertEquals(at.plusSeconds(3).toString(),pages[2].upserts.single().sourceChangedAt)
    }
    @Test fun changesProviderIgnoringSingleEventBudgetIsRejected() {
        val t=SyntheticSamsungTransport();t.changes={SamsungPage(listOf(SamsungFixtures.change(false),SamsungFixtures.change(true)),null)}
        val r=SamsungChangesReader(t,SamsungRecordType.SLEEP,window)
        assertThrows(IllegalArgumentException::class.java){runBlocking{r.page(start(r.stream))}}
    }
    @Test fun routeChoiceNeedsAdditionalReadPermission() = runBlocking {
        val t=SyntheticSamsungTransport();t.permission={p->p.filter{it.dataType!=DataTypes.EXERCISE_LOCATION}.toSet()}
        val plain=SamsungSnapshotReader(t,SamsungRecordType.EXERCISE,window)
        val gps=SamsungSnapshotReader(t,SamsungRecordType.EXERCISE,window,true)
        assertTrue(plain.canRead(plain.stream));assertFalse(gps.canRead(gps.stream));assertNotEquals(plain.stream,gps.stream)
    }
    @Test fun noReaderEverRequestsWrite() = runBlocking {
        val t=SyntheticSamsungTransport();t.permission={p->assertTrue(p.all{it.accessType==AccessType.READ});p}
        val r=SamsungSnapshotReader(t,SamsungRecordType.EXERCISE,window,true);assertTrue(r.canRead(r.stream))
    }
    @Test fun energyRequiresExplicitLocalDateWindow() {
        assertThrows(IllegalArgumentException::class.java){SamsungSnapshotReader(SyntheticSamsungTransport(),SamsungRecordType.ENERGY_SCORE,window)}
    }
    @Test fun cursorCannotBeReusedForAnotherFamilyOrWindow() {
        val t=SyntheticSamsungTransport();val a=SamsungSnapshotReader(t,SamsungRecordType.HEART_RATE,window)
        val b=SamsungSnapshotReader(t,SamsungRecordType.BODY_COMPOSITION,window)
        assertThrows(IllegalArgumentException::class.java){b.request(start(a.stream))}
        assertThrows(IllegalArgumentException::class.java){SamsungWindow.Instants(at,at.plusSeconds(29*86400+1))}
    }
    @Test fun cancellationIsNotConvertedToEmptySuccess() {
        val t=SyntheticSamsungTransport();t.records={throw CancellationException("TEST-cancel")}
        val r=SamsungSnapshotReader(t,SamsungRecordType.HEART_RATE,window);val archive=store()
        assertThrows(CancellationException::class.java){runBlocking{ArchiveIngestion(r,archive).collect(start(r.stream))}}
        assertNull(archive.cursor(r.stream))
    }
    @Test fun aggregateMissingValueRetainsQueryAndNeverInventsDevice() = runBlocking {
        val t=SyntheticSamsungTransport();t.aggregates={SamsungPage(listOf(SamsungFixtures.aggregate(null)),null)}
        val days=SamsungWindow.Days(LocalDate.of(2026,10,25),LocalDate.of(2026,10,26))
        val r=SamsungAggregateReader(t,SamsungAggregateKind.STEPS_TOTAL,days)
        val raw=r.page(start(r.stream)).upserts.single()
        assertEquals(JsonNull,raw.fields["value"]);assertNull(raw.provenance.deviceId)
        assertEquals("PROVIDER_AGGREGATE",raw.fidelity)
        assertEquals("QUERY_BUCKET_NOT_SOURCE_UID",raw.fields.getValue("identityKind").jsonPrimitive.content)
    }
    @Test fun profileIsObservationNotNewWeightMeasurement() = runBlocking {
        val t=SyntheticSamsungTransport();t.profile={SamsungPage(listOf(SamsungFixtures.profile()),null)}
        val r=SamsungProfileReader(t,"TEST-observation"){SamsungFixtures.imported}
        val raw=r.page(start(r.stream)).upserts.single()
        assertEquals("UserProfileObservation",raw.key.type);assertEquals("PROFILE_OBSERVATION",raw.fidelity)
        assertEquals(SamsungFixtures.imported.toString(),raw.time.start)
        assertEquals("OBSERVED_AT_NOT_MEASUREMENT_TIME",raw.fields.getValue("timeMeaning").jsonPrimitive.content)
    }
    @Test fun associationPreservesExplicitParentChildRelation() = runBlocking {
        val t=SyntheticSamsungTransport();t.associated={SamsungPage(listOf(SamsungFixtures.association()),null)}
        val p=SamsungAssociatedReader(t,"TEST-SLEEP",SamsungRecordType.BLOOD_OXYGEN).read().values.single()
        assertEquals("TEST-SLEEP",p.parent.externalId);assertEquals("TEST-UID",p.children.single().key.externalId)
    }
    @Test fun associationCannotLinkUnexpectedParent() {
        val t=SyntheticSamsungTransport();t.associated={SamsungPage(listOf(SamsungFixtures.association("TEST-WRONG")),null)}
        assertThrows(IllegalArgumentException::class.java){runBlocking{SamsungAssociatedReader(t,"TEST-SLEEP",SamsungRecordType.BLOOD_OXYGEN).read()}}
    }
}
