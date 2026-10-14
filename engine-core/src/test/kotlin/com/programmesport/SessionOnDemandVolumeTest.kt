package com.programmesport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Relevé réel des séances produites par le checkpoint 42, et contre-épreuves
 * de volume et de compléments. Les plafonds du moteur ne sont pas modifiés.
 */
class SessionOnDemandVolumeTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val samples = listOf(20, 45, 90, 120, 180)

    private fun goal(id: String, quality: String) = Goal(
        id, id, quality, "general_$quality",
        null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now,
    )

    private fun exposure(id: String, exercise: String, daysAgo: Long, reps: Int) = Activity(
        id, "strength", now - daysAgo * day, "dos", duration = 240000,
        sources = listOf(Source(Origin.MANUAL, "test", at = now - daysAgo * day)),
        sets = (1..3).map { n ->
            SetResult(
                "$id-$n", "$id-main", exercise, Block.MAIN, n, now - daysAgo * day,
                Load(LoadKind.BODYWEIGHT), reps = reps, techniqueOk = true,
            )
        },
        planned = mapOf("$id-main" to 3),
    )

    private fun input(
        activities: List<Activity> = emptyList(),
        goals: List<Goal> = listOf(goal("run", "run")),
        pain: List<Pain> = emptyList(),
        confirmEquipment: Boolean = true,
    ) = Input(
        activities,
        goals,
        pain,
        pack.equipment.map { it.copy(confirmed = confirmEquipment) },
        Settings(),
        emptyList(),
        false,
        false,
        emptyList(),
    )

    private fun propose(
        kind: SessionKind,
        minutes: Int,
        activities: List<Activity> = emptyList(),
        goals: List<Goal> = listOf(goal("run", "run")),
        pain: List<Pain> = emptyList(),
        confirmEquipment: Boolean = true,
    ) = SessionOnDemand.propose(
        pack,
        input(activities, goals, pain, confirmEquipment),
        now,
        SessionOnDemandRequest(kind, minutes, at = now),
    )

    private fun catalogMain(exercise: String): Step? =
        pack.templates.flatMap { it.steps }.firstOrNull { it.block == Block.MAIN && it.exercise == exercise }

    private data class Row(
        val exercise: String,
        val block: String,
        val order: Int,
        val passages: Int,
        val sets: Int,
        val repsEach: String,
        val totalReps: Int,
        val restSeconds: Int,
        val load: String,
        val qualities: String,
        val zones: String,
        val catalogSets: Int,
    )

    private fun rows(plan: Plan): List<Row> {
        val grouped = plan.steps.groupBy { it.block to it.exercise }
        return grouped.entries.map { (key, steps) ->
            val first = steps.first()
            val exercise = pack.exercises.firstOrNull { it.id == first.exercise }
            val repsEach = steps.map { it.reps?.toString() ?: "${it.seconds ?: 0}s" }.distinct().joinToString("/")
            val totalReps = steps.sumOf { step ->
                val dose = step.reps ?: 0
                dose * step.sets * (if (step.perSide) 2 else 1)
            }
            Row(
                exercise = first.exercise,
                block = key.first.name,
                order = plan.steps.indexOfFirst { it.exercise == first.exercise && it.block == first.block },
                passages = steps.size,
                sets = steps.sumOf { it.sets },
                repsEach = repsEach,
                totalReps = totalReps,
                restSeconds = steps.sumOf { it.rest * (it.sets - 1).coerceAtLeast(0) },
                load = steps.map { it.load.kind.name + (it.load.kg?.let { kg -> " $kg" } ?: "") }.distinct().joinToString("/"),
                qualities = exercise?.transfers?.keys?.sorted()?.joinToString(" ").orEmpty(),
                zones = exercise?.zones?.sorted()?.joinToString(" ").orEmpty(),
                catalogSets = catalogMain(first.exercise)?.sets ?: 0,
            )
        }.sortedBy { it.order }
    }

    private fun blockMinutes(plan: Plan, block: Block): Int =
        Coach.estimateMinutes(plan.copy(steps = plan.steps.filter { it.block == block })).let { minutes ->
            if (plan.steps.none { it.block == block }) 0 else minutes
        }

    private fun section(title: String, proposal: SessionOnDemandProposal, budget: Int): String {
        val plan = proposal.plan?.plan
        if (plan == null) {
            return "## $title\n\nRefus : ${proposal.blockers.joinToString(" | ")}\n"
        }
        val estimated = proposal.plan!!.estimatedMinutes
        val table = rows(plan).joinToString("\n") { row ->
            "| ${row.order} | ${row.block} | ${row.exercise} | ${row.passages} | ${row.sets} | ${row.catalogSets} | ${row.repsEach} | ${row.totalReps} | ${row.restSeconds} | ${row.load} | ${row.qualities} | ${row.zones} |"
        }
        val notices = proposal.notices.joinToString(" ; ").ifBlank { "(aucune)" }
        return """
            ## $title

            Durée demandée $budget min, durée calculée $estimated min, écart ${budget - estimated} min.
            Échauffement ${blockMinutes(plan, Block.WARMUP)} min, travail principal ${blockMinutes(plan, Block.MAIN)} min, tronc ${blockMinutes(plan, Block.CORE)} min, mobilité ${blockMinutes(plan, Block.MOBILITY)} min, retour au calme ${blockMinutes(plan, Block.COOLDOWN)} min.
            Étapes difficiles : ${plan.steps.count { it.hard }}. Nom : ${plan.name}.

            | ordre | bloc | exercice | passages | séries | séries catalogue | répétitions ou durée | répétitions totales | repos comptés (s) | charge | qualités | zones |
            | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
            $table

            Notices : $notices

        """.trimIndent() + "\n"
    }

    @Test
    fun `representative sessions and the duration range are measured without changing the ceilings`() {
        val report = StringBuilder()
        report.append("# Relevé des doses — checkpoint 42\n\n")
        samples.forEach { minutes ->
            report.append(section("Force $minutes min sans historique", propose(SessionKind.STRENGTH, minutes), minutes))
        }
        val history = listOf(exposure("h-push", "pushup", 3, 6), exposure("h-pull", "pullup", 3, 3))
        report.append(section("Force 90 min avec expositions récentes", propose(SessionKind.STRENGTH, 90, history), 90))
        val recentSquat = (1..6).map { exposure("sq$it", "squat", it.toLong(), 8) }
        report.append(section("Force 180 min après six séances de squat", propose(SessionKind.STRENGTH, 180, recentSquat, listOf(goal("legs", "legs"))), 180))
        listOf(SessionKind.RUN, SessionKind.MOBILITY, SessionKind.CALISTHENICS).forEach { kind ->
            listOf(20, 45, 90, 180).forEach { minutes ->
                report.append(section("${kind.name} $minutes min", propose(kind, minutes), minutes))
            }
        }
        report.append("## Balayage force 10..180 sans historique\n\n")
        report.append("| demandé | calculé | écart | passages max | séries max d'un exercice | complément | refus |\n| --- | --- | --- | --- | --- | --- | --- |\n")
        var previousPassages = -1
        val transitions = mutableListOf<String>()
        for (minutes in 10..180) {
            val proposal = propose(SessionKind.STRENGTH, minutes)
            val plan = proposal.plan?.plan
            if (plan == null) {
                report.append("| $minutes | — | — | — | — | — | ${proposal.blockers.joinToString(" / ")} |\n")
                continue
            }
            val mains = plan.steps.filter { it.block == Block.MAIN }
            val passages = mains.groupBy { it.exercise }.values.maxOf { it.size }
            val maxSets = mains.groupBy { it.exercise }.values.maxOf { steps -> steps.sumOf { it.sets } }
            val supplement = plan.steps.any { it.id.startsWith("od-supp-") }
            if (passages != previousPassages) {
                transitions += "$minutes min → $passages passage(s)"
                previousPassages = passages
            }
            report.append("| $minutes | ${proposal.plan!!.estimatedMinutes} | ${minutes - proposal.plan!!.estimatedMinutes} | $passages | $maxSets | $supplement |  |\n")
        }
        report.append("\nChangements de passages : ${transitions.joinToString(" ; ")}\n")
        val file = File("engine-core/build/reports/session-dose-survey.md")
        file.parentFile.mkdirs()
        file.writeText(report.toString())
        val anchor = propose(SessionKind.STRENGTH, 45)
        assertTrue(anchor.blockers.joinToString(" | "), anchor.plan != null)
        assertTrue(file.length() > 0)
    }

    @Test
    fun `without history a long request does not stack the same moderate exercise far beyond the catalog`() {
        val lines = mutableListOf<String>()
        var disproportionate = false
        samples.forEach { minutes ->
            val proposal = propose(SessionKind.STRENGTH, minutes)
            val plan = proposal.plan?.plan
            if (plan == null) {
                lines += "$minutes min : refus ${proposal.blockers.joinToString(" | ")}"
                return@forEach
            }
            rows(plan).filter { it.block == "MAIN" }.forEach { row ->
                val ratio = if (row.catalogSets == 0) 0 else row.sets / row.catalogSets
                lines += "$minutes min ${row.exercise} : ${row.passages} passages, ${row.sets} séries (catalogue ${row.catalogSets}), ${row.totalReps} répétitions, repos ${row.restSeconds}s, ${row.load}"
                if (row.passages > 1 || row.sets > row.catalogSets) disproportionate = true
            }
        }
        assertFalse(
            "Sans historique, la composition dépasse la dose catalogue ou répète un exercice dans la même séance.\n" + lines.joinToString("\n"),
            disproportionate,
        )
    }

    @Test
    fun `a late core supplement does not reject the whole session when the shoulder is already restricted`() {
        val pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")))
        val proposal = propose(SessionKind.STRENGTH, 45, pain = pain)
        val plan = proposal.plan?.plan
        val present = plan?.steps?.map { it.exercise }?.distinct().orEmpty()
        assertTrue(
            "Une douleur d'épaule doit laisser les exercices compatibles. Bloqueurs : ${proposal.blockers}. Exercices : $present",
            proposal.blockers.isEmpty() && plan != null && plan.steps.any { it.exercise == "squat" },
        )
        assertTrue(
            "Le complément ajouté après le filtre de douleur ne doit pas réintroduire l'épaule. Exercices : $present",
            plan!!.steps.none { step ->
                val zones = pack.exercises.firstOrNull { it.id == step.exercise }?.zones.orEmpty()
                BodyLocation.affects("epaule", zones)
            },
        )
    }

    @Test
    fun `missing equipment is not reintroduced by a supplement`() {
        val proposal = propose(SessionKind.STRENGTH, 90, confirmEquipment = false)
        val plan = proposal.plan?.plan
        assertTrue(proposal.blockers.joinToString(" | "), plan != null)
        val equipped = plan!!.steps.filter { step ->
            pack.exercises.firstOrNull { it.id == step.exercise }?.equipment.orEmpty().isNotEmpty()
        }.map { it.exercise }
        assertTrue("Complément ou étape avec matériel : $equipped", equipped.isEmpty())
    }
}
