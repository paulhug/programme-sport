package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ManualSessionContributionPrivacyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val phrase="Programme de musculation : 25 tractions (actuellement 6)"
    private fun goal(body:Boolean=false):Goal {
        val text=if(body) "$phrase ; développé couché 140 kg (actuellement 60 kg) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio" else phrase
        return Goal("ambition-123e4567-e89b-12d3-a456-426614174020",text,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,now-10000,now-10000,ambitionConfiguration=AmbitionProtocols.configure(text,pack,emptyList()))
    }
    private fun original():Activity {
        val step=Step("pull","pullup",Block.MAIN,1,reps=6,rest=0,instruction="Tractions propres réellement saisies.",purpose="Travail enregistré.")
        var session=SessionReducer.start("manual-session",Plan("recorded","Séance manuelle","strength",listOf(step)),now-5000)
        session=SessionReducer.apply(session,Action("set",session.id,ActionKind.VALIDATE,now-4000,1000,"boot",
            SetResult("result",step.id,"pullup",Block.MAIN,1,now-4000,Load(LoadKind.BODYWEIGHT),reps=6,rir=3,techniqueOk=true)))
        session=SessionReducer.apply(session,Action("ready",session.id,ActionKind.READY,now-3000,2000,"boot"))
        session=SessionReducer.apply(session,Action("finish",session.id,ActionKind.FINISH,now-2000,3000,"boot"))
        return SessionReducer.activity(session,zone.id)
    }
    private fun entry(kind:String,id:String,payload:String)=Entry("$kind-$id",id,kind,now,now,zone.id,payload)
    private fun base(body:Boolean=false)=listOf(entry("goal",goal(body).id,Codec.json.encodeToString(goal(body))),
        entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))
    private fun proof(a:Activity):Entry {
        val raw=RawActivityObservation("manual:${a.id}",a,application="Programme Sport",receivedAt=now)
        return entry("raw_activity",raw.id,Codec.json.encodeToString(raw)).copy(source="manual",sourceId=raw.id)
    }
    private fun read(before:List<Entry>,after:List<Entry>,authorized:Boolean?=null):SessionAmbitionContributions.Reading {
        fun facts(e:List<Entry>)=if(authorized==null) AmbitionAdoption.facts(pack,e,now) else PathFacts.authorized(pack,e,now,authorized)
        return SessionAmbitionContributions.read(facts(before),facts(after),"manual-session",zone)
    }
    @Test fun provedManualPublicationFeedsTheActualSportBilanWithoutAHealthGrant() {
        val original=original();val proof=proof(original);val canonical=original.copy(rawObservationIds=setOf(proof.entity))
        val before=base();val after=before+proof+entry("activity",canonical.id,Codec.json.encodeToString(canonical))
        val r=read(before,after)
        assertFalse("Le seul marqueur de transport manuel prouvé n’est pas une origine Santé.",r.activityHealthSensitive)
        assertFalse(r.modelFacts(false).isEmpty())
        assertTrue(r.modelFacts(false).any {it.contains("6 répétitions")})
        assertEquals(canonical,r.afterActivity);assertEquals(setOf(proof.entity),r.afterActivity!!.rawObservationIds)
        assertEquals(canonical,Codec.json.decodeFromString<Activity>(after.single {it.kind=="activity"}.payload))
    }
    @Test fun missingUnknownHealthOrMixedProvenanceStillWithholdsAutomaticFacts() {
        val original=original();val proof=proof(original);val canonical=original.copy(rawObservationIds=setOf(proof.entity))
        val health=canonical.copy(sources=canonical.sources+Source(Origin.IMPORTED,"Nom manuel trompeur","health",now,SourceDataDomain.HEALTH))
        for((a,raw) in listOf(canonical to emptyList(),canonical.copy(rawObservationIds=setOf("unknown")) to listOf(proof),
            health to listOf(proof),canonical to listOf(proof.copy(deleted=true,payload="null")))) {
            val r=read(base(),base()+raw+entry("activity",a.id,Codec.json.encodeToString(a)))
            assertTrue(r.activityHealthSensitive);assertTrue(r.modelFacts(false).isEmpty())
            assertEquals(a,r.afterActivity)
        }
    }
    @Test fun aPublicManualActivityNeverOpensTheBodyPartOfACompositeWithoutConsent() {
        val original=original();val proof=proof(original);val canonical=original.copy(rawObservationIds=setOf(proof.entity))
        val before=base(true);val after=before+proof+entry("activity",canonical.id,Codec.json.encodeToString(canonical))
        val r=read(before,after)
        assertEquals(6,r.ambitions.single().rows.size)
        assertTrue(r.modelFacts(false).isEmpty());assertTrue(r.modelFacts(true).isEmpty())
        val allowed=read(before,after,true)
        assertTrue(allowed.modelFacts(false).isEmpty())
        assertFalse(allowed.modelFacts(true).isEmpty())
        assertTrue(allowed.modelFacts(true).all {it.startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER)})
        assertTrue(read(before,after,false).modelFacts(true).isEmpty())
    }
    @Test fun authorizationUsesTheOriginalFileProofWithoutRepublishingItsRawPayload() {
        val original=original().copy(sources=listOf(Source(Origin.IMPORTED,"Fichier volontaire","tcx:fixture:0",now-5000)))
        val raw=RawActivityObservation("tcx:fixture:0",original,application="Fichier TCX",receivedAt=now)
        val proof=entry("raw_activity",raw.id,Codec.json.encodeToString(raw)).copy(source="tcx",sourceId=raw.id)
        val canonical=original.copy(rawObservationIds=setOf(raw.id))
        val before=base()+proof
        val after=before+entry("activity",canonical.id,Codec.json.encodeToString(canonical))
        val authorized=PathFacts.authorized(pack,after,now,false)
        assertTrue(authorized.journal.entries.none {it.kind=="raw_activity"})
        val conservative=SessionAmbitionContributions.read(PathFacts.authorized(pack,before,now,false),authorized,canonical.id,zone)
        assertTrue(conservative.activityHealthSensitive)
        val r=SessionAmbitionContributions.fromRevision(pack,after,null,canonical.id,now,zone,false)
        assertFalse(r.activityHealthSensitive);assertFalse(r.modelFacts(false).isEmpty())
        assertTrue(r.provenanceSources.any {it.kind=="raw_activity" && it.id==raw.id && it.revision==proof.id})
        assertEquals(canonical,r.afterActivity)
        val manual=original();val manualProof=proof(manual)
        val manualCanonical=manual.copy(rawObservationIds=setOf(manualProof.entity))
        val manualRead=SessionAmbitionContributions.fromRevision(pack,base()+manualProof+
            entry("activity",manualCanonical.id,Codec.json.encodeToString(manualCanonical)),null,manualCanonical.id,now,zone,false)
        assertFalse(manualRead.modelFacts(false).isEmpty())
    }

    @Test fun beforeAndAfterUseTheirActualCurrentProofsAndNeverDeclassifyAnOldHealthSource() {
        val original=original();val proof=proof(original);val public=original.copy(rawObservationIds=setOf(proof.entity))
        val health=public.copy(sources=public.sources+Source(Origin.IMPORTED,"Origine Santé",at=now, dataDomain=SourceDataDomain.HEALTH))
        val before=base()+proof+entry("activity",health.id,Codec.json.encodeToString(health))
        val after=base()+proof+entry("activity",public.id,Codec.json.encodeToString(public.copy(corrected=true)))
        val r=read(before,after)
        assertTrue(r.activityHealthSensitive);assertTrue(r.modelFacts(false).isEmpty())
        assertEquals(health,r.beforeActivity)
        val previous=before.single {it.kind=="activity"}
        val current=after.single {it.kind=="activity"}.copy(id="new-manual-head",recorded=now+1,supersedes=previous.id)
        val currentHeads=after.filterNot {it.kind=="activity"}+current
        val authorized=SessionAmbitionContributions.fromRevision(pack,currentHeads,previous,public.id,now+1,zone,false)
        assertNull(authorized.beforeActivity) // the Health payload was withheld before comparison
        assertTrue(authorized.activityHealthSensitive)
        assertTrue(authorized.modelFacts(false).isEmpty())
    }
}
