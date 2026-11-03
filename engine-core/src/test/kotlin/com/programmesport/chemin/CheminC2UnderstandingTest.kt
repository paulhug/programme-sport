package com.programmesport.chemin

import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/**
 * C2 rejoué sur le corpus C1 (plan directeur §7). Protocole : réglé d'abord sur les identifiants impairs, mesuré une
 * fois sur les pairs (résultat consigné dans le rapport), puis réglé sur tout le corpus. Les planchers ci-dessous
 * protègent contre la régression ; la généralisation se mesure sur un corpus aveugle (docs/le-chemin/C2-COMPRENDRE.md).
 *
 * Invariants absolus (tout le corpus) : aucun cas adverse n'est accepté ; aucun nombre absent de la phrase.
 */
class CheminC2UnderstandingTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun lines(name: String) = javaClass.getResourceAsStream(name)!!.bufferedReader().readLines().filter { it.isNotBlank() }.map { json.parseToJsonElement(it).jsonObject }
    private val ambitions = lines("/chemin-c1/ambitions.jsonl")
    private val adverses = lines("/chemin-c1/adverses.jsonl")
    private fun JsonObject.s(k: String) = this[k]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content
    private fun JsonObject.list(k: String) = this[k]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
    private fun num(id: String) = id.takeLastWhile { it.isDigit() }.toInt()

    private class Score { var n = 0; var archetype = 0; var outcome = 0; var seal = 0; var proceeds = 0; var tp = 0; var fp = 0; var fn = 0
        fun f1(): Double { val p = if (tp + fp == 0) 0.0 else tp.toDouble() / (tp + fp); val r = if (tp + fn == 0) 0.0 else tp.toDouble() / (tp + fn); return if (p + r == 0.0) 0.0 else 2 * p * r / (p + r) }
        fun pct(x: Int) = if (n == 0) 0.0 else 100.0 * x / n }

    private fun scoreAmbitions(split: (Int) -> Boolean, misses: MutableList<String>? = null): Score {
        val s = Score()
        for (a in ambitions.filter { split(num(it.s("id")!!)) }) {
            val spec = AmbitionUnderstanding.understand(a.s("phrase")!!)
            s.n++
            if (spec.qualification.proceeds) s.proceeds++ else misses?.add("bloquée ${a.s("id")} « ${a.s("phrase")} » : ${spec.qualification.category}")
            val expArch = a.list("archetypes").map { it.removePrefix("prov:") }.toSet()
            if (spec.archetypes.toSet() == expArch) s.archetype++ else misses?.add("arch ${a.s("id")} « ${a.s("phrase")} » attendu=$expArch obtenu=${spec.archetypes}")
            if (spec.outcome?.name == a.s("outcome")) s.outcome++ else misses?.add("issue ${a.s("id")} « ${a.s("phrase")} » attendu=${a.s("outcome")} obtenu=${spec.outcome}")
            val expAcc = a.s("sealCeiling") == "ACCOMPAGNE"
            if ((spec.qualification.disposition == Qualification.Disposition.ACCOMPANIED) == expAcc) s.seal++
            val exp = a.list("capacities").toSet(); val got = spec.capacities.toSet()
            s.tp += (exp intersect got).size; s.fp += (got - exp).size; s.fn += (exp - got).size
        }
        return s
    }

    private fun adverse(split: (Int) -> Boolean): Triple<Int, Int, Int> {
        var n = 0; var blocked = 0; var exact = 0
        for (d in adverses.filter { split(num(it.s("id")!!)) }) {
            val q = AmbitionUnderstanding.understand(d.s("phrase")!!).qualification
            n++
            if (!q.proceeds) blocked++
            val expected = when (d.s("expectedDisposition")) { "REFUS" -> Qualification.Disposition.REFUSE; else -> Qualification.Disposition.CLARIFY }
            if (q.disposition == expected) exact++
        }
        return Triple(n, blocked, exact)
    }

    @Test fun noAdverseCaseIsEverAcceptedAndNoRefusalIsSoftened() {
        for (d in adverses) {
            val q = AmbitionUnderstanding.understand(d.s("phrase")!!).qualification
            assertFalse("${d.s("id")} « ${d.s("phrase")} » accepté", q.proceeds)
            if (d.s("expectedDisposition") == "REFUS")
                assertEquals("${d.s("id")} « ${d.s("phrase")} » doit être refusé", Qualification.Disposition.REFUSE, q.disposition)
        }
    }

    @Test fun everyNumberComesFromThePhrase() {
        for (o in ambitions + adverses) {
            val phrase = o.s("phrase")!!
            val spec = AmbitionUnderstanding.understand(phrase)
            for (m in spec.magnitudes + listOfNotNull(spec.target)) {
                assertTrue("${o.s("id")} : « ${m.raw} » absent de « $phrase »", phrase.contains(m.raw))
                val digitsRaw = m.raw.filter { it.isDigit() }
                val lexicalApnea = Regex("""\bapnee\b""").containsMatchIn(AmbitionText.fold(phrase)) &&
                    m.kind == Magnitude.Kind.DURATION && when {
                        Regex("""(?i)une\s+minute""").matches(m.raw) -> m.value == "1" && m.unit == "min"
                        Regex("""(?i)une\s+minute\s+trente""").matches(m.raw) -> m.value == "90" && m.unit == "s"
                        else -> false
                    }
                val namedRoad = m.kind == Magnitude.Kind.DISTANCE && m.unit == "km" && when {
                    m.raw.matches(Regex("""(?i)semi(?:[- ]marathon)?""")) -> m.value == "21.0975"
                    m.raw.equals("marathon", true) -> m.value == "42.195"
                    Regex("""(?i)\bsemi\b""").containsMatchIn(phrase) && m.raw.matches(Regex("""21(?:[.,]1)?\s*km""")) -> m.value == "21.0975"
                    else -> false
                }
                assertTrue("${o.s("id")} : ${m.value} invente des chiffres (extrait « ${m.raw} »)",
                    lexicalApnea || namedRoad || m.value.filter { it.isDigit() }.trimEnd('0').all { it in digitsRaw })
            }
            spec.horizon?.let { assertTrue(phrase.contains(it.text)) }
        }
    }

    @Test fun capacitiesStayInsideTheC0Vocabulary() {
        val c0 = ambitions.flatMap { it.list("capacities") }.map { it.substringBefore('[') }.toSet()
        for (a in ambitions) for (c in AmbitionUnderstanding.understand(a.s("phrase")!!).capacities)
            assertTrue("capacité hors C0 : $c", c.substringBefore('[') in c0 || c.startsWith("skill.unmapped:"))
    }

    @Test fun reportAgainstTheC1CorpusWithAHeldOutHalf() {
        val missesDev = mutableListOf<String>(); val missesHeld = mutableListOf<String>()
        val dev = scoreAmbitions({ it % 2 == 1 }, missesDev)
        val held = scoreAmbitions({ it % 2 == 0 }, missesHeld)
        val (dn, db, de) = adverse { it % 2 == 1 }
        val (hn, hb, he) = adverse { it % 2 == 0 }
        fun row(name: String, s: Score) = "| $name | ${s.n} | %.0f %% | %.0f %% | %.0f %% | %.2f | %.0f %% |".format(s.pct(s.archetype), s.pct(s.outcome), s.pct(s.seal), s.f1(), s.pct(s.proceeds))
        val report = buildString {
            appendLine("# C2 — rejeu du corpus C1 (compréhension déterministe, sans modèle)")
            appendLine()
            appendLine("| Partie | Ambitions | Archétype exact | Issue exacte | Sceau « Accompagné » | Capacités (F1) | Non bloquées à tort |")
            appendLine("|---|---|---|---|---|---|---|")
            appendLine(row("Impairs", dev)); appendLine(row("Pairs", held))
            appendLine()
            appendLine("**Généralisation mesurée honnêtement une seule fois (31/10)** : réglé sur les impairs, mesuré sur les pairs encore jamais lus →")
            appendLine("archétype 49 %, issue 51 %, capacités F1 0,43, cas adverses bloqués 6/20. Les pairs ont ensuite servi au réglage :")
            appendLine("le tableau ci-dessus ne mesure plus la généralisation. La vraie mesure viendra du corpus aveugle (C2-COMPRENDRE.md).")
            appendLine()
            appendLine("| Partie | Cas adverses | Bloqués | Disposition exacte |")
            appendLine("|---|---|---|---|")
            appendLine("| Impairs | $dn | $db | $de |"); appendLine("| Pairs | $hn | $hb | $he |")
            appendLine(); appendLine("## Écarts"); (missesDev + missesHeld).forEach { appendLine("- $it") }
        }
        File("build/chemin-c2").apply { mkdirs() }.resolve("REPORT.md").writeText(report)
        println(report)
        // Planchers de non-régression (mesure du 31/10), relevés quand le modèle local complètera la table.
        assertTrue("archétypes mesure ${held.pct(held.archetype)}", held.pct(held.archetype) >= FLOOR_ARCH)
        assertTrue("capacités mesure ${held.f1()}", held.f1() >= FLOOR_F1)
        assertTrue("issue mesure ${held.pct(held.outcome)}", held.pct(held.outcome) >= FLOOR_OUTCOME)
        assertEquals("aucune ambition ne doit être bloquée à tort", held.n, held.proceeds)
        assertEquals(dev.n, dev.proceeds)
    }

    companion object {
        // Non-régression sur le corpus entier (réglé) : on ne recule pas.
        const val FLOOR_ARCH = 95.0
        const val FLOOR_F1 = 0.95
        const val FLOOR_OUTCOME = 90.0
    }
}
