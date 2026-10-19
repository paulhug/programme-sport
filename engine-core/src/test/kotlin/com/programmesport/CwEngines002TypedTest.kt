package com.programmesport

import com.programmesport.CwEngines002Scenarios.NOW
import com.programmesport.CwEngines002Scenarios.pack
import com.programmesport.SportReasons.Code
import com.programmesport.SportReasons.Kind
import com.programmesport.StepPrescriptions.Effort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * CW-ENGINES-002 — chemins TYPÉS : sur toute la matrice [CwEngines002Scenarios],
 * 1) les API `explain` / `proposeExplained` rendent exactement la sortie historique ;
 * 2) chaque phrase historique a UNE raison typée, dans le même ordre ;
 * 3) une raison de refus n'est jamais une information, un avis n'est jamais un refus ;
 * 4) chaque étape d'un plan produit par un moteur porte rôle ET effort connus.
 */
class CwEngines002TypedTest {
    private val S = CwEngines002Scenarios

    private val explainedRecord by lazy {
        S.recordAll(
            propose = { c, r -> SessionOnDemand.proposeExplained(pack, c.input, NOW, r.request, c.tests).proposal },
            run = { c, k, b -> RunSessionsOnDemand.explain(pack, c.input, c.tests, NOW, k, b).report },
            multi = { c, k, b, t -> MultisportOnDemand.explain(pack, c.input, NOW, k, b, sessionType = t).report },
            hyrox = { c -> HyroxPrograms.explain(pack, c.input, NOW).report },
        )
    }

    @Test
    fun `explained paths render exactly the legacy output on the whole matrix`() {
        val legacy = S.recordAll()
        assertEquals(legacy.keys, explainedRecord.keys)
        legacy.forEach { (k, v) -> assertEquals("scénario $k", v, explainedRecord.getValue(k)) }
    }

    private data class Row(val key: String, val refusals: List<SportReasons.Reason>, val notices: List<SportReasons.Reason>,
                           val blockers: List<String>, val legacyNotices: List<String>, val plan: Plan?, val intents: Map<String, StepPrescriptions.Intent>,
                           val prescriptions: List<StepPrescriptions.Prescription>)

    private val rows: List<Row> by lazy {
        buildList {
            for (c in S.contexts) {
                for (r in S.requests) {
                    val x = SessionOnDemand.proposeExplained(pack, c.input, NOW, r.request, c.tests)
                    add(Row("propose/${c.id}/${r.id}", x.refusals, x.notices, x.proposal.blockers, x.proposal.notices, x.proposal.plan?.plan, x.intents, x.prescriptions))
                }
                for (k in RunSessionsOnDemand.Kind.entries) for (b in listOf(30, 60)) {
                    val x = RunSessionsOnDemand.explain(pack, c.input, c.tests, NOW, k, b)
                    add(Row("run/${c.id}/${k.name}/$b", x.refusals, x.notices, x.report.blockers, x.report.notices, x.report.plan, x.intents, x.prescriptions))
                }
                for (s in listOf(SessionKind.WALK, SessionKind.RUCK, SessionKind.BIKE, SessionKind.SWIM))
                    for (t in listOf(null) + MultisportOnDemand.MultisportSessionKind.entries) {
                        val x = MultisportOnDemand.explain(pack, c.input, NOW, s, 50, sessionType = t)
                        add(Row("multi/${c.id}/${s.name}/${t?.name}", x.refusals, x.notices, x.report.blockers, x.report.notices, x.report.plan, x.intents, x.prescriptions))
                    }
                val h = HyroxPrograms.explain(pack, c.input, NOW)
                add(Row("hyrox/${c.id}", h.refusals, h.notices, h.report.blockers, h.report.notes, h.report.plan, h.intents, h.prescriptions))
            }
        }
    }

    @Test
    fun `one typed reason per legacy sentence, same order`() {
        rows.forEach { r ->
            assertEquals("refus ${r.key}", r.blockers, r.refusals.map { it.legacyText })
            assertEquals("avis ${r.key}", r.legacyNotices, r.notices.map { it.legacyText })
        }
    }

