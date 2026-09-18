package com.programmesport

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.*

/** A deadline and cancellation cover both headers and body, including a slow trickle of bytes. */
class MapTileHttp(
    private val callTimeoutMillis: Long = 20_000,
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    companion object {
        const val MAX_BYTES = 1_000_000
    }

    /** Null denotes HTTP 304, valid only when a cached representation was supplied. */
    suspend fun bytes(url: String, modifiedSince: Long = 0): ByteArray? {
        val target = MapNetworkPolicy.url(url, tile = true)
        // Wrap the nullable result so a 304 cannot be mistaken for an elapsed deadline.
        val response =
            withTimeoutOrNull(callTimeoutMillis) {
                val connection = withContext(Dispatchers.IO) { open(target) }
                listOf(read(connection, modifiedSince))
            } ?: throw SocketTimeoutException("Map tile exceeded its total deadline")
        return response.single()
    }

    private suspend fun read(connection: HttpURLConnection, modifiedSince: Long): ByteArray? =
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
                    if (modifiedSince > 0) connection.ifModifiedSince = modifiedSince
                    when (connection.responseCode) {
                        304 -> {
                            if (modifiedSince <= 0) throw IOException("No cached tile")
                            null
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
                        else -> throw IOException("Tile unavailable")
                    }
                }
                runCatching { connection.disconnect() }
                continuation.resumeWith(result)
            }
        }
}
