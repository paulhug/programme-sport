package com.programmesport

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.CharacterCodingException
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class InputSecurityTest {
    private val deep = "[".repeat(2000) + "0" + "]".repeat(2000)

    @Test fun largestReadBoundDoesNotOverflowBeforeReadingOneByte() {
        assertArrayEquals(byteArrayOf(7), InputLimits.read(ByteArrayInputStream(byteArrayOf(7)), Int.MAX_VALUE))
        assertTrue(InputLimits.read(ByteArrayInputStream(byteArrayOf()), Int.MAX_VALUE).isEmpty())
    }

    @Test
    fun deeplyNestedUnusedNetworkFieldsCannotExhaustTheParserStack() {
        val body = "{\"features\":[],\"extra\":$deep}"
        assertThrows(IllegalArgumentException::class.java) { RouteMath.parsePlaces(body) }
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.parseElevation(body, emptyList())
        }
        val request = RouteRequest(GeoPoint(48.0, 2.0), distanceM = 1000.0)
        assertThrows(IllegalArgumentException::class.java) {
            RouteMath.parseRoute(body, request, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BicycleRoutes.parse(body, request.copy(travel = TravelMode.BIKE), 0)
        }
    }

    @Test
    fun encodedJournalPayloadGetsItsOwnDepthCheckBeforeDeserialization() {
        val payload = "{\"id\":\"x\",\"metric\":\"weight\",\"extra\":$deep}"
        val entry = Entry("e", "x", "observation", 0, 0, "UTC", payload, null, false)
        val backup = Codec.json.encodeToString(Backup(Versions.DB, 0, listOf(entry)))
        InputLimits.json(
            backup,
            InputLimits.BACKUP_BYTES,
        ) // Embedded JSON is a string at this level.
        assertThrows(IllegalArgumentException::class.java) { Journal.inspect(backup) }
        assertTrue(Journal.validate(listOf(entry)).isNotEmpty())
    }

    @Test
    fun escapedQuotesAndBracketsInUserNotesDoNotCountAsStructure() {
        val value = "Crochets : " + "[".repeat(200) + " \\\" \\\\ fin"
        val text = Codec.json.encodeToString(mapOf("notes" to value))
        InputLimits.json(text)
        assertEquals(value, Codec.json.decodeFromString<Map<String, String>>(text)["notes"])
        for (bad in listOf("{[}]", "{\"x\":\"unfinished", "[0", "{\"x\":\"a\u0000b\"}")) {
            assertThrows(IllegalArgumentException::class.java) { InputLimits.json(bad) }
        }
    }

    @Test
    fun byteLimitStopsAtTheFirstExtraByteAndRejectsStalledReaders() {
        val stream =
            object : ByteArrayInputStream(ByteArray(1000)) {
                var consumed = 0

                override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
                    super.read(bytes, offset, length).also { if (it > 0) consumed += it }
            }
        assertThrows(IllegalArgumentException::class.java) { InputLimits.read(stream, 100) }
        assertEquals(101, stream.consumed)
        assertEquals(100, InputLimits.read(ByteArrayInputStream(ByteArray(100)), 100).size)
        val stalled =
            object : InputStream() {
                override fun read() = 0

                override fun read(bytes: ByteArray, offset: Int, length: Int) = 0
            }
        assertThrows(IllegalArgumentException::class.java) { InputLimits.read(stalled, 100) }
    }

    @Test
    fun malformedUtf8IsRejectedInsteadOfSilentlyReplacingTheJournalText() {
        assertThrows(CharacterCodingException::class.java) {
            InputLimits.utf8(byteArrayOf(0xc3.toByte(), 0x28))
        }
        assertEquals("{\"nom\":\"été\"}", InputLimits.utf8("\uFEFF{\"nom\":\"été\"}".toByteArray()))
    }

    @Test
    fun csvCellsCannotBecomeSpreadsheetFormulaeEvenWithLeadingWhitespace() {
        for (source in
            listOf("=1+1", "+SUM(1,2)", "-1+2", "@SUM(1,2)", "  =1", "\t=1", "\uFEFF=1", "＝1+1")) {
            val entry =
                Entry("e", "x", "observation", 0, 0, "UTC", "{}", null, false, source = source)
            val csv = Journal.csv(listOf(entry))
            assertTrue(csv.contains("\"'" + source + "\""))
        }
        val ordinary =
            Entry(
                "e",
                "x",
                "observation",
                0,
                0,
                "UTC",
                "{}",
                null,
                false,
                source = "Health Connect · appareil",
            )
        assertTrue(Journal.csv(listOf(ordinary)).contains("\"Health Connect · appareil\""))
        assertFalse(Journal.csv(listOf(ordinary)).contains("'Health"))
    }

    @Test
    fun oversizedEventCountIsRejectedBeforeBuildingIndexesOrReplayingHistory() {
        val entry = Entry("e", "x", "observation", 0, 0, "UTC", "{}", null, false)
        assertEquals(
            listOf("Journal trop volumineux pour cette version"),
            Journal.validate(List(100001) { entry }),
        )
    }
}
