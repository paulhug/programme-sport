import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import kotlinx.serialization.encodeToString

fun main() {
    val pack = ContentPack.load()
    val now = 1_800_000_000_000L
    val p = pack.tests.single { it.id == "run_marathon_42195" }
    val test = TestResult("d43-result-${p.id}", p.id, 7200.0, now - 1000, true, true,
        context = "standardized", version = p.version, attempt = "d43-result-${p.id}", seconds = 7200.0,
        distanceM = p.guided!!.distanceM, lowerIsBetter = true,
        conditions = BenchmarkConditions("SYNTHETIC measured flat route", warmupDose = 1,
            course = BenchmarkCourse("road", true, true, 300, 390)))
    for (variant in 0..3) {
        val equipment = if (variant and 1 != 0) pack.equipment.map { it.copy(confirmed = true) } else pack.equipment
        val entries = if (variant and 2 != 0) listOf(Entry("d43-revision-${test.id}", test.id, "test", test.at,
            now, "UTC", Codec.json.encodeToString(test))) else emptyList()
        val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), equipment,
            Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })),
            tests = listOf(test), entries = entries), now, "d43-synthetic-revision", true)
        val project = CheminProjector.project(AmbitionUnderstanding.understand("Courir un marathon en 3 h 15"), facts)
        println("VARIANT $variant confirmed=${variant and 1 != 0} canonical=${variant and 2 != 0} seal=${project.seal} sessions=${project.sessions.size}")
        println("REASONS ${project.reasonsFr}")
        println("LIMITS ${project.limitsFr}")
        println("OFFERS ${PathMethods.evaluate(project.requirements, facts).map { Triple(it.requirementIds, it.plans.size, it.blockersFr) }}")
    }
}
