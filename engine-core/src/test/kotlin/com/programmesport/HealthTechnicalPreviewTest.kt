package com.programmesport
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
class HealthTechnicalPreviewTest {
    private fun record(fields:JsonObject)=RawHealthRecord(RecordKey("SYNTHETIC","ExerciseType","test"),MeasureTime("2026-03-12T08:00:00Z"),Provenance(null,sdkVersion="test"),"2026-10-04T00:00:00Z",fields)
    @Test fun ordinaryTechnicalViewStaysCompleteAndDenseRecordKeepsItsOriginalTree() {
        val small=record(buildJsonObject {put("unicode","SYNTHETIC • mars 🌍");put("value",13)})
        assertEquals(SamsungPresentation.technicalJson(small),HealthTechnicalPreview.text(small))
        val values=JsonArray((0..50000).map {JsonPrimitive(it)})
        val large=record(buildJsonObject {put("log",values)})
        assertNull(HealthTechnicalPreview.text(large));assertSame(values,large.fields["log"])
    }
    @Test fun escapedTextIsBudgetedBeforeEncodingAndExcessiveNestingIsExplicit() {
        val huge=record(buildJsonObject {put("log","\u0001".repeat(200000))})
        assertNull(HealthTechnicalPreview.text(huge))
        var nested:JsonElement=JsonPrimitive(1);repeat(150) {nested=JsonArray(listOf(nested))}
        assertNull(HealthTechnicalPreview.text(record(buildJsonObject {put("nested",nested)})))
    }
}
