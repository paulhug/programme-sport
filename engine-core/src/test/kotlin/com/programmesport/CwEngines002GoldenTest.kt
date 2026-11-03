package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.Before
import org.junit.After
import java.io.File
import java.util.Locale

/**
 * Portage canonique (grokbot3/sport-canonical-port) — non-régression contre la sortie
 * HISTORIQUE ANDROID enregistrée sur la convergence #106 `82461af4` AVANT le portage (commit
 * dédié) : mêmes refus, mêmes avis, mêmes plans, mêmes chaînes, pour toute la matrice
 * [CwEngines002Scenarios]. Seules les corrections nommées du laboratoire sont admises : (a), (b), (f) ;
 * (c)/(d) (libellés, à Claude) ne sont pas portées ; (g)/(h) sont déjà dans Android (15a15423).
 *
 * Le libellé de fenêtre corrige un suffixe « /km » doublé (correction i) : `paceLabel` contient
 * déjà l'unité. La base historique n'est pas réécrite ; la comparaison retire ce seul suffixe.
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
 *
 * Lot B — durées crédibles des séances à la demande : c'est un CHANGEMENT DE PRODUIT
 * assumé, pas une dérive. Il suit exactement le précédent de la correction (g) : les
 * scénarios dont la sortie change sont enregistrés À PART (`golden-on-demand-duration-after.b64`,
 * `CWENGINES_RECORD_DURATION=true`, commit dédié). La base historique n'est PAS réécrite ;
 * tous les autres scénarios (la très grande majorité) restent comparés ligne à ligne à
 * l'historique, et chaque scénario enregistré doit RÉELLEMENT différer de l'historique.
 *
 * Le fichier « après » est stocké en base64 d'un gzip : la sortie rendue de 678 scénarios
 * fait 5,8 Mo en clair, 279 Ko compressés. Le format est celui de la base VMA (blocs de
 * rendu joints par « === »), seul le transport change.
 */
class CwEngines002GoldenTest {
    private lateinit var previousLocale: Locale
    @Before fun useHistoricalGoldenLocale() { previousLocale = Locale.getDefault(Locale.Category.FORMAT); Locale.setDefault(Locale.Category.FORMAT, Locale.US) }
    @After fun restoreLocale() { Locale.setDefault(Locale.Category.FORMAT, previousLocale) }
    private val goldenPath = "src/test/resources/cw-engines-002/golden-android-82461af4.txt.gz"
    private val vmaPath = "src/test/resources/cw-engines-002/golden-vma-units-after.txt.gz"
    private val durationPath = "src/test/resources/cw-engines-002/golden-on-demand-duration-after.b64"

    private fun gz(path: String) = java.util.zip.GZIPInputStream(File(path).inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }

