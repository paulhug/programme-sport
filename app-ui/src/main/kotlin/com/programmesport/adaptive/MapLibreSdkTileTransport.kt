package com.programmesport.adaptive

import com.programmesport.MapHttp
import com.programmesport.MapTileHttp
import com.programmesport.MapTileResponse
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import org.maplibre.android.http.HttpRequest
import org.maplibre.android.http.HttpResponder
import org.maplibre.android.module.http.HttpRequestImpl
import org.maplibre.android.module.http.HttpRequestUtil

/** The official SDK owns calls, HTTP/2 multiplexing, scheduling and cancellation.
 * The adapter keeps the existing per-view admission and cache contract outside the SDK.
 * No application semaphore or second HTTP implementation schedules raster requests. */
internal class MapLibreSdkTileTransport(private val createRequest: () -> HttpRequest = { HttpRequestImpl() }) {
    suspend fun response(url: String, etag: String, modified: String): MapTileResponse = responseScoped(url,etag,modified,null)

    suspend fun budgetedResponse(url:String,maximumBytes:Int):MapTileResponse {
        val scope=MapSdkTransferScope.open(url,maximumBytes)
        return try {responseScoped(url,"","",scope)} finally {scope.close()}
    }

    private suspend fun responseScoped(url:String,etag:String,modified:String,scope:MapSdkTransferScope?):MapTileResponse {
        require(nativeTileRequestAllowed(url)) { "Ressource cartographique non autorisée" }
        require(listOf(etag, modified).all { it.length <= 1024 && '\r' !in it && '\n' !in it })
        return suspendCancellableCoroutine { continuation ->
            val request = createRequest()
            val completed = AtomicBoolean()
            val lifetime = Any()
            continuation.invokeOnCancellation {
                synchronized(lifetime) {
                    completed.set(true)
                    request.cancelRequest()
                }
            }
            val responder = object : HttpResponder {
                override fun onResponse(code: Int, etag: String?, modified: String?, policy: String?, expires: String?,
                    retryAfter: String?, rateLimit: String?, body: ByteArray?) {
                    if (!completed.compareAndSet(false, true)) return
                    val result = try {
                        val raw = body ?: ByteArray(0)
                        val bytes = if(code == 200) MapResourcePayload.decoded(url,raw) else ByteArray(0)
                        if(scope!=null && bytes.size>scope.maximumBytes)throw IOException("Ressource trop volumineuse")
                        val delivered = if (code == 200 && com.programmesport.map.VectorBasemapSource.resource(url) == null && MapTileHttp.osmPolicyBlock(bytes)) 403 else code
                        Result.success(MapTileResponse(delivered, if (delivered == 200) bytes else ByteArray(0), clean(etag), clean(modified),
                            clean(policy), clean(expires), clean(retryAfter), clean(rateLimit), httpStatus = code,
                            downloadedBytes = scope?.encodedBytes?.get()?.toInt() ?: raw.size))
                    } catch (_: Exception) { Result.failure(IOException("Fond cartographique indisponible")) }
                    continuation.resumeWith(result)
                }
                override fun handleFailure(type: Int, message: String?) {
                    if (completed.compareAndSet(false, true))
                        continuation.resumeWith(Result.failure(IOException("Fond cartographique indisponible")))
                }
            }
            synchronized(lifetime) {
                // Cancellation before execute must not be followed by a newly-created SDK call.
                if (continuation.isActive) {
                    try {
                        NativeMapNetworkRequests.started()
                        request.executeRequest(responder, 0L, scope?.sdkUrl ?: url, "", etag, modified, false)
                    }
                    catch (_: Exception) {
                        request.cancelRequest()
                        if (completed.compareAndSet(false, true))
                            continuation.resumeWith(Result.failure(IOException("Fond cartographique indisponible")))
                    }
                }
            }
        }
    }

    companion object {
        private val client by lazy {
            OkHttpClient.Builder()
                .followRedirects(false).followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .connectTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS)
                .callTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(MapLibreTilePolicyInterceptor())
                .addNetworkInterceptor(MapSdkEncodedBodyGuard())
                .build()
        }
        /** Called after MapLibre.getInstance and before the first MapView. No URL logs. */
        fun install() {
            HttpRequestUtil.setLogEnabled(false)
            HttpRequestUtil.setPrintRequestUrlOnFailure(false)
            HttpRequestUtil.setOkHttpClient(client)
        }
        private fun clean(value: String?) = value.orEmpty().take(1024).replace("\r", "").replace("\n", "")
    }
}

/** Guards run inside the SDK's OkHttp path, before any socket and before body allocation. */
internal class MapLibreTilePolicyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = MapSdkTransferScope.admitted(chain.request())
        val maxBytes = request.tag(MapSdkTransferScope::class.java)?.maximumBytes ?: MapResourcePayload.limit(request.url.toString())
        if (maxBytes == null || request.header("Range") != null)
            throw IOException("Ressource cartographique non autorisée")
        val response = chain.proceed(request.newBuilder().header("User-Agent", MapHttp.USER_AGENT).build())
        if (response.code != 200) {
            // Do not buffer redirects or arbitrary error bodies. The SDK still receives the status/retry policy.
            response.body?.close()
            return response.newBuilder().body(ByteArray(0).toResponseBody(null)).build()
        }
        val body = response.body ?: run { response.close(); throw IOException("Tuile absente") }
        if (body.contentLength() > maxBytes) {
            response.close()
            throw IOException("Tuile trop volumineuse")
        }
        val age = response.header("Age")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val serverDate = response.headers.getDate("Date")?.time
        val apparentAge = serverDate?.let { ((System.currentTimeMillis() - it).coerceAtLeast(0L) / 1000L) } ?: 0L
        // HttpResponder has no Age parameter. Reduce the delivered lifetime once, never refresh server age.
        val policy = MapTileResponse(200, ByteArray(0), cacheControl = response.header("Cache-Control").orEmpty(),
            ageSeconds = maxOf(age, apparentAge)).cacheControlForDelivery()
        return response.newBuilder().header("Cache-Control", policy).body(object : ResponseBody() {
            private val limited: BufferedSource by lazy {
                object : ForwardingSource(body.source()) {
                    private var received = 0L
                    override fun read(sink: Buffer, byteCount: Long): Long {
                        val count = super.read(sink, minOf(byteCount, maxBytes - received + 1L))
                        if (count > 0) received += count
                        if (received > maxBytes) throw IOException("Tuile trop volumineuse")
                        return count
                    }
                }.buffer()
            }
            override fun contentType() = body.contentType()
            override fun contentLength() = body.contentLength()
            override fun source() = limited
        }).build()
    }
}
