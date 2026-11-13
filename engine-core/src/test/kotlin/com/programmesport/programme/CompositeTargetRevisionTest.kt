package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeTargetRevisionTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; " +
        "améliorer mon cardio ; échéance le 20/03/2027"
    private fun heads(text: String = phrase): List<Entry> {
        val g = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", text, null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, now-1000, now-1000,
            ambitionConfiguration=AmbitionProtocols.configure(text, pack, emptyList()))
        val settings = Settings(timeZoneId=zone.id, easyPace=null)
        return listOf(Entry("goal-head",g.id,"goal",now-1000,now-1000,zone.id,Codec.json.encodeToString(g)),
            Entry("settings-head","settings","settings",now-1000,now-1000,zone.id,Codec.json.encodeToString(settings)))
    }
    private fun goal(h: List<Entry>) = Codec.json.decodeFromString<Goal>(h.first().payload)
    private fun selection(h: List<Entry>, exercise: String) = CompositeTargetRevision.Selection(
        ProgramSheet.parse(goal(h).name, Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
            .goals.single { it.exercise == exercise })
    private fun prepare(h: List<Entry>, exercise: String, target: Double) =
        CompositeTargetRevision.prepare(pack,h,goal(h).id,selection(h,exercise),target,now,zone)
    private fun rejects(block: () -> Unit) {
        try { block(); fail("La révision doit être refusée") } catch (_: IllegalArgumentException) { }
    }

    @Test fun sixTargetsSurviveSpecificRevisionAndDurableProjectReplay() {
        val h=heads()
        val review=prepare(h,"bench",150.0)
        assertEquals(phrase.replace("140 kg","150 kg"),review.revisedPhrase)
        assertEquals(6,review.after.goals.size)
        assertEquals(60.0,review.after.goals.first().start!!,0.0)
        assertEquals(review.before.deadline,review.after.deadline)
        assertEquals(review.before.goals.drop(1),review.after.goals.drop(1))
        assertEquals(goal(h).ambitionConfiguration!!.choices,review.configuration!!.choices)
        assertEquals(review,CompositeTargetRevision.replay(review,pack,h,now+1,zone))
        val decision=HeldPathDecision("review-decision","review-proposal",PathDecision.ADOPT,now,
            "source-facts",AmbitionProtocols.packFingerprint(pack),"Modification explicite de la cible du développé couché.")
        val facts=AmbitionAdoption.facts(pack,h,now)
        val held=HeldPathCodec.capture(review.project,facts.journal,pack,now,decision)
        assertEquals(review.project,HeldPathCodec.readProject(Codec.json.decodeFromString<HeldAmbitionPath>(Codec.json.encodeToString(held))))
        assertEquals(phrase,goal(h).name) // preview neither mutates source nor changes validated records
        assertTrue(review.project.ambitions.single().phrase.contains("150 kg"))
        assertTrue(review.project.requirements.any { it.selection.conditions["lifts"]?.contains("bench:150:60") == true })
        val changedGoal=review.sourceGoal.copy(name=review.revisedPhrase,ambitionConfiguration=review.configuration,
            modified=now,heldPath=held)
        val restored=Codec.json.decodeFromString<Goal>(Codec.json.encodeToString(changedGoal))
        assertEquals(review.sourceGoal.id,restored.id)
        assertEquals(review.sourceGoal.created,restored.created)
        assertEquals(review.after,ProgramSheet.parse(restored.name,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises))
    }

    @Test fun anExistingAdoptedDocumentRemainsHistoricalUntilTheNewReviewIsConfirmed() {
        val initial=heads();val f=AmbitionAdoption.facts(pack,initial,now)
        val old=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(goal(initial),f))
        val decision=HeldPathDecision("original","original-proposal",PathDecision.ADOPT,now,"original-facts",
            AmbitionProtocols.packFingerprint(pack),"Programme initial confirmé.")
        val held=HeldPathCodec.capture(old,f.journal,pack,now,decision)
        val adopted=goal(initial).copy(heldPath=held)
        val h=initial.map { if(it.kind=="goal") it.copy(id="adopted-head",payload=Codec.json.encodeToString(adopted)) else it }
        val r=prepare(h,"bench",150.0)
        assertEquals(held,r.sourceGoal.heldPath)
        assertEquals(old,HeldPathCodec.readProject(goal(h).heldPath!!))
        assertNotEquals(old,r.project)
        assertEquals(r,CompositeTargetRevision.replay(r,pack,h,now+1,zone))
        assertEquals(listOf(140.0),ProgramSheet.parse(HeldPathCodec.readProject(held).ambitions.single().phrase,
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises).goals.first().targets)
    }

    @Test fun timedRepetitionsKeepTheirWindowAndTheOtherTargets() {
        val h=heads();val r=prepare(h,"pushup",120.0)
        val changed=r.after.goals.single { it.exercise=="pushup" }
        assertEquals(listOf(120.0),changed.targets);assertEquals(180,changed.windowSeconds)
        assertEquals(r.before.goals.filterNot { it.exercise=="pushup" },r.after.goals.filterNot { it.exercise=="pushup" })
        rejects { prepare(h,"pushup",120.5) }
        rejects { prepare(h,"pushup",0.0) }
        rejects { prepare(h,"pushup",Double.NaN) }
        rejects { CompositeTargetRevision.prepare(pack,h,goal(h).id,
            CompositeTargetRevision.Selection(r.before.goals.single { it.kind==ProgramSheet.Kind.BODY_WEIGHT }),78.0,now,zone) }
        rejects { CompositeTargetRevision.prepare(pack,h,goal(h).id,
            CompositeTargetRevision.Selection(r.before.goals.single { it.kind==ProgramSheet.Kind.GRIP }),60.0,now,zone) }
    }

    @Test fun repeatedNumberNeverChangesBaselineOrAnotherExercise() {
        val h=heads(phrase.replace("140 kg","100 kg"))
        val r=prepare(h,"bench",110.0)
        assertTrue(r.revisedPhrase.contains("110 kg (actuellement 60 kg)"))
        assertTrue(r.revisedPhrase.contains("100 pompes en 3 min"))
        rejects { CompositeTargetRevision.prepare(pack,h,goal(h).id,selection(h,"bench").copy(targetIndex=1),110.0,now,zone) }
        rejects { CompositeTargetRevision.prepare(pack,h,goal(h).id,selection(heads(),"bench"),110.0,now,zone) }
    }

    @Test fun configuredGripConditionsRemainExactAndDoNotAcquireAResult() {
        val text="Je veux tenir un dead hang de 60 secondes en pronation ; développé couché 140 kg (actuellement 60 kg)"
        val initial=heads(text);val g=goal(initial)
        val required=CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(text)),pack)
        val requirement=requireNotNull(required.singleOrNull { it.selection.capacityId=="muscle.grip_endurance" }) { required.toString() }
        val choice=AmbitionProtocolChoice(requirement.id,"hang_max",pack.tests.single { it.id=="hang_max" }.version,
            mapOf("grip" to "pronation","load" to "bodyweight"))
        val configured=g.copy(ambitionConfiguration=AmbitionProtocols.configure(text,pack,listOf(choice)))
        val h=initial.map { if(it.kind=="goal") it.copy(payload=Codec.json.encodeToString(configured)) else it }
        val r=prepare(h,"bench",150.0)
        assertEquals(listOf(choice),r.configuration!!.choices)
        val grip=r.project.requirements.single { it.selection.capacityId=="muscle.grip_endurance" }
        assertEquals("pronation",grip.selection.conditions["grip"])
        assertEquals("bodyweight",grip.selection.conditions["load"])
        assertEquals("hang_max",grip.selection.conditions["protocol"])
        assertEquals(r.before.goals.single { it.exercise=="dead_hang" },r.after.goals.single { it.exercise=="dead_hang" })
        assertEquals(r,CompositeTargetRevision.replay(r,pack,h,now+1,zone))
    }

    @Test fun exactSourcesTombstonesCatalogZoneAndExpiryInvalidateReview() {
        val h=heads();val r=prepare(h,"pullup",30.0)
        val corrected=h.map { if(it.kind=="settings") it.copy(payload=Codec.json.encodeToString(Settings(timeZoneId=zone.id,coachMaxMinutes=15))) else it }
        rejects { CompositeTargetRevision.replay(r,pack,corrected,now+1,zone) } // same event ID, changed payload
        rejects { CompositeTargetRevision.replay(r,pack,h.map { if(it.kind=="goal") it.copy(deleted=true) else it },now+1,zone) }
        rejects { CompositeTargetRevision.replay(r,pack.copy(version=pack.version+"-changed"),h,now+1,zone) }
        rejects { CompositeTargetRevision.replay(r,pack,h,now+1,ZoneId.of("UTC")) }
        rejects { CompositeTargetRevision.replay(r,pack,h,now+AmbitionAdoption.REVIEW_MILLIS+1,zone) }
        rejects { CompositeTargetRevision.replay(r.copy(revisedPhrase=phrase),pack,h,now+1,zone) }
        assertEquals(r,CompositeTargetRevision.replay(r,pack,h,now+2,zone))
    }
}