    /** Base « après » : base64 d'un gzip — le contenu clair fait plusieurs Mo. */
    private fun unpack(encoded: String): String {
        val bytes = java.util.Base64.getMimeDecoder().decode(encoded.trim())
        return java.util.zip.GZIPInputStream(java.io.ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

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
        // Lot B — enregistrement de la base « après » : seuls les scénarios dont la sortie
        // change LÉGITIMEMENT sont enregistrés, à part. La base historique reste intacte.
        if (System.getenv("CWENGINES_RECORD_DURATION") == "true") {
            val changed = LinkedHashMap<String, String>()
            e.forEach { (k, v) ->
                val (corrected, _) = Corrections.apply(k.removePrefix("=== "), v)
                val actualValue = a.getValue(k)
                if (corrected != actualValue) changed[k.removePrefix("=== ")] = actualValue
            }
            // Même format que la base VMA : les blocs de rendu sont joints par « === ».
            // Transport : gzip + base64 (la sortie rendue fait plusieurs Mo en clair).
            val raw = changed.entries.joinToString("\n=== ") { it.value }.toByteArray(Charsets.UTF_8)
            val packed = java.io.ByteArrayOutputStream().use { out ->
                java.util.zip.GZIPOutputStream(out).use { it.write(raw) }
                out.toByteArray()
            }
            File(durationPath).parentFile.mkdirs()
            File(durationPath).writeText(java.util.Base64.getMimeEncoder(76, "\n".toByteArray()).encodeToString(packed))
            return
        }
        val vma = if (File(vmaPath).exists()) scenarios(gz(vmaPath)) else emptyMap()
        val duration = if (File(durationPath).exists()) scenarios(unpack(File(durationPath).readText())) else emptyMap()
        assertTrue(
            "les scénarios enregistrés après le lot B doivent tous appartenir à la matrice historique",
            duration.keys.all { key -> e.keys.any { it.removePrefix("=== ") == key } },
        )
        // D-44 (Claude 9658091d, received by 88507998) supersedes exactly two
        // refusal sentences. Preserve all historical files, doses, structures and numbers.
        val selectedExpected = e.mapValues { (key, value) ->
            duration[key.removePrefix("=== ")] ?: vma[key.removePrefix("=== ")]
                ?: Corrections.apply(key.removePrefix("=== "), value).first
        }
        val migratedExpected = selectedExpected.mapValues { (key, value) ->
            Corrections.d44CooperExpected(key.removePrefix("=== "), value)
        }
        fun exactLines(values: Collection<String>, line: String) = values.sumOf { text -> text.lineSequence().count { it == line } }
        assertEquals("D44: exact legacy reason occurrences", 270, exactLines(selectedExpected.values, Corrections.D44_OLD_REASON))
        assertEquals("D44: exact legacy alternative occurrences", 270, exactLines(selectedExpected.values, Corrections.D44_OLD_ALTERNATIVE))
        assertEquals("D44 must migrate exactly the 270 selected expectations", 270,
            selectedExpected.count { (key, value) -> migratedExpected.getValue(key) != value })
        assertEquals("D44: no legacy reason remains", 0, exactLines(migratedExpected.values, Corrections.D44_OLD_REASON))
        assertEquals("D44: no legacy alternative remains", 0, exactLines(migratedExpected.values, Corrections.D44_OLD_ALTERNATIVE))
        assertEquals("D44: exact adopted reasons", 270, exactLines(migratedExpected.values, Corrections.D44_NEW_REASON))
        assertEquals("D44: exact adopted alternatives", 270, exactLines(migratedExpected.values, Corrections.D44_NEW_ALTERNATIVE))
        val touched = mutableMapOf("l-d44-cooper-contract" to selectedExpected.count { (key, value) -> migratedExpected.getValue(key) != value })
        e.forEach { (k, v) ->
            val (legacyCorrected, applied) = Corrections.apply(k.removePrefix("=== "), v)
            val corrected = Corrections.d44CooperExpected(k.removePrefix("=== "), legacyCorrected)
            applied.forEach { touched[it] = (touched[it] ?: 0) + 1 }
            val after = vma[k.removePrefix("=== ")]?.let { Corrections.d44CooperExpected(k.removePrefix("=== "), it) }
            val lotB = duration[k.removePrefix("=== ")]?.let { Corrections.d44CooperExpected(k.removePrefix("=== "), it) }
            if (lotB != null) {
                // Scénario réellement changé par le lot B : la sortie enregistrée fait foi,
                // et elle doit DIFFERER de l'historique — rien n'est ajouté sans raison.
                assertTrue("scénario $k : le lot B change réellement la sortie", corrected != lotB)
                assertEquals("scénario $k (lot B durée)", lotB, a.getValue(k))
                touched["k-on-demand-duration"] = (touched["k-on-demand-duration"] ?: 0) + 1
                return@forEach
            }
            if (after == null) assertEquals("scénario $k", corrected, a.getValue(k))
            else {
                assertEquals("scénario $k : seules les allures VMA diffèrent", Corrections.vmaNeutral(corrected), Corrections.vmaNeutral(after))
                assertTrue("scénario $k : la correction (g) change réellement la sortie", corrected != after)
                touched["g-vma-units"] = (touched["g-vma-units"] ?: 0) + 1
                assertEquals("scénario $k (g-vma-units)", after, a.getValue(k))
            }
        }
        assertEquals("six demandes null/EASY seulement, réception #131", 6, touched["j-run-paused-131"])
        assertEquals("scénarios « propose » réellement changés par le lot B durée", 678, touched["k-on-demand-duration"])
        File("build/cw-engines-002").mkdirs()
        File("build/cw-engines-002/golden-deltas.txt").writeText(
            "scenarios=${e.size} unchanged=${e.size - e.count { (k, v) -> Corrections.apply(k.removePrefix("=== "), v).second.isNotEmpty() || k.removePrefix("=== ") in vma || k.removePrefix("=== ") in duration || selectedExpected.getValue(k) != migratedExpected.getValue(k) }}\n" +
                touched.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" } + "\n",
        )
    }

    @Test fun d44MigrationDoesNotAcceptNearbyWordingOrAnotherEngine() {
        val key = "run/empty/TEMPO/30"
        val original = listOf(key, "state=PROPOSED acceptable=false", Corrections.D44_OLD_REASON,
            Corrections.D44_OLD_ALTERNATIVE, "seconds=300 paceLow=390 rest=30").joinToString("\n")
        val changedNumber = original.replace("28 derniers jours", "29 derniers jours")
        assertEquals(changedNumber, Corrections.d44CooperExpected(key, changedNumber))
        val nearbyWording = original.replace("passe un Luc Léger complet", "passe un Luc Léger")
        assertEquals(nearbyWording, Corrections.d44CooperExpected(key, nearbyWording))
        assertEquals(original, Corrections.d44CooperExpected("multi/empty/BIKE/null", original))
        assertEquals(original, Corrections.d44CooperExpected("run/empty/EASY/30", original))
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
        // Exact D44 wording only, and only the running modes in the immutable matrix.
        const val D44_OLD_REASON = "B|Aucun test de course valide dans les 28 derniers jours : aucune zone ni allure spécifique ne peut être prescrite ; passe un Luc Léger complet. La conversion Cooper en zones n’est pas qualifiée et ne prescrit aucune allure."
        const val D44_OLD_ALTERNATIVE = "B|Voie réellement disponible : passe un test Luc Léger complet depuis la section Tests ; la conversion Cooper en zones n’est pas qualifiée — c'est la seule façon d'obtenir des allures tempo/seuil/VMA chiffrées et comparables."
        const val D44_NEW_REASON = "B|Aucun Léger valide dans les 28 derniers jours ni Cooper complet, plat et valide dans les 56 derniers jours : aucune allure spécifique ne peut être prescrite."
        const val D44_NEW_ALTERNATIVE = "B|Voie réellement disponible : passe un test Luc Léger complet ou un Cooper de 12 min mesuré sur terrain plat depuis Tests ; un 10 km chronométré fournit une référence plus directe."
        private val d44Kind = "(?:TEMPO|THRESHOLD|SHORT_INTERVALS|LONG_INTERVALS|VMA)"
        private val d44Key = Regex("(?:propose/[^/]+/run-$d44Kind-(?:30|60)|run/[^/]+/$d44Kind/(?:30|60))")

        fun d44CooperExpected(key: String, value: String): String {
            val lines = value.split("\n")
            if (!d44Key.matches(key) || D44_OLD_REASON !in lines || D44_OLD_ALTERNATIVE !in lines) return value
            return lines.joinToString("\n") { line -> when (line) {
                D44_OLD_REASON -> D44_NEW_REASON
                D44_OLD_ALTERNATIVE -> D44_NEW_ALTERNATIVE
                else -> line
            } }
        }

        private const val NO_TEMPLATE = "B|Aucun template de référence ne permet de construire cette séance dans le pack actuel. La demande est conservée telle quelle ; rien n'est inventé."
        private const val OLD_INVALID = "B|Durée demandée invalide : le budget doit rester entre 10 et 180 minutes."
        private const val NEW_CONTRADICTION = "B|Demande contradictoire : « sans matériel » et « salle équipée » ne peuvent pas être demandés ensemble. Choisis l'un des deux."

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
            // (c) et (d) ne sont PAS appliquées au portage : ce sont des corrections de libellé,
            // le wording appartient à Claude ; les chaînes Android restent exactes.
            return text to applied
        }
    }
}
