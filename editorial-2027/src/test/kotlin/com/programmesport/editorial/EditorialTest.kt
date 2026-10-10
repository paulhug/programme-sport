package com.programmesport.editorial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class EditorialTest {
    private val corpus = EditorialCorpus.default
    private val start = LocalDate.of(2027, 1, 4) // un lundi

    // ---------------------------------------------------------------- Corpus

    @Test
    fun corpusIsCleanAndCoversEveryCategory() {
        assertEquals(emptyList<String>(), corpus.validate())
        assertTrue("corpus initial substantiel : ${corpus.size}", corpus.size >= 500)
        val categories = corpus.entries.flatMap { it.categories }.toSet()
        assertEquals("catégories sans aucune entrée", emptySet<Category>(), Category.entries.toSet() - categories)
        assertEquals("tons sans aucune entrée", emptySet<Tone>(), Tone.entries.toSet() - corpus.entries.flatMap { it.tones }.toSet())
        assertTrue("assez de titres de semaine pour un an sans répétition", corpus.weekTitles.size >= 52)
        // Les sources demandées sont présentes, avec leur vraie nature.
        mapOf(
            "bible-esaie-6-8" to EntryKind.SCRIPTURE, "fury-here-am-i" to EntryKind.FICTION_QUOTE,
            "eric-thomas-beast" to EntryKind.REAL_QUOTE, "crawford-surprise" to EntryKind.REAL_QUOTE,
            "hallyday-dakar" to EntryKind.REAL_QUOTE, "got-winter" to EntryKind.FICTION_QUOTE,
            "wandavision-grief" to EntryKind.FICTION_QUOTE, "fd-sicario-mains" to EntryKind.FICTIONAL_DIALOGUE,
            "fd-thriller-monstres" to EntryKind.FICTIONAL_DIALOGUE, "nemo-swimming" to EntryKind.FICTION_QUOTE,
        ).forEach { (id, kind) -> assertEquals(id, kind, corpus[id]?.kind) }
    }

    @Test
    fun inventedTextIsNeverPresentedAsAQuote() {
        corpus.entries.filter { it.kind == EntryKind.ORIGINAL || it.kind == EntryKind.FICTIONAL_DIALOGUE }.forEach { e ->
            assertTrue(e.id, e.author == null && e.character == null && e.work == null)
            assertTrue(e.id, e.attributionFr.startsWith("Programme Sport") || e.attributionFr.startsWith("Dialogue fictif — inspiration "))
        }
        assertEquals("Dialogue fictif — inspiration Sicario", corpus["fd-sicario-mains"]!!.attributionFr)
        // Une attribution douteuse le dit, partout où elle s'affiche.
        corpus.entries.filter { it.reliability == Reliability.UNCERTAIN }.forEach { e ->
            assertTrue(e.id, e.attributionFr.endsWith("(attribution incertaine)"))
            assertTrue("${e.id} : la fiche doit dire d'où vient le doute", e.contextFr != null)
        }
        // Le langage cru ne vient que d'œuvres réelles, jamais d'un texte inventé.
        corpus.entries.filter { it.crude }.forEach { assertEquals(it.id, EntryKind.FICTION_QUOTE, it.kind) }
    }

    @Test
    fun attributionsReadNaturally() {
        assertEquals("Ésaïe 6:8, trad. Louis Segond 1910", corpus["bible-esaie-6-8"]!!.attributionFr)
        assertEquals("Eddard Stark — Game of Thrones (2011)", corpus["got-winter"]!!.attributionFr)
        assertEquals("Proverbe japonais", corpus["jp-nana-korobi"]!!.attributionFr)
        assertEquals("Winston Churchill (attribution incertaine)", corpus["churchill-success-final"]!!.attributionFr)
        assertEquals("Programme Sport — inspiration Albert Camus, Retour à Tipasa", corpus["wk-ete-invincible"]!!.attributionFr)
        assertEquals("pas d'auteur répété", "Sénèque, Lettres à Lucilius, 1, 3", corpus["seneque-tempus"]!!.attributionFr)
        assertEquals("Michel de Montaigne, Essais, II, 12 (Apologie de Raymond Sebond)", corpus["montaigne-que-sais-je"]!!.attributionFr)
        assertEquals("Jules César, Suétone, Vie des douze Césars, César, 37", corpus["cesar-veni-vidi-vici"]!!.attributionFr)
    }

    @Test
    fun validationCatchesProvenanceMistakes() {
        fun entry(id: String, kind: EntryKind, r: Reliability, use: Usage, t: String = "Phrase.", author: String? = null, character: String? = null,
                  insp: String? = null, lang: String = "fr", original: String? = null, tr: String? = null, wk: Boolean = false) =
            EditorialEntry(id, t, original, lang, kind, r, author, character, null, null, listOf(Category.ORIGINAL), listOf(Tone.OFFBEAT),
                translation = tr, inspiredBy = insp, usage = use, weekTitle = wk)
        val bad = EditorialCorpus(listOf(
            entry("faux-dialogue", EntryKind.FICTIONAL_DIALOGUE, Reliability.ORIGINAL, Usage.OWN, character = "Alejandro", insp = "Sicario"),
            entry("dialogue-sans-source", EntryKind.FICTIONAL_DIALOGUE, Reliability.ORIGINAL, Usage.OWN),
            entry("original-attribue", EntryKind.ORIGINAL, Reliability.SOURCED, Usage.OWN),
            entry("scene-entiere", EntryKind.REAL_QUOTE, Reliability.ATTRIBUTED, Usage.SHORT_EXCERPT, author = "X", t = List(60) { "mot" }.joinToString(" ")),
            entry("sans-original", EntryKind.REAL_QUOTE, Reliability.ATTRIBUTED, Usage.SHORT_EXCERPT, author = "X", lang = "en"),
            entry("cliche", EntryKind.ORIGINAL, Reliability.ORIGINAL, Usage.OWN, t = "Rise. Grind. Conquer. Repeat.", wk = true),
            entry("cliche", EntryKind.ORIGINAL, Reliability.ORIGINAL, Usage.OWN),
        )).validate().joinToString("\n")
        listOf(
            "faux-dialogue : un texte inventé n'a ni auteur ni personnage réels",
            "dialogue-sans-source : dialogue fictif sans inspiration déclarée",
            "original-attribue : un texte inventé est ORIGINAL, jamais attribué",
            "scene-entiere : extrait trop long pour une œuvre protégée",
            "sans-original : original manquant (langue en)",
            "sans-original : traducteur non indiqué",
            "cliche : titre de semaine banni (cliché)",
            "cliche : identifiant en double",
        ).forEach { assertTrue("attendu : $it\nobtenu :\n$bad", bad.contains(it)) }
    }

    // ---------------------------------------------------------------- Phrase du jour

    @Test
    fun dailyPickIsStableWithinADayAndRecordedOnce() {
        val store = InMemoryEditorialStore()
        val selector = DailySelector(corpus)
        val first = selector.show(start, store)
        repeat(3) { assertEquals(first, selector.show(start, store)) }
        assertEquals(1, store.history().size)
        assertEquals(ShownEntry(first.id, "2027-01-04", Slot.DAILY, "2027-W01"), store.history().single())
        // Même graine, même historique : même choix (rouvrir l'application ne change rien).
        assertEquals(selector.pick(start.plusDays(1), store.history()), DailySelector(corpus).pick(start.plusDays(1), store.history()))
        assertTrue("les titres de semaine purs ne sont jamais phrase du jour", corpus.daily.none { !it.daily })
    }

    @Test
    fun aYearOfDailyPicksStaysVariedWithoutVisibleRepetition() {
        val store = InMemoryEditorialStore()
        val selector = DailySelector(corpus)
        val days = (0 until 365).map { start.plusDays(it.toLong()) }
        val picks = days.map { selector.show(it, store) }

        assertEquals("aucune phrase deux fois dans l'année", picks.size, picks.map { it.id }.toSet().size)
        picks.windowed(10).forEach { w ->
            val people = w.mapNotNull { it.author ?: it.character }
            assertEquals("même personne deux fois en 10 jours : $people", people.size, people.toSet().size)
        }
        picks.windowed(7).forEach { w ->
            val works = w.mapNotNull { it.work?.title }
            assertEquals("même œuvre deux fois en 7 jours : $works", works.size, works.toSet().size)
            assertTrue("surcharge militaire", w.count { Category.MILITARY in it.categories } <= 1)
        }
        picks.windowed(14).forEach { w -> assertTrue("surcharge motivation", w.count { Category.MOTIVATION in it.categories } <= 3) }
        picks.windowed(3).forEach { w -> assertTrue("trois jours du même ton : ${w.map { it.id }}", w.map { it.tones.first() }.toSet().size > 1) }
        picks.windowed(5).forEach { w ->
            val u = w.mapNotNull { it.universe }
            assertEquals("même univers deux fois en 5 jours : $u", u.size, u.toSet().size)
        }
        // Éclectique : pas une base « motivation sport ».
        val sportLike = setOf(Category.SPORT, Category.BODYBUILDING, Category.MOTIVATION, Category.MILITARY, Category.COMBAT)
        val share = picks.count { it.categories.any { c -> c in sportLike } }.toFloat() / picks.size
        assertTrue("part sport/motivation : $share", share < 0.4f)
        assertTrue(picks.map { it.kind }.toSet().size == EntryKind.entries.size)
        picks.zipWithNext().forEach { (a, b) -> assertNotEquals("même registre deux jours de suite : ${a.id}, ${b.id}", a.categories.first(), b.categories.first()) }
        // Aucun registre ne fait à lui seul la bibliothèque d'une année, même s'il est le plus fourni du corpus.
        val registers = picks.groupingBy { it.categories.first() }.eachCount()
        assertTrue("registre dominant : $registers", registers.values.max() < picks.size * 0.2)
        assertTrue("au moins 15 registres dans l'année : ${registers.size}", registers.size >= 15)
    }

    @Test
    fun contextNudgesButNeverGoverns() {
        val hard = DayContext(DayContext.Effort.HARD)
        val warrior = setOf(Tone.WARRIOR, Tone.MOTIVATING, Tone.DARK)
        fun share(ctx: DayContext, salt: Long): Float {
            val store = InMemoryEditorialStore()
            val s = DailySelector(corpus, salt = salt)
            val picks = (0 until 200).map { s.show(start.plusDays(it.toLong()), store, ctx) }
            return picks.count { p -> p.tones.any { it in warrior } }.toFloat() / picks.size
        }
        val neutral = (1L..4L).map { share(DayContext(), it) }.average()
        val heavy = (1L..4L).map { share(hard, it) }.average()
        assertTrue("le contexte infléchit : $neutral → $heavy", heavy > neutral)
        assertTrue("le contexte ne gouverne pas : $heavy", heavy < 0.75)
    }

    @Test
    fun crudeEntriesCanBeExcluded() {
        val store = InMemoryEditorialStore()
        val s = DailySelector(corpus)
        val ctx = DayContext(allowCrude = false)
        assertTrue((0 until 365).map { s.show(start.plusDays(it.toLong()), store, ctx) }.none { it.crude })
        assertTrue(corpus.entries.any { it.crude })
    }

    @Test
    fun smallOrFilteredCorpusRelaxesRulesInsteadOfFailing() {
        val tiny = EditorialCorpus(corpus.entries.filter { it.universe == "South Park" })
        val store = InMemoryEditorialStore()
        val s = DailySelector(tiny)
        val picks = (0 until 30).map { s.show(start.plusDays(it.toLong()), store) }
        assertEquals(30, picks.size)
        // Corpus épuisé : on repasse d'abord par les moins récemment vues.
        assertEquals(tiny.daily.size, picks.take(tiny.daily.size).map { it.id }.toSet().size)
    }

    // ---------------------------------------------------------------- Titres de semaine

    @Test
    fun weekTitleHoldsAllWeekAndNeverRepeatsInAYear() {
        val store = InMemoryEditorialStore()
        val s = WeekTitleSelector(corpus)
        val titles = (0 until 52).map { w ->
            val monday = start.plusWeeks(w.toLong())
            val t = s.show(monday, store)
            (1..6).forEach { d -> assertEquals("stable du lundi au dimanche", t, s.show(monday.plusDays(d.toLong()), store)) }
            assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
            t
        }
        assertEquals(52, store.history().count { it.slot == Slot.WEEK_TITLE })
        assertEquals(52, titles.map { it.id }.toSet().size)
        titles.zipWithNext().forEach { (a, b) ->
            assertNotEquals("même ton deux semaines de suite", a.tones.first(), b.tones.first())
            if (a.universe != null) assertNotEquals(a.universe, b.universe)
        }
        assertTrue(titles.none { t -> EditorialCorpus.BANNED_TITLES.any { t.textFr.contains(it, ignoreCase = true) } })
        assertTrue("des sources variées, pas seulement nos phrases", titles.map { it.kind }.toSet().size >= 3)
    }

    // ---------------------------------------------------------------- Recherche, historique, favoris, fiche

    @Test
    fun searchFindsByTextPeopleWorksAndFilters() {
        val search = EditorialSearch(corpus)
        fun ids(q: String, scope: EditorialSearch.Scope = EditorialSearch.Scope.ALL) = search.search(q, scope).map { it.entry.id }

        assertEquals("camus-sisyphe", ids("sisyphe").first())
        assertTrue("sans accents ni casse", "seneque-astra" in ids("SENEQUE etoiles"))
        assertTrue("préfixe pendant la frappe", "nemo-swimming" in ids("dor"))
        assertTrue("dans le texte original", "got-winter" in ids("\"winter is coming\""))
        assertTrue(ids("auteur:sénèque").all { corpus[it]!!.author == "Sénèque" })
        assertTrue("yoda-fear" in ids("univers:\"star wars\" peur"))
        assertTrue(ids("type:proverbe langue:ja").all { corpus[it]!!.kind == EntryKind.PROVERB && corpus[it]!!.lang == "ja" })
        assertTrue(ids("ton:absurde").all { Tone.ABSURD in corpus[it]!!.tones })
        assertTrue("fd-sicario-mains" in ids("oeuvre:sicario"))
        assertTrue("tag" , "fury-here-am-i" in ids("tag:ésaïe"))
        assertEquals("mots en ET", emptyList<String>(), ids("sisyphe stockholm"))
    }

    @Test
    fun historyAndFavoritesAreSearchableAndSortable() {
        val store = InMemoryEditorialStore()
        val daily = DailySelector(corpus)
        val shown = (0 until 20).map { daily.show(start.plusDays(it.toLong()), store) }
        WeekTitleSelector(corpus).show(start, store)
        store.setFavorite(shown[3].id, true, "2027-01-08")
        store.setFavorite(shown[3].id, true, "2027-01-09") // idempotent
        store.setFavorite(shown[5].id, true, "2027-01-10")
        store.setFavorite(shown[5].id, false, "2027-01-11")
        assertEquals(listOf(Favorite(shown[3].id, "2027-01-08")), store.favorites())

        val search = EditorialSearch(corpus)
        val inHistory = search.search("", EditorialSearch.Scope.history(store)).map { it.entry.id }.toSet()
        assertTrue(shown.map { it.id }.toSet().all { it in inHistory })
        val week2 = search.search("", EditorialSearch.Scope.history(store, from = "2027-01-11", until = "2027-01-17")).map { it.entry.id }
        assertEquals(shown.subList(7, 14).map { it.id }.toSet(), week2.toSet())
        assertEquals(listOf(shown[3].id), search.search("", EditorialSearch.Scope.favorites(store)).map { it.entry.id })

        val newest = EditorialHistory.items(store, corpus, EditorialHistory.Sort.NEWEST, Slot.DAILY)
        assertEquals(shown.reversed().map { it.id }, newest.map { it.entry?.id })
        assertEquals(1, EditorialHistory.items(store, corpus, slot = Slot.WEEK_TITLE).size)
    }

    @Test
    fun retiredReferencesStayListedAsRetiredNeverReplaced() {
        // Un identifiant disparu du corpus (mise à jour) reste dans l'historique et les favoris, marqué « retiré ».
        val store = InMemoryEditorialStore()
        store.record(ShownEntry("got-winter", "2027-02-01", Slot.DAILY, "2027-W05"))
        store.record(ShownEntry("retiree-inconnue", "2027-02-02", Slot.DAILY, "2027-W05"))
        store.setFavorite("retiree-inconnue", true, "2027-02-02")
        store.setFavorite("got-winter", true, "2027-02-03")
        val newest = EditorialHistory.items(store, corpus)
        assertEquals(listOf("retiree-inconnue", "got-winter"), newest.map { it.shown.entryId })
        assertTrue(newest[0].retired && newest[0].entry == null)
        val byAuthor = EditorialHistory.items(store, corpus, EditorialHistory.Sort.AUTHOR)
        assertEquals("retiree-inconnue", byAuthor.last().shown.entryId)
        val favorites = EditorialHistory.favorites(store, corpus)
        assertEquals(listOf("got-winter", "retiree-inconnue"), favorites.map { it.favorite.entryId })
        assertTrue(favorites[1].retired && !favorites[0].retired)
    }

    @Test
    fun quoteSheetCarriesEverythingAndShareKeepsAttribution() {
        val store = InMemoryEditorialStore()
        store.record(ShownEntry("got-winter", "2027-02-01", Slot.DAILY, "2027-W05"))
        store.record(ShownEntry("got-winter", "2026-03-02", Slot.DAILY, "2026-W10"))
        store.setFavorite("got-winter", true, "2027-02-01")
        val sheet = QuoteSheet.of(corpus["got-winter"]!!, store)
        assertTrue(sheet.favorite)
        assertEquals(listOf("2026-03-02", "2027-02-01"), sheet.shownOn)
        assertEquals("Winter is coming.", sheet.originalText)
        assertEquals("Réplique", sheet.kindFr)
        assertEquals("Source précise", sheet.reliabilityFr)
        assertEquals("Extrait court d'une œuvre protégée", sheet.usageFr)
        assertEquals("« L'hiver vient. »\n— Eddard Stark — Game of Thrones (2011)\nWinter is coming.", sheet.shareText)
        val fictional = QuoteSheet.of(corpus["fd-sicario-mains"]!!, store)
        assertTrue(fictional.shareText.endsWith("— Dialogue fictif — inspiration Sicario"))
    }

    // ---------------------------------------------------------------- Échelle 10 000+

    @Test
    fun scalesToTenThousandEntries() {
        val big = EditorialCorpus((0 until 10_000).map { i -> corpus.entries[i % corpus.size].let { it.copy(id = "${it.id}-$i") } })
        val t0 = System.nanoTime()
        val search = EditorialSearch(big)
        val hits = search.search("courage")
        val indexMs = (System.nanoTime() - t0) / 1e6
        val t1 = System.nanoTime()
        repeat(20) { search.search("ton:melancolique pluie") }
        val queryMs = (System.nanoTime() - t1) / 1e6 / 20
        val store = InMemoryEditorialStore()
        val selector = DailySelector(big)
        val t2 = System.nanoTime()
        (0 until 60).forEach { selector.show(start.plusDays(it.toLong()), store) }
        val pickMs = (System.nanoTime() - t2) / 1e6 / 60
        println("10 000 entrées (JVM de développement, pas un téléphone) : index + 1re requête ${"%.0f".format(indexMs)} ms, requête ${"%.1f".format(queryMs)} ms, tirage ${"%.1f".format(pickMs)} ms")
        assertTrue(hits.isNotEmpty())
        assertTrue("index $indexMs ms", indexMs < 3_000)
        assertTrue("requête $queryMs ms", queryMs < 200)
        assertTrue("tirage $pickMs ms", pickMs < 200)
        assertFalse(big.validate().any { "double" in it })
    }
}
