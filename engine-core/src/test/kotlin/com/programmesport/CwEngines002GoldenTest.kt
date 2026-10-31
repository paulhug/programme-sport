package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

/**
 * Portage canonique (grokbot3/sport-canonical-port) — non-régression contre la sortie
 * HISTORIQUE ANDROID enregistrée sur la convergence #106 `82461af4` AVANT le portage (commit
 * dédié) : mêmes refus, mêmes avis, mêmes plans, mêmes chaînes, pour toute la matrice
 * [CwEngines002Scenarios]. Seules les corrections nommées du laboratoire sont admises : (a), (b), (f),
 * (k) ; (c)/(d) (libellés, à Claude) ne sont pas portées ; (g)/(h) sont déjà dans Android (15a15423).
 *
 * Le libellé de fenêtre corrige un suffixe « /km » doublé (correction i) : `paceLabel` contient
 * déjà l'unité. La base historique n'est pas réécrite ; la comparaison retire ce seul suffixe.
 *
 * Correction (k), tutoiement (CW-UX27-019) : le moteur sportif passe au tutoiement. La base
 * historique n'est pas réécrite ; chaque phrase convertie est remplacée explicitement.
 *
 * Réception #131 : six demandes RUN null/EASY du contexte paused-run-bike deviennent
 * explicitement refusées (discipline en pause). Les demandes typées déléguées et tous les
 * autres contextes gardent leur comparaison historique exacte. Voir preuve 31.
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
        assertEquals("six demandes null/EASY seulement, réception #131", 6, touched["j-run-paused-131"])
        File("build/cw-engines-002").mkdirs()
        File("build/cw-engines-002/golden-deltas.txt").writeText(
            "scenarios=${e.size} unchanged=${e.size - e.count { (k, v) -> Corrections.apply(k.removePrefix("=== "), v).second.isNotEmpty() || k.removePrefix("=== ") in vma }}\n" +
                touched.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" } + "\n",
        )
    }

    @Test fun theHistoricalRendererRejectsPresentationInsteadOfSilentlyIgnoringIt() {
        val step = Step("SYNTHETIC", "run", Block.MAIN, 1, seconds = 300, rest = 30,
            instruction = "Fixture", purpose = "Fixture",
            presentation = StepPresentation("run", Block.MAIN, "Course · VMA"))
        assertThrows(IllegalArgumentException::class.java) { CwEngines002Scenarios.historicalStep(step) }
    }

    @Test fun theHistoricalRendererStillDistinguishesDoseLoadPaceAndRecovery() {
        val step = Step("SYNTHETIC", "run", Block.MAIN, 1, seconds = 300, rest = 30,
            paceLow = 390, paceHigh = 410, instruction = "Fixture", purpose = "Fixture")
        val baseline = CwEngines002Scenarios.historicalStep(step)
        val changed = listOf(step.copy(seconds = 301), step.copy(rest = 31), step.copy(paceLow = 391),
            step.copy(load = Load(LoadKind.BODYWEIGHT_PLUS, 5.0)))
        changed.forEach { assertTrue("Toute différence métier doit rester visible", baseline != CwEngines002Scenarios.historicalStep(it)) }
        assertTrue(baseline.contains("seconds=300")); assertTrue(baseline.contains("paceLow=390, paceHigh=410"))
        assertTrue(baseline.contains("rest=30")); assertTrue(!baseline.contains("presentation="))
    }

    /**
     * Les SEULES différences admises avec la sortie historique : corrections de défauts
     * démontrés, chacune nommée (voir HANDOFF-GROKBOT3-CW-ENGINES-002.md). Tout autre écart échoue.
     */
    object Corrections {
        private const val NO_TEMPLATE = "B|Aucun template de référence ne permet de construire cette séance dans le pack actuel. La demande est conservée telle quelle ; rien n'est inventé."
        private const val OLD_INVALID = "B|Durée demandée invalide : le budget doit rester entre 10 et 180 minutes."
        private const val NEW_CONTRADICTION = "B|Demande contradictoire : « sans matériel » et « salle équipée » ne peuvent pas être demandés ensemble. Choisissez l'un des deux."

        /**
         * (g) Neutralise UNIQUEMENT ce que le correctif d'unité VMA peut changer : les allures
         * chiffrées des étapes (paceLow/paceHigh, fenêtre « m:ss/km à m:ss/km · x à y km/h »,
         * ou l'ancien suffixe doublé « m:ss/km/km »)
         * et la base affichée du palier Léger : historique « palier N, navette n (v m/s du
         * palier) » → base Android « dernier palier entièrement réussi N (v km/h) ». La
         * réécriture garde N et v tels quels : si le palier retenu change (navette incomplète),
         * l'égalité échoue — elle ne peut rien masquer d'autre que l'unité et le libellé.
         */
        fun vmaNeutral(text: String): String = text
            .replace(Regex("paceLow=\\d+, paceHigh=\\d+"), "paceLow=?, paceHigh=?")
            .replace(Regex("\\d+:\\d\\d/km à \\d+:\\d\\d/km(?:/km)? · [\\d.]+ à [\\d.]+ km/h"), "?/km à ?/km · ? à ? km/h")
            .replace(Regex("Luc Léger : palier (\\d+), navette \\d+ \\(([\\d.]+) (?:m/s|km/h) du palier\\)"), "Luc Léger : dernier palier entièrement réussi $1 ($2 km/h)")

        /**
         * (k) Tutoiement des phrases moteur (CW-UX27-019) : le moteur sportif parle désormais
         * à la personne en mode tutoiement (« tes réglages », « demande au moins… »).
         * La base historique n'est PAS réécrite : chaque phrase convertie est remplacée
         * explicitement, une à une, et rien d'autre n'est touché. Les phrases du catalogue
         * d'exercices (consignes d'exécution) ne sont pas converties et restent identiques.
         */
        private val TUTOIEMENT: List<Pair<String, String>> = listOf(
            "si vous l'utilisez régulièrement." to "si tu l'utilises régulièrement.",
            "praticables, adaptez l'allure" to "praticables, adapte l'allure",
            "puis allongez progressivement" to "puis allonge progressivement",
            "ou interrompez explicitement" to "ou interromps explicitement",
            "descente, raccourcissez le" to "descente, raccourcis le",
            "comparable. Choisissez la" to "comparable. Choisis la",
            "initiale. Commencez léger" to "initiale. Commence léger",
            "mouvement. Choisissez la" to "mouvement. Choisis la",
            "dans vos préférences." to "dans tes préférences.",
            "dans votre historique" to "dans ton historique",
            "maximum), ajustez dès" to "maximum), ajuste dès",
            "montée, acceptez que" to "montée, accepte que",
            "par vos restrictions" to "par tes restrictions",
            "; confirmez-le dans" to "; confirme-le dans",
            "déclarée. Gardez le" to "déclarée. Garde le",
            "et vos restrictions" to "et tes restrictions",
            "par vos expositions" to "par tes expositions",
            "par votre dernière" to "par ta dernière",
            "dans votre budget" to "dans ton budget",
            "de votre dernière" to "de ta dernière",
            "par votre dernier" to "par ton dernier",
            "puis saisissez la" to "puis saisis la",
            "sur vos capacités" to "sur tes capacités",
            "sur votre demande" to "sur ta demande",
            ": arrêtez chaque" to ": arrête chaque",
            "de votre dernier" to "de ton dernier",
            "et vos objectifs" to "et tes objectifs",
            "sur votre budget" to "sur ton budget",
            "et saisissez la" to "et saisis la",
            "et saisissez le" to "et saisis le",
            "ou demandez une" to "ou demande une",
            "— choisissez la" to "— choisis la",
            "— commencez par" to "— commence par",
            "; allongez les" to "; allonge les",
            ": précisez le" to ": précise le",
            "; demandez au" to "; demande au",
            "B|Terminez ou" to "B|Termine ou",
            "et gardez des" to "et garde des",
            "kg. Gardez le" to "kg. Garde le",
            "ou revenez au" to "ou reviens au",
            ": restez sur" to ": reste sur",
            "; arrêtez au" to "; arrête au",
            ": passez un" to ": passe un",
            "; passez un" to "; passe un",
        )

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
            // (j) #131 bloque RUN null/EASY lorsque la course est en pause. Ce n'est
            // pas un changement global de mots : ces six propositions deviennent des refus.
            // Les séances typées (INTERVALS, etc.) restent dans leur moteur délégué.
            if (key in setOf("propose/paused-run-bike/run-10", "propose/paused-run-bike/run-25",
                    "propose/paused-run-bike/run-45", "propose/paused-run-bike/run-90",
                    "propose/paused-run-bike/run-EASY-30", "propose/paused-run-bike/run-EASY-60")) {
                lines = listOf(key, "state=PROPOSED acceptable=false",
                    "B|La course est en pause ou indisponible dans tes préférences.")
                applied += "j-run-paused-131"
            }
            var text = lines.joinToString("\n")
            // (i) PaceWindow.labelFr collait « /km » après paceLabel, qui le contient déjà.
            // Les secondes/km, les km/h et le palier ne bougent pas : seul le second suffixe tombe.
            val doubledPace = Regex("(\\d+:\\d\\d/km à \\d+:\\d\\d/km)/km( · [\\d.]+ à [\\d.]+ km/h)")
            if (doubledPace.containsMatchIn(text)) {
                text = doubledPace.replace(text, "$1$2")
                applied += "i-pace-window-single-unit"
            }
            // (k) tutoiement des phrases moteur : remplacement littéral, phrase par phrase.
            var kApplied = false
            for ((from, to) in TUTOIEMENT) {
                if (from in text) { text = text.replace(from, to); kApplied = true }
            }
            if (kApplied) applied += "k-tutoiement-moteur"
            // (c) et (d) ne sont PAS appliquées au portage : ce sont des corrections de libellé,
            // le wording appartient à Claude ; les chaînes Android restent exactes.
            return text to applied
        }
    }
}
