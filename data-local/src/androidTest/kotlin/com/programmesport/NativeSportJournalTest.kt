package com.programmesport

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith

/** Vrai dépôt SQLCipher, réouverture et sauvegarde portable ; aucune mesure personnelle. */
@RunWith(AndroidJUnit4::class)
class NativeSportJournalTest {
    private lateinit var h: NativeDurabilityHarness
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    @Before fun setup() { h = NativeDurabilityHarness(); h.close(); h = NativeDurabilityHarness() }
    @After fun cleanup() = h.close()
    private fun battery() = AssessmentBattery("battery", "SYNTHETIC_PRIVATE_MARKER",
        listOf(BatteryItem("one", "pullup_max", 1), BatteryItem("two", "plank_120", 2)), createdAt = now)
    private fun score() = TestResult("measure", "pullup_max", 5.0, now, true, true)
    private suspend fun rejected(block: suspend () -> Unit) {
        try { block(); fail("OPERATION_INVALID_EXPECTED_REJECTION") } catch (_: IllegalArgumentException) { }
    }
    private fun day(value: String) = LocalDate.parse(value).atStartOfDay(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli()

    @Test fun engagementsExceptionsZoneAndEncryptedRestoreSurviveReopenWithoutCreatingActivities() = runBlocking {
        val original = withTimeout(120_000) {
            var repo = Repository(h.open())
            val regular = SportEngagement("club", "SYNTHETIC_PRIVATE_MARKER", "swim", SportEngagement.Recurrence.RECURRENT,
                dayIso = 1, startMinute = 1080, minutes = 60, zoneId = "Europe/Paris")
            val oneOff = SportEngagement("single", "SYNTHETIC", "run", SportEngagement.Recurrence.ONE_OFF,
                dayAt = day("2027-01-13"), startMinute = 600, minutes = 30, zoneId = "Europe/Paris")
            repo.saveSportEngagement(regular); repo.saveSportEngagement(oneOff)
            val count = repo.backup().entries.size
            repo.saveSportEngagement(regular)
            assertEquals(count, repo.backup().entries.size)
            val moved = repo.changeSportEngagement(regular.id, regular) { it.copy(exceptions = listOf(
                EngagementException("move", day("2027-01-11"), EngagementException.Kind.MOVED, 1140, day("2027-01-12")))) }
            rejected { repo.changeSportEngagement(regular.id, regular) { it.copy(status = SportEngagement.Status.ENDED) } }
            repo = Repository(h.reopen())
            assertEquals(setOf(moved, oneOff), repo.sportSnapshot(pack).engagements.toSet())
            val plan = SportPlanner.plan(pack, repo.sportSnapshot(pack).input, repo.sportSnapshot(pack).engagements, day("2027-01-11"), 7)
            val occurrence = plan.occurrences.single { it.engagementId == "club" && it.startAt == day("2027-01-11") + 1080L * 60_000 }
            assertNotNull(occurrence.movedTo)
            assertEquals(day("2027-01-12") + 1140L * 60_000, occurrence.movedTo!!.startAt)
            assertTrue(repo.sportSnapshot(pack).input.activities.isEmpty())
            repo.backup()
        }
        // Le budget borne les opérations du dépôt, pas le coût CPU des deux PBKDF2.
        // Témoin TCG : environ 158 s de chiffrement/déchiffrement, sans défaut fonctionnel.
        val password = CharArray(20) { ('a'.code + it % 20).toChar() } // fixture publique
        try {
            val encrypted = EncryptedBackup.encrypt(Codec.json.encodeToString(original).toByteArray(), password)
            val restored = Codec.json.decodeFromString<Backup>(EncryptedBackup.decrypt(encrypted, password).decodeToString())
            withTimeout(120_000) {
                var repo = Repository(h.open())
                repo.reset(); repo.restore(restored)
                repo = Repository(h.reopen())
                assertEquals(original.entries, repo.backup().entries)
                assertEquals(2, repo.sportSnapshot(pack).engagements.size)
                assertTrue(repo.sportSnapshot(pack).tests.isEmpty())
                h.assertEncrypted(); h.assertNoPlaintextFiles()
            }
        } finally { password.fill('\u0000') }
    }

    @Test fun batteryInterruptionCorrectionMissingResultAndRestoreKeepOneCanonicalMeasure() = runBlocking {
        withTimeout(120_000) {
            var repo = Repository(h.open())
            repo.saveAssessmentBattery(pack, battery())
            val link = repo.recordBatteryResult(pack, "battery", "one", score())
            val beforeRepeat = repo.backup().entries.size
            assertEquals(link, repo.recordBatteryResult(pack, "battery", "one", score()))
            assertEquals(beforeRepeat, repo.backup().entries.size)
            repo.setAssessmentBatteryStatus("battery", AssessmentBattery.Status.PARTIAL)
            repo = Repository(h.reopen())
            assertEquals(AssessmentBattery.Status.PARTIAL, repo.sportSnapshot(pack).batteries.single().status)
            assertEquals(1, repo.sportSnapshot(pack).resultsFor("battery").size)
            rejected { repo.setAssessmentBatteryStatus("battery", AssessmentBattery.Status.COMPLETED) }
            repo.setAssessmentBatteryStatus("battery", AssessmentBattery.Status.IN_PROGRESS)
            val corrected = score().copy(value = 8.0)
            repo.put("test", corrected.id, Codec.json.encodeToString(corrected), corrected.at)
            val snapshot = repo.sportSnapshot(pack)
            assertEquals(1, snapshot.tests.size)
            assertEquals(8.0, snapshot.resultsFor("battery").single().result.value, 0.0)
            val report = AssessmentBatteryEngine.build(pack, snapshot.input, snapshot.tests, snapshot.batteries.single(), snapshot.resultsFor("battery"), now)
            assertEquals(listOf(false, true), report.reviews.map { it.missing })
            assertNull(report.reviews.last().targetDelta)
            assertTrue(snapshot.input.activities.isEmpty()) // un score de force n'est pas une seconde activité
            val full = repo.backup()
            assertTrue(Journal.validate(full.entries).isEmpty())
            assertTrue(BenchmarkReducer.journalIssues(full.entries).isEmpty())
            repo.reset(); repo.restore(full)
            repo = Repository(h.reopen())
            assertEquals(corrected, repo.sportSnapshot(pack).tests.single())
            repo.delete("test", corrected.id)
            val deleted = repo.backup()
            repo = Repository(h.reopen())
            assertTrue(repo.sportSnapshot(pack).resultsFor("battery").isEmpty())
            assertEquals(1, repo.sportSnapshot(pack).missingResultLinks.size)
            repo.restore(deleted) // les tombstones explicites restent restaurables
            assertTrue(repo.sportSnapshot(pack).tests.isEmpty())
            rejected { repo.recordBatteryResult(pack, "battery", "one", score()) }
            h.assertNoPlaintextFiles()
        }
    }

    @Test fun invalidAssociationAndFailedWriteLeaveTheExistingJournalIntact() = runBlocking {
        withTimeout(120_000) {
            val repo = Repository(h.open())
            repo.saveAssessmentBattery(pack, battery())
            repo.recordBatteryResult(pack, "battery", "one", score())
            val original = repo.backup()
            val invalid = Entry("bad-link", "battery:two", "battery_result_link", now, now + 1000, "UTC",
                Codec.json.encodeToString(BatteryResultLink("battery", "two", "absent", now)))
            rejected { repo.restore(original.copy(entries = original.entries + invalid)) }
            assertEquals(original.entries, repo.backup().entries)
            rejected { repo.recordBatteryResult(pack, "battery", "one", score().copy(id = "other")) }
            assertEquals(original.entries, repo.backup().entries) // création de « other » annulée par la transaction
            rejected { repo.put("test", "measure", Codec.json.encodeToString(score().copy(protocol = "plank_120")), now) }
            assertEquals(original.entries, repo.backup().entries)
            rejected { repo.saveAssessmentBattery(pack, battery().copy(status = AssessmentBattery.Status.COMPLETED)) }
            assertEquals(original.entries, repo.backup().entries)
            repo.delete("assessment_battery", "battery")
            assertTrue(repo.sportSnapshot(pack).links.isEmpty())
            assertEquals(1, repo.sportSnapshot(pack).tests.size) // retirer le regroupement ne supprime pas le résultat
        }
    }

    @Test fun repeatedImportLateCorrectionAndDeletionNeverDoubleTheContribution() = runBlocking {
        withTimeout(120_000) {
            var repo = Repository(h.open())
            val activity = Activity("ride", "bike", now, "UTC", duration = 3600, activeDuration = 1800,
                effortContinuity = EffortContinuity.CONTINUOUS, rpe = 4.0,
                sources = listOf(Source(Origin.MEASURED, "SYNTHETIC TCX", "tcx:synthetic", now)))
            val raw = RawActivityObservation("tcx:synthetic", activity, receivedAt = now)
            assertEquals(1, repo.importActivityFile(listOf(raw)))
            assertEquals(0, repo.importActivityFile(listOf(raw)))
            val canonical = repo.sportSnapshot(pack).input.activities.single()
            repo.saveActivity(canonical.copy(activeDuration = 1200, corrected = true))
            repo = Repository(h.reopen())
            assertEquals(1200L, repo.sportSnapshot(pack).input.activities.single().activeDuration)
            assertEquals(0, repo.importActivityFile(listOf(raw)))
            assertEquals(1, repo.sportSnapshot(pack).input.activities.size)
            repo.delete("activity", canonical.id)
            assertEquals(0, repo.importActivityFile(listOf(raw)))
            assertTrue(Repository(h.reopen()).sportSnapshot(pack).input.activities.isEmpty())
        }
    }
    @Test fun selectiveErasureDeclaresAndRemovesTheNewSportDataWithoutErasingOtherKinds() = runBlocking {
        withTimeout(120_000) {
            val repo = Repository(h.open())
            repo.saveSportEngagement(SportEngagement("club", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
                dayIso = 1, startMinute = 1080, minutes = 60, zoneId = "Europe/Paris"))
            repo.saveAssessmentBattery(pack, battery())
            repo.recordBatteryResult(pack, "battery", "one", score())
            assertTrue(DataInventory.uncategorisedKinds(repo.sportSnapshot(pack).entries).isEmpty())
            assertEquals(3, repo.deleteCategory("tests"))
            val snapshot = Repository(h.reopen()).sportSnapshot(pack)
            assertTrue(snapshot.batteries.isEmpty())
            assertTrue(snapshot.links.isEmpty())
            assertTrue(snapshot.tests.isEmpty())
            assertEquals(1, snapshot.engagements.size)
            assertEquals(1, Repository(h.open()).deleteCategory("sport_planning"))
            assertTrue(Repository(h.reopen()).sportSnapshot(pack).engagements.isEmpty())
        }
    }

    @Test fun guidanceAndPlanningPreferencesMergeAndRestoreWithoutLosingExistingSettings() = runBlocking {
        withTimeout(120_000) {
            var repo = Repository(h.open())
            val initial = Settings(theme = "dark", haptics = false, guidanceVibration = false, timeZoneId = "Europe/Paris", easyPace = 390)
            repo.put("settings", "preferences", Codec.json.encodeToString(initial), now)
            repo.updateGuidanceSettings(voice = false, vibration = true)
            repo.replaceSportEngagements(emptyList(), listOf(SportEngagement("club", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
                dayIso = 2, startMinute = 1080, minutes = 60, zoneId = "Europe/Paris")), "UTC")
            val expected = initial.copy(guidanceVoice = false, guidanceVibration = true)
            repo = Repository(h.reopen())
            assertEquals(expected, repo.sportSnapshot(pack).input.settings)
            val backup = repo.backup()
            repo.reset(); repo.restore(backup)
            assertEquals(expected, Repository(h.reopen()).sportSnapshot(pack).input.settings)
        }
    }

}
