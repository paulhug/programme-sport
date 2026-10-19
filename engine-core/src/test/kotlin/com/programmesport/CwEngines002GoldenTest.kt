package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Portage canonique (grokbot3/sport-canonical-port) — non-régression contre la sortie
 * HISTORIQUE ANDROID enregistrée sur la convergence #106 `82461af4` AVANT le portage (commit
 * dédié) : mêmes refus, mêmes avis, mêmes plans, mêmes chaînes, pour toute la matrice
 * [CwEngines002Scenarios]. Seules les corrections nommées du laboratoire (a…h) sont admises ;
 * (g) et (h) sont déjà dans Android (15a15423) et doivent compter 0.
 *
 * Enregistrement (uniquement à la base historique) : variable d'environnement `CWENGINES_RECORD=true`.
 *
 * Correction (g), unité VMA : les scénarios concernés sont enregistrés à part
 * (`golden-vma-units-after.txt.gz`, `CWENGINES_RECORD_VMA=true`, commit dédié). La base
 * historique n'est pas réécrite ; chaque scénario enregistré doit, en plus, ne différer de
 * l'historique corrigé QUE par les allures dérivées de la VMA et la mention d'unité du palier
 * (voir docs/evidence/cw-engines-002/golden-vma-units.md).
 */
class CwEngines002GoldenTest {
    private val goldenPath = "src/test/resources/cw-engines-002/golden-android-82461af4.txt.gz"
    private val vmaPath = "src/test/resources/cw-engines-002/golden-vma-units-after.txt.gz"

    private fun gz(path: String) = java.util.zip.GZIPInputStream(File(path).inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }
    private fun scenarios(text: String) = text.split("\n=== ").associateBy { it.substringBefore('\n').removePrefix("=== ") }

    @Test
    fun `historical outputs are unchanged on the whole scenario matrix`() {
        val actual = CwEngines002Scenarios.serialize(CwEngines002Scenarios.recordAll())
        val file = File(goldenPath)
        if (System.getenv("CWENGINES_RECORD") == "true") {
            file.parentFile.mkdirs()
            java.util.zip.GZIPOutputStream(file.outputStream()).bufferedWriter(Charsets.UTF_8).use { it.write(actual) }
            return
        }
        val expected = gz(goldenPath)
        val e = expected.split("\n=== ").associateBy { it.substringBefore('\n') }
        val a = actual.split("\n=== ").associateBy { it.substringBefore('\n') }
        assertEquals("même ensemble de scénarios", e.keys, a.keys)
        if (System.getenv("CWENGINES_RECORD_VMA") == "true") {
            val changed = e.filter { (k, v) -> Corrections.apply(k.removePrefix("=== "), v).first != a.getValue(k) }.keys.sorted()
            java.util.zip.GZIPOutputStream(File(vmaPath).outputStream()).bufferedWriter(Charsets.UTF_8).use { w ->
                w.write(changed.joinToString("\n=== ") { a.getValue(it) })
            }
            return
        }
        val vma = if (File(vmaPath).exists()) scenarios(gz(vmaPath)) else emptyMap()
        val touched = mutableMapOf<String, Int>()
        e.forEach { (k, v) ->
            val (corrected, applied) = Corrections.apply(k.removePrefix("=== "), v)
            applied.forEach { touched[it] = (touched[it] ?: 0) + 1 }
            val after = vma[k.removePrefix("=== ")]
            if (after == null) assertEquals("scénario $k", corrected, a.getValue(k))
            else {
                assertEquals("scénario $k : seules les allures VMA diffèrent", Corrections.vmaNeutral(corrected), Corrections.vmaNeutral(after))
                assertTrue("scénario $k : la correction (g) change réellement la sortie", corrected != after)
                touched["g-vma-units"] = (touched["g-vma-units"] ?: 0) + 1
                assertEquals("scénario $k (g-vma-units)", after, a.getValue(k))
            }
        }
        File("build/cw-engines-002").mkdirs()
        File("build/cw-engines-002/golden-deltas.txt").writeText(
            "scenarios=${e.size} unchanged=${e.size - e.count { (k, v) -> Corrections.apply(k.removePrefix("=== "), v).second.isNotEmpty() || k.removePrefix("=== ") in vma }}\n" +
                touched.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" } + "\n",
        )
    }

