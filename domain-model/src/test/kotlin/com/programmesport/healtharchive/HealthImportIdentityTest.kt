package com.programmesport.healtharchive

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HealthImportIdentityTest {
    private val samsung=buildJsonObject {
        put("from","2026-10-01");put("until","2026-10-02");put("zone","UTC")
        putJsonArray("families") { add("RECORD:SLEEP") }
    }
    @Test fun familiesAloneDoesNotIdentifyAnImport() {
        assertEquals(HealthImportSource.UNKNOWN,HealthImportIdentity.source(buildJsonObject { put("families",samsung.getValue("families")) }))
        assertEquals(HealthImportSource.SAMSUNG_DIRECT,HealthImportIdentity.source(samsung))
    }
    @Test fun healthConnectEnvelopeAndTasksCannotBeTakenBySamsung() {
        val hc=buildJsonObject { put("hcChoice",buildJsonObject {});put("families",samsung.getValue("families")) }
        assertEquals(HealthImportSource.HEALTH_CONNECT,HealthImportIdentity.source(hc))
        assertEquals(HealthImportSource.HEALTH_CONNECT,HealthImportIdentity.source(samsung,tasks=listOf(buildJsonObject { put("channel","health_connect") })))
    }
    @Test fun contradictoryDeclaredSourceOrMixedTasksStaysUnknown() {
        val hc=buildJsonObject { put("hcChoice",buildJsonObject {}) }
        assertEquals(HealthImportSource.UNKNOWN,HealthImportIdentity.source(hc,HealthImportSource.SAMSUNG_DIRECT))
        assertEquals(HealthImportSource.UNKNOWN,HealthImportIdentity.source(samsung,tasks=listOf(
            buildJsonObject { put("channel","health_connect") },buildJsonObject { put("kind","RECORD:SLEEP") })))
    }
    @Test fun legacyCopyAndDamagedTypedSamsungRequestRemainDistinct() {
        assertEquals(HealthImportSource.LEGACY_ARCHIVE,HealthImportIdentity.source(JsonObject(samsung+mapOf("legacyArchive" to JsonPrimitive("SYNTHETIC")))))
        assertEquals(HealthImportSource.SAMSUNG_DIRECT,HealthImportIdentity.source(buildJsonObject {},HealthImportSource.SAMSUNG_DIRECT))
    }
}
