package com.programmesport.adaptive

import com.programmesport.experience.outdoor.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** IO belongs to this ViewModel. No camera data is copied to preferences, bundles or logs. */
internal class OutdoorCameraOwner(private val store:()->OutdoorUniverseStore,private val scope:CoroutineScope) {
    private val _problem=MutableStateFlow<String?>(null)
    val problem:StateFlow<String?> = _problem
    suspend fun open(context:String):OutdoorCameraAccess=withContext(Dispatchers.IO) {store().openCamera(context)}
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
