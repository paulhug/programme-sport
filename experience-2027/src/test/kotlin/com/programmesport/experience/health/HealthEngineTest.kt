package com.programmesport.experience.health

import com.programmesport.experience.health.HealthDemo.PHONE
import com.programmesport.experience.health.HealthDemo.WATCH
import com.programmesport.experience.health.HealthDemo.now
import com.programmesport.experience.health.HealthDemo.today
import com.programmesport.experience.health.HealthDemo.value
import com.programmesport.experience.health.HealthDemo.zone
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vérité des données et états difficiles du moteur Santé (HEALTH-2027). Données : DÉMO synthétiques. */
class HealthEngineTest {
    private val series = SeriesComposer(zone)
    private val daily = DailyComposer(zone)
    private fun window(days: Long) = TimeWindow(today.minusDays(days - 1).atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())

    // ------------------------------------------------------------------ catalogue et précision

    @Test fun valuesNeverGainPrecisionTheyDoNotHave() {
        val weight = HealthCatalog.spec("weight"); val bpm = HealthCatalog.spec("resting_heart_rate"); val steps = HealthCatalog.spec("steps")
        assertEquals("72 kg", HealthCatalog.format(BigDecimal("72"), "kg", weight))
        assertEquals("72,4 kg", HealthCatalog.format(BigDecimal("72.4"), "kg", weight))
        assertEquals("72,5 kg", HealthCatalog.format(BigDecimal("72.46"), "kg", weight)) // affichage moins précis, jamais plus
        assertEquals("54 bpm", HealthCatalog.format(BigDecimal("54"), "bpm", bpm))
        assertEquals("12 480 pas", HealthCatalog.format(BigDecimal("12480"), "count", steps))
        assertEquals("55,3 bpm", HealthCatalog.format(BigDecimal("55.3333"), "bpm", bpm, calculated = true)) // un calcul : une décimale de plus au plus
        assertEquals("7 h 12 min", HealthCatalog.format(BigDecimal(7 * 3600 + 12 * 60), "s", HealthCatalog.spec("sleep_duration")))
        // Métrique et unité inconnues : montrées telles quelles, jamais cachées ni converties.
        val unknown = HealthCatalog.spec("glucose_x", "Nutrition", "Glucose (source)")
        assertEquals(MetricNature.SPOT, unknown.nature); assertEquals(HealthFamily.NUTRITION, unknown.family)
        assertEquals("5,4 mmol/L", HealthCatalog.format(BigDecimal("5.4"), "mmol/L", unknown))
    }

    // ------------------------------------------------------------------ séries

    @Test fun absenceIsNeverDrawnAndEveryPlottedPointIsARealObservation() {
        val values = HealthDemo.resting()
        val scene = series.compose(SeriesKey("resting_heart_rate", "bpm", WATCH), values, window(30), now.toInstant())
        val ids = values.map { it.id }.toSet()
        assertTrue(scene.points.all { it.obs.id in ids })
        // Le silence de 3 jours (il y a 20–22 jours) est une lacune : ligne coupée, phrase dite.
        assertTrue(scene.gaps.any { Duration.between(it.from, it.until).toDays() >= 3 })
        assertTrue("la ligne est coupée en segments", scene.points.map { it.segment }.distinct().size >= 2)
        assertNotNull(scene.gapSummaryFr)
        val s = scene.stats!!
        assertEquals(values.filter { scene.window.contains(it.at) }.minOf { it.value }, s.min.value)
        assertTrue(s.min.id in ids && s.max.id in ids)
        assertTrue(scene.descriptionFr.contains("lacune"))
    }

