package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId

/** The unchanged synthetic C14 world, shared by acceptance and opt-in diagnostics. No Room or network. */
internal fun nativeDigitalBodyC14World(): SelfWorld {
    val pack=ContentPack.load()
    val anatomy=TodayAnatomy.shared.catalog
    val exercise=pack.exercises.first {anatomy[it.id]?.muscles?.containsValue(MuscleRole.PRIMARY)==true &&
        !it.type.lowercase().contains("mobil") && it.families.none {family->family.lowercase().contains("mobil")}}
    val now=1_800_000_000_000L
    val activities=(1..73).map {index->
        val at=now-index*10L*86_400_000L
        Activity("SYNTHETIC-C14-$index","strength",at,"UTC",duration=600,
        sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=at)),
        sets=(1..3).map {set->SetResult("SYNTHETIC-$index-$set","synthetic-step",exercise.id,Block.MAIN,
            set,at+set,Load(LoadKind.BODYWEIGHT),reps=8,techniqueOk=true)})
    } + Activity("SYNTHETIC-C14-current","strength",now-86_400_000L,"UTC",duration=600,
        sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=now-86_400_000L)),sets=listOf(SetResult("SYNTHETIC-current-set","synthetic-step",exercise.id,Block.MAIN,
        1,now-86_400_000L,Load(LoadKind.BODYWEIGHT),reps=8,techniqueOk=true)))
    val sessions=activities.map {a->Session(a.id,Plan("SYNTHETIC-plan-${a.id}","SYNTHETIC", "strength",emptyList()),
        a.at,null,stage=Stage.COMPLETE,actual=a.sets,finished=a.at+600_000L)}
    return SelfWorld(activities=activities,sessions=sessions,pack=pack,anatomy=anatomy,now=now,zone=ZoneId.of("UTC"))
}
