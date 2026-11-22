package com.programmesport.adaptive

import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.io.*
import java.nio.file.Files
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

/** Actual legacy codecs, Room and health SQLite; software recovery-key fixture, not a phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class UnifiedBackupServiceTest {
    @get:Rule(order=0) val journalOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createComposeRule()
    private val phrase="SYNTHETIC one phrase for both".toCharArray()
    private fun entry(id:String):Entry {
        val item=Observation(id,"weight",72.5,"kg",1000,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=1000))
        return Entry(UUID.randomUUID().toString(),id,"observation",1000,1000,"UTC",Codec.json.encodeToString(item))
    }
    private fun journalBytes(backup:Backup)=EncryptedBackup.encrypt(Codec.json.encodeToString(backup).toByteArray(),phrase)
    private fun healthBytes(source:SyntheticHealthDatabase):ByteArray {
        val spool=Files.createTempFile("SYNTHETIC-portable-",".enc").toFile()
        return ByteArrayOutputStream().also {out->HealthPortableStore.export(source.data,out,spool,phrase)}.toByteArray()
    }
    private fun bundle(journal:ByteArray,health:ByteArray):ByteArray {
        val dir=Files.createTempDirectory("SYNTHETIC-members-").toFile()
        try {
            val j=File(dir,"j.enc").apply {writeBytes(journal)};val h=File(dir,"h.enc").apply {writeBytes(health)}
            return ByteArrayOutputStream().also {BackupBundle.write(it,mapOf(BackupBundle.Part.JOURNAL to j,BackupBundle.Part.HEALTH to h),phrase)}.toByteArray()
        } finally {dir.deleteRecursively()}
    }
    private fun input(bytes:ByteArray,suffix:String):Uri {
        val uri=Uri.parse("content://synthetic-unified/${UUID.randomUUID()}.$suffix")
        shadowOf(ApplicationProvider.getApplicationContext<TestSportApplication>().contentResolver)
            .registerInputStreamSupplier(uri) {ByteArrayInputStream(bytes)}
        return uri
    }
    private fun withModel(block:(TestSportApplication,AppModel)->Unit) {
        compose.setContent {Text("SYNTHETIC unified backup boundary")}
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>();val vm=AppModel(app)
        val owner=ViewModelStore().apply {put("SYNTHETIC-backup",vm)}
        try {
            compose.awaitOrDump("journal ready",20000) {vm.state.value.loaded && !vm.busy.value}
            compose.repositoryFixture {vm.repo.backup()};journalOwner.attach(app.fixtureJournalDatabase)
            block(app,vm)
        } finally {compose.runOnIdle {owner.clear()}}
    }
    @After fun wipe() {phrase.fill('\u0000')}
    @Test fun legacyJournalAndHealthAreDetectedByBytesEvenWhenTheirSuffixesAreSwapped()=withModel {app,vm->
        val sourceHealth=SyntheticHealthDatabase();val target=SyntheticHealthDatabase()
        try {
            val raw=EpisodeFixtures.record(701)
            sourceHealth.data.confirm(EpisodeFixtures.put(sourceHealth.data,listOf(raw)).id,true)
            val original=Backup(Versions.DB,1000,listOf(entry("SYNTHETIC-legacy-journal")))
            val service=UnifiedBackupService(app,vm,target.data)
            compose.repositoryFixture {
                service.capture(input(journalBytes(original),"pshealth")).use {file->service.preview(file,phrase).use {review->
                    assertEquals(UnifiedBackupScope.JOURNAL,review.scope);assertEquals(1,review.journalEntries)
                    assertTrue(vm.repo.backup().entries.isEmpty());assertTrue(target.data.runs().isEmpty())
                    assertEquals(1,service.confirm(review,phrase).journalEntries)
                }}
                assertEquals(original.entries,vm.repo.backup().entries)
                service.capture(input(healthBytes(sourceHealth),"psbackup")).use {file->service.preview(file,phrase).use {review->
                    assertEquals(UnifiedBackupScope.HEALTH,review.scope);assertNull(review.journalEntries)
                    assertTrue(target.data.runs().isEmpty());assertEquals(1,service.confirm(review,phrase).health!!.addedRevisions)
                }}
                service.capture(input(Codec.json.encodeToString(original).toByteArray(),"json")).use {file->
                    assertFalse(file.needsPassword)
                    service.preview(file,null).use {review->
                        assertEquals(UnifiedBackupScope.JOURNAL,review.scope)
                        service.confirm(review,null)
                    }
                }
                assertEquals(original.entries,vm.repo.backup().entries)
                assertEquals(raw,target.data.history(raw.key).single().raw)
                assertNull(target.data.setting("hc_auto_choice"));assertNull(target.data.setting("hc_auto_last"))
            }
        } finally {sourceHealth.helper.close();target.helper.close()}
    }
    @Test fun theDefaultExportContainsBothExactLegacyPayloadsAndDetectsProviderTruncation()=withModel {app,vm->
        val health=SyntheticHealthDatabase();val replacement=SyntheticHealthDatabase()
        val directory=Files.createTempDirectory("SYNTHETIC-export-check-").toFile()
        try {
            val raw=EpisodeFixtures.record(704);health.data.confirm(EpisodeFixtures.put(health.data,listOf(raw)).id,true)
            compose.repositoryFixture {
                val note=Observation("SYNTHETIC-export-journal","weight",72.5,"kg",1000,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=1000))
                vm.repo.put("observation",note.id,Codec.json.encodeToString(note),note.at)
                val before=vm.repo.backup().entries
                val resolver=shadowOf(app.contentResolver)
                val uri=Uri.parse("content://synthetic-unified/default-export.psbackup")
                val output=ByteArrayOutputStream();resolver.registerOutputStream(uri,output)
                resolver.registerInputStreamSupplier(uri) {ByteArrayInputStream(output.toByteArray())}
                val service=UnifiedBackupService(app,vm,health.data)
                val exported=service.export(uri,phrase)
                assertEquals(UnifiedBackupScope.BOTH,exported.scope)
                assertEquals(before.size,exported.journalEntries);assertEquals(1,exported.health!!.revisions)
                val parts=BackupBundle.read(ByteArrayInputStream(output.toByteArray()),phrase,directory)
                try {
                    parts.getValue(BackupBundle.Part.JOURNAL).inputStream().use {BackupImportFile.capture(it,directory)}.use {captured->
                        val checked=captured.inspect(phrase,directory)
                        try {assertEquals(before,checked.entries)}finally {(checked.entries as? Closeable)?.close()}
                    }
                    parts.getValue(BackupBundle.Part.HEALTH).inputStream().use {HealthPortableStore.restore(replacement.data,it,phrase,true)}
                    assertEquals(raw,replacement.data.history(raw.key).single().raw)
                } finally {parts.values.forEach {it.delete()}}
                val badUri=Uri.parse("content://synthetic-unified/truncated-export.psbackup")
                val badOutput=ByteArrayOutputStream();resolver.registerOutputStream(badUri,badOutput)
                resolver.registerInputStreamSupplier(badUri) {ByteArrayInputStream(badOutput.toByteArray().dropLast(1).toByteArray())}
                try {service.export(badUri,phrase);fail("Truncated provider bytes must not announce success")}
                catch(t:IllegalStateException) {assertEquals("UNIFIED_BACKUP_CHANGED",t.message)}
                assertEquals(before,vm.repo.backup().entries)
                assertEquals(raw,health.data.history(raw.key).single().raw)
            }
        } finally {directory.deleteRecursively();health.helper.close();replacement.helper.close()}
    }
    @Test fun preparedCiphertextSurvivesServiceReplacementWithoutKeepingAPhraseOrClinicalInventory()=withModel {app,vm->
        val health=SyntheticHealthDatabase()
        try {
            compose.repositoryFixture {
                val first=UnifiedBackupService(app,vm,health.data)
                val operationSecret=phrase.copyOf()
                val prepared=try {first.prepareExport(operationSecret)}finally {operationSecret.fill('\u0000')}
                prepared.use {
                    assertEquals(UnifiedBackupScope.BOTH,prepared.scope)
                    assertFalse(UnifiedPreparedExport::class.java.declaredFields.any {field->
                        field.type==CharArray::class.java || field.type==Backup::class.java || field.type==HealthRestoreReport::class.java || field.type==HealthBackupInventory::class.java
                    })
                    val replacement=UnifiedBackupService(app,vm,health.data)
                    val uri=Uri.parse("content://synthetic-unified/after-picker.psbackup")
                    val output=ByteArrayOutputStream();val resolver=shadowOf(app.contentResolver)
                    resolver.registerOutputStream(uri,output);resolver.registerInputStreamSupplier(uri) {ByteArrayInputStream(output.toByteArray())}
                    val exported=replacement.exportPrepared(prepared,uri)
                    assertEquals(UnifiedBackupScope.BOTH,exported.scope);assertNull(exported.health)
                    assertTrue(BackupBundle.isBundle(output.toByteArray()))
                    prepared.file.appendBytes(byteArrayOf(1))
                    try {replacement.exportPrepared(prepared,uri);fail("Tampered prepared ciphertext must be refused")}
                    catch(t:IllegalStateException) {assertEquals("UNIFIED_BACKUP_INTEGRITY",t.message)}
                }
                try {first.exportPrepared(prepared,Uri.parse("content://synthetic-unified/closed.psbackup"));fail("Closed handoff must not be copied")}
                catch(t:IllegalStateException) {assertEquals("UNIFIED_BACKUP_CLOSED",t.message)}
            }
        } finally {health.helper.close()}
    }
    @Test fun secondStoreFailureIsExplicitAndReopenedRetryNeverReplaysJournalOrErasesItsFreshWrite()=lateFailureRetry("health_restore_receipt")
    @Test fun healthMarkerFailureAfterJournalCommitStillSkipsTheJournalAfterCloseReopenAndFreshWrite()=lateFailureRetry("unified_backup_completed")
    private fun lateFailureRetry(failingSetting:String)=withModel {app,vm->
        val sourceHealth=SyntheticHealthDatabase();val target=SyntheticHealthDatabase()
        try {
            val raw=EpisodeFixtures.record(702)
            sourceHealth.data.confirm(EpisodeFixtures.put(sourceHealth.data,listOf(raw)).id,true)
            val original=Backup(Versions.DB,1000,listOf(entry("SYNTHETIC-bundle-journal")))
            val uri=input(bundle(journalBytes(original),healthBytes(sourceHealth)),"psbackup")
            compose.repositoryFixture {
                val service=UnifiedBackupService(app,vm,target.data)
                service.capture(uri).use {file->service.preview(file,phrase).use {review->
                    assertEquals(UnifiedBackupScope.BOTH,review.scope)
                    target.helper.writableDatabase.execSQL("CREATE TRIGGER fail_unified_receipt BEFORE INSERT ON settings WHEN NEW.name='$failingSetting' BEGIN SELECT RAISE(ABORT,'SYNTHETIC receipt failure'); END")
                    var committedSignal=false
                    try {service.confirm(review,phrase) {committedSignal=true};fail("Both stores must finish before success")}
                    catch(partial:UnifiedBackupPartialFailure) {assertTrue(partial.journalDone);assertFalse(partial.healthDone)}
                    assertFalse(committedSignal)
                    assertEquals(original.entries,vm.repo.backup().entries)
                    assertTrue(target.data.runs().isEmpty());assertTrue(target.data.history(raw.key).isEmpty())
                    assertTrue(vm.repo.hasUnifiedJournalRestored(file.digest))
                    val expectedHealthMarker=if(failingSetting=="health_restore_receipt")true to false else false to false
                    assertEquals(expectedHealthMarker,HealthPortableStore.unifiedRestoreProgress(target.data,file.digest))
                }}
                val fresh=Observation("SYNTHETIC-fresh-after-partial","weight",73.0,"kg",2000,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=2000))
                vm.repo.put("observation",fresh.id,Codec.json.encodeToString(fresh),fresh.at)
                val journalWithFreshWrite=vm.repo.backup().entries
                target.reopen();target.helper.writableDatabase.execSQL("DROP TRIGGER fail_unified_receipt")
                val resumed=UnifiedBackupService(app,vm,target.data)
                resumed.capture(uri).use {file->resumed.preview(file,phrase).use {review->
                    assertTrue(review.journalAlreadyRestored)
                    var callbackAfterBoth=false
                    val done=resumed.confirm(review,phrase) {callbackAfterBoth=HealthPortableStore.unifiedRestoreProgress(target.data,file.digest)==(true to true)}
                    assertTrue(callbackAfterBoth)
                    assertEquals(0,done.journalEntries);assertEquals(1,done.health!!.addedRevisions)
                    assertEquals(journalWithFreshWrite,vm.repo.backup().entries)
                    assertEquals(raw,target.data.history(raw.key).single().raw)
                    assertEquals(true to true,HealthPortableStore.unifiedRestoreProgress(target.data,file.digest))
                    val replay=resumed.confirm(review,phrase)
                    assertEquals(0,replay.journalEntries);assertEquals(0,replay.health!!.addedRevisions)
                    assertEquals(journalWithFreshWrite,vm.repo.backup().entries)
                }}
            }
        } finally {sourceHealth.helper.close();target.helper.close()}
    }
    @Test fun journalTransactionFailureDoesNotStartTheHealthCommitOrRecordACompletedPart()=withModel {app,vm->
        val originalHealth=SyntheticHealthDatabase();val target=SyntheticHealthDatabase()
        try {
            val raw=EpisodeFixtures.record(705);originalHealth.data.confirm(EpisodeFixtures.put(originalHealth.data,listOf(raw)).id,true)
            val journal=Backup(Versions.DB,1000,listOf(entry("SYNTHETIC-first-store-failure")))
            val uri=input(bundle(journalBytes(journal),healthBytes(originalHealth)),"psbackup")
            compose.repositoryFixture {
                val service=UnifiedBackupService(app,vm,target.data)
                service.capture(uri).use {file->service.preview(file,phrase).use {review->
                    app.fixtureJournalDatabase.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_bundle_journal BEFORE INSERT ON journal BEGIN SELECT RAISE(ABORT,'SYNTHETIC journal failure'); END")
                    try {service.confirm(review,phrase);fail("Failed journal transaction cannot announce restoration")}
                    catch(t:Exception) {assertTrue(t is android.database.sqlite.SQLiteException);assertFalse(t is UnifiedBackupPartialFailure)}
                    assertTrue(vm.repo.backup().entries.isEmpty());assertTrue(target.data.runs().isEmpty())
                    assertTrue(target.data.history(raw.key).isEmpty())
                    assertEquals(false to false,HealthPortableStore.unifiedRestoreProgress(target.data,file.digest))
                    app.fixtureJournalDatabase.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_bundle_journal")
                    val retry=service.confirm(review,phrase)
                    assertEquals(1,retry.journalEntries);assertEquals(1,retry.health!!.addedRevisions)
                }}
            }
        } finally {originalHealth.helper.close();target.helper.close()}
    }
    @Test fun aCorruptSecondMemberOrWrongPhraseCannotRestoreTheJournalFirst()=withModel {app,vm->
        val sourceHealth=SyntheticHealthDatabase();val target=SyntheticHealthDatabase()
        try {
            val raw=EpisodeFixtures.record(703);sourceHealth.data.confirm(EpisodeFixtures.put(sourceHealth.data,listOf(raw)).id,true)
            val original=Backup(Versions.DB,1000,listOf(entry("SYNTHETIC-corruption-guard")))
            val bytes=bundle(journalBytes(original),healthBytes(sourceHealth))
            compose.repositoryFixture {
                val service=UnifiedBackupService(app,vm,target.data)
                val bad=bytes.copyOf().also {it[it.lastIndex]=(it.last().toInt() xor 1).toByte()}
                service.capture(input(bad,"psbackup")).use {file->
                    try {service.preview(file,phrase);fail("Corrupt second ciphertext must be refused")}
                    catch(_:IllegalArgumentException) {}
                }
                service.capture(input(bytes,"pshealth")).use {file->
                    val wrong="SYNTHETIC wrong phrase".toCharArray()
                    try {service.preview(file,wrong);fail("Wrong phrase must be refused")}
                    catch(t:IllegalArgumentException) {assertEquals("Phrase incorrecte ou sauvegarde endommagée.",unifiedBackupFailure(t))}
                    finally {wrong.fill('\u0000')}
                    service.preview(file,phrase).use {review->
                        file.file.appendBytes(byteArrayOf(1))
                        try {service.confirm(review,phrase);fail("Changed prepared file must be refused")}
                        catch(_:IllegalStateException) {}
                    }
                }
                assertTrue(vm.repo.backup().entries.isEmpty());assertTrue(target.data.runs().isEmpty())
                assertTrue(target.data.history(raw.key).isEmpty())
            }
        } finally {sourceHealth.helper.close();target.helper.close()}
    }
}