    @Test fun aDenseSeriesKeepsTrueExtremesInEachSlice() {
        val values = HealthDemo.heartToday()
        val key = SeriesKey("heart_rate", "bpm", WATCH)
        val scene = SeriesComposer(zone, budget = 40).compose(key, values, TimeWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()), now.toInstant())
        assertTrue(scene.dense)
        assertTrue(scene.envelopes.all { e -> e.low.obs.value <= e.high.obs.value })
        // Les extrêmes de la fenêtre restent tracés, avec leur identité réelle.
        assertTrue(scene.points.any { it.obs.value == values.maxOf { v -> v.value } })
        assertTrue(scene.points.any { it.obs.value == values.minOf { v -> v.value } })
        assertTrue(scene.sampledOut > 0)
        // Montre retirée (3 h 10 → 4 h 40) : lacune, aucune plage à cheval dessus.
        val gap = scene.gaps.single { !it.open }
        assertTrue(scene.envelopes.none { it.x0 < gap.x0 && it.x1 > gap.x1 })
        // Fenêtre qui déborde dans le futur : « maintenant » est marqué, l'après n'est pas une absence.
        assertNotNull(scene.nowX)
        assertTrue(scene.gaps.none { it.until.isAfter(now.toInstant()) })
    }

    @Test fun inspectionAlwaysLandsOnARealObservationAndStepsAreAccessible() {
        val scene = series.compose(SeriesKey("resting_heart_rate", "bpm", WATCH), HealthDemo.resting(), window(14), now.toInstant())
        val p = SeriesComposer.inspect(scene, 0.5f)!!
        assertTrue(scene.points.contains(p))
        val next = SeriesComposer.step(scene, p.obs.id, 1)!!
        assertTrue(next.obs.at > p.obs.at)
        assertEquals(scene.points.last(), SeriesComposer.step(scene, scene.points.last().obs.id, 1))
        assertEquals(scene.points.last(), SeriesComposer.step(scene, null, 1))
    }

    @Test fun sourcesAreNeverMixedAndDuplicatesCountOnce() {
        val a = value("resting_heart_rate", "Cardio", "FC repos", 55, "bpm", today.atTime(7, 0).atZone(zone).toInstant(), revision = "dup")
        val other = value("resting_heart_rate", "Cardio", "FC repos", 80, "bpm", today.atTime(7, 1).atZone(zone).toInstant(), key = PHONE)
        val scene = series.compose(SeriesKey("resting_heart_rate", "bpm", WATCH), listOf(a, a, other), window(2), now.toInstant())
        assertEquals(1, scene.stats!!.count)
        assertEquals(BigDecimal(55), scene.stats!!.max.value)
        assertEquals("Une seule mesure dans cette période : rien à relier.", scene.emptyFr)
    }

    @Test fun emptySeriesSaysSoAndSparseSeriesInventsNoGapCadence() {
        val key = SeriesKey("weight", "kg", HealthDemo.SCALE)
        val empty = series.compose(key, emptyList(), window(7), now.toInstant())
        assertTrue(empty.points.isEmpty()); assertNotNull(empty.emptyFr); assertNull(empty.stats)
        val two = HealthDemo.weight().take(2)
        val sparse = series.compose(key, two, window(30), now.toInstant())
        assertEquals(2, sparse.points.size)
        assertTrue("deux mesures ne suffisent pas à établir une cadence", sparse.gaps.isEmpty())
    }

    @Test fun usualRangeNeedsEnoughPriorObservationsAndIsPersonal() {
        val values = HealthDemo.resting()
        val w = window(14)
        val scene = series.compose(SeriesKey("resting_heart_rate", "bpm", WATCH), values, w, now.toInstant(), previous = values)
        val usual = scene.usual!!
        assertTrue(usual.low <= usual.high && usual.basedOn >= SeriesComposer.USUAL_MIN)
        assertTrue(usual.textFr.contains("pas une norme médicale"))
        val fewPrior = values.filter { it.at >= w.from.minus(Duration.ofDays(5)) }
        assertNull(series.compose(SeriesKey("resting_heart_rate", "bpm", WATCH), values, w, now.toInstant(), previous = fewPrior).usual)
    }

    // ------------------------------------------------------------------ jours

    @Test fun aDayWithoutStepsIsAbsentNotZeroAndTodayIsPartial() {
        val values = HealthDemo.steps()
        val scene = daily.fromValues(SeriesKey("steps", "count", PHONE), values, today.minusDays(13), today, now.toInstant(),
            factWindow = com.programmesport.healtharchive.HealthMetricRange(today.minusDays(34).atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()))
        val absent = scene.slots.filterIsInstance<DaySlot.Absent>().map { it.day }
        assertEquals(listOf(today.minusDays(10), today.minusDays(9)), absent)
        val todaySlot = scene.slots.last() as DaySlot.Present
        assertTrue(todaySlot.partial); assertEquals(DayValueKind.SUM_OF_INTERVALS, todaySlot.kind)
        assertEquals(values.filter { it.at.atZone(zone).toLocalDate() == today }.fold(BigDecimal.ZERO) { a, v -> a + v.value }, todaySlot.value)
        // Statistiques sur les journées complètes seulement.
        assertEquals(scene.slots.count { it is DaySlot.Present } - 1, scene.stats!!.daysWithValue)
        assertTrue(scene.bars); assertTrue(scene.captionFr.contains("ce n'est pas zéro"))
    }

    @Test fun aDailyValueReceivedTodayIsCompleteOnlyQuantitiesArePartial() {
        val scene = daily.fromValues(SeriesKey("resting_heart_rate", "bpm", WATCH), HealthDemo.resting(), today.minusDays(6), today, now.toInstant())
        val todaySlot = scene.slots.last() as DaySlot.Present
        assertFalse(todaySlot.partial); assertEquals(DayValueKind.OBSERVED, todaySlot.kind)
        assertEquals("vendredi 9 octobre", todaySlot.dayFr)
        // Toutes les nuits de démonstration restent de vraies nuits (moins de 12 h), même couchées après minuit.
        assertTrue(HealthDemo.nights().all { java.time.Duration.between(it.start, it.end).toHours() in 5..11 })
    }

    @Test fun futureDaysAreNeitherDataNorAbsence() {
        val scene = daily.fromValues(SeriesKey("steps", "count", PHONE), HealthDemo.steps(), today.minusDays(3), today.plusDays(3), now.toInstant())
        assertEquals(3, scene.slots.count { it is DaySlot.Future })
        assertTrue(scene.slots.filterIsInstance<DaySlot.Future>().all { it.day > today })
    }

    @Test fun daylightSavingDaysKeepTheirOwnValues() {
        // 25 octobre 2026 : passage à l'heure d'hiver à Paris (journée de 25 h).
        val dst = LocalDate.of(2026, 10, 25)
        val vals = (0 until 25).map { h -> value("steps", "Activité", "Pas", 100, "count", dst.atStartOfDay(zone).plusHours(h.toLong()).toInstant(), key = PHONE) } +
            value("steps", "Activité", "Pas", 7, "count", dst.plusDays(1).atStartOfDay(zone).toInstant(), key = PHONE)
        val scene = daily.fromValues(SeriesKey("steps", "count", PHONE), vals, dst, dst.plusDays(1), ZonedDateTime.of(2026, 11, 2, 12, 0, 0, 0, zone).toInstant())
        assertEquals(BigDecimal(2500), (scene.slots[0] as DaySlot.Present).value)
        assertEquals(BigDecimal(7), (scene.slots[1] as DaySlot.Present).value)
    }

    @Test fun aggregatedDaysAreCalculationsAndSayItAndALimitedReadIsPartial() {
        val values = HealthDemo.heartToday()
        val acc = com.programmesport.healtharchive.HealthMetricDayAccumulator(today, today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
        acc.add(values)
        val scene = daily.fromAggregates(SeriesKey("heart_rate", "bpm", WATCH), listOfNotNull(acc.build()), today.minusDays(6), today, now.toInstant(), limited = true)
        val slot = scene.slots.last() as DaySlot.Present
        assertEquals(DayValueKind.MEAN_OF_DAY, slot.kind); assertTrue(slot.partial)
        assertTrue(scene.descriptionFr.contains("Lecture limitée"))
        assertEquals(6, scene.slots.count { it is DaySlot.Absent })
    }

    // ------------------------------------------------------------------ inhabituel

    @Test fun unusualIsACountNeverADiagnosis() {
        val spec = HealthCatalog.spec("resting_heart_rate")
        val prior = (1..30).map { BigDecimal(50 + it % 7) }
        val s = Unusual.of(BigDecimal(70), prior, spec)!!
        assertEquals(1, s.direction); assertEquals(30, s.beyond)
        assertTrue(s.textFr.startsWith("Plus haute que tes 30 mesures précédentes"))
        assertTrue(s.textFr.contains("sans autre conclusion"))
        assertNull("une valeur ordinaire n'est pas signalée", Unusual.of(BigDecimal(53), prior, spec))
        assertNull("moins de dix mesures : rien à démontrer", Unusual.of(BigDecimal(90), prior.take(9), spec))
        val partial = Unusual.of(BigDecimal(55.5), (1..20).map { BigDecimal(if (it <= 19) 50 else 60) }, spec)!!
        assertEquals("Plus haute que 19 de tes 20 mesures précédentes. Inhabituel pour toi, sans autre conclusion.", partial.textFr)
    }

    // ------------------------------------------------------------------ sommeil

    @Test fun nightsAreDatedByWakeCountedOnceAndNeverGivenInventedPhases() {
        val nights = HealthDemo.nights()
        val scene = SleepComposer(zone).compose(nights, today.minusDays(29), today, now.toInstant())
        val first = scene.nights.first()
        assertEquals(today, first.wakeDay)
        assertTrue(first.hasPhases); assertTrue(first.bands.all { it.x0 >= 0f && it.x1 <= 1.0001f && it.x1 > it.x0 })
        val merged = scene.nights.single { it.id == "demo-night-1" }
        assertEquals("Vue par 2 sources, comptée comme une seule nuit.", merged.mergedFr)
        val noPhases = scene.nights.single { it.id == "demo-night-2" }
        assertFalse(noPhases.hasPhases); assertTrue(noPhases.bands.isEmpty()); assertTrue(noPhases.descriptionFr.contains("phases indisponibles"))
        // Nuits absentes : emplacements vides dans la tendance et la régularité.
        assertNull(scene.trend!!.slots.single { it.wakeDay == today.minusDays(4) }.nightId)
        assertNull(scene.regularity!!.slots.single { it.wakeDay == today.minusDays(4) }.bedX)
        assertTrue(scene.limitsFr.first().contains("ces durées restent distinctes"))
        assertNotNull(scene.regularity!!.bedSpreadFr)
        // Le score Samsung est attribué, jamais réinterprété.
        assertTrue(scene.nights.mapNotNull { it.scoreFr }.all { it.contains("Score de sommeil Samsung") })
    }

    @Test fun noNightsIsAnHonestEmptyState() {
        val scene = SleepComposer(zone).compose(emptyList(), today.minusDays(6), today, now.toInstant())
        assertTrue(scene.nights.isEmpty()); assertNotNull(scene.emptyFr); assertNull(scene.trend)
    }

    // ------------------------------------------------------------------ cardio

    @Test fun heartDistributionCountsMeasuresNotTimeAndPressureIsPairedStrictly() {
        val cardio = CardioComposer(zone)
        val day = TimeWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
        val heart = cardio.heartDay(SeriesKey("heart_rate", "bpm", WATCH), HealthDemo.heartToday(), day, now.toInstant(), HealthDemo.nights(2), HealthDemo.activities())
        val d = heart.distribution!!
        assertEquals(HealthDemo.heartToday().size, d.bins.sumOf { it.count })
        assertTrue(d.captionFr.contains("Ce n'est pas un temps passé"))
        assertTrue(heart.context.any { it.sleep } && heart.context.any { !it.sleep })
        val bp = cardio.pressure(HealthDemo.pressure(), window(30))
        assertEquals(3, bp.pairs.size)
        assertEquals(1, bp.unpaired.size)
        assertTrue(bp.pairs.all { it.systolic.revision == it.diastolic.revision && it.systolic.at == it.diastolic.at })
    }

    // ------------------------------------------------------------------ activité

    @Test fun anActivitySeenTwiceCountsOnceAndEmptyWeeksCountZero() {
        val scene = ActivityComposer(zone).compose(HealthDemo.activities(), today.minusDays(27), today)
        assertEquals(4, scene.sessions.size)
        assertEquals("Vue par 2 sources, comptée une fois.", scene.sessions.first().mergedFr)
        assertTrue(scene.sessions.first().paceFr!!.endsWith("(calcul)"))
        assertTrue(scene.sessions.single { it.id == "demo-bike" }.conflictsFr!!.contains("distance"))
        assertTrue(scene.weeks.any { it.sessions == 0 })
        assertEquals(4, scene.weeks.sumOf { it.sessions })
    }

    // ------------------------------------------------------------------ accueil

    @Test fun homeShowsOnlyWhatExistsAndSaysChangesAndSilencesFactually() {
        val values = HealthDemo.everything().filter { it.at.atZone(zone).toLocalDate() >= today.minusDays(34) } + HealthDemo.heartToday()
        val scene = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), values, HealthDemo.nights(35), HealthDemo.activities()))
        val titles = scene.objects.map { it.titleFr }
        assertEquals(listOf("Nuit", "Cœur", "Mouvement"), titles.take(3))
        assertTrue("Corps" in titles && "Récupération" in titles)
        val heart = scene.objects.filterIsInstance<HomeObject.Heart>().single()
        assertEquals("Fréquence cardiaque au repos", heart.resting!!.labelFr)
        assertTrue(heart.others.any { it.labelFr == "Tension" && it.valueFr.contains("/") })
        // VFC du jour très au-dessus de ses 30 précédentes : changement compté, sans cause.
        assertTrue(scene.changes.any { it.textFr.startsWith("Variabilité cardiaque") && it.textFr.contains("sans autre conclusion") })
        assertTrue(scene.headlineFr.startsWith("Aujourd'hui : "))
        assertFalse(scene.descriptionFr.contains("score de forme"))
        assertNull(scene.emptyFr)
        assertTrue(scene.families.any { it.family == HealthFamily.SLEEP && it.summaryFr.contains("nuits") })
    }

    @Test fun silenceIsReportedOnlyWhenItExceedsTheSeriesOwnCadence() {
        // FC au repos quotidienne, puis plus rien depuis 6 jours.
        val values = HealthDemo.resting(40).filter { it.at.atZone(zone).toLocalDate() < today.minusDays(5) }
        val scene = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), values))
        val note = scene.missing.single { it.key?.metric == "resting_heart_rate" }
        assertTrue(note.textFr.startsWith("Fréquence cardiaque au repos : aucune mesure depuis"))
        // Pesées toutes les ~4 jours : 3 jours sans pesée n'est pas un manque.
        val weights = HealthDemo.weight().filter { it.at.atZone(zone).toLocalDate() <= today.minusDays(3) }
        val calm = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), weights))
        assertTrue(calm.missing.none { it.key?.metric == "weight" })
    }

    @Test fun emptyAndLimitedHomesAreHonest() {
        val empty = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), emptyList()))
        assertNotNull(empty.emptyFr); assertTrue(empty.objects.isEmpty())
        assertTrue(empty.headlineFr.startsWith("Aucune donnée Santé reçue sur cette période"))
        val limited = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), HealthDemo.everything(), limited = true))
        assertTrue(limited.objects.isEmpty()); assertEquals("Lecture limitée", limited.limitedFr)
        val read = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), HealthDemo.resting(), readStatusFr = "Lecture partielle"))
        assertTrue(read.missing.any { it.kind == NoteKind.READ && it.textFr.contains("Lecture partielle") })
    }

    /**
     * Accueil réel de la bêta 0.46 (photo) : pesées fréquentes d'une balance jusqu'au 16 sept., puis une pesée plus
     * récente d'une autre source. L'accueil montrait la plus ancienne et un « silence » de 28 j ; la cause des manques
     * (lecture à confirmer) était la dernière de treize lignes à la minute près.
     */
    @Test fun theLatestValueWinsTheReadCauseComesFirstAndSilencesAreInDays() {
        val scale = HealthDemo.weight().filter { it.at.atZone(zone).toLocalDate() <= today.minusDays(25) }
        val newest = scale.last().let { it.copy(revision = it.revision + "-p", sourceKey = PHONE, source = HealthDemo.PHONE_FR,
            at = now.minusDays(11).toInstant()) }
        val rest = HealthDemo.resting(40).filter { it.at.atZone(zone).toLocalDate() < today.minusDays(9) }
        val scene = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), scale + newest + rest,
            reads = listOf(SourceRead("Samsung direct", SourceReadKind.REVIEW))))
        val weight = scene.objects.filterIsInstance<HomeObject.Lines>().flatMap { it.lines }.single { it.key.metric == "weight" }
        assertEquals(PHONE, weight.key.sourceKey)
        assertEquals(1, weight.otherSources)
        assertTrue("pas de faux silence du poids", scene.missing.none { it.key?.metric == "weight" })
        assertEquals(NoteKind.READ, scene.missing.first().kind)
        val fc = scene.missing.single { it.key?.metric == "resting_heart_rate" }.textFr
        assertTrue(fc, Regex("depuis \\d+ jours \\(dernière ").containsMatchIn(fc))
        assertFalse("une seule source : non répétée", fc.contains(HealthDemo.WATCH_FR))
        assertFalse("jamais à la minute", fc.contains(" min"))
        assertTrue(scene.headlineFr, scene.headlineFr.startsWith("Rien de nouveau depuis le ") &&
            scene.headlineFr.endsWith(" : un aperçu de tes sources attend ta vérification."))
    }

    /**
     * L-CL-21 : « attend » n'est dit que pour un aperçu à vérifier. Une interruption, un échec, une autorisation retirée
     * ou un état inconnu ne deviennent jamais une attente ; sans cause connue, la tête date le silence et s'arrête là.
     */
    @Test fun theHeadlineNamesOnlyTheReadCauseThatIsKnown() {
        val stale = HealthDemo.resting(40).filter { it.at.atZone(zone).toLocalDate() < today.minusDays(9) }
        fun headline(vararg reads: SourceRead, legacy: String? = null) = HealthHomeComposer(zone)
            .compose(HealthHomeInputs(now, today.minusDays(34), stale, readStatusFr = legacy, reads = reads.toList()))
        val samsung = "Samsung direct"; val hc = "Health Connect"
        val cases = mapOf(
            SourceReadKind.REVIEW to "un aperçu de tes sources attend ta vérification",
            SourceReadKind.PAUSED to "la lecture de tes sources est interrompue",
            SourceReadKind.CANCELLED to "la lecture de tes sources est interrompue",
            SourceReadKind.FAILED to "la dernière lecture a échoué",
            SourceReadKind.PARTIAL to "la dernière lecture est partielle",
            SourceReadKind.READING to "une lecture est en cours",
            SourceReadKind.PERMISSION to "une autorisation de lecture est retirée",
        )
        cases.forEach { (kind, clause) ->
            val h = headline(SourceRead(samsung, kind)).headlineFr
            assertTrue("$kind : $h", h.startsWith("Rien de nouveau depuis le ") && h.endsWith(" : $clause."))
            if (kind != SourceReadKind.REVIEW) assertFalse("$kind n'est pas une attente : $h", h.contains("attend"))
        }
        // Inconnu, texte libre ou rien : le silence est daté, aucune cause n'est affirmée.
        listOf(headline(SourceRead(samsung, SourceReadKind.UNKNOWN)), headline(legacy = "Lecture à confirmer"), headline()).forEach {
            assertTrue(it.headlineFr, Regex("^Rien de nouveau depuis le \\d+\u00A0[a-zéû]+\\.$").matches(it.headlineFr))
        }
        // Photo de la bêta : un aperçu Samsung à vérifier et Health Connect interrompu. La plus déterminante d'abord.
        val both = headline(SourceRead(hc, SourceReadKind.PAUSED), SourceRead(samsung, SourceReadKind.REVIEW))
        assertTrue(both.headlineFr, both.headlineFr.endsWith(" : un aperçu de tes sources attend ta vérification, et une autre lecture est interrompue."))
        val note = both.missing.first()
        assertEquals(NoteKind.READ, note.kind)
        assertTrue(note.textFr, note.textFr.startsWith("Sources : Health Connect : lecture interrompue ; Samsung direct : aperçu lu, à vérifier."))
        assertTrue(note.textFr, note.textFr.contains("suspendues jusqu'à ta vérification"))
        assertFalse("sans aperçu, pas de suspension annoncée", headline(SourceRead(hc, SourceReadKind.PAUSED)).missing.first().textFr.contains("suspendues"))
        // Des mesures du jour : la tête les dit, aucune cause n'est plaquée dessus.
        val fresh = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), HealthDemo.resting(40), reads = listOf(SourceRead(samsung, SourceReadKind.FAILED))))
        assertTrue(fresh.headlineFr, fresh.headlineFr.startsWith("Aujourd'hui : Fréquence cardiaque au repos"))
    }

    /**
     * L-CL-21 (H8) : la courbe du poids s'arrêtait trois semaines avant aujourd'hui sur un long hachuré. Elle s'arrête
     * à sa dernière pesée (+ 3 jours) et le dit ; elle nomme sa source ; une valeur plus récente d'une autre source est
     * dite. Aucun point n'est ajouté, aucune absence n'est tue.
     */
    @Test fun theWeightCurveStopsAtItsLastWeighInAndSaysSo() {
        val scale = HealthDemo.weight().filter { it.at.atZone(zone).toLocalDate() <= today.minusDays(25) }
        val newest = scale.last().let { it.copy(revision = it.revision + "-p", sourceKey = PHONE, source = HealthDemo.PHONE_FR, at = now.minusDays(11).toInstant()) }
        val body = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), scale + newest))
            .objects.filterIsInstance<HomeObject.Lines>().single { it.family == HealthFamily.BODY }
        val trend = requireNotNull(body.trend)
        assertEquals(scale.first().sourceKey, trend.key.sourceKey)
        val inWindow = scale.filter { it.at.atZone(zone).toLocalDate() >= today.minusDays(34) }
        assertEquals("aucun point ajouté", inWindow.size, trend.stats!!.count)
        val lastDay = scale.maxOf { it.at }.atZone(zone).toLocalDate()
        assertEquals(lastDay.plusDays(4).atStartOfDay(zone).toInstant(), trend.window.until)
        val note = requireNotNull(body.trendNoteFr)
        assertTrue(note, note.startsWith("Courbe : ${scale.first().source}."))
        assertTrue(note, note.contains("Aucune pesée de cette source depuis le ") && note.contains("la courbe s'arrête à sa dernière mesure"))
        assertTrue(note, note.contains("vient de ${HealthDemo.PHONE_FR}"))
        assertTrue("la description lit la note", body.descriptionFr.contains("Aucune pesée de cette source"))
        // Pesées récentes : courbe jusqu'à aujourd'hui, seule la source est dite.
        val recent = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), HealthDemo.weight()))
            .objects.filterIsInstance<HomeObject.Lines>().single { it.family == HealthFamily.BODY }
        assertEquals(today.plusDays(1).atStartOfDay(zone).toInstant(), recent.trend!!.window.until)
        assertEquals("Courbe : ${scale.first().source}.", recent.trendNoteFr)
        // Une seule pesée : pas de courbe.
        val one = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), listOf(newest)))
            .objects.filterIsInstance<HomeObject.Lines>().single { it.family == HealthFamily.BODY }
        assertNull(one.trend); assertNull(one.trendNoteFr)
    }

    /** L-CL-21 : le même fait ne change pas d'un écran à l'autre (accueil → détail ouvert depuis la ligne). */
    @Test fun aHomeLineAndTheDetailItOpensTellTheSameFact() {
        val scale = HealthDemo.weight().filter { it.at.atZone(zone).toLocalDate() <= today.minusDays(25) }
        val newest = scale.last().let { it.copy(revision = it.revision + "-p", sourceKey = PHONE, source = HealthDemo.PHONE_FR, at = now.minusDays(11).toInstant()) }
        val values = scale + newest + HealthDemo.resting(40)
        val home = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), values))
        val lines = home.objects.flatMap { o -> when (o) { is HomeObject.Lines -> o.lines; is HomeObject.Heart -> listOfNotNull(o.resting) + o.others; else -> emptyList() } }
        assertTrue(lines.isNotEmpty())
        lines.forEach { line ->
            // L'accueil ouvre la ligne en MOIS (mesures ponctuelles et valeurs quotidiennes) jusqu'à aujourd'hui.
            val detail = MetricDetailComposer(zone).compose(line.key, HealthPeriod.MONTH, today, now.toInstant(), values)
            val shown = values.single { it.id == line.evidenceId }
            assertEquals(line.labelFr, detail.titleFr)
            assertEquals(shown.source, detail.sourceFr)
            assertEquals(line.sourceFr, detail.sourceFr)
            val latest = when (val c = detail.chart) {
                is MetricChart.Points -> c.scene.stats!!.latest.let { it.valueFr to it.at }
                is MetricChart.Days -> (c.scene.slots.last { it is DaySlot.Present } as DaySlot.Present).let { it.valueFr to null }
            }
            assertEquals("${line.labelFr} : même valeur", line.valueFr, latest.first)
            latest.second?.let { assertEquals("${line.labelFr} : même instant", shown.at, it) }
        }
    }

    @Test fun catalogueLabelsSpeakToThePerson() {
        listOf("skin_temperature_min_source", "skin_temperature_max_source").forEach {
            val label = HealthCatalog.spec(it).shortFr
            assertFalse(label, label.contains("(source)") || label.contains("min.") || label.contains("max."))
            assertTrue(label, label.endsWith("fournie"))
        }
    }

    @Test fun severalSourcesForOneMetricAreCountedNeverAveraged() {
        val watch = HealthDemo.resting(20)
        val phone = watch.take(3).map { it.copy(sourceKey = PHONE, source = HealthDemo.PHONE_FR, revision = it.revision + "-p", value = it.value + BigDecimal(10)) }
        val scene = HealthHomeComposer(zone).compose(HealthHomeInputs(now, today.minusDays(34), watch + phone))
        val resting = scene.objects.filterIsInstance<HomeObject.Heart>().single().resting!!
        assertEquals(WATCH, resting.key.sourceKey); assertEquals(1, resting.otherSources)
        assertEquals(watch.maxBy { it.at }.value.toPlainString() + " bpm", resting.valueFr)
    }

    /**
     * 15 octobre, dernière mesure confirmée le 5. La date affichée ne bouge pas.
     * Une source relue jusqu’au 15 et vide, un aperçu en attente, et une lecture qui n’a pas
     * couvert le trou ne produisent pas la même phrase. Samsung au 15 octobre prime sur une
     * source secondaire restée au 5.
     */
    @Test fun october5To15DistinguishesAReadSourceFromAnEmptyOneAndFromSamsung() {
        val zone = HealthDemo.zone
        val now = ZonedDateTime.of(2026, 10, 15, 9, 30, 0, 0, zone)
        val from = LocalDate.parse("2026-09-11")
        val oct5 = LocalDate.parse("2026-10-05").atTime(8, 0).atZone(zone).toInstant()
        val oct15 = LocalDate.parse("2026-10-15").atTime(7, 40).atZone(zone).toInstant()
        val day = DateTimeFormatter.ofPattern("d\u00A0MMMM", Locale.FRENCH).format(LocalDate.parse("2026-10-05"))
        val home = HealthHomeComposer(zone)
        fun scene(values: List<com.programmesport.healtharchive.HealthDashboardValue>, reads: List<SourceRead>) =
            home.compose(HealthHomeInputs(now, from, values, reads = reads))
        val stopped = HealthDemo.value("resting_heart_rate", "Cardio", "Fréquence cardiaque au repos", 58, "bpm", oct5)
        val unread = scene(listOf(stopped), emptyList())
        assertTrue(unread.headlineFr, unread.headlineFr.startsWith("Rien de nouveau depuis le $day"))
        assertFalse(unread.headlineFr.contains("plus récente"))
        assertFalse(unread.headlineFr.contains("aperçu"))
        assertEquals("Dernière mesure ${home.age(oct5, now)}", unread.lastMeasureFr)
        assertFalse(unread.lastMeasureFr!!.contains("15"))
        val emptySource = scene(listOf(stopped), listOf(SourceRead("Samsung direct", SourceReadKind.SOURCE_EMPTY)))
        assertTrue(emptySource.headlineFr, emptySource.headlineFr.startsWith("Rien de nouveau depuis le $day"))
        assertTrue(emptySource.headlineFr, emptySource.headlineFr.contains("tes sources ont été lues et n’ont pas de mesure plus récente"))
        assertEquals(unread.lastMeasureFr, emptySource.lastMeasureFr)
        val waiting = scene(listOf(stopped), listOf(SourceRead("Samsung direct", SourceReadKind.REVIEW)))
        assertTrue(waiting.headlineFr, waiting.headlineFr.endsWith(" : un aperçu de tes sources attend ta vérification."))
        assertFalse(waiting.headlineFr.contains("plus récente"))
        assertEquals(unread.lastMeasureFr, waiting.lastMeasureFr)
        val samsung = HealthDemo.value("resting_heart_rate", "Cardio", "Fréquence cardiaque au repos", 61, "bpm", oct15,
            source = HealthDemo.WATCH_FR, key = HealthDemo.WATCH, revision = "samsung-oct15")
        val secondary = stopped.copy(sourceKey = HealthDemo.PHONE, source = HealthDemo.PHONE_FR, revision = "hc-oct5")
        val mixed = scene(listOf(secondary, samsung), listOf(SourceRead("Health Connect", SourceReadKind.SOURCE_EMPTY)))
        assertTrue(mixed.headlineFr, mixed.headlineFr.startsWith("Aujourd'hui : Fréquence cardiaque au repos"))
        assertFalse(mixed.headlineFr.contains("octobre"))
        val line = mixed.objects.filterIsInstance<HomeObject.Heart>().single().resting!!
        assertEquals(HealthDemo.WATCH, line.key.sourceKey)
        assertEquals(home.age(oct15, now), line.whenFr)
        assertEquals(1, line.otherSources)
        val note = mixed.missing.first { it.kind == NoteKind.READ }.textFr
        assertTrue(note, note.contains("Health Connect : lue jusqu’à aujourd’hui, aucune mesure plus récente"))
    }

    @Test fun relativeAgesAreHuman() {
        val home = HealthHomeComposer(zone)
        assertEquals("il y a 12 min", home.age(now.minusMinutes(12).toInstant(), now))
        assertEquals("aujourd'hui à 07:12", home.age(now.withHour(7).withMinute(12).toInstant(), now))
        assertEquals("hier à 22:40", home.age(now.minusDays(1).withHour(22).withMinute(40).toInstant(), now))
        assertEquals("le 25 sept.", home.age(now.minusDays(14).toInstant(), now))
    }
}
