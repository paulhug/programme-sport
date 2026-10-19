package com.programmesport.healtharchive

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HealthImportReadingScopeTest {
    private fun task(kind:String?=null,type:String="WeightRecord",parent:RecordKey?=null)=HealthImportTask("task",buildJsonObject {
        if(kind==null) { put("channel","health_connect");put("mode","snapshot");put("type",type) }
        else {put("kind",kind);if(kind=="ASSOCIATED_SLEEP")put("child","SKIN_TEMPERATURE")}
    },parent=parent)
    private fun run(task:HealthImportTask,source:HealthImportSource)=HealthImportRun("run",buildJsonObject {
        when(source) {
            HealthImportSource.HEALTH_CONNECT -> putJsonObject("hcChoice") {putJsonArray("types") {add("WeightRecord");add("StepsRecord")}}
            HealthImportSource.SAMSUNG_DIRECT -> {putJsonArray("families") {add("RECORD:BODY_COMPOSITION")};put("from","2026-01-01");put("until","2026-02-01");put("zone","Europe/Paris")}
            HealthImportSource.LEGACY_ARCHIVE -> put("legacyArchive","SYNTHETIC")
            else -> Unit
        }
    },listOf(task),"2026-10-19T00:00:00Z",status=HealthImportStatus.CONFIRMED,source=source)
    private val weight=RecordKey("health_connect","WeightRecord","SYNTHETIC")

    @Test fun healthConnectUsesOnlyTheTaskFamilyNotEveryFamilyOfTheRequest() {
        assertEquals(HealthImportReadingScope(HealthImportSource.HEALTH_CONNECT,setOf("WeightRecord")),
            HealthImportReadingScopes.of(run(task(),HealthImportSource.HEALTH_CONNECT),"task",weight))
    }
    @Test fun legacyEnvelopeCannotBecomeHealthConnectBecauseItsRecordKeptThatProvider() {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
        val imported=run(HealthImportTask("task",spec),HealthImportSource.LEGACY_ARCHIVE)
        assertEquals(HealthImportReadingScope(HealthImportSource.LEGACY_ARCHIVE,emptySet<String>()),HealthImportReadingScopes.of(imported,"task",weight))
    }
    @Test fun changesUseTheirCanonicalRecordFamilyWithoutRenamingTheMeasure() {
        val key=RecordKey("samsung_direct","BodyCompositionType","SYNTHETIC")
        assertEquals(setOf("RECORD:BODY_COMPOSITION"),HealthImportReadingScopes.of(run(task("CHANGES:BODY_COMPOSITION"),HealthImportSource.SAMSUNG_DIRECT),"task",key)!!.families)
    }
    @Test fun associatedSleepRequiresBothTheParentAndChildFamilies() {
        val associated=task("ASSOCIATED_SLEEP",parent=RecordKey("samsung_direct","SleepType","SYNTHETIC-parent"))
        assertEquals(setOf("RECORD:SLEEP","RECORD:SKIN_TEMPERATURE"),HealthImportReadingScopes.of(
            run(associated,HealthImportSource.SAMSUNG_DIRECT),"task",RecordKey("samsung_direct","SkinTemperatureType","SYNTHETIC-child"))!!.families)
    }
    @Test fun pendingRunMissingTaskDuplicateTaskAndMismatchedRecordStayUnknown() {
        val imported=run(task(),HealthImportSource.HEALTH_CONNECT)
        assertNull(HealthImportReadingScopes.of(imported.copy(status=HealthImportStatus.REVIEW),"task",weight))
        assertNull(HealthImportReadingScopes.of(imported,"missing",weight))
        assertNull(HealthImportReadingScopes.of(imported.copy(tasks=imported.tasks+imported.tasks),"task",weight))
        assertNull(HealthImportReadingScopes.of(imported,"task",weight.copy(type="StepsRecord")))
        assertNull(HealthImportReadingScopes.of(imported,"task",weight.copy(provider="samsung_direct")))
    }
    @Test fun partialConfirmedRecordsHaveAnIdentityButNoCoverageIsCreatedByThatIdentity() {
        val partial=task().copy(result=HealthTaskResult.MISSING_PERMISSION)
        assertNotNull(HealthImportReadingScopes.of(run(partial,HealthImportSource.HEALTH_CONNECT),"task",weight))
        // La portée ne contient ni date de couverture, ni consentement, ni résultat de synchronisation.
        assertEquals(setOf("WeightRecord"),HealthImportReadingScopes.of(run(partial,HealthImportSource.HEALTH_CONNECT),"task",weight)!!.families)
    }
}
