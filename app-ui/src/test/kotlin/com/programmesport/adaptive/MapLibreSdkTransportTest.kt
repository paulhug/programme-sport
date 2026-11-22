package com.programmesport.adaptive

import com.programmesport.MapHttp
import com.programmesport.MapTileHttp
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpRequest
import org.maplibre.android.http.HttpResponder

/** SDK request/responder contract and real OkHttp interceptor, synthetic terminal bodies; no sockets or JNI. */
class MapLibreSdkTransportTest {
    private val url = MapLayer.OSM.url(8505, 5831, 14)
    private class NativeRequest(val execute: (HttpResponder, String, String, String) -> Unit) : HttpRequest {
        var cancelled = 0
        override fun executeRequest(responder: HttpResponder, nativePtr: Long, resourceUrl: String,
            range: String, etag: String, modified: String, offline: Boolean) {
            assertEquals(0L, nativePtr); assertEquals("", range); assertFalse(offline)
            execute(responder, resourceUrl, etag, modified)
        }
        override fun cancelRequest() { cancelled++ }
    }

    @Test fun nativeRequestReceivesCanonicalUrlAndValidatorsAndCompletesOnlyOnce() = runBlocking {
        val request = NativeRequest { responder, actual, etag, modified ->
            assertEquals(url, actual); assertEquals("before", etag); assertEquals("yesterday", modified)
            responder.onResponse(304, null, null, "max-age=60", null, "120", null, ByteArray(0))
            responder.handleFailure(1, "SYNTHETIC late failure")
        }
        val response = MapLibreSdkTileTransport(nowNanos = { 0L }) { request }.response(url, "before", "yesterday")
        assertEquals(304, response.status); assertEquals("", response.etag)
        assertEquals("max-age=60", response.cacheControl); assertEquals("120", response.retryAfter)
        assertEquals(0, request.cancelled)
    }

