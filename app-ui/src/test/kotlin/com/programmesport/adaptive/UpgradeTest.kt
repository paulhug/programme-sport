package com.programmesport.adaptive

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class UpgradeTest {
    @Test fun publishedVersionThreeJournalKeepsItsLiveSessionOnUpgrade() = upgrade(3)

    @Test fun publishedVersionFourJournalKeepsItsTimersOnUpgrade() = upgrade(4)

    @Test fun publishedVersionFiveKeepsItsJournalAndTimersOnUpgrade() = upgrade(5)

    @Test fun publishedVersionSixKeepsItsLiveSessionAndTimersOnUpgrade() = upgrade(6)

    @Test fun publishedVersionSevenKeepsCorrectionsOnUpgrade() = upgrade(7)

    @Test fun publishedVersionEightRetainsItsJournalAndCreatesAnEmptySyncCheckpoint() = upgrade(8)

    @Test fun publishedVersionNineKeepsSessionAndHealthCheckpointOnUpgrade() = upgrade(9)

    @Test fun publishedVersionTenKeepsLiveEditsAndHealthCheckpointOnUpgrade() = upgrade(10)

    @Test fun publishedVersionElevenKeepsExactInventoryOnUpgrade() = upgrade(11)

    @Test fun versionTwelveKeepsRangesAndPainOnUpgrade() = upgrade(12)

    @Test fun versionThirteenKeepsPainAndScoresOnUpgrade() = upgrade(13)

    @Test fun versionFourteenKeepsStrengthScoresOnUpgrade() = upgrade(14)

    @Test fun versionFifteenKeepsRunningJournalOnUpgrade() = upgrade(15)
    @Test fun versionSixteenKeepsJournalAndBuildsSearchIndex() = upgrade(16)

    @Test fun versionSeventeenKeepsConversationAndBuildsPortableMetadata() = upgrade(17)

    private fun upgrade(oldVersion: Int) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "published-upgrade.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val old = SQLiteDatabase.openOrCreateDatabase(file, null)
        val schema =
            Codec.json
                .parseToJsonElement(
                    javaClass
                        .getResourceAsStream("/schema-v$oldVersion.json")!!
                        .bufferedReader()
                        .readText()
                )
                .jsonObject["database"]!!
                .jsonObject
        for (entity in schema["entities"]!!.jsonArray) {
            val e = entity.jsonObject
            val table = e["tableName"]!!.jsonPrimitive.content
            old.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            for (index in e["indices"]?.jsonArray.orEmpty()) old.execSQL(
                index.jsonObject["createSql"]!!
                    .jsonPrimitive
                    .content
                    .replace("\${TABLE_NAME}", table)
            )
        }
        for (sql in schema["setupQueries"]!!.jsonArray) old.execSQL(sql.jsonPrimitive.content)
        val plan = ContentPack.load().templates.first().copy(engine = "0.1.0", pack = "1.0.0")
        val step = plan.steps.first { it.exercise == "wall_pushup" }
        val actual =
            SetResult(
                "actual",
                step.id,
                step.exercise,
                step.block,
                1,
                100,
                step.load,
                reps = 6,
                rir = 4,
            )
        val session =
            Session(
                "s",
                plan,
                0,
                step.id,
                stage = Stage.REST,
                actual = listOf(actual),
                actions = if (oldVersion >= 7) setOf("edit") else emptySet(),
                corrections =
                    if (oldVersion >= 7)
                        listOf(SessionCorrection("edit", "EDIT_RESULT", 101, "actual"))
                    else emptyList(),
                timer = Timer(100, 100, "old", 90),
                workTimer = if (oldVersion >= 4) Timer(100, 100, "old", 240, 123) else null,
            )
        val encoded =
            Codec.json.encodeToJsonElement(Session.serializer(), session).jsonObject.toMutableMap()
        if (oldVersion < 10) {
            encoded.remove("planUndo")
            encoded.remove("retired")
            encoded.remove("plannedReference")
        }
        val planObject = encoded.getValue("plan").jsonObject.toMutableMap()
        planObject["steps"] =
            JsonArray(
                planObject.getValue("steps").jsonArray.map { item ->
                    JsonObject(
                        item.jsonObject.filterKeys {
                            it != "adjustment" && it != "suggestion" && it != "prepares"
                        }
                    )
                }
            )
        encoded["plan"] = JsonObject(planObject)
        if (oldVersion == 3) {
            encoded.remove("workTimer")
            encoded.remove("resumeWorkTimer")
        }
        if (oldVersion < 5) encoded.remove("corrections")
        val payload = JsonObject(encoded).toString()
        old.execSQL(
            "INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,deleted,source,schema) VALUES(?,?,?,?,?,?,?,?,?,?)",
            arrayOf<Any>("event", "s", "session", 0, 0, "UTC", payload, 0, "manual", oldVersion),
        )
        old.execSQL("INSERT INTO heads(`key`,event) VALUES('session:s','event')")
        val machinePayload =
            if (oldVersion >= 12)
                """{"id":"pulley","name":"Poulie","kind":"MACHINE","values":[],"confirmed":true,"minKg":10.0,"maxKg":70.0}"""
            else
                """{"id":"pulley","name":"Poulie","kind":"MACHINE","values":[10,70],"confirmed":true}"""
        old.execSQL(
            "INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,deleted,source,schema) VALUES(?,?,?,?,?,?,?,?,?,?)",
            arrayOf<Any>(
                "equipment-event",
                "pulley",
                "equipment",
                0,
                0,
                "UTC",
                machinePayload,
                0,
                "manual",
                oldVersion,
            ),
        )
        old.execSQL("INSERT INTO heads(`key`,event) VALUES('equipment:pulley','equipment-event')")
        val painPayload =
            """{"id":"old-pain","zone":"genou","side":"gauche","intensity":3,"at":1000,"context":"effort","rules":["zone"],"until":110000}"""
        old.execSQL(
            "INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,deleted,source,schema) VALUES(?,?,?,?,?,?,?,?,?,?)",
            arrayOf<Any>(
                "pain-event",
                "old-pain",
                "pain",
                1000,
                1000,
                "UTC",
                painPayload,
                0,
                "manual",
                oldVersion,
            ),
        )
        old.execSQL("INSERT INTO heads(`key`,event) VALUES('pain:old-pain','pain-event')")
        if (oldVersion >= 9)
            old.execSQL(
                "INSERT INTO health_sync(slot,revision,encrypted) VALUES(1,'previous-revision','opaque-encrypted-checkpoint')"
            )
        if(oldVersion>=17) {
            val turn=AssistantTurn("old-turn","old-thread",1000,"Question conservée","Reçu conservé","fixture")
            old.execSQL("INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,deleted,source,schema) VALUES(?,?,?,?,?,?,?,?,?,?)",
                arrayOf<Any>("turn-event",turn.id,"assistant_turn",1000,1000,"UTC",Codec.json.encodeToString(AssistantTurn.serializer(),turn),0,"manual",oldVersion))
            old.execSQL("INSERT INTO heads(`key`,event) VALUES('assistant_turn:old-turn','turn-event')")
            old.execSQL("INSERT INTO journal_search(journal_search) VALUES('rebuild')")
        }
        old.version = oldVersion
        old.close()
        val db =
            Room.databaseBuilder(context, LocalDatabase::class.java, name)
                .addMigrations(
                    LocalDatabase.MIGRATION_3_4,
                    LocalDatabase.MIGRATION_4_5,
                    LocalDatabase.MIGRATION_5_6,
                    LocalDatabase.MIGRATION_6_7,
                    LocalDatabase.MIGRATION_7_8,
                    LocalDatabase.MIGRATION_8_9,
                    LocalDatabase.MIGRATION_9_10,
                    LocalDatabase.MIGRATION_10_11,
                    LocalDatabase.MIGRATION_11_12,
                    LocalDatabase.MIGRATION_12_13,
                    LocalDatabase.MIGRATION_13_14,
                    LocalDatabase.MIGRATION_14_15,
                    LocalDatabase.MIGRATION_15_16,
                    LocalDatabase.MIGRATION_16_17,
                    LocalDatabase.MIGRATION_17_18,
                )
                .build()
        try {
            val entries = Repository(db).visible.first()
            val event = entries.single { it.kind == "session" }
            val equipment =
                Codec.json.decodeFromString<Equipment>(
                    entries.single { it.kind == "equipment" }.payload
                )
            if (oldVersion >= 12) {
                assertTrue(equipment.hasRange)
                assertEquals(10.0, equipment.minKg!!, 0.0)
                assertEquals(70.0, equipment.maxKg!!, 0.0)
                assertTrue(equipment.allows(Load(LoadKind.MACHINE, 52.5, equipment.id)))
            } else {
                assertEquals(listOf(10.0, 70.0), equipment.values)
                assertFalse(equipment.hasRange)
                assertFalse(equipment.allows(Load(LoadKind.MACHINE, 52.5, equipment.id)))
            }
            val painEntry = entries.single { it.kind == "pain" }
            assertEquals(painPayload, painEntry.payload)
            val pain = Codec.json.decodeFromString<Pain>(painEntry.payload)
            assertNull(pain.bodyView)
            assertNull(pain.reviewAt)
            assertEquals(110000L, pain.until)
            assertEquals(payload, event.payload)
            if (oldVersion >= 9) {
                assertEquals("previous-revision", db.events().healthCheckpoint()!!.revision)
                assertEquals(
                    "opaque-encrypted-checkpoint",
                    db.events().healthCheckpoint()!!.encrypted,
                )
            }
            val restored = Codec.json.decodeFromString<Session>(event.payload)
            assertEquals(6, restored.actual.single().reps)
            assertEquals(4, restored.actual.single().rir)
            assertEquals(90, restored.timer!!.seconds)
            if (oldVersion == 3) assertNull(restored.workTimer)
            else assertEquals(123, restored.workTimer!!.frozen)
            assertEquals(18, db.openHelper.readableDatabase.version)
            if(oldVersion>=17) {
                val repo=Repository(db)
                assertEquals("Question conservée",repo.conversation("old-thread").single().userText)
                assertEquals(1,repo.conversations().single().turnCount)
                assertEquals("old-turn",repo.retrieveMemory(MemoryQuery("conservée",kinds=setOf("assistant_turn"))).single().entity)
            }
            assertTrue(restored.plan.steps.all { it.suggestion == null })
            assertTrue(restored.plan.steps.all { it.adjustment == null })
            if (oldVersion >= 7) assertEquals("EDIT_RESULT", restored.corrections.single().kind)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
