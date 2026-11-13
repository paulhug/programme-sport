import org.junit.runner.JUnitCore
import org.junit.runner.Request
fun main() {
 val r=JUnitCore().run(Request.method(com.programmesport.regional.RegionalOpenMapTilesTest::class.java,"unrelatedPoiNamesCannotConsumeTheLocalPlaceLabelBudget"))
 println("run="+r.runCount+" failures="+r.failureCount+" ignored="+r.ignoreCount);r.failures.forEach { println(it.trace) };check(r.wasSuccessful())
}
