package com.programmesport.adaptive

import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer

/** HttpRequestImpl exposes no Request.tag input. Its opaque token is resolved to an in-memory
 * tag before policy admission and never reaches a socket, persistent cache or application log. */
internal class MapSdkTransferScope private constructor(val url:String,val maximumBytes:Int,private val id:String):AutoCloseable {
    val encodedBytes=AtomicLong()
    val sdkUrl get()="$url?$PARAMETER=$id"
    override fun close() {active.remove(id,this)}
    companion object {
        private const val PARAMETER="__ps_sdk_transfer"
        private val active=ConcurrentHashMap<String,MapSdkTransferScope>()
        @Synchronized fun open(url:String,maximumBytes:Int):MapSdkTransferScope {
            val maximum=MapResourcePayload.limit(url) ?: throw IOException("Ressource non autorisée")
            require('?' !in url && maximumBytes in 1..maximum)
            val record=MapSdkTransferScope(url,maximumBytes,UUID.randomUUID().toString().replace("-",""))
            check(active.size<16) {"Trop de téléchargements"}
            active[record.id]=record;return record
        }
        fun admitted(request:Request):Request {
            if(request.url.queryParameterNames.none {it==PARAMETER})return request
            val query=request.url.encodedQuery.orEmpty()
            val id=query.removePrefix("$PARAMETER=")
            if(query!="$PARAMETER=$id" || !id.matches(Regex("[0-9a-f]{32}")))throw IOException("Ressource non autorisée")
            val scope=active[id] ?: throw IOException("Téléchargement terminé")
            val clean=request.url.newBuilder().query(null).build()
            if(clean.toString()!=scope.url)throw IOException("Ressource non autorisée")
            return request.newBuilder().url(clean).tag(MapSdkTransferScope::class.java,scope).build()
        }
        internal fun activeCount()=active.size
    }
}

/** Network interceptors run before OkHttp's transparent gzip decoder. Counts encoded HTTP body
 * bytes consumed, never TLS/radio bytes. Application policy separately bounds the decoded body. */
internal class MapSdkEncodedBodyGuard:Interceptor {
    override fun intercept(chain:Interceptor.Chain):Response {
        val request=chain.request()
        val scope=request.tag(MapSdkTransferScope::class.java)
        val limit=scope?.maximumBytes ?: MapResourcePayload.limit(request.url.toString())
            ?: throw IOException("Ressource non autorisée")
        val response=chain.proceed(request)
        if(response.code!=200)return response // Application policy closes error/redirect bodies without reading.
        val body=response.body ?: return response
        if(body.contentLength()>limit) {response.close();throw IOException("Ressource trop volumineuse")}
        val source=object:ForwardingSource(body.source()) {
            private var received=0L
            override fun read(sink:Buffer,byteCount:Long):Long {
                if(byteCount==0L)return 0
                if(received==limit.toLong()) {
                    if(body.contentLength()==received)return -1
                    throw IOException("Limite atteinte avant fin démontrée")
                }
                val count=super.read(sink,minOf(byteCount,limit.toLong()-received))
                if(count>0) {
                    received+=count;scope?.encodedBytes?.addAndGet(count)
                    if(received>limit)throw IOException("Ressource trop volumineuse")
                }
                return count
            }
        }.buffer()
        return response.newBuilder().body(object:ResponseBody() {
            override fun contentType()=body.contentType()
            override fun contentLength()=body.contentLength()
            override fun source():BufferedSource=source
        }).build()
    }
}
