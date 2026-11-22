package com.programmesport.experience.chapters
import com.programmesport.experience.copilot.SelfWorld
import org.junit.Assert.assertEquals
object CompareRaw {
 @JvmStatic fun main(args:Array<String>) {
  val method=ChaptersBenchmarkTest::class.java.getDeclaredMethod("denseWorld",Int::class.javaPrimitiveType).apply {isAccessible=true}
  for(n in listOf(36,2000,10000)) {
   val w=method.invoke(ChaptersBenchmarkTest(),n) as SelfWorld
   var t=System.nanoTime();val coldBefore=BaselineChapters.book(w);val coldBeforeNs=System.nanoTime()-t
   t=System.nanoTime();val coldAfter=Chapters.book(w);val coldAfterNs=System.nanoTime()-t
   assertEquals(coldBefore,coldAfter)
   repeat(3) {assertEquals(BaselineChapters.book(w),Chapters.book(w))}
   val before=ArrayList<Long>();val after=ArrayList<Long>()
   repeat(12) { i ->
    fun old(){val b=System.nanoTime();BaselineChapters.book(w);before+=System.nanoTime()-b}
    fun new(){val b=System.nanoTime();Chapters.book(w);after+=System.nanoTime()-b}
    if(i%2==0){old();new()}else{new();old()}
   }
   val bean=java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
   bean.isThreadAllocatedMemoryEnabled=true
   val id=Thread.currentThread().threadId()
   val oldBytes=ArrayList<Long>();val newBytes=ArrayList<Long>()
   repeat(5) {
    var begin=bean.getThreadAllocatedBytes(id);BaselineChapters.book(w);oldBytes+=bean.getThreadAllocatedBytes(id)-begin
    begin=bean.getThreadAllocatedBytes(id);Chapters.book(w);newBytes+=bean.getThreadAllocatedBytes(id)-begin
   }
   println("ALLOC_HOST_ONLY n=$n baseline_bytes=$oldBytes after_bytes=$newBytes sports=${w.facts.map {it.sport}.distinct().size}")
   println("RAW_HOST_ONLY n=$n first_before_ns=$coldBeforeNs first_after_ns=$coldAfterNs before_ns=$before after_ns=$after median_before_ns=${before.sorted()[6]} median_after_ns=${after.sorted()[6]}")
  }
 }
}
