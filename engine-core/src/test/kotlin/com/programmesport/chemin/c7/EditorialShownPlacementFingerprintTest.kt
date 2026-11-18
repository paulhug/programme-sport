package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.PathPlacement
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Real C4/held-placement/P4 boundaries; only public synthetic display receipts are irrelevant to sport. */
class EditorialShownPlacementFingerprintTest {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private val day=86_400_000L
    private val protocol=pack.tests.single {it.id=="hang_max"}
    private val ambition=AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private val selections=mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
        scopeId=PathMethods.HANG_SCOPE,metric=protocol.metric,conditions=mapOf("protocol" to protocol.id,
            "protocol_version" to protocol.version,"grip" to "pronation","load" to "bodyweight")))
    private val measured=TestResult("SYNTHETIC-hang",protocol.id,40.0,now-day,true,true,
        context="standardized",version=protocol.version,attempt="SYNTHETIC-hang",
        conditions=BenchmarkConditions("pronation",warmupDose=1),seconds=40.0)
    private fun entry(kind:String,id:String,payload:String,at:Long=now-1000)=
        Entry("SYNTHETIC-head-$kind-$id",id,kind,at,now-1000,"UTC",payload)
    private fun facts(heads:List<Entry>)=AmbitionAdoption.facts(pack,heads,now)
    private fun project(facts:PathFacts)=CheminProjector.project(ambition,facts,selections)
    private fun base():PathFacts {
        val heads=listOf(
            entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="UTC",
                weeklyMinutes=(1..7).associateWith {180},windows=listOf("00:00","23:59")))),
            entry("equipment","pullbar",Codec.json.encodeToString(pack.equipment.single {it.id=="pullbar"}.copy(confirmed=true))),
            entry("test",measured.id,Codec.json.encodeToString(measured),measured.at))
        val owner=AmbitionAdoption.goal(project(facts(heads)),0,now-1000)
        return facts(heads+entry("goal",owner.id,Codec.json.encodeToString(owner),owner.modified))
    }
    private fun shown(slot:EditorialSlot):Entry {
        val date=Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate()
        val receipt=EditorialShown("synthetic-display",date.toString(),slot,EditorialUserData.week(date))
        assertTrue(EditorialUserData.valid(receipt))
        return entry("editorial_shown",receipt.key,Codec.json.encodeToString(receipt),
            date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    }
    private fun placement(held:PathProject,before:PathFacts,after:PathFacts)=HeldPathPlacement.review(
        held,before.journal,project(after),after,AmbitionProtocols.packFingerprint(pack))

    @Test fun displayReceiptsKeepSportingCandidatesAndTheAdoptionRevision() {
        val before=base();val held=project(before)
        assertTrue(held.sessions.isNotEmpty())
        val daily=shown(EditorialSlot.DAILY);val week=shown(EditorialSlot.WEEK_TITLE)
        val variants=listOf(daily,daily.copy(id="SYNTHETIC-display-correction",supersedes=daily.id),
            daily.copy(id="SYNTHETIC-display-deletion",supersedes=daily.id,deleted=true))
        for(receipt in variants) {
            val after=facts(before.journal.entries+listOf(receipt,week))
            assertEquals(JournalFingerprint.of(before.journal),JournalFingerprint.of(after.journal))
            // Audit E : un reçu d'affichage n'invalide plus la revue d'adoption (AmbitionAdoption.REVISION_EXCLUDED_KINDS).
            assertEquals(before.canonicalRevision,after.canonicalRevision)
            assertEquals(receipt,after.journal.entries.single {it.kind=="editorial_shown"&&it.entity==daily.entity})
            val result=placement(held,before,after)
            assertTrue(result.reasonsFr.toString(),result.candidates.isNotEmpty())
            assertEquals(held.sessions.map {it.plan},result.candidates.map {it.plan})
            assertFalse(result.writes);assertTrue(result.requiresP4)
        }
    }

    @Test fun onlyTheExactDisplayReceiptKindIsExcluded() {
        val before=base();val held=project(before)
        val favorite=EditorialFavorite("synthetic-favorite",Instant.ofEpochMilli(now-1000).toString())
        assertTrue(EditorialUserData.valid(favorite))
        val neighbour=shown(EditorialSlot.DAILY).copy(kind="editorial_shown_other")
        assertTrue("An unknown neighbouring kind is rejected by the canonical reader.",
            runCatching {facts(before.journal.entries+neighbour)}.isFailure)
        val after=facts(before.journal.entries+entry("editorial_favorite",favorite.entryId,Codec.json.encodeToString(favorite)))
        assertNotEquals(JournalFingerprint.of(before.journal),JournalFingerprint.of(after.journal))
        assertTrue(placement(held,before,after).candidates.isEmpty())
    }

    @Test fun activityTestPainConfigurationBudgetEquipmentAndControlsStillInvalidatePlacement() {
        val before=base();val held=project(before)
        val heads=before.journal.entries
        val pain=Pain("SYNTHETIC-pain","shoulder","right",3,now-500,"SYNTHETIC",setOf("no_heavy"))
        val activity=Activity("SYNTHETIC-done","walk",now-500,"UTC",duration=600,
            sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=now-500)))
        val owner=before.journal.input.goals.single()
        val configured=owner.copy(ambitionConfiguration=AmbitionProtocols.configure(owner.name,pack,emptyList()))
        val changed=listOf(
            facts(heads+entry("activity",activity.id,Codec.json.encodeToString(activity),activity.at)),
            facts(heads.map {if(it.kind=="test") it.copy(id="SYNTHETIC-test-corrected",supersedes=it.id,
                payload=Codec.json.encodeToString(measured.copy(value=45.0,seconds=45.0))) else it}),
            facts(heads+entry("pain",pain.id,Codec.json.encodeToString(pain),pain.at)),
            facts(heads.map {if(it.kind=="goal") it.copy(id="SYNTHETIC-configured",supersedes=it.id,
                payload=Codec.json.encodeToString(configured)) else it}),
            facts(heads.map {if(it.kind=="settings") it.copy(id="SYNTHETIC-budget-changed",supersedes=it.id,
                payload=Codec.json.encodeToString(before.journal.input.settings.copy(weeklyMinutes=(1..7).associateWith {170}))) else it}),
            facts(heads.filterNot {it.kind=="equipment"}),
            before.copy(journal=before.journal.copy(input=before.journal.input.copy(declined=true))),
            before.copy(journal=before.journal.copy(input=before.journal.input.copy(live=true))))
        for(after in changed) {
            assertNotEquals(JournalFingerprint.of(before.journal),JournalFingerprint.of(after.journal))
            val review=placement(held,before,after)
            assertTrue(review.candidates.isEmpty())
            assertTrue(review.reasonsFr.toString(),review.reasonsFr.any {it.contains("faits canoniques")})
        }
    }

    @Test fun displayReceiptsKeepTheReviewButNeverAuthorizeAnIncompleteHeadList() {
        val before=base();val held=project(before);val candidate=held.sessions.first()
        val clock=Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC)
        val choice=PathPlacement.Choice(LocalDate.parse(candidate.envelope!!.civilDay),
            clock.toLocalTime().plusHours(1).withSecond(0).withNano(0),"UTC",now)
        val ids=before.journal.entries.map {it.id}
        assertTrue(PathPlacement.prepare(held,before,candidate.id,choice,ids) is PathPlacement.Result.Ready)
        val after=facts(before.journal.entries+shown(EditorialSlot.DAILY))
        assertEquals(JournalFingerprint.of(before.journal),JournalFingerprint.of(after.journal))
        // Audit E : le reçu ne périme plus la revue, mais la liste P4 doit toujours porter sa tête.
        assertEquals(before.canonicalRevision,after.canonicalRevision)
        val incomplete=PathPlacement.prepare(held,after,candidate.id,choice,ids) as PathPlacement.Result.Rejected
        assertEquals(PathPlacement.Code.INVALID_P4_REVISIONS,incomplete.code)
        val kept=PathPlacement.prepare(held,after,candidate.id,choice,after.journal.entries.map {it.id})
        assertTrue(kept.toString(),kept is PathPlacement.Result.Ready)
        val fresh=project(after)
        val omitted=PathPlacement.prepare(fresh,after,fresh.sessions.first().id,choice,ids) as PathPlacement.Result.Rejected
        assertEquals(PathPlacement.Code.INVALID_P4_REVISIONS,omitted.code)
        val current=PathPlacement.prepare(fresh,after,fresh.sessions.first().id,choice,after.journal.entries.map {it.id})
        assertTrue(current.toString(),current is PathPlacement.Result.Ready)
    }
}
