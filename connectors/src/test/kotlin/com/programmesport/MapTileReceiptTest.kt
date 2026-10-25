package com.programmesport

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MapTileReceiptTest {
    private fun response(code:Int,body:ByteArray)=object:HttpURLConnection(URL("https://tile.openstreetmap.org/14/8299/5636.png")) {
        override fun connect()=Unit
        override fun disconnect()=Unit
        override fun usingProxy()=false
        override fun getResponseCode()=code
        override fun getInputStream()=body.inputStream()
    }
    @Test fun policyImageKeepsTheActualHttpReceiptButCannotBecomeATile()=runBlocking {
        val body=javaClass.getResourceAsStream("/osm-policy-block-20261025.png")!!.readBytes()
        val result=MapTileHttp(open={response(200,body)}).response("https://tile.openstreetmap.org/14/8299/5636.png")
        assertEquals(403,result.status);assertEquals(200,result.httpStatus);assertEquals(6987,result.downloadedBytes)
        assertTrue(result.body.isEmpty())
    }
    @Test fun rejectedResponsesKeepTheirCodeWithoutReadingAnErrorPage()=runBlocking {
        val result=MapTileHttp(open={response(403,"private error page".toByteArray())}).response("https://tile.openstreetmap.org/14/8299/5636.png")
        assertEquals(403,result.status);assertEquals(403,result.httpStatus);assertEquals(0,result.downloadedBytes)
        assertTrue(result.body.isEmpty())
    }
}
