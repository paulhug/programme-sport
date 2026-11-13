package com.programmesport.experience.body
import com.programmesport.experience.chapters.ChaptersBenchmarkTest
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
object BodyEquivalence {
 @JvmStatic fun main(args:Array<String>) {
  val factory=ChaptersBenchmarkTest::class.java.getDeclaredMethod("denseWorld",Int::class.javaPrimitiveType).apply {isAccessible=true}
  var cases=0
  var dense:SelfWorld?=null
  for(n in listOf(36,2000,10000)) {
   val raw=factory.invoke(ChaptersBenchmarkTest(),n) as SelfWorld
   val w=raw.copy(pack=com.programmesport.ContentPack.load())
   if(n==10000)dense=raw
   val ids=w.pack!!.exercises.map {it.id}+"missing-exercise"
   val mixed=w.copy(sessions=w.sessions.mapIndexed { i,s -> s.copy(actual=s.actual.mapIndexed { j,r -> r.copy(exercise=ids[(i*3+j)%ids.size]) }) })
   for(world in listOf(w,mixed,mixed.copy(pack=null),w.copy(anatomy=null),mixed.copy(zone=ZoneId.of("Pacific/Auckland")))) {
    val windows=BodySpan.entries.map {BodyWindow.ending(it,world.today,DigitalBody.firstDay(world))}+
     (0L..61L).map {k->val end=world.today.plusDays(1).minusMonths(k);BodyWindow(BodySpan.MONTH,end,end.minusDays(30))}
    for(window in windows)for(layer in BodyLayer.entries.filter {it!=BodyLayer.DEMANDS})for(compare in listOf(false,true)) {
     val a=ReferenceDigitalBody.scene(world,layer,window,compare)
     val b=DigitalBody.scene(world,layer,window,compare)
     check(a.highlights.entries.toList()==b.highlights.entries.toList()) {"highlight order changed"}
     check(a==b) {"mismatch n=$n layer=$layer window=$window compare=$compare"};cases++
    }
   }
  }
  println("EXACT_SCENE_EQUIVALENCE cases=$cases")
  val w=dense!!;val win=BodyWindow.ending(BodySpan.ALL,w.today,DigitalBody.firstDay(w))
  repeat(15){ReferenceDigitalBody.scene(w,BodyLayer.LOAD,win,false);DigitalBody.scene(w,BodyLayer.LOAD,win,false)}
  val old=mutableListOf<Long>();val newer=mutableListOf<Long>()
  repeat(31){i->
   fun baseline(){val at=System.nanoTime();ReferenceDigitalBody.scene(w,BodyLayer.LOAD,win,false);old+=System.nanoTime()-at}
   fun candidate(){val at=System.nanoTime();DigitalBody.scene(w,BodyLayer.LOAD,win,false);newer+=System.nanoTime()-at}
   if(i%2==0){baseline();candidate()}else{candidate();baseline()}
  }
  println("HOST_RAW_LOAD_ALL baseline_median_ns=${old.sorted()[15]} candidate_median_ns=${newer.sorted()[15]} ratio=${newer.sorted()[15].toDouble()/old.sorted()[15]}")
 }
}
