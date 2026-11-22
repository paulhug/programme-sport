package com.programmesport

import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** The public tomorrow preview reads canonical intentions without crediting them as achievements. */
class JournalTomorrowCanonicalTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val at=Instant.parse("2026-11-14T10:00:00Z").toEpochMilli()
    private val planned=Activity("planned-source","strength",at,"Europe/Paris",duration=1800,
        sources=listOf(Source(Origin.MANUAL,"Séance adoptée",at=now)),state=ActivityState.PLANNED,
        targets=pack.templates.first { it.id=="foundation" }.steps)
    private val settings=Settings(easyPace=390,timeZoneId="Europe/Paris")
    private fun input(activities:List<Activity> = emptyList())=Input(activities,emptyList(),emptyList(),
        pack.equipment.map { it.copy(confirmed=true) },settings)
    private fun head(a:Activity=planned,deleted:Boolean=false)=Entry("current-${a.id}",a.id,"activity",now,now,
        "Europe/Paris",Codec.json.encodeToString(a),deleted=deleted)

    @Test fun aCanonicalPlannedActivityAppearsWhenTrainingInputCorrectlyExcludesIt() {
        val snapshot=SportJournalSnapshot.fromCurrent(pack,listOf(head()))
        assertTrue(snapshot.input.activities.isEmpty())
        val journal=SelfJournal(snapshot.input.copy(settings=settings),entries=snapshot.entries)
        val before=journal.toString()
        val preview=SelfModel.tomorrowPreview(pack,journal,now)
        assertFalse(preview.empty);assertFalse(preview.invented)
        assertEquals(planned.id,preview.id);assertEquals(planned.at,preview.at)
        assertEquals("2026-11-14",preview.civil);assertEquals(planned.duration,preview.durationSeconds)
        assertEquals("PLANNED_ACTIVITY",preview.kind)
        assertEquals(planned.targets.map { it.instruction },preview.instructions)
        assertTrue(preview.loads.isNotEmpty())
        assertTrue(preview.loads.all { it.origin=="PLANNED_TARGET" })
        assertEquals(before,journal.toString())
        assertTrue(journal.input.activities.isEmpty())
    }

    @Test fun aTombstoneSuppressesAStaleLegacyCopyAndARevisedHeadWinsOverItsOlderDoseAndDate() {
        val stale=planned.copy(at=at-3600000,duration=900)
        val dead=SelfJournal(input(listOf(stale)),entries=listOf(head(deleted=true)))
        val hidden=SelfModel.tomorrowPreview(pack,dead,now)
        assertTrue(hidden.empty);assertNull(hidden.id);assertNull(hidden.at)
        val revised=planned.copy(at=at+86_400_000,duration=2700)
        val visible=SelfModel.tomorrowPreview(pack,SelfJournal(input(listOf(stale)),entries=listOf(head(revised))),now)
        assertEquals(revised.at,visible.at);assertEquals(revised.duration,visible.durationSeconds)
        assertEquals("2026-11-15",visible.civil)
        assertEquals(stale,dead.input.activities.single())
    }

    @Test fun anExistingLegacyIntentionWithoutACanonicalHeadRemainsVisibleAndUnchanged() {
        val journal=SelfJournal(input(listOf(planned)))
        val preview=SelfModel.tomorrowPreview(pack,journal,now)
        assertFalse(preview.empty);assertFalse(preview.invented)
        assertEquals(planned.id,preview.id);assertEquals(planned.at,preview.at)
        assertEquals(planned.duration,preview.durationSeconds)
        assertEquals(listOf(planned),journal.input.activities)
    }
}