    @Test
    fun `refusals and notices never swap kinds`() {
        rows.forEach { r ->
            r.refusals.forEach { assertTrue("${r.key} : ${it.code} dans les refus", it.kind == Kind.REFUSAL || it.kind == Kind.GUIDANCE || it.code == Code.RECOVERY_EXPLANATION) }
            r.notices.forEach { assertTrue("${r.key} : ${it.code} dans les avis", it.kind == Kind.ADJUSTMENT || it.kind == Kind.INFORMATION || it.kind == Kind.GUIDANCE) }
            if (r.plan == null) assertTrue("${r.key} : un refus sans cause", r.refusals.isNotEmpty())
            else assertTrue("${r.key} : plan ET refus", r.refusals.isEmpty())
        }
    }

    @Test
    fun `every engine step carries a known role and effort`() {
        rows.filter { it.plan != null }.forEach { r ->
            assertEquals(r.key, r.plan!!.steps.map { it.id }, r.prescriptions.map { it.stepId })
            r.prescriptions.forEach { p ->
                assertTrue("${r.key}/${p.stepId} : intention absente", p.fromEngine)
                assertTrue("${r.key}/${p.stepId} : effort inconnu", p.effort != Effort.UNKNOWN)
                if (p.pace != null) assertNotNull("${r.key}/${p.stepId} : allure sans base", p.pace!!.basis)
                // Une charge connue chiffrée dit son unité ; « poids du corps » est explicite.
                if (p.load.load.kind == LoadKind.BODYWEIGHT) assertEquals(StepPrescriptions.LoadConvention.BODYWEIGHT, p.load.convention)
                if (p.load.known && p.load.load.kg != null && p.load.load.kind != LoadKind.BODYWEIGHT && p.load.load.kind != LoadKind.BAND) assertEquals("kg", p.load.unit)
                if (p.load.load.kind == LoadKind.EQUIPMENT_UNKNOWN) assertFalse(p.load.known)
            }
        }
    }

    /** Preuve chiffrée pour la PR : nombre réel de scénarios et d'occurrences par code. */
    @Test
    fun `write code coverage report`() {
        val counts = (rows.flatMap { it.refusals } + rows.flatMap { it.notices }).groupingBy { "${it.engine}/${it.code}" }.eachCount().toSortedMap()
        val out = File("build/cw-engines-002/code-coverage.txt")
        out.parentFile.mkdirs()
        out.writeText(buildString {
            appendLine("scenarios=${rows.size} plans=${rows.count { it.plan != null }} refused=${rows.count { it.plan == null }}")
            appendLine("steps=${rows.sumOf { it.prescriptions.size }} reasons=${counts.values.sum()} distinctCodes=${counts.keys.map { it.substringAfter('/') }.toSet().size}/${Code.entries.size}")
            counts.forEach { (k, v) -> appendLine("$k=$v") }
            appendLine("unused=" + (Code.entries.map { it.name }.toSet() - counts.keys.map { it.substringAfter('/') }.toSet()).sorted())
        })
        // Table des codes observés : genre, actions proposées, faits renseignés (réels, matrice complète).
        val all = rows.flatMap { it.refusals + it.notices }
        File("build/cw-engines-002/code-table.md").writeText(buildString {
            appendLine("| Code | Genre | Moteurs | Occurrences | Actions | Faits renseignés |")
            appendLine("|---|---|---|---|---|---|")
            all.groupBy { it.code }.toSortedMap(compareBy { it.name }).forEach { (code, rs) ->
                val facts = rs.flatMap { r ->
                    r.facts.javaClass.declaredFields.filter { f -> f.isAccessible = true; val v = f.get(r.facts); v != null && !(v is Collection<*> && v.isEmpty()) }.map { it.name }
                }.toSortedSet()
                appendLine("| `${code.name}` | ${code.kind} | ${rs.map { it.engine }.toSortedSet().joinToString()} | ${rs.size} | ${rs.mapNotNull { it.alternative?.action }.toSortedSet().joinToString().ifEmpty { "—" }} | ${facts.joinToString().ifEmpty { "—" }} |")
            }
        })
        assertTrue(rows.isNotEmpty())
    }
}
