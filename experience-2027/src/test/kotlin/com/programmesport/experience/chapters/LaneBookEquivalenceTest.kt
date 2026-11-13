package com.programmesport.experience.chapters
import com.programmesport.*
import com.programmesport.experience.copilot.SelfWorld
import java.time.*
import org.junit.Assert.*
import org.junit.Test
class LaneBookEquivalenceTest {
 @Test fun repeatedRawAndTrimmedUnknownSportsKeepEveryFigureMomentAndUnknownExactly() {
  val sports=listOf("run"," RUN ","trail","course","walk","randonnee","randonnée","hike","ruck","bike","vélo","cycling","mtb","swim","row","natation","strength","hyrox","crossfit","climb","bloc","mobility","yoga","karaté","mma","boxe","future-sport","", " UNKNOWN ")
  val zone=ZoneId.of("Europe/Paris");val now=LocalDate.of(2026,11,4).atTime(12,0).atZone(zone).toInstant().toEpochMilli()
  val activities=(0 until 700).map {i->val at=now-i*86400000L
   Activity("a-$i",sports[i%sports.size],at,zone.id,if(i%3==0)null else (i+1).toLong(),if(i%4==0)null else i.toDouble(),sources=listOf(Source(Origin.MANUAL,"synthetic",at=at))) }
  val w=SelfWorld(activities,now=now,zone=zone)
  assertEquals(ReferenceChapters.book(w),Chapters.book(w))
  assertTrue(Chapters.book(w).years.sumOf {it.chapter.figures.unknownDuration}>0)
 }
}
