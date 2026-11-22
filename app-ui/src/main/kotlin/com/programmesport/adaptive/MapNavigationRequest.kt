package com.programmesport.adaptive

import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import org.maplibre.android.http.HttpResponder

/** Reuses the visible owner's exact admission, persistent cache, SDK transport and cancellation. */
internal suspend fun mapNavigationRequest(url:String,cache:MapLibreRasterContentCache):Int = suspendCancellableCoroutine {pending->
    val lock=Any()
    val request=GuardedTileRequest(visibleLoad=false).usingContentCache(cache)
    pending.invokeOnCancellation {synchronized(lock) {request.cancelRequest()}}
    synchronized(lock) {
        if(pending.isActive)request.executeRequest(object:HttpResponder {
            override fun onResponse(code:Int,e:String,m:String,c:String,x:String,retry:String,rate:String,body:ByteArray) {
                if(pending.isActive) {
                    if(code==200)pending.resume(body.size)
                    else pending.resumeWithException(IOException("Anticipation cartographique indisponible"))
                }
            }
            override fun handleFailure(type:Int,message:String) {
                if(pending.isActive)pending.resumeWithException(IOException("Anticipation cartographique indisponible"))
            }
        },0,url,"","","",false)
    }
}
