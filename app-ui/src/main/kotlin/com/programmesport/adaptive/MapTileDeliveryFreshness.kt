package com.programmesport.adaptive

import com.programmesport.MapTileResponse

/** Conservative residual age between transport/local read and storage/SDK publication.
 * Header freshness is never restarted by a slow cache write, monitor or JNI callback queue. */
internal object MapTileDeliveryFreshness {
    fun afterWait(response:MapTileResponse,elapsedNanos:Long):MapTileResponse {
        val original=response.ageSeconds ?: 0L
        if(elapsedNanos<0 || original<0)return response.copy(cacheControl="no-store",expires="",ageSeconds=null)
        val elapsedSeconds=elapsedNanos/1_000_000_000L + if(elapsedNanos%1_000_000_000L==0L)0L else 1L
        if(original>Long.MAX_VALUE-elapsedSeconds)return response.copy(cacheControl="no-store",expires="",ageSeconds=null)
        if(elapsedSeconds==0L)return response
        return response.copy(ageSeconds=original+elapsedSeconds)
    }
}
