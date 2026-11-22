package com.programmesport.adaptive

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpRequest
import org.maplibre.android.http.HttpResponder

/** Real OkHttp interceptors with a synthetic terminal and fake SDK request. No socket or JNI. */
class MapSdkTransferScopeTest {
    private val url="https://tiles.openfreemap.org/planet/latest/12/2124/1479.pbf"
    private val mvt=byteArrayOf(0x1a,2,8,1)
    private fun gzip(bytes:ByteArray)=ByteArrayOutputStream().also {out->GZIPOutputStream(out).use {it.write(bytes)}}.toByteArray()
    private fun transport(body:ByteArray,observe:(Request)->Unit={},code:Int=200):MapLibreSdkTileTransport {
        val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .addInterceptor(MapLibreTilePolicyInterceptor())
            // Synthetic terminal has no network stack/Bridge. This exercises the encoded guard
            // before manually passing its body through the SDK adapter's gzip decoder.
            .addInterceptor(MapSdkEncodedBodyGuard())
            .addInterceptor {chain->observe(chain.request());Response.Builder().request(chain.request())
                .protocol(Protocol.HTTP_2).code(code).message("SYNTHETIC").body(body.toResponseBody(null)).build()}.build()
        return MapLibreSdkTileTransport {object:HttpRequest {
            private var call:Call?=null
            override fun executeRequest(responder:HttpResponder,nativePtr:Long,resourceUrl:String,range:String,etag:String,modified:String,offline:Boolean) {
                call=client.newCall(Request.Builder().url(resourceUrl).build())
                call!!.execute().use {response->responder.onResponse(response.code,null,null,null,null,null,null,response.body!!.bytes())}
            }
            override fun cancelRequest() {call?.cancel()}
        }}
    }
    @Test fun encodedCountIsRealAndInternalScopeNeverReachesTheTerminalUrlOrHeaders()=runBlocking {
        val zipped=gzip(mvt);var calls=0
        val response=transport(zipped,observe={request->
            calls++;assertEquals(url,request.url.toString())
            assertFalse(request.headers.toString().contains("__ps_sdk_transfer"))
        }).budgetedResponse(url,1024)
        assertArrayEquals(mvt,response.body)
        assertEquals(zipped.size,response.downloadedBytes)
        assertEquals(1,calls);assertEquals(0,MapSdkTransferScope.activeCount())
    }
    @Test fun remainingBudgetBoundsEncodedAndDecodedBodiesAndDoesNotRetry()=runBlocking {
        var calls=0
        val tooMuch=gzip(ByteArray(4096))
        for((body,maximum) in listOf(ByteArray(1025) to 1024,tooMuch to 1024)) {
            val failure=runCatching {transport(body,observe={calls++}).budgetedResponse(url,maximum)}.exceptionOrNull()
            assertTrue(failure is IOException);assertEquals(0,MapSdkTransferScope.activeCount())
        }
        assertEquals(2,calls)
    }
    @Test fun cancellationRemovesTheScopeAndCancelsItsNativeCall()=runBlocking {
        val entered=CompletableDeferred<Unit>();var cancelled=0
        val transport=MapLibreSdkTileTransport {object:HttpRequest {
            override fun executeRequest(responder:HttpResponder,nativePtr:Long,resourceUrl:String,range:String,etag:String,modified:String,offline:Boolean) {entered.complete(Unit)}
            override fun cancelRequest() {cancelled++}
        }}
        val job=launch {transport.budgetedResponse(url,1024)}
        entered.await();assertEquals(1,MapSdkTransferScope.activeCount())
        job.cancelAndJoin();assertEquals(1,cancelled);assertEquals(0,MapSdkTransferScope.activeCount())
    }
    @Test fun anUnknownLengthBodyAtTheCapFailsWithoutAnExtraUnbudgetedProbe() {
        val scope=MapSdkTransferScope.open(url,4)
        var terminalSource:okio.Buffer?=null
        val client=OkHttpClient.Builder().addInterceptor(MapLibreTilePolicyInterceptor())
            .addInterceptor(MapSdkEncodedBodyGuard()).addInterceptor {chain->
                val buffer=okio.Buffer().write(ByteArray(5))
                terminalSource=buffer
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_2).code(200).message("SYNTHETIC")
                    .body(object:ResponseBody() {
                        override fun contentType():MediaType?=null
                        override fun contentLength()=-1L
                        override fun source():okio.BufferedSource=buffer
                    }).build()
            }.build()
        try {
            val failure=runCatching {client.newCall(Request.Builder().url(scope.sdkUrl).build()).execute().use {it.body!!.bytes()}}.exceptionOrNull()
            assertTrue(failure is IOException)
            assertEquals(4L,scope.encodedBytes.get())
            assertEquals(1L,terminalSource!!.size)
        } finally {scope.close()}
    }
    @Test fun absentOrExpiredScopeCannotAuthorizeAnInternalQuery() {
        val request=Request.Builder().url("$url?__ps_sdk_transfer="+"0".repeat(32)).build()
        assertTrue(runCatching {MapSdkTransferScope.admitted(request)}.exceptionOrNull() is IOException)
        val scope=MapSdkTransferScope.open(url,128);val admitted=MapSdkTransferScope.admitted(Request.Builder().url(scope.sdkUrl).build())
        assertEquals(scope,admitted.tag(MapSdkTransferScope::class.java));scope.close()
        assertTrue(runCatching {MapSdkTransferScope.admitted(Request.Builder().url(scope.sdkUrl).build())}.exceptionOrNull() is IOException)
    }
}
