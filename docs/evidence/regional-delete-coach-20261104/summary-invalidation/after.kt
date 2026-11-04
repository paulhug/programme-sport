package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.programmesport.OfflineMapLimits
import com.programmesport.ScreenFailures
import com.programmesport.regional.RegionalMapStore
import com.programmesport.regional.RegionalVectorDownloadPlan
import com.programmesport.regional.RegionalVectorDownloader
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Same capacity envelope as the existing IGN packages; includes uncommitted files. */
internal object RegionalMapFiles {
    val budgetGate=Any()
    fun root(context:Context)=File(context.noBackupFilesDir,"regional-maps")
    fun ignRoot(context:Context)=File(context.noBackupFilesDir,"outdoor-offline-v1")
    fun bytes(root:File):Long = RegionalMapStore.storageBytes(root)
    fun count(root:File)=root.listFiles().orEmpty().count {it.isDirectory}
    fun renderCopy(context:Context,opened:RegionalMapStore.Open):RegionalMapStore.Open {
        val directory=requireNotNull(opened.file.parentFile)
        val target=File(directory,".render-${opened.card.sha256}.pmtiles")
        synchronized(budgetGate) {
            require(!Files.isSymbolicLink(target.toPath()))
            // Android SELinux refuses hard links even within app data. Rename the sole
            // verified payload; the store resolves its digest through the existing manifest.
            if(opened.file!=target) {
                require(RegionalMapStore.sha256(opened.file)==opened.card.sha256) {"L’archive a changé pendant son ouverture. Réessayez."}
                try {
                    Files.move(opened.file.toPath(),target.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE)
                } catch(_:java.nio.file.AtomicMoveNotSupportedException) {
                    check(opened.file.renameTo(target)) {"La région n’a pas pu être ouverte ; son archive est conservée."}
                }
            }
            require(RegionalMapStore.sha256(target)==opened.card.sha256) {"L’archive a changé pendant son ouverture. Réessayez."}
            directory.listFiles().orEmpty().filter {it.name.startsWith(".render-") && it!=target}.forEach {it.delete()}
            File(context.cacheDir,"regional-render").deleteRecursively()
        }
        return RegionalMapStore.Open(opened.card,target,com.programmesport.regional.PmTiles.Archive(target))
    }
    fun open(context:Context)=RegionalMapStore(root(context),OfflineMapLimits.PACKAGE_BYTES,OfflineMapLimits.TOTAL_BYTES,
        externalBytes={bytes(ignRoot(context))},externalPackages={count(ignRoot(context))},lock=budgetGate)
}

/** Only exact application-authored refusals may reach the document import presentation. */
private object RegionalMapPublicFailure {
    private const val fallback="Archive refusée ; l'ancienne archive reste disponible."
    private val approvedBusinessMessages=setOf(
        "Archive illisible : elle n'est pas publiée.",
        "Archive régionale trop volumineuse (" + OfflineMapLimits.PACKAGE_BYTES + " octets maximum). Le plafond IGN reste inchangé.",
        "Identifiant d'archive illisible",
        "Stockage cartographique plein. L’ancienne archive est conservée ; retirez une zone avant de réessayer.",
        "Vingt zones cartographiques maximum ; retirez une ancienne zone.",
        "Publication interrompue : la dernière archive validée reste consultable.",
        "Déplacement interrompu",
        "Dossier régional illisible",
        "Index racine régional supérieur à 16 Kio.",
        "Index régional trop volumineux.",
        "Répertoire régional hors de la section feuilles.",
        "Index régional à plus d’un niveau de feuilles refusé.",
        "Répertoires régionaux chevauchants.",
        "Tuile régionale hors de la section de données.",
        "Emprise ou zooms régionaux invalides.",
        "Compression régionale non prise en charge.",
        "Compression interne régionale non prise en charge.",
        "Index racine régional hors des premiers 16 Kio.",
        "Sections régionales hors archive ou chevauchantes.",
        "Identifiants régionaux chevauchants.",
        "Octets inattendus après l’index régional.",
        "Entier régional hors limite.",
        "Décompression au-delà de la limite",
        "Archive sans identifiant de région",
        "Archive sans licence",
        "Archive sans attribution",
        "Archive sans date de donnée",
        "Archive trop volumineuse : 64 Mio maximum.",
    )

    fun message(failure:Throwable):String = when(failure) {
        is SecurityException -> "Accès au document refusé. Choisissez-le à nouveau."
        is java.io.IOException -> "Lecture interrompue ; l'ancienne archive reste disponible."
        is IllegalArgumentException, is IllegalStateException ->
            failure.message?.takeIf {it.length<=220 && it in approvedBusinessMessages} ?: fallback
        else -> fallback
    }
}

internal data class RegionalMapState(val enabled:Boolean=false,val selected:String?=null,
    val regions:List<RegionalMapStore.Summary> = emptyList(),val opened:RegionalMapStore.Open?=null,
    val busy:Boolean=false,val publishing:Boolean=false,val message:String?=null,val error:String?=null,val revision:Int=0,
    val plan:RegionalVectorDownloadPlan?=null,val completedTiles:Int=0)

