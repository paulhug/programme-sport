import org.junit.runner.JUnitCore
import org.junit.runner.Request
fun main() {
 val r=JUnitCore().run(Request.method(com.programmesport.regional.RegionalMapTest::class.java,"processDeathKeepsTheLastValidatedPair"))
 println("run="+r.runCount+" failures="+r.failureCount+" ignored="+r.ignoreCount);r.failures.forEach { println(it.trace) };check(r.wasSuccessful())
}
