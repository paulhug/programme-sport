package com.programmesport.adaptive

import com.programmesport.PortableHealthBackup
import com.programmesport.healtharchive.*
import java.io.*
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPortableStoreTest {
    @Test fun theOwnersHealthVersionRefusalIsReproducedByAValidLegacyJournalFile() {
        val target=SyntheticHealthDatabase()
        val directory=java.nio.file.Files.createTempDirectory("SYNTHETIC-journal-health-route-").toFile()
        val secret="SYNTHETIC one recovery phrase".toCharArray()
        try {
            val original=com.programmesport.Backup(com.programmesport.Versions.DB,1000,emptyList())
            val plain=com.programmesport.Codec.json.encodeToString(com.programmesport.Backup.serializer(),original).toByteArray()
            val bytes=try { com.programmesport.EncryptedBackup.encrypt(plain,secret) } finally { plain.fill(0) }
            com.programmesport.BackupImportFile.capture(ByteArrayInputStream(bytes),directory).use { captured ->
                assertTrue(captured.encrypted)
                val checked=captured.inspect(secret,directory)
                try { assertEquals(original.schema,checked.schema);assertTrue(checked.entries.isEmpty()) }
                finally { (checked.entries as? java.io.Closeable)?.close() }
            }
            val refusal=assertThrows(IllegalArgumentException::class.java) {
                HealthPortableStore.restore(target.data,ByteArrayInputStream(bytes),secret,false)
            }
            assertEquals("HEALTH_BACKUP_VERSION",refusal.message)
            assertTrue(target.data.runs().isEmpty())
            assertTrue(target.data.corrections().history.isEmpty())
        } finally { secret.fill('\u0000');target.helper.close();directory.deleteRecursively() }
    }

    private val password="SYNTHETIC portable recovery phrase".toCharArray()
    private fun export(data:HealthDataStore):ByteArray {
        val file=Files.createTempFile("synthetic-health-export-",".enc").toFile()
        return ByteArrayOutputStream().also { HealthPortableStore.export(data,it,file,password) }.toByteArray().also { assertFalse(file.exists()) }
    }
    private fun restore(data:HealthDataStore,bytes:ByteArray,confirmed:Boolean)=HealthPortableStore.restore(data,ByteArrayInputStream(bytes),password,confirmed)
    private fun records(data:HealthDataStore)=data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records
    private fun rawCount(db:SyntheticHealthDatabase,table:String)=db.helper.writableDatabase.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst();it.getInt(0) }
    @Test fun freshSeparateStoreRestoresRevisionsCorrectionsAndTombstonesWithoutTokensThenReplayIsIdempotent()=runBlocking {
        val original=SyntheticHealthDatabase();val fresh=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(1,5000);val b=CorrectionFixtures.activity(2,8000)
            val hc=EpisodeFixtures.record(3).copy(key=RecordKey("health_connect","HeartRateRecord","SYNTHETIC-HC"))
            original.data.confirm(EpisodeFixtures.put(original.data,listOf(a,b,hc)).id,true)
            val revised=b.copy(fields=CorrectionFixtures.activity(2,8100).fields,provenance=b.provenance.copy(modifiedAt=EpisodeFixtures.t.plusSeconds(5).toString()))
            original.data.confirm(EpisodeFixtures.put(original.data,listOf(revised)).id,true)
            original.data.correct(CorrectionFixtures.merge(a,b));original.data.correct(CorrectionFixtures.prefer(a,b))
            val deletion=RawDeletion(hc.key,EpisodeFixtures.t.plusSeconds(10).toString(),EpisodeFixtures.t.plusSeconds(10).toString())
            original.data.confirm(EpisodeFixtures.put(original.data,emptyList(),ImportMode.ORDERED_CHANGES,listOf(deletion)).id,true)
            original.data.setting("auto_choice","SYNTHETIC-SHOULD-NOT-TRAVEL")
            original.data.setting("hc_auto_choice","SYNTHETIC-SHOULD-NOT-TRAVEL")
            original.data.setting("auto_choice_paused","SYNTHETIC-PAUSED-SHOULD-NOT-TRAVEL")
            original.data.setting("hc_auto_choice_paused","SYNTHETIC-PAUSED-SHOULD-NOT-TRAVEL")
            original.data.setting("auto_pause_legacy_enabled","true")
            val pending=EpisodeFixtures.put(original.data,listOf(EpisodeFixtures.record(999)))
            val bytes=export(original.data)
            val preview=restore(fresh.data,bytes,false)
            assertEquals(4,preview.addedRevisions);assertEquals(2,preview.addedCorrections)
            assertTrue(records(fresh.data).isEmpty());assertEquals(0,rawCount(fresh,"pages"));assertEquals(0,rawCount(fresh,"imports"))
            val done=restore(fresh.data,bytes,true);assertEquals(preview,done)
            fresh.reopen();assertEquals(2,records(fresh.data).size)
            assertEquals(2,fresh.data.history(b.key).size)
            assertEquals(original.data.corrections().history,fresh.data.corrections().history)
            assertNull(fresh.data.setting("auto_choice"));assertNull(fresh.data.setting("hc_auto_choice"))
            assertNull(fresh.data.setting("auto_choice_paused"));assertNull(fresh.data.setting("hc_auto_choice_paused"))
            assertNull(fresh.data.setting("auto_pause_legacy_enabled"))
            assertEquals(0,fresh.data.pendingRuns().size)
            val metric=CorrectionFixtures.view(fresh.data).canonicalMetrics.single { it.metric=="distance" }
            assertEquals("8100",metric.canonical!!.evidence.normalizedValue!!.toPlainString())
            val pages=rawCount(fresh,"pages");val runs=rawCount(fresh,"imports")
            val again=restore(fresh.data,bytes,true)
            assertEquals(0,again.addedRevisions);assertEquals(0,again.addedHeads);assertEquals(0,again.addedCorrections)
            assertEquals(pages,rawCount(fresh,"pages"));assertEquals(runs,rawCount(fresh,"imports"))
            assertEquals(HealthImportStatus.REVIEW,original.data.run(pending.id)!!.status)
            // The restored tombstone must still block an old snapshot from resurrecting HC.
            val replay=EpisodeFixtures.put(fresh.data,listOf(hc));assertEquals(1,fresh.data.confirm(replay.id,true).conflicts)
            assertTrue(records(fresh.data).none { it.raw.key==hc.key })
        } finally { original.helper.close();fresh.helper.close() }
    }
    @Test fun existingCurrentDataAndPersonalDecisionWinWhileBackupAlternativesRemainAuditable()=runBlocking {
        val original=SyntheticHealthDatabase();val local=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(1,5000);val b=CorrectionFixtures.activity(2,8000)
            original.data.confirm(EpisodeFixtures.put(original.data,listOf(a,b)).id,true)
            original.data.correct(CorrectionFixtures.merge(a,b));original.data.correct(CorrectionFixtures.prefer(a,b))
            val own=b.copy(fields=CorrectionFixtures.activity(2,8200).fields,provenance=b.provenance.copy(modifiedAt=EpisodeFixtures.t.plusSeconds(20).toString()))
            local.data.confirm(EpisodeFixtures.put(local.data,listOf(a,own)).id,true)
            local.data.correct(CorrectionFixtures.merge(a,b))
            val chooseA=CorrectionFixtures.prefer(a,b).copy(target=HealthEpisodes.stableId(a.key))
            local.data.correct(chooseA)
            val report=restore(local.data,export(original.data),true)
            assertEquals(1,report.retainedLocalHeads)
            assertEquals(own,records(local.data).single { it.raw.key==b.key }.raw)
            assertEquals(2,local.data.history(b.key).size)
            assertEquals("5000",CorrectionFixtures.view(local.data).canonicalMetrics.single { it.metric=="distance" }.canonical!!.evidence.normalizedValue!!.toPlainString())
        } finally { original.helper.close();local.helper.close() }
    }
    @Test fun failureAfterRecordsWereStagedRollsBackEveryTableAndCorrection() {
        val original=SyntheticHealthDatabase();val destination=SyntheticHealthDatabase()
        try {
            original.data.confirm(EpisodeFixtures.put(original.data,listOf(CorrectionFixtures.activity(1,5000))).id,true)
            val bytes=export(original.data)
            // Re-encrypt synthetically altered plaintext: authentication succeeds but the final
            // logical footer fails AFTER source pages were staged in the transaction.
            val plain=PortableHealthBackup.read(ByteArrayInputStream(bytes),password) { input,_->input.readBytes() }
            plain[plain.lastIndex]=(plain.last().toInt() xor 1).toByte()
            val spool=Files.createTempFile("synthetic-hostile-",".enc").toFile()
            val hostile=ByteArrayOutputStream().also { out->PortableHealthBackup.write(out,spool,password) { it.write(plain) } }.toByteArray();plain.fill(0)
            assertThrows(IllegalArgumentException::class.java) { restore(destination.data,hostile,true) }
            listOf("pages","chunks","revisions","heads","imports","pending_keys").forEach { assertEquals(it,0,rawCount(destination,it)) }
            assertEquals("0",destination.data.setting("raw_bytes"));assertTrue(destination.data.corrections().history.isEmpty())
            assertFalse(destination.helper.writableDatabase.query("SELECT 1 FROM sqlite_master WHERE name='portable_restore_seen'").use { it.moveToFirst() })
        } finally { original.helper.close();destination.helper.close() }
    }
    @Test fun storageQuotaOrWriteFailurePreservesExistingHcAndItsPendingImport() {
        val original=SyntheticHealthDatabase();val destination=SyntheticHealthDatabase()
        try {
            original.data.confirm(EpisodeFixtures.put(original.data,listOf(CorrectionFixtures.activity(1,5000))).id,true)
            val hc=EpisodeFixtures.record(7).copy(key=RecordKey("health_connect","HeartRateRecord","SYNTHETIC-existing"))
            destination.data.confirm(EpisodeFixtures.put(destination.data,listOf(hc)).id,true)
            val pending=EpisodeFixtures.put(destination.data,listOf(EpisodeFixtures.record(8)))
            destination.data.setting("hc_auto_choice","SYNTHETIC-local-consent")
            val initialPages=rawCount(destination,"pages");val initialBytes=destination.data.setting("raw_bytes")
            val bytes=export(original.data)
            destination.data.setting("raw_bytes",HealthDataStore.MAX_BYTES.toString())
            assertThrows(HealthImportFailure::class.java) { restore(destination.data,bytes,true) }
            destination.data.setting("raw_bytes",initialBytes)
            destination.helper.writableDatabase.execSQL("CREATE TRIGGER fail_restore BEFORE INSERT ON chunks BEGIN SELECT RAISE(ABORT,'SYNTHETIC'); END")
            assertThrows(HealthImportFailure::class.java) { restore(destination.data,bytes,true) }
            assertEquals(initialPages,rawCount(destination,"pages"));assertEquals(listOf(hc),records(destination.data).map { it.raw })
            assertEquals(HealthImportStatus.REVIEW,destination.data.run(pending.id)!!.status)
            assertEquals("SYNTHETIC-local-consent",destination.data.setting("hc_auto_choice"))
        } finally { original.helper.close();destination.helper.close() }
    }
    @Test fun wrongPasswordAndCiphertextTruncationDoNotCreatePendingRestoreRows() {
        val original=SyntheticHealthDatabase();val destination=SyntheticHealthDatabase()
        try {
            original.data.confirm(EpisodeFixtures.put(original.data,listOf(EpisodeFixtures.record(1))).id,true)
            val bytes=export(original.data)
            assertThrows(IllegalArgumentException::class.java) { HealthPortableStore.restore(destination.data,ByteArrayInputStream(bytes),"SYNTHETIC wrong password".toCharArray(),true) }
            assertThrows(EOFException::class.java) { restore(destination.data,bytes.copyOf(bytes.size-1),true) }
            assertEquals(0,rawCount(destination,"imports"));assertEquals(0,rawCount(destination,"pages"))
        } finally { original.helper.close();destination.helper.close() }
    }
    @Test fun personalActivityAndPointExclusionSurvivePortableRestoreAndUndo()=runBlocking {
        val original=SyntheticHealthDatabase();val fresh=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(1,5000);val p=EpisodeFixtures.record(2)
            original.data.confirm(EpisodeFixtures.put(original.data,listOf(a,p)).id,true)
            val point=HealthEpisodes.points(records(original.data).single { it.raw.key==p.key }).single()
            original.data.correct(HealthCorrection(kind=HealthCorrectionKind.ACTIVITY_TYPE,anchors=listOf(HealthEpisodes.stableId(a.key)),activity=HealthEpisodeKind.TRAIL))
            original.data.correct(HealthCorrection.exclude(point))
            val bytes=export(original.data);assertEquals(2,restore(fresh.data,bytes,true).addedCorrections)
            fresh.reopen()
            fun rebuilt()=HealthEpisodes.build(records(fresh.data),corrections=fresh.data.corrections()).single()
            assertEquals(HealthEpisodeKind.TRAIL,rebuilt().kind);assertTrue(HealthEpisodes.series(rebuilt()).isEmpty())
            assertTrue(rebuilt().attachments.single().point.excludedByUser)
            assertEquals(p,records(fresh.data).single { it.raw.key==p.key }.raw)
            fresh.data.correct(HealthCorrection.exclude(point,true))
            fresh.reopen();assertEquals(1,HealthEpisodes.series(rebuilt()).single().points.size)
            restore(fresh.data,bytes,true) // local restore-point decision keeps priority over backup
            assertEquals(1,HealthEpisodes.series(rebuilt()).single().points.size)
        } finally { original.helper.close();fresh.helper.close() }
    }

}