    @Test fun cancellationReachesNativeCallAndLateCompletionCannotReviveIt() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        var callback: HttpResponder? = null
        val request = NativeRequest { responder, _, _, _ -> callback = responder; entered.complete(Unit) }
        var delivered = false
        val job = launch { MapLibreSdkTileTransport { request }.response(url, "", ""); delivered = true }
        entered.await()
        job.cancelAndJoin()
        callback!!.onResponse(200, null, null, null, null, null, null, byteArrayOf(1))
        assertEquals(1, request.cancelled); assertFalse(delivered)
    }

    @Test fun admissionRejectsUnknownResourcesBeforeCreatingNativeCallsAndErrorsStayPrivate() = runBlocking {
        val created = AtomicInteger()
        val request = NativeRequest { responder, _, _, _ -> responder.handleFailure(1, "private $url") }
        val transport = MapLibreSdkTileTransport { created.incrementAndGet(); request }
        assertTrue(runCatching { transport.response("https://evil.example/style.json", "", "") }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0, created.get())
        val failure = runCatching { transport.response(url, "", "") }.exceptionOrNull()
        assertTrue(failure is IOException); assertFalse(failure!!.message.orEmpty().contains("https://"))
    }

    @Test fun slowNativeBodyDeliveryConsumesRemainingFreshnessBeforeTheCallerCanCacheIt() = runBlocking {
        var elapsed = 0L
        val request = NativeRequest { responder, _, _, _ ->
            elapsed = 2_000_000_001L
            responder.onResponse(304, "current", null, "max-age=60, must-revalidate", null, null, null, ByteArray(0))
        }
        val response = MapLibreSdkTileTransport(nowNanos = { elapsed }) { request }.response(url, "before", "")
        assertEquals(304, response.status)
        assertEquals("current", response.etag)
        assertEquals("max-age=57, must-revalidate", response.cacheControl)
    }

    @Test fun oversizedNativePolicyCannotDropItsTrailingStorageProhibition() = runBlocking {
        val oversized = "max-age=60, extension=\"" + "a".repeat(1100) + "\", no-store"
        val request = NativeRequest { responder, _, _, _ ->
            responder.onResponse(304, "current", null, oversized, null, null, null, ByteArray(0))
        }
        val response = MapLibreSdkTileTransport(nowNanos = { 0L }) { request }.response(url, "before", "")
        assertEquals("no-store", response.cacheControl)
        assertEquals(304, response.status)
        assertEquals("current", response.etag)
    }

    @Test fun unsafeNativeValidatorsAreClearedAndPreventStorageInsteadOfInventingPrefixes() = runBlocking {
        for (unsafe in listOf("\"" + "a".repeat(8190) + "\"", "tag\r\nother")) {
            for (badEtag in listOf(true, false)) {
                val request = NativeRequest { responder, _, _, _ ->
                    responder.onResponse(304, if (badEtag) unsafe else "\"current\"",
                        if (badEtag) "Tue, 14 Nov 2023 22:13:20 GMT" else unsafe,
                        "max-age=60", null, null, null, ByteArray(0))
                }
                val response = MapLibreSdkTileTransport(nowNanos = { 0L }) { request }.response(url, "before", "")
                assertEquals(304, response.status)
                assertEquals("no-store", response.cacheControl)
                assertEquals(if (badEtag) "" else "\"current\"", response.etag)
                assertEquals(if (badEtag) "Tue, 14 Nov 2023 22:13:20 GMT" else "", response.lastModified)
            }
        }
    }

    private val receivedAt = 1_700_000_000_000L
    private fun client(code: Int = 200, body: () -> ResponseBody,
        observe: (Request) -> Unit = {}, age: String? = null): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .addInterceptor(MapLibreTilePolicyInterceptor { receivedAt })
        .addInterceptor { chain ->
            observe(chain.request())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_2).code(code).message("SYNTHETIC")
                .sentRequestAtMillis(receivedAt).receivedResponseAtMillis(receivedAt)
                .header("Cache-Control", "max-age=60").apply { if (age != null) header("Age", age) }
                .body(body()).build()
        }.build()

    @Test fun sdkClientRetainsHttp2IdentificationAndServerAgeWithoutFollowingRedirects() {
        val client = client(body = { byteArrayOf(1, 2).toResponseBody(null) }, age = "59", observe = {
            assertEquals(MapHttp.USER_AGENT, it.header("User-Agent"))
        })
        assertTrue(client.protocols.contains(Protocol.HTTP_2))
        assertFalse(client.followRedirects); assertFalse(client.followSslRedirects)
        client.newCall(Request.Builder().url(url).build()).execute().use {
            assertEquals("max-age=1", it.header("Cache-Control"))
            assertArrayEquals(byteArrayOf(1, 2), it.body!!.bytes())
        }
        var errorBodyRead = false
        val redirect = client(code = 302, body = { object : ResponseBody() {
            override fun contentType() = null
            override fun contentLength() = Long.MAX_VALUE
            override fun source(): BufferedSource { errorBodyRead = true; error("untrusted redirect body") }
            override fun close() {}
        } })
        redirect.newCall(Request.Builder().url(url).build()).execute().use {
            assertEquals(302, it.code); assertTrue(it.body!!.bytes().isEmpty())
        }
        assertFalse(errorBodyRead)
    }

    @Test fun oversizedDeclaredAndStreamingBodiesAreRefusedBeforeSdkBuffering() {
        val declared = client(body = { object : ResponseBody() {
            override fun contentType() = null
            override fun contentLength() = MapTileHttp.MAX_BYTES + 1L
            override fun source(): BufferedSource = error("An oversized body must not be opened")
            override fun close() {}
        } })
        assertTrue(runCatching { declared.newCall(Request.Builder().url(url).build()).execute() }.exceptionOrNull() is IOException)
        val streaming = client(body = { object : ResponseBody() {
            val bytes = Buffer().write(ByteArray(MapTileHttp.MAX_BYTES + 1))
            override fun contentType() = null
            override fun contentLength() = -1L
            override fun source(): BufferedSource = bytes
        } })
        val failure = runCatching {
            streaming.newCall(Request.Builder().url(url).build()).execute().use { it.body!!.bytes() }
        }.exceptionOrNull()
        assertTrue(failure is IOException)
    }

    @Test fun interceptorAdmissionRejectsRangeAndForeignHostsBeforeItsTerminalTransport() {
        var calls = 0
        val client = client(body = { ByteArray(0).toResponseBody(null) }, observe = { calls++ })
        listOf(Request.Builder().url("https://evil.example/0/0/0.png").build(),
            Request.Builder().url(url).header("Range", "bytes=0-1").build()).forEach { request ->
            assertTrue(runCatching { client.newCall(request).execute() }.exceptionOrNull() is IOException)
        }
        assertEquals(0, calls)
    }
}
