package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.io.*
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*

internal enum class UnifiedBackupScope { BOTH, JOURNAL, HEALTH }
internal enum class UnifiedArchiveKind { BUNDLE, JOURNAL, HEALTH, PLAIN_JOURNAL }
internal class UnifiedBackupSource internal constructor(internal val file:File,internal val kind:UnifiedArchiveKind,
    internal val digest:String):Closeable {
    internal val closed=AtomicBoolean(false)
    val needsPassword get()=kind!=UnifiedArchiveKind.PLAIN_JOURNAL
    override fun close() {if(closed.compareAndSet(false,true))check(!file.exists() || file.delete()) {"UNIFIED_BACKUP_CLEANUP"}}
    override fun toString()="UnifiedBackupSource(REDACTED)"
}
internal class UnifiedBackupReview internal constructor(internal val owner:UnifiedBackupService,
    internal val source:UnifiedBackupSource,internal val members:Map<BackupBundle.Part,File>,
    internal val journal:Backup?,val health:HealthRestoreReport?,val scope:UnifiedBackupScope):Closeable {
    val journalEntries get()=journal?.entries?.size
    internal var journalDone=false
    internal var healthDone=false
    val journalAlreadyRestored get()=journalDone
    val healthAlreadyRestored get()=healthDone
    internal val closed=AtomicBoolean(false)
    override fun close() {if(closed.compareAndSet(false,true)) {
        var failure:Throwable?=null
        try {(journal?.entries as? Closeable)?.close()}catch(t:Throwable) {failure=t}
        members.values.filter {it!=source.file}.forEach {file->try {check(!file.exists() || file.delete()) {"UNIFIED_BACKUP_CLEANUP"}}catch(t:Throwable) {if(failure==null)failure=t else failure!!.addSuppressed(t)}}
        failure?.let {throw it}
    }}
    override fun toString()="UnifiedBackupReview(REDACTED)"
}
/** Opaque ciphertext survives the Android file picker. No password, report or clinical count. */
internal class UnifiedPreparedExport internal constructor(internal val file:File,internal val digest:String,
    val scope:UnifiedBackupScope,val nonce:String=java.util.UUID.randomUUID().toString()):Closeable {
    internal val closed=AtomicBoolean(false)
    override fun close() {if(closed.compareAndSet(false,true))check(!file.exists() || file.delete()) {"UNIFIED_BACKUP_CLEANUP"}}
    override fun toString()="UnifiedPreparedExport(REDACTED)"
}
internal data class UnifiedBackupExport(val scope:UnifiedBackupScope,val journalEntries:Int?,val health:HealthBackupInventory?)
internal data class UnifiedBackupRestoreResult(val journalEntries:Int?,val health:HealthRestoreReport?,val temporaryCleanupIncomplete:Boolean=false)
internal class UnifiedBackupPartialFailure(val journalDone:Boolean,val healthDone:Boolean,cause:Throwable):IOException("UNIFIED_BACKUP_PARTIAL",cause)