    /**
     * Les SEULES différences admises avec la sortie historique : corrections de défauts
     * démontrés, chacune nommée (voir HANDOFF-GROKBOT3-CW-ENGINES-002.md). Tout autre écart échoue.
     */
    object Corrections {
        private const val NO_TEMPLATE = "B|Aucun template de référence ne permet de construire cette séance dans le pack actuel. La demande est conservée telle quelle ; rien n'est inventé."
        private const val OLD_INVALID = "B|Durée demandée invalide : le budget doit rester entre 10 et 180 minutes."
        /** (h) politique VMA Android canonique (programme-sport 15a15423) : textes exacts avant → après. */
        private val COOPER_POLICY = listOf(
            "Aucun test de course valide dans les 28 derniers jours : aucune zone ni allure spécifique ne peut être prescrite ; passez un Luc Léger ou un Cooper." to
                "Aucun test de course valide dans les 28 derniers jours : aucune zone ni allure spécifique ne peut être prescrite ; passez un Luc Léger complet. La conversion Cooper en zones n’est pas qualifiée et ne prescrit aucune allure.",
            "Voie réellement disponible : passez un test Luc Léger (mesure de palier, prioritaire) ou un Cooper (VMA estimée, dite comme telle) depuis la section Tests — c'est la seule façon d'obtenir des allures tempo/seuil/VMA chiffrées et comparables." to
                "Voie réellement disponible : passez un test Luc Léger complet depuis la section Tests ; la conversion Cooper en zones n’est pas qualifiée — c'est la seule façon d'obtenir des allures tempo/seuil/VMA chiffrées et comparables.",
        )
        private const val NEW_CONTRADICTION = "B|Demande contradictoire : « sans matériel » et « salle équipée » ne peuvent pas être demandés ensemble. Choisissez l'un des deux."

        /**
         * (g) Neutralise UNIQUEMENT ce que le correctif d'unité VMA peut changer : les allures
         * chiffrées des étapes (paceLow/paceHigh, fenêtre « m:ss/km à m:ss/km/km · x à y km/h »)
         * et la base affichée du palier Léger : historique « palier N, navette n (v m/s du
         * palier) » → base Android « dernier palier entièrement réussi N (v km/h) ». La
         * réécriture garde N et v tels quels : si le palier retenu change (navette incomplète),
         * l'égalité échoue — elle ne peut rien masquer d'autre que l'unité et le libellé.
         */
        fun vmaNeutral(text: String): String = text
            .replace(Regex("paceLow=\\d+, paceHigh=\\d+"), "paceLow=?, paceHigh=?")
            .replace(Regex("\\d+:\\d\\d/km à \\d+:\\d\\d/km/km · [\\d.]+ à [\\d.]+ km/h"), "?/km à ?/km/km · ? à ? km/h")
            .replace(Regex("Luc Léger : palier (\\d+), navette \\d+ \\(([\\d.]+) (?:m/s|km/h) du palier\\)"), "Luc Léger : dernier palier entièrement réussi $1 ($2 km/h)")

        fun apply(key: String, value: String): Pair<String, List<String>> {
            val applied = mutableListOf<String>()
            var lines = value.split("\n")
            // (a) « Aucun template… » ajouté après une cause réelle déjà dite.
            if (key.startsWith("propose/")) {
                val i = lines.indexOf(NO_TEMPLATE)
                if (i >= 0 && lines.take(i).any { it.startsWith("B|") }) { lines = lines.filterIndexed { j, _ -> j != i }; applied += "a-no-template-after-real-cause" }
            }
            // (b) demande « sans matériel » + « salle équipée » présentée comme durée invalide.
            if (key.startsWith("propose/") && key.endsWith("/bw-and-gym") && OLD_INVALID in lines) {
                lines = lines.map { if (it == OLD_INVALID) NEW_CONTRADICTION else it }; applied += "b-contradictory-request"
            }
            // (f) course typée : une même restriction répétée une fois par étape.
            if (key.startsWith("run/")) {
                val b = lines.filter { it.startsWith("B|") }
                if (b.size != b.distinct().size) {
                    val seen = mutableSetOf<String>()
                    lines = lines.filter { !it.startsWith("B|") || seen.add(it) }; applied += "f-run-duplicate-refusals"
                }
            }
            var text = lines.joinToString("\n")
            // (c) « la demande à la demande ».
            if ("la demande à la demande" in text) { text = text.replace("la demande à la demande", "la séance à la demande"); applied += "c-demande-a-la-demande" }
            // (h) Cooper : aucune zone dérivée (politique Android) — deux phrases exactes remplacées.
            if (COOPER_POLICY.any { it.first in text }) { COOPER_POLICY.forEach { (old, new) -> text = text.replace(old, new) }; applied += "h-cooper-policy-android" }
            // (d) anglicisme « comfortable ».
            if ("sac à dos comfortable" in text) { text = text.replace("sac à dos comfortable", "sac à dos confortable"); applied += "d-confortable" }
            return text to applied
        }
    }
}
