package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantToolProgressTest {
    @Test fun progressIsShownDuringTheToolAndTheTimelineRecordsItsDuration() = runBlocking {
        AssistantToolProgress.begin()
        var seen: String? = null
        val inner = object : ExternalTool {
            override val spec = ToolSpec("trouver_lieux", "", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput { seen = AssistantToolProgress.current.value
                return ToolOutput("ok", routes = listOf(RouteProposal("lieu", "Piste", 0.0, points = listOf(GeoPoint(48.0, 2.0))))) }
        }
        AssistantToolProgress.wrap(inner).run(buildJsonObject { put("categorie", "piste"); put("autour_de", "ma position") })
        assertEquals("Je cherche des pistes autour de toi…", seen)
        assertNull(AssistantToolProgress.current.value)
        val line = AssistantToolProgress.timeline().single()
        assertTrue(line, line.startsWith("trouver_lieux · ") && line.endsWith(" ms · 1 résultat(s)"))
        assertFalse("aucun argument ni lieu dans le diagnostic", line.contains("position"))
    }

    @Test fun labelsNameTheWorkInPlainFrench() {
        assertEquals("Je calcule des parcours depuis Annecy…", AssistantToolProgress.labelFr("calculer_itineraire", buildJsonObject { put("depart", "Annecy") }))
        assertEquals("Je prépare le trek étape par étape…", AssistantToolProgress.labelFr("preparer_trek", JsonObject(emptyMap())))
    }
}

class SessionMemoTest {
    @Test fun successesAreReusedFailuresAreAskedAgainAndEntriesExpire() = runBlocking {
        var clock = 0L; var calls = 0
        val memo = SessionMemo<String>(ttlMillis = 1_000, now = { clock })
        assertEquals("Lille", memo.get("lille") { calls++; "Lille" }); assertEquals("Lille", memo.get("lille") { calls++; "autre" })
        assertEquals(1, calls)
        memo.get("panne", keepIf = { it != "échec" }) { calls++; "échec" }; memo.get("panne", keepIf = { it != "échec" }) { calls++; "échec" }
        assertEquals(3, calls)
        clock = 2_000; memo.get("lille") { calls++; "Lille" }; assertEquals(4, calls)
    }
}
