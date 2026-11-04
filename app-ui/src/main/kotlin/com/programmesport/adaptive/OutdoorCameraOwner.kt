package com.programmesport.adaptive

import com.programmesport.experience.outdoor.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** IO belongs to this ViewModel. No camera data is copied to preferences, bundles or logs. */
internal class OutdoorCameraOwner(private val store:()->OutdoorUniverseStore,private val scope:CoroutineScope) {
    private val _problem=MutableStateFlow<String?>(null)
    val problem:StateFlow<String?> = _problem
    private val prepared=HashMap<String,Deferred<OutdoorCameraAccess>>()
    private val attempted=HashSet<String>()
    private val readGate=Mutex()

    /** Once per owner, after unlock. Only IO is anticipated, never a MapView or network request. */
    fun prepare(context:String) {
        val pending=synchronized(prepared) {
            if(!scope.isActive || !attempted.add(context)) return
            scope.async(Dispatchers.IO,start=CoroutineStart.LAZY) {store().prepareCamera(context)}
                .also {prepared[context]=it}
        }
        pending.start()
    }

    suspend fun open(context:String):OutdoorCameraAccess=readGate.withLock {
        scope.coroutineContext.ensureActive()
        val pending=synchronized(prepared) {attempted.add(context);prepared[context]}
        val access=try {
            pending?.await()
        } catch(cancelled:CancellationException) {
            throw cancelled // A cancelled UI waiter does not cancel the owner or consume its pending read.
        } catch(failure:Throwable) {
            synchronized(prepared) {if(prepared[context]===pending)prepared.remove(context)}
            throw failure // Surface the failure; retry remains explicit in RoutePlanner.
        }
        withContext(Dispatchers.IO) {
            scope.coroutineContext.ensureActive()
            val current=if(access!=null && store().isCurrentCamera(access))access else store().openCamera(context)
            synchronized(prepared) {if(prepared[context]===pending)prepared.remove(context)}
            current
        }
    }
    fun save(access:OutdoorCameraAccess,snapshot:OutdoorCameraSnapshot) {
        val sequence=access.reserveWrite() // reserve before dispatch; IO completion order cannot rewind the last pose
        scope.launch(Dispatchers.IO) {
            try {if(store().saveCamera(access,snapshot,sequence))_problem.value=null}
            catch(cancelled:CancellationException) {throw cancelled}
            catch(failure:Throwable) {
                if(com.programmesport.ScreenFailures.fatal(failure))throw failure
                _problem.value="La dernière vue Outdoor n’a pas pu être conservée. Tes traces sont intactes."
            }
        }
    }
}
