import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import com.programmesport.chemin.c6.*
import kotlinx.serialization.encodeToString
import java.time.Instant

fun main() {
    val test = D41UltraMethodsTest()
    val fixture = test.javaClass.getDeclaredMethod("fixture", Int::class.javaPrimitiveType).apply { isAccessible = true }
    val pair = fixture.invoke(test, 180) as Pair<*, *>
    val requirement = pair.first as PathRequirement
    val base = pair.second as PathFacts
    val pack = ContentPack.load()
    val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    for (minutes in listOf(60, 75)) {
        val history = Activity("second-real-easy", "run", at - 4 * 86_400_000L, "UTC", duration = 3600, rpe = 4.0, sources = emptyList())
        val support = Activity("future-support", "run", at + 86_400_000L, "UTC", duration = minutes * 60L,
            rpe = 3.0, sources = emptyList(), state = ActivityState.PLANNED)
        val second = support.copy(id = "second-future-support", at = at + 2 * 86_400_000L)
        val rows = listOf(history, support, second).map { a -> Entry("revision-${a.id}", a.id, "activity", a.at, at - 500, "UTC", Codec.json.encodeToString(a)) }
        val facts = AmbitionAdoption.facts(pack, base.journal.entries + rows, at)
        val offer = D41UltraMethods.evaluate(requirement, facts)
        println("SUPPORT $minutes x2 admitted=${D41UltraMethods.inputsAdmitted(offer.method!!, facts)} seal=${offer.seal}")
        println("BLOCKERS ${offer.blockersFr}")
        println("PLANS ${offer.plans.map { p -> p.steps.filter { it.exercise == "run" }.sumOf { it.seconds!! * it.sets } }}")
        println("ACTUAL ${UltraRunning.actualRuns(facts.journal.input, at).map { it.first.id to it.second }}")
    }
}
