package com.programmesport.experience.chapters
import com.programmesport.experience.copilot.SelfWorld
object C18RawProfile {
 @JvmStatic fun main(args:Array<String>) {
  val method=ChaptersBenchmarkTest::class.java.getDeclaredMethod("denseWorld",Int::class.javaPrimitiveType).apply {isAccessible=true}
  val w=method.invoke(ChaptersBenchmarkTest(),10000) as SelfWorld
  val count=args.firstOrNull()?.toInt()?:100
  val t=System.nanoTime()
  repeat(count) {val b=Chapters.book(w);check(b.years.size==6);check(b.years.sumOf {it.months.size}==61)}
  println("RAW book count=$count total_ns=${System.nanoTime()-t} facts=${w.facts.size}")
 }
}
