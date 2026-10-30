package com.programmesport

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.*

/** HTTP cache metadata reaches MapLibre verbatim. No URL is retained in this result. */
data class MapTileResponse(val status:Int,val body:ByteArray,val etag:String="",val lastModified:String="",
    val cacheControl:String="",val expires:String="",val retryAfter:String="",val rateLimitReset:String="",
    val httpStatus:Int=status,val downloadedBytes:Int=body.size,val ageSeconds:Long?=null) {
    override fun toString()="MapTileResponse(status=$status, bytes=${body.size})"
}

/** A deadline and cancellation cover both headers and body, including a slow trickle of bytes. */
class MapTileHttp(
    private val callTimeoutMillis: Long = 20_000,
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    companion object {
        const val MAX_BYTES = 1_000_000

        /**
         * PNG constant que tile.openstreetmap.org renvoie en HTTP 200 quand l'identifiant
         * est absent ou générique (okhttp). Ce n'est pas une carte : c'est l'avis « Access blocked ».
         * Empreinte mesurée le 25 octobre 2026, identique aux zooms 12 et 14.
         */
        private const val OSM_POLICY_BLOCK_SHA256 =
            "b02c44252dac5a5e820ecef1e9bf9200e9407c042df668a466a1aa81a9ecca7a"

        fun osmPolicyBlock(bytes: ByteArray): Boolean {
            if (bytes.size != 6987) return false
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val hex = digest.joinToString("") { "%02x".format(it) }
            return hex == OSM_POLICY_BLOCK_SHA256
        }
    }

    /** Compatibility for the Canvas cache: null requires an existing cached representation. */
    suspend fun bytes(url:String,modifiedSince:Long=0):ByteArray? {
        val result=response(url,modifiedSince=modifiedSince)
        return when(result.status) {200->result.body;304->null;else->throw IOException("Tile unavailable (${result.status})")}
    }

    /** Keep validators and server retry/cache policy instead of inventing seven days of freshness. */
    suspend fun response(url:String,etag:String="",modified:String="",modifiedSince:Long=0):MapTileResponse {
        val target=MapNetworkPolicy.url(url,tile=true)
        return withTimeoutOrNull(callTimeoutMillis) {
            val connection=withContext(Dispatchers.IO) {open(target)}
            read(connection,etag,modified,modifiedSince)
        } ?: throw SocketTimeoutException("Map tile exceeded its total deadline")
    }

    private suspend fun read(connection:HttpURLConnection,etag:String,modified:String,modifiedSince:Long):MapTileResponse =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                    runCatching { connection.disconnect() }
                }
            }
            Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                fun checkActive() {
                    if (!continuation.isActive) throw CancellationException()
                }
                val result = runCatching {
                    checkActive()
                    connection.connectTimeout = 8000
                    connection.readTimeout = 8000
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("User-Agent", MapHttp.USER_AGENT)
                    require(listOf(etag,modified).all {it.length<=1024 && '\r' !in it && '\n' !in it})
                    if(etag.isNotEmpty())connection.setRequestProperty("If-None-Match",etag)
                    if(modified.isNotEmpty())connection.setRequestProperty("If-Modified-Since",modified)
                    else if(modifiedSince>0)connection.ifModifiedSince=modifiedSince
                    val code=connection.responseCode
                    val body=when (code) {
                        304 -> {
                            if(modifiedSince<=0 && etag.isEmpty() && modified.isEmpty())throw IOException("No cached tile")
                            ByteArray(0)
                        }
                        200 -> {
                            if (connection.contentLengthLong > MAX_BYTES)
                                throw IOException("Tile too large")
                            connection.inputStream.use { stream ->
                                val output = ByteArrayOutputStream()
                                val buffer = ByteArray(8192)
                                while (true) {
                                    checkActive()
                                    val n = stream.read(buffer)
                                    if (n < 0) break
                                    if (output.size() + n > MAX_BYTES)
                                        throw IOException("Tile too large")
                                    output.write(buffer, 0, n)
                                }
                                checkActive()
                                output.toByteArray()
                            }
                        }
                        in 300..599 -> ByteArray(0) // Do not read an untrusted error body or start a retry loop.
                        else -> throw IOException("Tile unavailable ($code)")
                    }
                    val delivered = if (code == 200 && osmPolicyBlock(body)) 403 to ByteArray(0) else code to body
                    fun header(name:String)=connection.getHeaderField(name).orEmpty().take(1024)
                        .replace("\r", "").replace("\n", "")
                    val serverDate = connection.getHeaderFieldDate("Date", -1L)
                    val apparentAge = if (serverDate >= 0) ((System.currentTimeMillis() - serverDate).coerceAtLeast(0) / 1000L) else 0L
                    val age = header("Age").takeIf {it.isNotBlank()}?.toLongOrNull()?.coerceAtLeast(0) ?: 0L
                    MapTileResponse(delivered.first,delivered.second,header("ETag"),header("Last-Modified"),header("Cache-Control"),
                        header("Expires"),header("Retry-After"),header("X-Rate-Limit-Reset"), code, body.size,
                        maxOf(apparentAge, age))
                }
                runCatching { connection.disconnect() }
                continuation.resumeWith(result)
            }
        }
}