/** AppModel owns document I/O across Activity recreation. Only completed publication is ready. */
internal class RegionalMapController(context:Context,private val scope:CoroutineScope,
    private val store:RegionalMapStore=RegionalMapFiles.open(context.applicationContext)) {
    private val context=context.applicationContext
    private val prefs=this.context.getSharedPreferences("regional-map-selection",Context.MODE_PRIVATE)
    private val mutable=MutableStateFlow(RegionalMapState(enabled=prefs.getBoolean("enabled",false),selected=prefs.getString("selected",null)))
    val state=mutable.asStateFlow()
    private var task:Job?=null
    init {refresh()}
    private fun preference(enabled:Boolean,slug:String?) {
        prefs.edit().putBoolean("enabled",enabled).putString("selected",slug).apply()
    }
    fun disable() {preference(false,mutable.value.selected);mutable.value=mutable.value.copy(enabled=false)}
    fun enable() {preference(true,mutable.value.selected);mutable.value=mutable.value.copy(enabled=true)}
    fun select(slug:String) {
        if(mutable.value.busy)return
        preference(true,slug);mutable.value=mutable.value.copy(enabled=true,selected=slug,opened=null)
        task?.cancel();task=scope.launch {load()}
    }
    fun refresh() {
        if(task?.isActive==true)return
        task=scope.launch {load()}
    }
    private suspend fun load() {
        val selected=mutable.value.selected
        try {
            val (rows,opened)=withContext(Dispatchers.IO) {store.summaries() to selected?.let(store::open)?.let {RegionalMapFiles.renderCopy(context,it)}}
            if(mutable.value.selected==selected)mutable.value=mutable.value.copy(regions=rows,opened=opened,revision=mutable.value.revision+1)
        } catch(c:CancellationException) {throw c}
          catch(t:Throwable) {if(ScreenFailures.fatal(t))throw t;mutable.value=mutable.value.copy(error="Les archives n’ont pas pu être vérifiées. Réessayez ; aucune région n’est déclarée prête.",message=null,opened=null)}
    }
    fun cancel() {if(!mutable.value.publishing)task?.cancel()}
    suspend fun stopAndJoin() {
        task?.cancelAndJoin()
        mutable.value=mutable.value.copy(plan=null,completedTiles=0)
    }
    fun importDocument(uri:Uri) {
        if(mutable.value.busy)return
        task?.cancel()
        mutable.value=mutable.value.copy(busy=true,error=null,message="Lecture de l’archive…")
        task=scope.launch {
            var temp:File?=null
            try {
                withContext(Dispatchers.IO) {
                    val owner=currentCoroutineContext()
                    temp=File.createTempFile("regional-import-",".pmtiles",context.cacheDir)
                    requireNotNull(context.contentResolver.openInputStream(uri)).use {input->
                        temp!!.outputStream().use {output->
                            val buffer=ByteArray(64*1024)
                            try {var total=0L
                                while(true) {
                                    owner.ensureActive();val n=input.read(buffer);if(n<0)break
                                    total+=n;require(total<=OfflineMapLimits.PACKAGE_BYTES) {"Archive trop volumineuse : 64 Mio maximum."}
                                    output.write(buffer,0,n)
                                }
                            } finally {buffer.fill(0)}
                        }
                    }
                }
                ensureActive()
                mutable.value=mutable.value.copy(publishing=true,message="Vérification et installation de la région…")
                // The atomic store owns publication/recovery. Do not cancel between its renames.
                val opened=withContext(NonCancellable+Dispatchers.IO) {store.importFile(requireNotNull(temp))}
                preference(true,opened.card.slug)
                mutable.value=mutable.value.copy(enabled=true,selected=opened.card.slug,opened=opened,
                    message="Ouverture de la région vérifiée…")
                withContext(NonCancellable) {load()}
                if(mutable.value.error==null && mutable.value.opened?.card?.sha256==opened.card.sha256)
                    mutable.value=mutable.value.copy(message="${opened.card.titleFr} prête et conservée sur cet appareil.")
            } catch(c:CancellationException) {
                mutable.value=mutable.value.copy(message="Lecture annulée ; les archives précédentes sont conservées.");throw c
            } catch(t:Throwable) {
                if(ScreenFailures.fatal(t))throw t
                val message=RegionalMapPublicFailure.message(t)
                mutable.value=mutable.value.copy(error=message,message=null)
            } finally {
                withContext(NonCancellable+Dispatchers.IO) {temp?.delete()}
                mutable.value=mutable.value.copy(busy=false,publishing=false)
            }
        }
    }
    fun prepareDownload(west:Double,south:Double,east:Double,north:Double) {
        if(mutable.value.busy)return
        try {
            val plan=RegionalVectorDownloadPlan.create(west,south,east,north)
            mutable.value=mutable.value.copy(plan=plan,completedTiles=0,error=null,message=null)
        } catch(_:IllegalArgumentException) {
            mutable.value=mutable.value.copy(plan=null,completedTiles=0,message=null,
                error="Cette zone est trop grande ou ses limites sont illisibles. Choisis une zone plus petite.")
        }
    }

    fun downloadRegion(reviewedPlan:RegionalVectorDownloadPlan,titleFr:String,
        fetch:suspend (RegionalVectorDownloadPlan.Tile,Int)->RegionalVectorDownloader.FetchedTile) {
        if(mutable.value.busy)return
        val plan=mutable.value.plan ?: return
        if(plan !== reviewedPlan) {
            mutable.value=mutable.value.copy(error="La zone a changé. Relis la proposition avant de télécharger.")
            return
        }
        if(titleFr.isBlank() || titleFr.length>120) {
            mutable.value=mutable.value.copy(error="Donne un nom à cette zone (120 caractères maximum).")
            return
        }
        task?.cancel()
        mutable.value=mutable.value.copy(busy=true,publishing=false,completedTiles=0,error=null,
            message="Téléchargement de la zone…")
        task=scope.launch {
            var installed:RegionalMapStore.Open?=null
            var presented=false
            suspend fun present(opened:RegionalMapStore.Open) {
                preference(true,opened.card.slug)
                mutable.value=mutable.value.copy(enabled=true,selected=opened.card.slug,opened=opened,plan=null)
                load()
                if(mutable.value.error==null && mutable.value.opened?.card?.sha256==opened.card.sha256)
                    mutable.value=mutable.value.copy(message="${opened.card.titleFr} prête et conservée sur cet appareil.")
                presented=true
            }
            try {
                val owner=currentCoroutineContext()
                val slug="ofm-"+java.util.UUID.randomUUID().toString()
                withContext(Dispatchers.IO) {
                    RegionalVectorDownloader(store,File(context.cacheDir,"regional-download-staging")).download(
                        plan,slug,titleFr,java.time.Instant.now(),true,{owner.ensureActive()},
                        fetch={ tile,maximum ->
                            val result=fetch(tile,maximum)
                            owner.ensureActive()
                            mutable.value=mutable.value.copy(completedTiles=mutable.value.completedTiles+1)
                            result
                        },
                        onPublishing={mutable.value=mutable.value.copy(publishing=true,message="Vérification et installation de la région…")}
                    ).also {installed=it}
                }
                withContext(NonCancellable) {present(requireNotNull(installed))}
            } catch(c:CancellationException) {
                // Once the atomic publication has returned, cancellation cannot turn
                // a complete READY archive into a claimed cancelled partial download.
                val ready=installed
                if(ready!=null && !presented)withContext(NonCancellable) {present(ready)}
                else if(ready==null)mutable.value=mutable.value.copy(message="Téléchargement annulé ; les archives précédentes sont conservées.")
                throw c
            } catch(t:Throwable) {
                if(ScreenFailures.fatal(t))throw t
                mutable.value=mutable.value.copy(error="Le téléchargement n’a pas abouti. Aucune carte partielle n’est publiée ; les archives précédentes sont conservées.",message=null)
            } finally {
                mutable.value=mutable.value.copy(busy=false,publishing=false)
            }
        }
    }

    fun delete(slug:String) {
        if(mutable.value.busy)return
        task?.cancel()
        // Deletion owns the same slot as import/download before its first dispatch.
        // Once file removal begins, cancellation must not leave a selected READY
        // archive pointing at deleted bytes.
        mutable.value=mutable.value.copy(busy=true,publishing=true,error=null,message=null)
        task=scope.launch(start=CoroutineStart.UNDISPATCHED) {
            try {
                ensureActive()
                withContext(NonCancellable) {
                    withContext(Dispatchers.IO) {
                        synchronized(RegionalMapFiles.budgetGate) {
                            store.delete(slug)
                            File(context.cacheDir,"regional-render").listFiles().orEmpty()
                                .filter {it.name.startsWith("$slug-")}.forEach {it.delete()}
                        }
                    }
                    if(mutable.value.selected==slug) {
                        preference(false,null);mutable.value=mutable.value.copy(enabled=false,selected=null,opened=null)
                    }
                    load()
                }
            } catch(c:CancellationException) {throw c}
              catch(t:Throwable) {
                if(ScreenFailures.fatal(t))throw t
                // A failed filesystem deletion may already have removed one member
                // of the archive pair. Reopen the actual files before claiming READY.
                withContext(NonCancellable) {
                    mutable.value=mutable.value.copy(regions=emptyList(),opened=null,error="La région n’a pas pu être retirée.",message=null)
                    load()
                    if(mutable.value.selected==slug && mutable.value.opened==null) {
                        preference(false,null)
                        mutable.value=mutable.value.copy(enabled=false,selected=null)
                    }
                    mutable.value=mutable.value.copy(error="La région n’a pas pu être retirée.",message=null)
                }
              }
              finally {mutable.value=mutable.value.copy(busy=false,publishing=false)}
        }
    }
}
