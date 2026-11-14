package com.programmesport.adaptive

import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Chantier D du mandat confiance-données : le parcours de confiance de bout en bout sur les
 * modules réels (MainActivity/AppModel/sauvegarde chiffrée du journal/lecteurs Santé réels).
 * Des mois de données synthétiques → consultation longitudinale Santé par les vrais lecteurs →
 * question Assistant déterministe sans modèle local (réponse honnête du moteur) → recréation
 * d'activité et reprise de conversation → sauvegarde chiffrée vérifiée → écritures locales →
 * restauration exacte : l'état local antérieur, y compris ses corrections et ajouts, reste
 * récupérable dans une archive privée authentifiée ; l'archive Santé reste séparée et consultable, et
 * l'Assistant répond après restauration. L'archive Santé vit ici sur SQLite framework (comme
 * HealthLongArchive2027Test) : SQLCipher/Keystore réels restent qualifiés sur émulateur.
 * Aucune donnée personnelle réelle.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrustJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createAndroidComposeRule<MainActivity>()
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 30)
    private val weeks = ChronoUnit.WEEKS.between(today.minusYears(1), today).toInt()

    private fun idle(model: AppModel) {
        compose.awaitOrDump("fin des opérations du modèle") {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !model.busy.value && model.assistantPending.value == null
        }
    }

    /** Un an de journal sportif synthétique : une sortie par semaine plus une séance close. */
    private fun seedJournal(model: AppModel) {
        compose.repositoryFixture {
            repeat(weeks) { w ->
                val day = today.minusWeeks((weeks - w).toLong()).with(java.time.DayOfWeek.SUNDAY)
                val at = day.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
                model.repo.put("activity", "trust-run-$w", Codec.json.encodeToString(
                    Activity("trust-run-$w", "run", at, zone.id, 2_400, 4_000.0 + w * 50,
                        sources = listOf(Source(Origin.MANUAL, "SYNTHETIC trust", at = at)))))
                if (w % 4 == 0) {
                    val start = day.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
                    val sets = (1..3).map { SetResult("trust-s$w-$it", "st", "back_squat", Block.MAIN, it,
                        start + it * 90_000L, Load(LoadKind.BAR_TOTAL, 60.0 + w / 4, tare = 20.0), reps = 5) }
                    val plan = Plan("trust-p$w", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
                    model.repo.put("session", "trust-s$w", Codec.json.encodeToString(
                        Session("trust-s$w", plan, start, null, actual = sets, finished = start + 1_800_000L)))
                }
            }
            model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(),
                Settings(timeZoneId = zone.id)))
        }
    }

    /** Trois mois de mesures Santé synthétiques, relues par les vrais lecteurs du Fil. */
    private fun healthStore(): HealthDataStore {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("SYNTHETIC-trust-journey-health.db")
                .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                    override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
                    override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                    override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
                }).build())
        val data = HealthDataStore(helper.writableDatabase)
        runBlocking {
            val spec = buildJsonObject { put("legacyArchive", JsonPrimitive("SYNTHETIC trust journey")) }
            val records = buildList {
                var day = today.minusMonths(3).withDayOfMonth(1)
                while (!day.isAfter(today)) {
                    val start = day.atStartOfDay(zone)
                    add(RawHealthRecord(
                        RecordKey("health_connect", "StepsRecord", "trust-steps-$day"),
                        MeasureTime(start.toInstant().toString(), start.plusDays(1).toInstant().toString(),
                            start.offset.totalSeconds, start.plusDays(1).offset.totalSeconds),
                        Provenance("synthetic.trust", sdkVersion = "SYNTHETIC"), "2026-10-01T00:00:00Z",
                        buildJsonObject { put("count", buildJsonObject { put("value", JsonPrimitive(2_100)); put("unit", "count") }) }))
                    add(RawHealthRecord(
                        RecordKey("health_connect", "RestingHeartRateRecord", "trust-rest-$day"),
                        MeasureTime(day.atTime(8, 0).atZone(zone).toInstant().toString(), day.atTime(8, 0).atZone(zone).toInstant().toString()),
                        Provenance("synthetic.trust", sdkVersion = "SYNTHETIC"), "2026-10-01T00:00:00Z",
                        buildJsonObject { put("beatsPerMinute", buildJsonObject { put("value", JsonPrimitive(55)); put("unit", "bpm") }) }))
                    day = day.plusDays(1)
                }
            }
            records.chunked(40).forEach { page ->
                var run = data.begin(spec, listOf(HealthImportTask("trust", spec)))
                val cursor = run.tasks.single().cursor ?: ArchiveCursor("trust", run.id, null)
                run = data.append(run.id, "trust", ArchiveBatch(cursor, cursor.copy(page = 1, complete = true), page, requestContext = spec))
                data.confirm(run.id, true)
            }
        }
        return data
    }

    /** Lecture du journal toujours via repositoryFixture : un runBlocking direct sur le thread
     *  du test peut s'interbloquer avec la lecture initiale de l'application (mutex du dépôt). */
    private fun journal(model: AppModel) = compose.repositoryFixture { model.repo.backup() }

    private fun turns(model: AppModel, conversation: String, count: Int) =
        compose.repositoryFixture { model.repo.conversation(conversation, count) }

    @Test fun yearsOfDataSurviveConsultationAssistantBackupAndVerifiedRestore() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val resolver = shadowOf(compose.activity.application.contentResolver)
        // Les écritures éditoriales automatiques de Today doivent être réglées avant toute capture.
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Today engagé avant la fixture") {
            compose.onAllNodesWithTag("today-epigraph").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
        }
        compose.repositoryFixture { model.repo.reset() }
        seedJournal(model)
        val seeded = journal(model).entries.count { it.kind == "activity" }
        assertTrue("le journal contient les sorties semées ($seeded)", seeded >= 20)
        val data = healthStore()
        compose.awaitOrDump("journal chargé dans l'état") { model.state.value.loaded }

        // 1. Consultation longitudinale réelle : les deux familles Santé sont lues.
        val consulted = runBlocking {
            readTimelineHealth(data, today, zone, today.plusDays(1).atStartOfDay(zone).toInstant(),
                from = today.minusDays(6))
        }
        assertTrue("la bande Santé du Fil lit les pas et la fréquence au repos",
            consulted.scenes.map { it.key.metric }.containsAll(listOf("steps", "resting_heart_rate")))

        // 2. Assistant sans modèle local installé : réponse honnête du moteur déterministe.
        val conversation = model.assistantConversation.value
        val baselineTurns = model.assistantTurns.value
        val question = "Quelle allure pour 5 kilomètres en 25 minutes ?"
        compose.runOnIdle { model.sendToAssistant(question, model.state.value, conversation) }
        compose.awaitOrDump("tour Assistant déterministe écrit") {
            model.assistantPending.value == null && model.assistantTurns.value > baselineTurns
        }
        val firstTurn = turns(model, conversation, 1).single()
        assertEquals(question, firstTurn.userText)
        assertEquals(com.programmesport.AssistantEngine.DETERMINISTIC, firstTurn.engineReport.engine)
        assertFalse("aucune réponse vide ni fictive présentée comme générée", firstTurn.answer.isBlank())

        // 3. Recréation de l'activité, puis reprise de la même conversation : le fil survit.
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("activité recréée et journal relu") { model.state.value.loaded }
        val turnsAfterRecreate = model.assistantTurns.value
        val followUp = "Et pour 10 kilomètres ?"
        compose.runOnIdle { model.sendToAssistant(followUp, model.state.value, conversation) }
        compose.awaitOrDump("second tour après recréation") {
            model.assistantPending.value == null && model.assistantTurns.value > turnsAfterRecreate
        }
        assertEquals(2, turns(model, conversation, 10).size)

        // 4. Sauvegarde chiffrée vérifiée du journal.
        val uri = Uri.parse("content://trust-journey/portable.psbackup")
        val output = ByteArrayOutputStream()
        resolver.registerOutputStream(uri, output)
        resolver.registerInputStreamSupplier(uri) { ByteArrayInputStream(output.toByteArray()) }
        compose.runOnIdle {
            model.prepareBackupExport("SYNTHETIC trust passphrase".toCharArray())
            model.exportBackup(uri)
        }
        idle(model)
        assertTrue(model.message.value, model.message.value.orEmpty().contains("Sauvegarde chiffrée exportée"))
        assertTrue(EncryptedBackup.isEncrypted(output.toByteArray()))
        val backupAtExport = journal(model)

        // 5. Écritures locales après la sauvegarde : ajout et correction à retrouver dans
        //    l'archive privée de l'état précédent après le remplacement exact CW068.
        var locallyCorrectedId = ""
        compose.repositoryFixture {
            val at = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            model.repo.put("activity", "trust-after-backup", Codec.json.encodeToString(
                Activity("trust-after-backup", "hike", at, zone.id, 5_400,
                    sources = listOf(Source(Origin.MANUAL, "SYNTHETIC trust", at = at)))))
            val corrected = backupAtExport.entries.filter { it.kind == "activity" && !it.deleted }
                .map { Codec.json.decodeFromString(Activity.serializer(), it.payload) }
                .first { it.id.startsWith("trust-run-") }
            locallyCorrectedId = corrected.id
            model.repo.put("activity", corrected.id, Codec.json.encodeToString(corrected.copy(distanceM = 9_999.0)),
                at = at + 1)
        }

        // 6. Restauration vérifiée : remplacement exact et état antérieur authentifié récupérable.
        resolver.registerInputStreamSupplier(uri) { ByteArrayInputStream(output.toByteArray()) }
        compose.runOnIdle { model.inspect(uri) }
        idle(model)
        assertTrue(model.backupNeedsPassword.value)
        compose.runOnIdle { model.unlockBackup("SYNTHETIC trust passphrase".toCharArray()) }
        compose.awaitOrDump("sauvegarde déchiffrée et vérifiée") {
            model.prepared.value != null && !model.backupNeedsPassword.value
        }
        val beforeRestore=journal(model)
        val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
        compose.repositoryFixture { restoreOwner.attach(database) }
        compose.runOnIdle { model.restore() }
        idle(model)
        val restoreMessage = model.message.value.orEmpty()
        assertTrue(restoreMessage, restoreMessage.contains("Sauvegarde restaurée"))
        assertTrue(restoreMessage, restoreMessage.contains("L'état précédent est disponible dans Gestion des données."))
        assertEquals(backupAtExport.entries,journal(model).entries)
        compose.repositoryFixture {
            val archive=model.repo.automaticJournalBackups().single()
            assertEquals(beforeRestore.entries.size,archive.entryCount)
            restoreOwner.assertPrivateArchive(database,archive)
            val previous=model.repo.prepareAutomaticJournalBackup(archive.id)
            try {
                assertEquals(beforeRestore.entries,previous.entries.toList())
                val kept=Snapshot(previous.entries.toList(),true).activities
                assertTrue("L'ajout local est récupérable dans l'état précédent",kept.any {it.id=="trust-after-backup"})
                assertTrue("La correction locale est récupérable dans l'état précédent",
                    kept.any {it.id==locallyCorrectedId && it.distanceM==9_999.0})
            } finally {(previous.entries as? java.io.Closeable)?.close()}
        }

        // 7. L'archive Santé, séparée, relit les mêmes familles après la restauration du
        //    journal sportif, et l'Assistant répond encore.
        val reconsulted = runBlocking {
            readTimelineHealth(data, today, zone, today.plusDays(1).atStartOfDay(zone).toInstant(),
                from = today.minusDays(6))
        }
        assertTrue("l'archive Santé survit à la restauration du journal sportif",
            reconsulted.scenes.map { it.key.metric }.containsAll(listOf("steps", "resting_heart_rate")))
        val turnsBeforeLast = model.assistantTurns.value
        val afterRestore = "Et un semi alors ?"
        compose.runOnIdle { model.sendToAssistant(afterRestore, model.state.value, conversation) }
        compose.awaitOrDump("l'Assistant répond après restauration") {
            model.assistantPending.value == null && model.assistantTurns.value > turnsBeforeLast
        }
        assertEquals(3, turns(model, conversation, 10).size)
    }
}