/** Fixed public vocabulary only. Never render provider/parser messages, paths, IDs or payloads. */
internal fun unifiedBackupFailure(t:Throwable):String=when {
    t is UnifiedBackupPartialFailure && t.journalDone && !t.healthDone -> "Le journal est restauré. La restauration Santé n’a pas abouti. Réessaie pour reprendre la partie Santé ; le journal déjà restauré sera conservé."
    t is UnifiedBackupPartialFailure && t.healthDone && !t.journalDone -> "Les données Santé sont restaurées. Le journal reste à restaurer. Réessaie pour reprendre cette partie."
    t.message==EncryptedBackup.FAILURE -> "Phrase incorrecte ou sauvegarde endommagée."
    t is EOFException -> "Ce fichier est incomplet ou abîmé. Choisis à nouveau la sauvegarde d’origine."
    t.message in setOf("UNIFIED_BACKUP_INTEGRITY","HEALTH_BACKUP_INTEGRITY","HEALTH_BACKUP_FORMAT","UNIFIED_BACKUP_FORMAT") -> "Ce fichier est abîmé ou ne peut pas être lu comme une sauvegarde. Aucune restauration n’a été validée."
    t.message=="UNIFIED_BACKUP_CHANGED" -> "Le fichier a changé pendant l’opération ou n’a pas conservé la sauvegarde complète. Recommence avec le fichier d’origine."
    t.message=="UNIFIED_BACKUP_CLOSED" -> "La préparation a été fermée. Choisis à nouveau le fichier."
    t.message in setOf("UNIFIED_BACKUP_VERSION","HEALTH_BACKUP_VERSION") -> "Cette version du fichier de sauvegarde ne peut pas être lue."
    t is android.database.sqlite.SQLiteException -> "Les données n’ont pas pu être enregistrées. Vérifie l’espace disponible puis réessaie."
    t.message in setOf("UNIFIED_BACKUP_SPACE","UNIFIED_BACKUP_SIZE","HEALTH_BACKUP_SPACE","HEALTH_BACKUP_SIZE","HEALTH_IMPORT_STORAGE_LIMIT","HEALTH_STORAGE_QUOTA_ERROR") -> "La restauration n’a pas pu aboutir. Vérifie l’espace disponible."
    t.message=="RESTORE_NEWER_REVISION_CONFLICT" -> "Le journal contient des corrections locales plus récentes. Elles ont été conservées."
    t.message in setOf("RESTORE_DELETED_ENTITY_CONFLICT","RESTORE_DELETION_HISTORY_REQUIRED") -> "Cette sauvegarde ne respecte pas les suppressions protégées. Le journal a été conservé."
    t.message=="RESTORE_HEALTH_CONSENT_CONFLICT" -> "Cette sauvegarde contient un ancien accord Santé retiré sur cet appareil. Il n’a pas été rétabli."
    t.message=="RESTORE_EVENT_ID_CONFLICT" -> "Un événement de cette sauvegarde est incompatible avec le journal actuel. Le journal a été conservé."
    else -> "La sauvegarde n’a pas pu être vérifiée ou restaurée. Réessaie avec le fichier d’origine."
}

/** No provider/permission is accessed. IO and prompt-cancellation resource delivery live here.
 * Passwords are borrowed for one call only and are never retained by the service or its reviews. */
