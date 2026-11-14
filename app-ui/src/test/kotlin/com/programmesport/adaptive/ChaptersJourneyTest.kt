package com.programmesport.adaptive

import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.chapters.Chapters
import java.io.File
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P10 dans l'application réelle : deux ans de journal (séances guidées, sorties, une pause, un test, un objectif atteint,
 * une douleur) deviennent des chapitres ; un moment ouvre son bilan et y ramène ; le partage ne montre ni douleur ni
 * corps ; la galerie ouvre chaque signature ; le coup d'œil dit la semaine sans santé. Captures : `CHAPTERS_TOUR=1`,
 * dossier `CHAPTERS_OUT`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h1500dp", application = TestSportApplication::class)
class ChaptersJourneyTest {
    @Before fun freshFileProviderRoots() = resetFileProviderRoots()
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private var n = 0
    private fun capture(name: String) {
        if (System.getenv("CHAPTERS_TOUR") != "1") return
        compose.waitForIdle()
        val out = File(System.getenv("CHAPTERS_OUT") ?: "build/screenshots/chapitres").apply { mkdirs() }
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf { it.isShowing && (has("chapter-share-sheet") || has("body-share-sheet")) }?.window?.decorView
        val bitmap = if (dialog != null && dialog.width > 0) Bitmap.createBitmap(dialog.width, dialog.height, Bitmap.Config.ARGB_8888).also {
            it.eraseColor(android.graphics.Color.BLACK); dialog.draw(android.graphics.Canvas(it)) }
            else compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        File(out, "%02d-%s.png".format(++n, name)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun await(tag: String, ms: Long = 30_000) {
        compose.revealBodyTag(tag)
        compose.awaitOrDump(tag, ms) { has(tag) }
    }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun click(tag: String) { await(tag); compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle() }
    private fun prefix(p: String) = SemanticsMatcher("tag $p") { it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(p) == true }
    private fun scrollTo(list: String, m: SemanticsMatcher) { compose.onNodeWithTag(list).performScrollToNode(m); compose.waitForIdle() }
    private fun firstTag(p: String) = compose.onAllNodes(prefix(p), useUnmergedTree = true).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]
    private fun customActions(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
        .first { SemanticsActions.CustomActions in it.config }.config[SemanticsActions.CustomActions]
    private fun assertTouchableSemantics(tag: String) {
        val node = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
            .first { SemanticsActions.CustomActions in it.config }
        assertEquals(Role.Button, node.config[SemanticsProperties.Role])
        assertTrue(node.config[SemanticsProperties.ContentDescription].isNotEmpty())
    }

    private val zone = ZoneId.systemDefault()
    private val today = java.time.LocalDate.now(zone)
    private fun at(daysAgo: Long, h: Int) = today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
    private fun mapped() = vm().pack.exercises.first { e -> TodayAnatomy.shared.catalog[e.id]?.muscles?.containsValue(MuscleRole.PRIMARY) == true }
    private val painZone = "Zone très privée"

    private fun seed(full: Boolean) {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        val ex = mapped()
        val moves = model.pack.exercises.filter { e -> TodayAnatomy.shared.catalog[e.id]?.muscles?.containsValue(MuscleRole.PRIMARY) == true }.take(4)
        if (full) compose.repositoryFixture {
            // Deux ans : force tous les 10 jours (charge qui monte), course tous les 7 jours, et une pause de 5 semaines.
            val pause = 230L..265L
            for (k in 0..72L) {
                val ago = k * 10 + 2
                if (ago in pause) continue
                // Des identifiants variés, comme ceux du journal réel : chaque signature a sa propre orientation.
                val start = at(ago, 18); val id = "s$k-${k * k * 7919 + 13}"; val kg = 40.0 + (72 - k) * .5
                val steps = (listOf(ex) + moves.filter { it.id != ex.id }).take(2 + (k % 3).toInt()).mapIndexed { i, e ->
                    Step("st$i", e.id, if (i == 0) Block.MAIN else if (i % 2 == 0) Block.CORE else Block.MAIN, 3, 8, rest = 120, instruction = "", purpose = "") }
                val sets = steps.flatMapIndexed { i, st -> (1..(if (i == steps.lastIndex) (k % 4).toInt() else 3)).map { j ->
                    SetResult("$id-$i-$j", st.id, st.exercise, st.block, j, start + (i * 3 + j) * 240_000L, Load(LoadKind.BAR_TOTAL, kg - i * 5, tare = 20.0), reps = 8, techniqueOk = true) } }
                val plan = Plan("p$k", "Force bas du corps", "strength", steps)
                model.repo.put("session", id, Codec.json.encodeToString(Session(id, plan, start, null, actual = sets, finished = start + 2_400_000L)))
                model.repo.put("activity", id, Codec.json.encodeToString(Activity(id, "strength", start, zone.id, 2400, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)), sets = sets)))
            }
            for (k in 0..100L) {
                val ago = k * 7 + 5
                if (ago in pause) continue
                val start = at(ago, 8)
                val km = 5.0 + ((100 - k) % 9) + if (k == 3L) 9.0 else 0.0
                model.repo.put("activity", "r$k", Codec.json.encodeToString(Activity("r$k", "run", start, zone.id, (km * 330).toLong(), km * 1000,
                    sources = listOf(Source(Origin.MEASURED, "Montre", at = start)))))
            }
            // Le souvenir d'il y a un an.
            val y = today.minusYears(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
            model.repo.put("activity", "memory", Codec.json.encodeToString(Activity("memory", "hike", y, zone.id, 3 * 3600, 14_000.0,
                sources = listOf(Source(Origin.MEASURED, "Montre", at = y)))))
            model.repo.put("test", "t1", Codec.json.encodeToString(TestResult("t1", "pushup_max", 24.0, at(120, 10), warmupDone = true, respected = true)))
            model.repo.put("test", "t2", Codec.json.encodeToString(TestResult("t2", "pushup_max", 31.0, at(40, 10), warmupDone = true, respected = true)))
            model.repo.put("goal", "g1", Codec.json.encodeToString(Goal("g1", "Courir 15 km", null, "distance", 15.0, "km", 1.0, null, GoalStatus.COMPLETE, at(300, 9), at(30, 9))))
            model.repo.put("pain", "p", Codec.json.encodeToString(Pain("p", painZone, "gauche", 4, at(20, 10), "séance", setOf("no_heavy"))))
        }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        click("space-tab-story")
        await("story")
    }

    private fun journey(prefix: String) {
        seed(full = true)
        await("story-book"); await("story-memories")
        compose.onNodeWithText("Il y a un an", substring = true, ignoreCase = true, useUnmergedTree = true).assertExists()
        capture("$prefix-chapitres-livre")
        // Un mois → son chapitre.
        val month = YearMonth.from(today.minusMonths(1))
        click("chapter-month-m-$month")
        await("chapter-page")
        compose.onNodeWithTag("chapter-title", useUnmergedTree = true).assertTextEquals(Chapters.monthFr(month))
        capture("$prefix-chapitre-mois")
        scrollTo("chapter-page", hasTestTag("chapter-moments"))
        capture("$prefix-chapitre-moments")
        // Un record → son bilan → retour au chapitre.
        val record = firstTag("chapter-moment-load-")
        click(record)
        await("training-recap")
        compose.onNodeWithText("Fermer").performScrollTo().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        await("chapter-page")
        // Montrer : on voit ce qui part, sans douleur ni corps, puis le partage du téléphone.
        scrollTo("chapter-page", hasTestTag("chapter-share"))
        click("chapter-share"); await("chapter-share-text")
        val text = compose.onNodeWithTag("chapter-share-text", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }
        // L'aperçu est l'image qui partira (C-17) : TalkBack en lit le texte exact de Chapters.shareFr.
        await("chapter-share-image")
        val card = compose.onNodeWithTag("chapter-share-card", useUnmergedTree = true).fetchSemanticsNode()
        val cardText = card.config[SemanticsProperties.ContentDescription].joinToString().removePrefix("Image du chapitre : ")
        assertEquals(text, cardText)
        val cardBounds = compose.onNodeWithTag("chapter-share-card", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(.8f, cardBounds.width / cardBounds.height, .03f)
        assertFalse(cardText.contains(painZone)); assertFalse(cardText.contains("douleur", ignoreCase = true)); assertFalse(cardText.contains("santé", ignoreCase = true))
        assertFalse(text.contains(painZone)); assertFalse(text.contains("douleur", ignoreCase = true)); assertFalse(text.contains("sollicitation", ignoreCase = true))
        assertTrue(text.startsWith(Chapters.monthFr(month)))
        capture("$prefix-chapitre-montrer")
        // L'image : un URI temporaire du FileProvider, en lecture seule ; annuler le sélecteur l'efface.
        click("chapter-share-image-send")
        compose.awaitOrDump("sélecteur d'image ouvert", 10_000) { shadowOf(compose.activity).peekNextStartedActivityForResult() != null }
        val started = shadowOf(compose.activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_CHOOSER, started.intent.action)
        val target = started.intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("image/png", target.type)
        assertTrue(target.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = target.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)!!
        assertEquals("${compose.activity.packageName}.partage", uri.authority)
        val file = java.io.File(java.io.File(compose.activity.cacheDir, ChapterShareImage.DIR), uri.lastPathSegment!!)
        assertTrue(file.exists())
        val shared = android.graphics.BitmapFactory.decodeFile(file.path)
        assertEquals(ChapterShareImage.WIDTH, shared.width); assertEquals(ChapterShareImage.HEIGHT, shared.height)
        shadowOf(compose.activity).receiveResult(started.intent, android.app.Activity.RESULT_CANCELED, null)
        compose.awaitOrDump("partage annulé, image effacée", 15_000) { !has("chapter-share-sheet") && !file.exists() }
        // Le texte : le partage existant est conservé.
        scrollTo("chapter-page", hasTestTag("chapter-share"))
        click("chapter-share"); await("chapter-share-send")
        click("chapter-share-send")
        val sent = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, sent.action)
        assertEquals(text, sent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!.getStringExtra(Intent.EXTRA_TEXT))
        compose.awaitOrDump("partage refermé", 10_000) { !has("chapter-share-sheet") }
        // Retour au livre, puis l'année.
        scrollTo("chapter-page", hasTestTag("chapter-back")); click("chapter-back"); await("story-book")
        click("story-year-read-${today.year}"); await("chapter-page")
        compose.onNodeWithTag("chapter-title", useUnmergedTree = true).assertTextEquals("${today.year}")
        capture("$prefix-annee")
        compose.activity.onBackPressedDispatcher.onBackPressed(); compose.waitForIdle(); await("story-book")
        // La galerie : chaque signature ouvre son bilan.
        click("story-view-gallery"); await("gallery"); await("gallery-tile-s0-13")
        capture("$prefix-galerie")
        click("gallery-records")
        click(firstTag("gallery-tile-"))
        await("training-recap")
        compose.onNodeWithText("Fermer").performScrollTo().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        await("gallery")
        // Le coup d'œil : la semaine, le corps estimé, la prochaine intention ; jamais la santé.
        click("story-view-glance"); await("glance-wide"); await("glance-figure")
        compose.onNodeWithTag("glance-privacy", useUnmergedTree = true).assertTextContains("ni douleur", substring = true)
        capture("$prefix-coup-d-oeil")
    }

    @Test fun twoYearsBecomeChaptersAndEveryOpeningReturns() = journey("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h1500dp-night") fun dark() = journey("sombre")
    @Test @Config(fontScale = 2f) fun large() = journey("grand")

    /** Mur des records et Corps à travers le temps, lus dans le même journal de deux ans ; jamais la douleur. */
    @Test fun recordsWallAndBodyVoyageReadTheSameJournal() = recordsAndVoyage("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h1500dp-night") fun recordsAndVoyageDark() = recordsAndVoyage("sombre")
    @Test @Config(fontScale = 2f) fun recordsAndVoyageLarge() = recordsAndVoyage("grand")

    private fun recordsAndVoyage(prefix: String) {
        seed(full = true)
        click("story-view-records"); await("records-wall")
        // Le mur est recalculé à chaque instantané du journal : attendre celui qui contient tout le jeu de données.
        compose.awaitOrDump("records du journal", 30_000) { runCatching { compose.onNodeWithTag("records-wall").performScrollToNode(hasTestTag("record-test-pushup_max")) }.isSuccess }
        compose.waitForIdle()
        val test = compose.onAllNodesWithTag("record-test-pushup_max", useUnmergedTree = true).fetchSemanticsNodes().first { SemanticsActions.CustomActions in it.config }
        val description = test.config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description, description.contains("record de 31") && description.contains("au-dessus de 24"))
        assertTrue(customActions("record-test-pushup_max").map { it.label }.containsAll(listOf("Ouvrir la source", "Voir l'historique")))
        scrollTo("records-wall", hasTestTag("record-dist-RUN"))
        scrollTo("records-wall", prefix("record-load-"))
        val load = firstTag("record-load-")
        assertTrue("la ligne de charge précise sa façon de charger", load.endsWith("-BAR_TOTAL"))
        scrollTo("records-wall", hasTestTag(load))
        click("record-history-toggle-${load.removePrefix("record-")}")
        await("record-history-${load.removePrefix("record-")}")
        compose.onAllNodesWithText("première référence", substring = true, useUnmergedTree = true).onFirst().assertExists()
        click("record-signature-${load.removePrefix("record-")}"); await("training-recap")
        compose.onNodeWithText("Fermer").performScrollTo().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        await("records-wall")
        scrollTo("records-wall", hasTestTag("records-rule"))
        capture("$prefix-records")
        // Le Corps numérique, mois par mois.
        compose.onNodeWithTag("nav-health").performClick(); compose.waitForIdle()
        await("digital-body"); await("body-summary")
        click("body-voyage-MONTH"); await("body-voyage-strip")
        val label = { compose.onAllNodesWithTag("body-voyage-label", useUnmergedTree = true).fetchSemanticsNodes()
            .singleOrNull()?.config?.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString { it.text } }
        val current = requireNotNull(label())
        assertEquals(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRENCH).format(today).replaceFirstChar { it.uppercase() }, current)
        click("body-voyage-previous")
        compose.awaitOrDump("mois précédent", 10_000) { label()?.let { it != current } == true }
        compose.awaitOrDump("figure du mois", 30_000) { has("body-summary") && !has("digital-body-reading") }
        capture("$prefix-corps-voyage")
        // La lecture avance puis se met en pause d'un geste.
        click("body-voyage-play"); click("body-voyage-play")
        compose.onNodeWithTag("body-voyage-play").assertTextEquals("Lire")
        await("body-share")
        click("body-share"); await("body-share-text"); await("body-share-image")
        capture("$prefix-corps-partage")
        val shared = compose.onNodeWithTag("body-share-text", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }
        assertTrue(shared, shared.startsWith("Corps numérique · ") && shared.contains("estimée"))
        assertFalse(shared.contains(painZone)); assertFalse(shared.contains("douleur", ignoreCase = true)); assertFalse(shared.contains("kg"))
        click("body-share-cancel")
        compose.awaitOrDump("feuille refermée", 10_000) { !has("body-share-sheet") }
        click("body-voyage-YEAR")
        compose.awaitOrDump("année en cours", 10_000) { has("body-voyage-label") && label() == "${today.year}" }
    }

    @Test fun anEmptyJournalWritesNothingAndSaysSo() {
        seed(full = false)
        await("story-empty")
        compose.onNodeWithText("Tes chapitres commenceront avec ta première activité enregistrée.", substring = true, useUnmergedTree = true).assertExists()
        capture("clair-chapitres-vide")
        click("story-view-gallery"); await("gallery-empty")
        click("story-view-records"); await("records-empty")
        click("story-view-glance"); await("glance-nothing")
        compose.onNodeWithTag("glance-wide").assertExists()
    }

    @Test fun chapterObjectsExposeOpenAndAskTalkBackActions() {
        seed(full = true)
        await("story-book")
        // Le livre est calculé hors du fil principal : attendre ses années plutôt que son premier état.
        compose.awaitOrDump("années du livre", 30_000) { runCatching { compose.onNodeWithTag("story-book").performScrollToNode(prefix("story-year-")) }.isSuccess }
        compose.waitForIdle()
        val month = firstTag("chapter-month-")
        assertTrue(customActions(month).map { it.label }.containsAll(listOf("Ouvrir", "Demander")))
        assertTouchableSemantics(month)
        click(month)
        // The prepared book can be visible before its session details finish on Default.
        await("chapter-page")
        scrollTo("chapter-page", hasTestTag("chapter-moments"))
        val moment = firstTag("chapter-moment-")
        assertTrue(customActions(moment).map { it.label }.containsAll(listOf("Ouvrir", "Demander")))
        assertTouchableSemantics(moment)
        click("story-view-gallery")
        scrollTo("gallery", prefix("gallery-tile-"))
        val tile = firstTag("gallery-tile-")
        assertTrue(customActions(tile).map { it.label }.containsAll(listOf("Ouvrir", "Demander")))
        assertTouchableSemantics(tile)
    }

    @Test fun selfKnowledgeReadsTheEmptyCurrentJournal() {
        seed(full = false)
        click("story-view-self"); await("self-knowledge-empty")
        compose.onNodeWithText("Aucun constat sportif accompagné de sources", substring = true, ignoreCase = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("self-actions-empty").assertExists()
        capture("clair-ce-que-je-sais-vide")
    }

    @Test fun reducedMotionKeepsTheBookReadable() {
        Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try { seed(full = true); await("story-book"); click("chapter-month-m-${YearMonth.from(today)}"); await("chapter-title") }
        finally { Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    }
}
