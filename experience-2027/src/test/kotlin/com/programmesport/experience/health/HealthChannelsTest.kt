package com.programmesport.experience.health

import com.programmesport.healtharchive.HealthImportRun
import com.programmesport.healtharchive.HealthImportSource
import com.programmesport.healtharchive.HealthImportStatus
import com.programmesport.healtharchive.HealthImportTask
import com.programmesport.healtharchive.HealthTaskResult
import com.programmesport.healtharchive.PendingHealthImport
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L-CL-28 — contre-épreuves de la Santé v2, sur des faits SYNTHÉTIQUES aux formats réels de la convergence #112
 * (`HealthImportRun`, `PendingHealthImport`, `BackfillCursor` v2, `BackfillLedger.plan`). Aucune donnée personnelle :
 * dates, comptes et sélections sont fabriqués pour le test.
 */
class HealthChannelsTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 19)
    private val now = Instant.parse("2026-10-19T07:30:00Z") // 09:30 à Paris
    private fun day(s: String) = LocalDate.parse(s)
    private fun at(s: String) = Instant.parse(s)

    /** Requête d'import synthétique : Samsung (`families`) ou Health Connect (`hcChoice.types`). */
    private fun request(channel: BackfillChannel, from: String, until: String, automatic: Boolean): JsonObject {
        fun choice() = buildJsonObject {
            put("from", from); put("until", until); put("zone", zone.id); put("automatic", automatic)
            putJsonArray(if (channel == BackfillChannel.HEALTH_CONNECT) "types" else "families") { add(kotlinx.serialization.json.JsonPrimitive("HEART_RATE")) }
        }
        return if (channel == BackfillChannel.HEALTH_CONNECT) buildJsonObject { put("hcChoice", choice()); put("backfillSlice", automatic) }
            else buildJsonObject { choice().forEach { (k, v) -> put(k, v) }; put("backfillSlice", automatic) }
    }

    private fun run(channel: BackfillChannel, id: String, started: String, status: HealthImportStatus, automatic: Boolean = true,
                    finished: String? = started, failedTask: Boolean = false, records: Int = 120, from: String = "2026-10-16", until: String = "2026-10-20") =
        HealthImportRun(id, request(channel, from, until, automatic),
            listOf(HealthImportTask("t-$id", buildJsonObject { put("kind", "RECORD:HEART_RATE") },
                result = if (failedTask) HealthTaskResult.SOURCE_ERROR else HealthTaskResult.SUCCESS)),
            started, status, pages = 3, records = records, finishedAt = finished,
            source = if (channel == BackfillChannel.HEALTH_CONNECT) HealthImportSource.HEALTH_CONNECT else HealthImportSource.SAMSUNG_DIRECT)

    private fun pending(r: HealthImportRun) = PendingHealthImport(r.id, r.source, r.request, r, r.status.name, r.pages)

    private fun plan(cursor: BackfillCursor, horizon: LocalDate, floor: LocalDate? = null, authorized: Boolean = floor == null) =
        BackfillLedger.plan(today, zone, cursor, horizon, authorized, floor, BackfillPhase.HISTORY)

    /** Registre v2 : deux plages confirmées séparées, une lecture récente ce matin. */
    private val disjoint = BackfillCursor(coverage = listOf(BackfillRange(day("2024-01-01"), day("2024-03-01")), BackfillRange(day("2026-09-20"), today)),
        recentFrom = today.minusDays(2), recentUntil = at("2026-10-19T07:12:00Z"))

    private fun facts(channel: BackfillChannel, access: ChannelAccess = ChannelAccess.GRANTED, plan: BackfillPlan? = null,
                      runs: List<HealthImportRun> = emptyList(), pendingRun: HealthImportRun? = null, archiveLast: Instant? = null,
                      opening: LocalDate? = plan?.cursor?.horizon, history: HistoryAccess2027? = null, floor: LocalDate? = null,
                      error: String? = null, reading: Boolean = false, supported: Set<ChannelAction> = ChannelAction.entries.toSet()) =
        ChannelFacts(channel, access, opening, plan, pendingRun?.let(::pending), reading, runs + listOfNotNull(pendingRun), null, archiveLast,
            now, zone, history, floor, error, supported)

    @Test fun samsungActiveAndHealthConnectNotConnectedAreTwoDifferentStories() {
        val samsung = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, plan = plan(disjoint, day("2024-01-01")),
            runs = listOf(run(BackfillChannel.SAMSUNG_DIRECT, "s1", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED, finished = "2026-10-19T07:12:00Z")),
            archiveLast = at("2026-10-19T06:00:00Z")))
        val hc = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, ChannelAccess.NEVER_GRANTED))
        assertEquals(ChannelState.KEPT, samsung.state)
        assertEquals("Conservé automatiquement il y a 18 min", samsung.titleFr)
        assertEquals(HealthChannels.AUTO_KEPT_FR, samsung.facts.single { it.key == "kept" }.valueFr)
        assertEquals(ChannelState.NOT_CONNECTED, hc.state)
        assertEquals("Health Connect non connecté", hc.titleFr)
        assertEquals(ChannelAction.SET_UP, hc.primary?.action)
        assertEquals(listOf("Samsung Health direct · Conservé automatiquement il y a 18 min", "Health Connect · Health Connect non connecté"),
            HealthChannels.overviewFr(listOf(samsung, hc)))
    }

    @Test fun healthConnectActiveSamsungInactiveNeverClaimsASamsungRead() {
        val hc = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, plan = plan(disjoint, day("2024-01-01")), history = HistoryAccess2027.GRANTED,
            runs = listOf(run(BackfillChannel.HEALTH_CONNECT, "h1", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED)), archiveLast = at("2026-10-19T06:00:00Z")))
        val samsung = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, ChannelAccess.UNKNOWN))
        assertEquals(ChannelState.KEPT, hc.state)
        assertEquals(ChannelState.NOT_CONNECTED, samsung.state)
        assertEquals("Rien n’est encore lu par ce canal", samsung.titleFr)
        assertEquals("aucune", samsung.facts.single { it.key == "started" }.valueFr)
        assertEquals("non vérifiable pour l’instant", samsung.facts.single { it.key == "access" }.valueFr)
    }

    @Test fun bothChannelsKeepTheirOwnDates() {
        val s = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, plan = plan(disjoint, day("2024-01-01")),
            runs = listOf(run(BackfillChannel.SAMSUNG_DIRECT, "s1", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED)), archiveLast = at("2026-10-19T06:00:00Z")))
        val h = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, plan = plan(disjoint.copy(recentUntil = at("2026-10-18T19:00:00Z")), day("2024-01-01")),
            history = HistoryAccess2027.GRANTED,
            runs = listOf(run(BackfillChannel.HEALTH_CONNECT, "h1", "2026-10-18T18:58:00Z", HealthImportStatus.CONFIRMED, automatic = false, finished = "2026-10-18T19:00:00Z")),
            archiveLast = at("2026-10-18T17:00:00Z")))
        assertEquals("Conservé automatiquement il y a 20 min", s.titleFr)
        assertEquals("Conservé après confirmation hier à 21:00", h.titleFr)
        assertEquals("jusqu’au 19 octobre", s.facts.single { it.key == "archive" }.valueFr)
        assertEquals("jusqu’au 18 octobre", h.facts.single { it.key == "archive" }.valueFr)
        assertEquals(HealthChannels.MANUAL_KEPT_FR, h.facts.single { it.key == "kept" }.valueFr)
    }

    @Test fun aSuccessfulReadWithoutConfirmationWaitsAndKeepsNothing() {
        val r = run(BackfillChannel.HEALTH_CONNECT, "h2", "2026-10-19T07:00:00Z", HealthImportStatus.REVIEW, automatic = false)
        val s = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, pendingRun = r, history = HistoryAccess2027.GRANTED))
        assertEquals(ChannelState.AWAITING_REVIEW, s.state)
        assertEquals("Lecture réussie · à vérifier", s.titleFr)
        assertTrue(s.facts.single { it.key == "result" }.valueFr.startsWith("réussie aujourd’hui à 09:00"))
        assertEquals("en attente de votre vérification", s.facts.single { it.key == "kept" }.valueFr)
        assertTrue(s.bodyFr.contains("Rien n’entre dans votre journal avant votre vérification"))
        assertEquals(ChannelAction.REVIEW, s.primary?.action)
        assertFalse("pas d'autre lecture pendant l'attente", s.secondary.any { it.action in setOf(ChannelAction.READ_NEXT, ChannelAction.READ_RECENT) })
    }

    @Test fun anAutomaticReadIsSaidKeptByTheAuthorizedSyncAndAManualOneByYourConfirmation() {
        val auto = run(BackfillChannel.SAMSUNG_DIRECT, "a", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED, automatic = true)
        val manual = run(BackfillChannel.SAMSUNG_DIRECT, "m", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED, automatic = false)
        assertTrue(HealthChannels.automatic(auto)); assertFalse(HealthChannels.automatic(manual))
        val a = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, runs = listOf(auto), archiveLast = at("2026-10-19T06:00:00Z")))
        val m = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, runs = listOf(manual), archiveLast = at("2026-10-19T06:00:00Z")))
        assertEquals("conservée par la synchronisation à l’ouverture, dans la sélection autorisée", a.facts.single { it.key == "kept" }.valueFr)
        assertEquals("conservée après votre confirmation", m.facts.single { it.key == "kept" }.valueFr)
        // Ni « toujours automatique », ni « toujours manuelle ».
        listOf(a, m).flatMap { it.facts.map(GlanceFact::valueFr) + it.bodyFr + it.titleFr }.forEach {
            assertFalse(it, it.contains("toujours manuelle") || it.contains("toujours automatique") || it.contains("jamais automatique"))
        }
    }

    @Test fun aPartialImportWaitsForAnActionAndIsNeverCalledCovered() {
        val r = run(BackfillChannel.HEALTH_CONNECT, "p", "2026-10-19T07:00:00Z", HealthImportStatus.REVIEW, failedTask = true, records = 40,
            from = "2026-09-01", until = "2026-09-29")
        val cursor = disjoint.copy(pendingFrom = day("2026-09-01"), pendingUntilExclusive = day("2026-09-29"))
        val s = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, plan = plan(cursor, day("2024-01-01")), pendingRun = r, history = HistoryAccess2027.GRANTED))
        assertEquals(ChannelState.PARTIAL, s.state)
        assertEquals("partielle : 40 enregistrements, tâches en échec", s.facts.single { it.key == "result" }.valueFr)
        assertEquals(listOf(ChannelAction.REVIEW, ChannelAction.RETRY_FAILED_TASKS, ChannelAction.CANCEL_PENDING), listOfNotNull(s.primary?.action) + s.secondary.map { it.action })
        assertTrue(s.bodyFr.contains("du 1 septembre au 28 septembre"))
        assertTrue(s.bodyFr.contains("la période ne sera pas dite couverte"))
        assertTrue("la période lue en partie reste en attente", s.spans.any { it.kind == SpanKind.PENDING && it.from <= day("2026-09-01") })
        assertFalse(s.spans.any { it.kind == SpanKind.COVERED && it.from == day("2026-09-01") })
    }

    @Test fun nineDaysWithoutASuccessfulReadSayTheDataIsOldButStillThere() {
        val old = run(BackfillChannel.SAMSUNG_DIRECT, "o", "2026-10-10T06:00:00Z", HealthImportStatus.CONFIRMED)
        val s = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, plan = plan(disjoint.copy(recentUntil = at("2026-10-10T06:00:00Z")), day("2024-01-01")),
            runs = listOf(old), archiveLast = at("2026-10-10T05:00:00Z")))
        assertEquals(ChannelState.STALE, s.state)
        assertEquals("Pas de lecture réussie depuis 9 jours", s.titleFr)
        assertTrue(s.bodyFr.contains("(dernière mesure : 10 octobre) restent consultables"))
        assertEquals(SyncTone.PROBLEM, s.tone)
        assertEquals(ChannelAction.READ_NEXT, s.primary?.action)
    }

    @Test fun disjointConfirmedRangesStayDisjointAndTheGapIsUnreadNotEmpty() {
        val s = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, plan = plan(disjoint, day("2024-01-01")),
            runs = listOf(run(BackfillChannel.SAMSUNG_DIRECT, "s", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED)), archiveLast = at("2026-10-19T06:00:00Z")))
        assertEquals(listOf(SpanKind.COVERED, SpanKind.UNREAD, SpanKind.COVERED), s.spans.map { it.kind })
        assertEquals("Lu et conservé du 1 janvier au 29 février 2024", s.spans[0].textFr)
        assertEquals("Reste à relire du 1 mars 2024 au 19 septembre", s.spans[1].textFr)
        assertEquals("Lu et conservé du 20 septembre au 18 octobre", s.spans[2].textFr)
        assertEquals("2 plages lues · 1 à relire", s.spansSummaryFr)
        assertTrue(s.notesFr.contains(HealthChannels.UNREAD_FR))
        assertTrue(s.notesFr.contains(HealthChannels.COVERED_FR))
        assertTrue(s.notesFr.contains("Derniers jours relus jusqu’au 19 octobre à 09:12."))
        assertEquals("pas « à jour » tant qu'une période reste à relire", ChannelState.KEPT, s.state)
        assertEquals("Lire la prochaine période (du 23 août au 19 septembre)", s.primary?.labelFr)
        assertNull("l'hôte ne lit pas tout d'un coup : action non proposée", HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT,
            plan = plan(disjoint, day("2024-01-01")), supported = HOST)).secondary.firstOrNull { it.action == ChannelAction.READ_ALL_REMAINING })
    }

    @Test fun upToDateOnlyWhenNothingRemainsAndTheLastDaysWereReadRecently() {
        val full = BackfillCursor(coverage = listOf(BackfillRange(day("2026-01-01"), today)), recentUntil = at("2026-10-19T07:12:00Z"))
        val s = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, plan = plan(full, day("2026-01-01")),
            runs = listOf(run(BackfillChannel.SAMSUNG_DIRECT, "s", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED)), archiveLast = at("2026-10-19T06:00:00Z")))
        assertEquals(ChannelState.UP_TO_DATE, s.state)
        assertEquals(SyncTone.OK, s.tone)
        assertEquals(listOf(SpanKind.COVERED), s.spans.map { it.kind })
    }

    @Test fun missingHistoryPermissionIsAnExplicitGestureNeverAnAutomaticRequest() {
        val floor = HealthSync.historyPermissionFloor(now, zone)
        val cursor = BackfillCursor(coverage = listOf(BackfillRange(floor, today)), recentUntil = at("2026-10-19T07:12:00Z"))
        fun scene(h: HistoryAccess2027, supported: Set<ChannelAction> = ChannelAction.entries.toSet()) = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT,
            plan = plan(cursor, day("2025-01-01"), floor), history = h, floor = floor, supported = supported,
            runs = listOf(run(BackfillChannel.HEALTH_CONNECT, "h", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED)), archiveLast = at("2026-10-19T06:00:00Z")))
        val s = scene(HistoryAccess2027.REQUESTABLE)
        assertEquals(SpanKind.NOT_AUTHORIZED, s.spans.first().kind)
        assertEquals("Non lisible du 1 janvier 2025 au ${HealthChannels.dayFr(floor.minusDays(1), today)} sans l’autorisation d’historique", s.spans.first().textFr)
        assertTrue((listOfNotNull(s.primary) + s.secondary).any { it.action == ChannelAction.ALLOW_HISTORY && it.noteFr!!.contains("seulement quand vous la lancez") })
        assertTrue(s.notesFr.contains(HealthChannels.HISTORY_NOTE_FR))
        val unsupported = scene(HistoryAccess2027.UNSUPPORTED)
        assertFalse((listOfNotNull(unsupported.primary) + unsupported.secondary).any { it.action == ChannelAction.ALLOW_HISTORY })
        assertTrue(unsupported.notesFr.any { it.contains("ne donne pas l’historique") })
        // Une période non lisible n'est jamais « à relire » ni « couverte ».
        assertFalse(s.spans.any { it.kind == SpanKind.UNREAD && it.from < floor })
    }

    @Test fun anInterruptedReadOffersToResumeAndARevokedPermissionToGrant() {
        val paused = run(BackfillChannel.SAMSUNG_DIRECT, "z", "2026-10-19T07:00:00Z", HealthImportStatus.PAUSED, finished = null, records = 12)
        val i = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, pendingRun = paused))
        assertEquals(ChannelState.INTERRUPTED, i.state)
        assertEquals("interrompue : 12 enregistrements lus", i.facts.single { it.key == "result" }.valueFr)
        assertEquals(ChannelAction.RESUME, i.primary?.action)
        val revoked = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, ChannelAccess.REVOKED, archiveLast = at("2026-10-01T06:00:00Z"),
            runs = listOf(run(BackfillChannel.HEALTH_CONNECT, "h", "2026-10-01T06:00:00Z", HealthImportStatus.CONFIRMED))))
        assertEquals(ChannelState.PERMISSION_REVOKED, revoked.state)
        assertTrue(revoked.bodyFr.contains("Les données déjà conservées restent dans votre journal"))
        assertEquals(ChannelAction.GRANT, revoked.primary?.action)
        assertTrue(revoked.facts.single { it.key == "access" }.alert)
    }

    @Test fun twoFailuresStopThePeriodWithRetryAndStopButNeverCallItRead() {
        val cursor = disjoint.copy(failures = listOf(BackfillFailure(day("2026-08-23"), day("2026-09-20"), "PROVIDER_LIMIT", 2)))
        val s = HealthChannels.scene(facts(BackfillChannel.SAMSUNG_DIRECT, plan = plan(cursor, day("2024-01-01")),
            runs = listOf(run(BackfillChannel.SAMSUNG_DIRECT, "s", "2026-10-19T07:10:00Z", HealthImportStatus.CONFIRMED)), archiveLast = at("2026-10-19T06:00:00Z")))
        val failed = s.spans.single { it.kind == SpanKind.FAILED }
        assertEquals("Pas relu du 1 mars 2024 au 19 septembre : limite de la source (2 essais)", failed.textFr)
        val all = listOfNotNull(s.primary) + s.secondary
        assertEquals(listOf(ChannelAction.RETRY_PERIOD, ChannelAction.STOP_AT), all.take(2).map { it.action })
        assertEquals("Arrêter le rattrapage au 20 septembre", all[1].labelFr)
    }

    @Test fun aRestoredArchiveWithoutLedgerClaimsNoCoverage() {
        // Sauvegarde restaurée : des mesures, aucun import ni registre relus — aucune plage n'est dite lue.
        val s = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, plan = plan(BackfillCursor(), day("2026-01-01")), history = HistoryAccess2027.GRANTED,
            archiveLast = at("2026-06-30T06:00:00Z")))
        assertEquals(ChannelState.STALE, s.state)
        assertEquals("Aucune lecture réussie", s.titleFr)
        assertFalse(s.spans.any { it.kind == SpanKind.COVERED })
        assertEquals(listOf(SpanKind.UNREAD), s.spans.map { it.kind })
        assertEquals("jusqu’au 30 juin", s.facts.single { it.key == "archive" }.valueFr)
    }

    @Test fun talkBackHearsChannelTitleBodyAndAction() {
        val s = HealthChannels.scene(facts(BackfillChannel.HEALTH_CONNECT, ChannelAccess.NEVER_GRANTED))
        assertEquals("Health Connect : Health Connect non connecté. Aucune donnée n’est lue par Health Connect tant que vous ne l’autorisez pas. " +
            "Action : Choisir les données à lire.", s.accessibilityFr)
    }

    // ------------------------------------------------------------------ Historique longitudinal

    private fun bucket(from: LocalDate, through: LocalDate, count: Long) = HistoryBucket(SeriesKey("resting_heart_rate", "bpm", "samsung"), "Samsung Health",
        from, through, count, BigDecimal(58 * count), BigDecimal(50), BigDecimal(70), BigDecimal(58), Instant.parse("${through}T07:00:00Z"))

    @Test fun threeYearsWithUnreadMonthsAreNeverShownAsEmptyOrZero() {
        val from = day("2023-11-01"); val through = today
        // Couverture SYNTHÉTIQUE : nov. 2023 → févr. 2024 et avr. 2024 → aujourd'hui ; mars 2024 jamais relu.
        val cov = SourceCoverage(BackfillChannel.SAMSUNG_DIRECT, listOf(day("2023-11-01") to day("2024-02-29"), day("2024-04-01") to today.minusDays(1)))
        // Des mesures chaque mois relu, sauf juin 2025 (relu, vide) ; mars 2024 non relu.
        val months = generateSequence(from) { it.plusMonths(1) }.takeWhile { it <= through }.toList()
        val buckets = months.filterNot { it == day("2024-03-01") || it == day("2025-06-01") }.map { bucket(it, minOf(it.plusMonths(1).minusDays(1), through), 30) }
        val s = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", from, through, HistoryResolution.MONTH,
            HistoryRead.Ready(buckets), null, today, zone, mapOf("samsung" to cov)))
        val march = s.columns.single { it.from == day("2024-03-01") }
        assertEquals(GapKind.UNREAD, march.gap)
        assertNull(march.mid); assertNull(march.drill)
        assertEquals("Mars 2024 : pas encore relu depuis Samsung Health direct — ni zéro ni absence", march.detailFr.replaceFirstChar { it.uppercase() })
        val june = s.columns.single { it.from == day("2025-06-01") }
        assertEquals(GapKind.COVERED_EMPTY, june.gap)
        assertTrue(june.detailFr.contains("relu entièrement, aucune mesure reçue (absence documentée)"))
        assertTrue(s.coverageFr!!.contains("1 mois pas encore relu"))
        assertTrue(s.coverageFr!!.contains("1 mois relu sans mesure"))
        assertEquals(BackfillChannel.SAMSUNG_DIRECT, s.catchUp)
        // Sans couverture fournie, rien n'est affirmé : « aucune mesure de cette source », comme avant.
        val unknown = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", from, through, HistoryResolution.MONTH,
            HistoryRead.Ready(buckets), null, today, zone))
        assertNull(unknown.columns.single { it.from == day("2024-03-01") }.gap)
        assertNull(unknown.catchUp)
    }

    @Test fun anEmptyPeriodSaysCoveredOrUnreadFromTheLedger() {
        fun empty(cov: SourceCoverage) = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", day("2025-01-01"), day("2025-01-31"),
            HistoryResolution.DAY, HistoryRead.Ready(emptyList()), null, today, zone, mapOf("hc" to cov)))
        val covered = empty(SourceCoverage(BackfillChannel.HEALTH_CONNECT, listOf(day("2024-12-01") to day("2025-02-28"))))
        assertTrue(covered.statusFr!!.startsWith("Période relue entièrement depuis Health Connect : aucune mesure"))
        val unread = empty(SourceCoverage(BackfillChannel.HEALTH_CONNECT, listOf(day("2025-01-10") to day("2025-02-28"))))
        assertTrue(unread.statusFr!!.contains("pas encore entièrement relue depuis Health Connect"))
        assertEquals(BackfillChannel.HEALTH_CONNECT, unread.catchUp)
        val locked = empty(SourceCoverage(BackfillChannel.HEALTH_CONNECT, emptyList(), unreadableBefore = day("2026-09-19")))
        assertTrue(locked.statusFr!!.contains("pas lisible sans l'autorisation d'historique"))
    }

    @Test fun aChangedArchiveAndAStorageErrorAreTwoDifferentMessages() {
        fun scene(read: HistoryRead) = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", day("2025-01-01"), day("2025-12-31"),
            HistoryResolution.MONTH, read, null, today, zone))
        val refused = scene(HistoryRead.Refused); val failed = scene(HistoryRead.Failed)
        assertTrue(refused.statusFr!!.contains("l'archive a changé pendant la lecture"))
        assertTrue(failed.statusFr!!.startsWith("Lecture impossible"))
        assertTrue(failed.statusFr!!.contains("Elle n'a pas été modifiée"))
        assertFalse(failed.statusFr!!.contains("a changé"))
        assertTrue(refused.retry && failed.retry)
        assertTrue(failed.columns.isEmpty())
    }

    private val HOST = setOf(ChannelAction.SET_UP, ChannelAction.GRANT, ChannelAction.READ_RECENT, ChannelAction.READ_NEXT,
        ChannelAction.RETRY_PERIOD, ChannelAction.STOP_AT, ChannelAction.ALLOW_HISTORY)
}
