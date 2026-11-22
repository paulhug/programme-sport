package com.programmesport.healtharchive

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HealthImportFaultMetadataTest {
    private val json=Json {encodeDefaults=true}
    private val original=HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_READ)
    @Test fun legacyFaultJsonRemainsReadableAndDoesNotInventAnExceptionClass() {
        val encoded=json.encodeToString(HealthImportFault.serializer(),original)
        assertFalse(encoded.contains("exceptionClass"))
        val restored=json.decodeFromString(HealthImportFault.serializer(),encoded)
        assertNull(restored.exceptionClass)
        val enriched=original.copy(exceptionClass=HealthExceptionClass.ILLEGAL_ARGUMENT)
        assertEquals(enriched,json.decodeFromString(HealthImportFault.serializer(),json.encodeToString(HealthImportFault.serializer(),enriched)))
    }
    private class UnknownSourceFailure:RuntimeException("SYNTHETIC_PRIVATE_MESSAGE_73451")
    @Test fun unknownClassesBecomeOnlyOtherAndNoMessageOrCauseIsSerialized() {
        assertEquals(HealthExceptionClass.ILLEGAL_ARGUMENT,healthExceptionClass(IllegalArgumentException("SYNTHETIC private")))
        assertEquals(HealthExceptionClass.OTHER,healthExceptionClass(UnknownSourceFailure()))
        val fault=original.copy(exceptionClass=healthExceptionClass(UnknownSourceFailure()))
        val encoded=json.encodeToString(HealthImportFault.serializer(),fault)
        assertFalse(encoded.contains("73451"))
        assertFalse(encoded.contains("UnknownSourceFailure"))
        assertTrue(encoded.contains("OTHER"))
    }
}