internal class UnifiedBackupService(context:Context,private val vm:AppModel,
    private val healthOverride:HealthDataStore?=null) {
    private val context=context.applicationContext
    private val gate=Mutex()
    private val healthOwner=lazy {healthOverride ?: HealthDataFiles.open(context.applicationContext)}
    private fun health()=healthOwner.value
    private fun directory():File=File(context.applicationContext.noBackupFilesDir,"unified-backup-staging").apply {
        check(isDirectory || mkdirs()) {"UNIFIED_BACKUP_SPACE"}
        check(canonicalFile.parentFile==context.applicationContext.noBackupFilesDir.canonicalFile) {"UNIFIED_BACKUP_FILE"}
    }
    private fun temporary()=File.createTempFile("unified-", ".enc",directory())
    private fun remove(file:File?) {if(file!=null)check(!file.exists() || file.delete()) {"UNIFIED_BACKUP_CLEANUP"}}
    private fun fingerprint(file:File,checkActive:()->Unit):String {
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use {input->val buffer=ByteArray(64*1024)
            try {while(true) {checkActive();val n=input.read(buffer);if(n<0)break;require(n>0);digest.update(buffer,0,n)}}finally {buffer.fill(0)}
        }
        return digest.digest().joinToString("") {"%02x".format(it)}
    }
    private fun kind(file:File):UnifiedArchiveKind {
        val prefix=ByteArray(8);val n=file.inputStream().use {input->var done=0;while(done<8) {val read=input.read(prefix,done,8-done);if(read<0)break;require(read>0);done+=read};done}
        val head=prefix.copyOf(n)
        return when {BackupBundle.isBundle(head)->UnifiedArchiveKind.BUNDLE;EncryptedBackup.isEncrypted(head)->UnifiedArchiveKind.JOURNAL
            head.contentEquals("PSHPARTS".toByteArray())->UnifiedArchiveKind.HEALTH;else->UnifiedArchiveKind.PLAIN_JOURNAL}
    }
    suspend fun capture(uri:Uri):UnifiedBackupSource {
        var owned:UnifiedBackupSource?=null
        try {
            val delivered=gate.withLock {withContext(Dispatchers.IO) {
                require(uri.scheme=="content") {"UNIFIED_BACKUP_FILE"}
                val active=currentCoroutineContext();val file=temporary()
                try {
                    requireNotNull(context.contentResolver.openInputStream(uri)) {"UNIFIED_BACKUP_FILE"}.use {input->file.outputStream().use {out->
                        val buffer=ByteArray(64*1024);var total=0L
                        try {while(true) {active.ensureActive();val n=input.read(buffer);if(n<0)break;require(n>0)
                            total+=n;check(total<=BackupBundle.MAX_FILE_BYTES) {"UNIFIED_BACKUP_SIZE"};out.write(buffer,0,n)
                        };require(total>0) {"UNIFIED_BACKUP_FILE"}}finally {buffer.fill(0)}
                    }}
                    UnifiedBackupSource(file,kind(file),fingerprint(file) {active.ensureActive()}).also {owned=it}
                } catch(t:Throwable) {remove(file);throw t}
            }}
            owned=null;return delivered
        } finally {owned?.close()}
    }
    private fun readJournal(file:File,password:CharArray?,checkActive:()->Unit):Backup =
        file.inputStream().use {BackupImportFile.capture(it,directory(),checkActive)}.use {captured->
            vm.validateUnifiedJournal(captured.inspect(password,directory(),checkActive))
        }
    private fun readHealth(file:File,password:CharArray,confirmed:Boolean,checkActive:()->Unit,
        beforeCommit:()->Unit={}):HealthRestoreReport = file.inputStream().use {
        HealthPortableStore.restoreWithCompletion(health(),it,password,confirmed,checkActive,beforeCommit)
    }
    private suspend fun progress(id:String)=vm.repo.hasUnifiedJournalRestored(id) to HealthPortableStore.unifiedRestoreProgress(health(),id).second
    private fun mark(id:String,journal:Boolean,healthDone:Boolean)=HealthPortableStore.markUnifiedRestoreProgress(health(),id,journal,healthDone)
    suspend fun preview(source:UnifiedBackupSource,password:CharArray?):UnifiedBackupReview {
        var owned:UnifiedBackupReview?=null
        try {
            val delivered=gate.withLock {withContext(Dispatchers.IO) {
                check(!source.closed.get()) {"UNIFIED_BACKUP_CLOSED"};val active=currentCoroutineContext()
                val checkActive={active.ensureActive();check(!source.closed.get()) {"UNIFIED_BACKUP_CLOSED"}}
                previewOwned(source,password,checkActive).also {review->
                    owned=review
                    if(review.scope==UnifiedBackupScope.BOTH) {
                        HealthPortableStore.checkUnifiedRestoreProgressCapacity(health(),source.digest)
                        progress(source.digest).let {(j,h)->review.journalDone=j;review.healthDone=h}
                    }
                }
            }}
            owned=null;return delivered
        } finally {owned?.close()}
    }
    suspend fun prepareExport(password:CharArray,scope:UnifiedBackupScope=UnifiedBackupScope.BOTH):UnifiedPreparedExport {
        var owned:UnifiedPreparedExport?=null
        try {
            val delivered=gate.withLock {withContext(Dispatchers.IO) {
                require(EncryptedBackup.passwordValid(password)) {EncryptedBackup.FAILURE}
                val active=currentCoroutineContext();val checkActive={active.ensureActive()}
                val members=linkedMapOf<BackupBundle.Part,File>();var completed:File?=null;var kept:File?=null
                // Passe de clôture du S21+ : la préparation semblait ne jamais revenir. Chaque étape est journalisée en
                // debug (Backup), sans contenu, pour mesurer où le temps passe.
                fun step(m:String) {if(BuildConfig.DEBUG)android.util.Log.i("Backup","prepare: $m")}
                try {
                    if(scope!=UnifiedBackupScope.HEALTH) {
                        step("journal")
                        EditorialInterimMigration.migrate(context,vm.repo)
                        val snapshot=vm.repo.backup();val length=StreamingBackup.serializedSize(snapshot,checkActive)
                        members[BackupBundle.Part.JOURNAL]=EncryptedBackup.encryptToFile(length,password,directory(),
                            {out->StreamingBackup.write(snapshot,out,checkActive)},checkActive)
                    }
                    if(scope!=UnifiedBackupScope.JOURNAL) {
                        step("health archive")
                        val file=temporary();members[BackupBundle.Part.HEALTH]=file;val spool=temporary()
                        try {file.outputStream().use {HealthPortableStore.export(health(),it,spool,password,checkActive)}}finally {remove(spool)}
                    }
                    val file=if(scope==UnifiedBackupScope.BOTH)temporary().also {completed=it
                        it.outputStream().use {out->BackupBundle.write(out,members,password,checkActive)}
                    } else members.values.single().also {completed=it}
                    step("bundle written, fingerprint")
                    val digest=fingerprint(file,checkActive)
                    step("verification")
                    // All authentication and logical validation happen now, in the foreground,
                    // before handing ciphertext (and no secret) to the document-picker owner.
                    val checked=previewOwned(UnifiedBackupSource(file,kind(file),digest),password,checkActive)
                    checked.close();checkActive();step("ready")
                    UnifiedPreparedExport(file,digest,scope).also {owned=it;kept=file}
                } finally {
                    members.values.filter {it!=kept}.forEach {remove(it)}
                    if(completed!=null && completed !in members.values && completed!=kept)remove(completed)
                }
            }}
            owned=null;return delivered
        } finally {owned?.close()}
    }
    suspend fun exportPrepared(prepared:UnifiedPreparedExport,uri:Uri):UnifiedBackupExport = gate.withLock {withContext(Dispatchers.IO) {
        require(uri.scheme=="content") {"UNIFIED_BACKUP_FILE"};check(!prepared.closed.get()) {"UNIFIED_BACKUP_CLOSED"}
        val active=currentCoroutineContext();val checkActive={active.ensureActive();check(!prepared.closed.get()) {"UNIFIED_BACKUP_CLOSED"}}
        check(fingerprint(prepared.file,checkActive)==prepared.digest) {"UNIFIED_BACKUP_INTEGRITY"}
        val expectedLength=prepared.file.length()
        requireNotNull(context.contentResolver.openOutputStream(uri,"wt")) {"UNIFIED_BACKUP_FILE"}.use {out->
            prepared.file.inputStream().use {input->val buffer=ByteArray(64*1024)
                try {while(true) {checkActive();val n=input.read(buffer);if(n<0)break;require(n>0);out.write(buffer,0,n)}}finally {buffer.fill(0)}
            }
        }
        val digest=MessageDigest.getInstance("SHA-256");var length=0L
        requireNotNull(context.contentResolver.openInputStream(uri)) {"UNIFIED_BACKUP_FILE"}.use {input->val buffer=ByteArray(64*1024)
            try {while(true) {checkActive();val n=input.read(buffer);if(n<0)break;require(n>0);length+=n;check(length<=expectedLength) {"UNIFIED_BACKUP_CHANGED"};digest.update(buffer,0,n)}}finally {buffer.fill(0)}
        }
        val reread=digest.digest().joinToString("") {"%02x".format(it)}
        check(length==expectedLength && reread==prepared.digest) {"UNIFIED_BACKUP_CHANGED"}
        UnifiedBackupExport(prepared.scope,null,null)
    }}
    /** Convenience for a foreground caller; the lifecycle UI uses the two steps separately. */
    suspend fun export(uri:Uri,password:CharArray,scope:UnifiedBackupScope=UnifiedBackupScope.BOTH):UnifiedBackupExport =
        prepareExport(password,scope).use {prepared->
            exportPrepared(prepared,uri)
            gate.withLock {withContext(Dispatchers.IO) {
                val active=currentCoroutineContext()
                previewOwned(UnifiedBackupSource(prepared.file,kind(prepared.file),prepared.digest),password) {active.ensureActive()}.use {
                    UnifiedBackupExport(it.scope,it.journalEntries,it.health?.inventory)
                }
            }}
        }
    /** Internal non-suspending counterpart used while the single IO operation owns [gate]. */
    private fun previewOwned(source:UnifiedBackupSource,password:CharArray?,checkActive:()->Unit):UnifiedBackupReview {
        var journal:Backup?=null;var members=emptyMap<BackupBundle.Part,File>()
        try {
            members=when(source.kind) {
                UnifiedArchiveKind.BUNDLE->source.file.inputStream().use {BackupBundle.read(it,requireNotNull(password),directory(),checkActive)}
                UnifiedArchiveKind.HEALTH->mapOf(BackupBundle.Part.HEALTH to source.file)
                else->mapOf(BackupBundle.Part.JOURNAL to source.file)
            }
            journal=members[BackupBundle.Part.JOURNAL]?.let {readJournal(it,password,checkActive)}
            val report=members[BackupBundle.Part.HEALTH]?.let {readHealth(it,requireNotNull(password),false,checkActive)}
            val scope=when {journal!=null && report!=null->UnifiedBackupScope.BOTH;journal!=null->UnifiedBackupScope.JOURNAL;else->UnifiedBackupScope.HEALTH}
            return UnifiedBackupReview(this,source,members,journal,report,scope)
        } catch(t:Throwable) {(journal?.entries as? Closeable)?.close();members.values.filter {it!=source.file}.forEach {remove(it)};throw t}
    }
    suspend fun confirm(review:UnifiedBackupReview,password:CharArray?,onCommitted:()->Unit={}):UnifiedBackupRestoreResult = gate.withLock {withContext(Dispatchers.IO) {
        require(review.owner===this@UnifiedBackupService && !review.closed.get() && !review.source.closed.get()) {"UNIFIED_BACKUP_CLOSED"}
        val active=currentCoroutineContext()
        val checkActive={active.ensureActive();check(!review.closed.get() && !review.source.closed.get()) {"UNIFIED_BACKUP_CLOSED"}}
        var checked:UnifiedBackupReview?=null
        var primary:Throwable?=null
        var committed=false
        var cleanupIncomplete=false
        val result=try {
            // Reauthenticate the entire source, both formats and both payloads before the first
            // store changes. A changed/corrupt second member can never restore the first.
            check(fingerprint(review.source.file,checkActive)==review.source.digest) {"UNIFIED_BACKUP_INTEGRITY"}
            checked=previewOwned(review.source,password,checkActive)
            if(review.scope==UnifiedBackupScope.BOTH) {
                HealthPortableStore.checkUnifiedRestoreProgressCapacity(health(),review.source.digest)
                progress(review.source.digest).let {(j,h)->review.journalDone=review.journalDone||j;review.healthDone=review.healthDone||h}
            }
            var journalCount:Int?=if(checked.journal!=null)0 else null
            if(checked.journal!=null && !review.journalDone) {
                checkActive()
                val receipt=vm.commitUnifiedJournal(requireNotNull(checked.journal),if(review.scope==UnifiedBackupScope.BOTH)review.source.digest else null)
                // Repository's existing commit boundary delivers the receipt even if cancellation
                // follows the commit. Record completion before any further cancellable operation.
                review.journalDone=true;journalCount=receipt.restoredEntryCount
                withContext(NonCancellable+Dispatchers.Main) {vm.noteUnifiedJournalCommitted()}
                if(review.scope==UnifiedBackupScope.BOTH)withContext(NonCancellable) {mark(review.source.digest,true,review.healthDone)}
            }
            checkActive()
            val report=if(checked.health!=null && !review.healthDone) {
                readHealth(checked.members.getValue(BackupBundle.Part.HEALTH),requireNotNull(password),true,checkActive) {
                    if(review.scope==UnifiedBackupScope.BOTH)mark(review.source.digest,review.journalDone,true)
                }.also {review.healthDone=true}
            } else checked.health?.let {it.copy(addedRevisions=0,addedHeads=0,addedCorrections=0)}
            committed=true
            withContext(NonCancellable+Dispatchers.Main) {onCommitted();vm.finishUnifiedRestore()}
            UnifiedBackupRestoreResult(journalCount,report)
        } catch(t:Throwable) {
            val failure=if(t is ThreadDeath || ScreenFailures.fatal(t))t
                else if(review.scope==UnifiedBackupScope.BOTH && (review.journalDone || review.healthDone) && !(review.journalDone && review.healthDone))
                    UnifiedBackupPartialFailure(review.journalDone,review.healthDone,t)
                else t
            primary=failure;throw failure
        } finally {
            try {checked?.close()}catch(cleanup:Throwable) {
                if(primary!=null)primary!!.addSuppressed(cleanup)
                else if(committed)cleanupIncomplete=true else throw cleanup
            }
        }
        if(cleanupIncomplete)withContext(NonCancellable+Dispatchers.Main) {
            vm.message.value="Restauration terminée. Le nettoyage de certains fichiers temporaires reste incomplet."
        }
        result.copy(temporaryCleanupIncomplete=cleanupIncomplete)
    }}
}
