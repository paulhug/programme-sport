package com.programmesport.experience.training

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.programme.SessionAmbitionContributions
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SessionContributionScenesTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone=ZoneId.of("Europe/Paris")
    private val goal=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",
        "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio",
        null,"free",null,"",1.0,null,GoalStatus.ACTIVE,now-10000,now-10000)
    private fun current():Activity {
        val step=Step("bench","bench",Block.MAIN,1,reps=5,load=Load(LoadKind.PAIR,20.0,"dumbbells"),rest=0,
            instruction="Série réellement enregistrée.",purpose="Repère de séance.")
        var s=SessionReducer.start("source",Plan("recorded","Séance","strength",listOf(step)),now-5000)
        s=SessionReducer.apply(s,Action("set",s.id,ActionKind.VALIDATE,now-4000,1000,"boot",
            SetResult("actual",step.id,"bench",Block.MAIN,1,now-4000,step.load,reps=5,rir=4,rpe=6.0,techniqueOk=true)))
        s=SessionReducer.apply(s,Action("ready",s.id,ActionKind.READY,now-3000,2000,"boot"))
        s=SessionReducer.apply(s,Action("finish",s.id,ActionKind.FINISH,now-2000,3000,"boot"))
        return SessionReducer.activity(s,zone.id)
    }
    private fun heads(a:Activity?=null):List<Entry> {
        fun e(kind:String,id:String,payload:String)=Entry("$kind-$id",id,kind,now-1000,now,zone.id,payload)
        return listOf(e("goal",goal.id,Codec.json.encodeToString(goal)),e("settings","settings",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))+
            listOfNotNull(a?.let {e("activity",it.id,Codec.json.encodeToString(it))})
    }
    @Test fun recordedPairLoadAndDeclaredStartNeverShareInventedUnitsOrDates() {
        val a=current()
        val read=SessionAmbitionContributions.read(AmbitionAdoption.facts(pack,heads(),now),AmbitionAdoption.facts(pack,heads(a),now),a.id,zone)
        val scene=SessionContributionScenes.read(read)
        assertEquals(6,scene.sections.single().rows.size)
        val bench=scene.sections.single().rows.single {it.key.endsWith(":bench")}
        assertTrue(bench.afterFr,bench.afterFr.contains("kg par main"))
        assertTrue(bench.afterFr.contains("estimation"))
        assertTrue(bench.beforeFr.contains("aucun repère"))
        assertTrue(bench.declaredFr!!.contains("60 kg"));assertFalse(bench.declaredFr!!.contains("par main"))
        assertTrue(bench.declaredFr!!.contains("Sans date"))
        assertEquals("source",bench.sources.single().parent!!.id)
        assertTrue(scene.sections.single().rows.filter {it.key.startsWith("GRIP") ||it.key.startsWith("BODY_WEIGHT")}.all {it.statusFr=="Non mesuré dans cette séance."})
    }
    @Test fun deletingTheSourceChangesTheSceneToWithdrawalWithoutARegressionClaim() {
        val a=current();val before=heads(a);val removed=before.map {if(it.kind=="activity")it.copy(id="deleted",deleted=true)else it}
        val read=SessionAmbitionContributions.read(AmbitionAdoption.facts(pack,before,now),AmbitionAdoption.facts(pack,removed,now),a.id,zone)
        val scene=SessionContributionScenes.read(read)
        assertTrue(scene.outcomeFr.contains("retirée"))
        val bench=scene.sections.single().rows.single {it.key.endsWith(":bench")}
        assertEquals("Repère retiré, pas une baisse de capacité.",bench.statusFr)
        assertTrue(bench.afterFr.contains("aucun nouveau repère"))
        assertTrue(bench.sources.isNotEmpty())
    }
}
