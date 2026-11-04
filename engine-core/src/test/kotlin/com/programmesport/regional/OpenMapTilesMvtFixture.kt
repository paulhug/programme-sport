package com.programmesport.regional

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Hand-authored standard MVT fields, not the production regional encoder. */
internal object OpenMapTilesMvtFixture {
    fun bytes(): ByteArray = layer("place", "town", "English place", "Ville locale", 1, listOf(9, 4096, 4096)) +
        layer("transportation_name", "primary", "English road", "Route locale", 2, listOf(9, 4096, 4096, 10, 512, 0)) +
        layer("transportation", "path", "", "", 2, listOf(9, 4096, 4096, 10, 512, 0)) +
        layer("water", "lake", "", "", 3, listOf(9, 2048, 2048, 26, 4096, 0, 0, 4096, 4095, 0, 15))

    fun truncatedNumeric(): ByteArray = field(3, text(1,"place") + field(4,byteArrayOf(25,1)))

    fun crowdedPoiBeforePlace(): ByteArray = layer("poi","shop","Shop","Boutique",1,listOf(9,4096,4096),600) +
        layer("place","town","English place","Ville locale",1,listOf(9,4096,4096))

    private fun layer(id: String, kind: String, name: String, french: String, type: Int, geometry: List<Int>, repeats: Int = 1): ByteArray {
        val properties = listOf("class", "name", "name:fr", "height", "rank")
        // Numeric values precede strings: their null slots must not shift tag indexes.
        val values = listOf(byteArrayOf(25) + ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(42.0).array(),
            byteArrayOf(21) + ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(3.5f).array(),
            text(1, kind), text(1, name), text(1, french))
        val feature = field(2, pack(listOf(0,2,1,3,2,4,3,0,4,1))) + number(3, type) + field(4, pack(geometry))
        val body = text(1, id) + List(repeats) { field(2,feature) }.fold(byteArrayOf()) {a,b->a+b} + properties.fold(byteArrayOf()) { a, key -> a + text(3, key) } +
            values.fold(byteArrayOf()) { a, value -> a + field(4, value) } + number(5,4096) + number(15,2)
        return field(3,body)
    }
    private fun text(number: Int, value: String) = field(number,value.toByteArray(Charsets.UTF_8))
    private fun number(number: Int, value: Int) = varint(number shl 3) + varint(value)
    private fun field(number: Int, bytes: ByteArray) = varint((number shl 3) or 2) + varint(bytes.size) + bytes
    private fun pack(values: List<Int>) = values.fold(byteArrayOf()) { a, value -> a + varint(value) }
    private fun varint(value: Int): ByteArray {
        var n=value;val out=ByteArrayOutputStream()
        while(n>=128) {out.write((n and 127) or 128);n=n ushr 7};out.write(n);return out.toByteArray()
    }
}
