package com.programmesport

import android.content.Context
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.HeldPathCodec
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import com.programmesport.chemin.c6.PathPlacement
import com.programmesport.chemin.c5.D37PracticeRuntime
import com.programmesport.chemin.c5.D37PracticeProjection
import com.programmesport.chemin.c5.D37PracticeMarkers
import com.programmesport.chemin.c5.D41UltraMethods
import com.programmesport.chemin.c5.D38LoadedMethods
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.Clock
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

@Entity(
    tableName = "journal",
    indices =
        [
            Index(value = ["kind", "entity", "recorded"]),
            Index(value = ["at"]),
            Index(value = ["dedupe"], unique = true),
        ],
)
data class EventRow(
    @PrimaryKey val id: String,
    val entity: String,
    val kind: String,
    val at: Long,
    val recorded: Long,
    val zone: String,
    val payload: String,
    val supersedes: String?,
    val deleted: Boolean,
    @ColumnInfo(defaultValue = "'manual'") val source: String = "manual",
    val sourceId: String? = null,
    val dedupe: String? = null,
    @ColumnInfo(defaultValue = "3") val schema: Int = 3,
) {
    fun entry() =
        Entry(
            id,
            entity,
            kind,
            at,
            recorded,
            zone,
            payload,
            supersedes,
            deleted,
            source,
            sourceId,
            schema,
        )

    companion object {
        fun from(e: Entry) =
            EventRow(
                e.id,
                e.entity,
                e.kind,
                e.at,
                e.recorded,
                e.zone,
                e.payload,
                e.supersedes,
                e.deleted,
                e.source,
                e.sourceId,
                if (e.sourceId != null && e.supersedes == null)
                    "${e.kind}|${e.source}|${e.sourceId}"
                else null,
                e.schema,
            )
    }
}

@Entity(tableName = "heads") data class Head(@PrimaryKey val key: String, val event: String)

/** Rebuildable index inside the same encrypted database; journal remains canonical. */
@Fts4(contentEntity = EventRow::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "journal_search")
data class JournalSearch(val payload: String)

@Entity(tableName = "health_sync")
data class HealthCheckpointRow(
    @PrimaryKey val slot: Int = 1,
    val revision: String,
    val encrypted: String?,
)

/** Rebuildable metadata, never an independent source of user facts. No SQLite JSON extension required. */
@Entity(tableName="journal_metadata",indices=[Index(value=["conversation"])])
data class JournalMetadata(@PrimaryKey val event:String,val conversation:String?=null,
    val excerpt:String?=null,val routeName:String?=null,val distanceM:Double?=null,val computedAt:Long?=null) {
    companion object {
        fun from(event:String,kind:String,payload:String):JournalMetadata? = when(kind) {
            "route" -> Codec.json.decodeFromString<RunningRoute>(payload).let {
                JournalMetadata(event,routeName=it.name,distanceM=it.distanceM,computedAt=it.computedAt)
            }
            "activity" -> Codec.json.decodeFromString<Activity>(payload).let {JournalMetadata(event,distanceM=it.distanceM)}
            "assistant_turn" -> Codec.json.decodeFromString<AssistantTurn>(payload).let {
                JournalMetadata(event,conversation=it.conversation,excerpt=it.userText.take(120))
            }
            else -> null
        }
    }
}

data class ConversationSummary(val id:String,val updatedAt:Long,val turnCount:Int,val excerpt:String)

/** Small current metadata only; decode JSON in Kotlin on every supported Android version. */
data class ConversationSearchRow(@Embedded val summary:ConversationSummary,val metadataPayload:String?)

data class RouteSummary(val id:String,val name:String,val distanceM:Double,val computedAt:Long)

@Dao
interface EventDao {
    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind NOT IN ('route','raw_activity','outdoor_activity_link','assistant_turn','editorial_shown','editorial_favorite') ORDER BY j.at DESC,j.kind,j.entity")
    fun observeDashboard(): Flow<List<EventRow>>

    /** Têtes d'itinéraire courantes, que le tableau de bord exclut (charge utile volumineuse). */
    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='route' ORDER BY j.at DESC,j.entity")
    fun observeRouteHeads(): Flow<List<EventRow>>

    @Query("SELECT COUNT(*) FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='raw_activity'")
    fun observeRawCount(): Flow<Int>

    @Query("SELECT j.entity AS id, m.routeName AS name, m.distanceM AS distanceM, m.computedAt AS computedAt FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='route' ORDER BY j.at DESC,j.entity LIMIT :limit OFFSET :offset")
    fun observeRouteSummaries(limit:Int,offset:Int): Flow<List<RouteSummary>>

    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='assistant_turn' AND m.conversation=:conversation ORDER BY j.at DESC,j.id LIMIT :limit OFFSET :offset")
    suspend fun conversationPage(conversation: String, limit: Int, offset: Int): List<EventRow>

    // Include superseded/deleted heads: erasure must remove every stored version.
    @Query("SELECT DISTINCT j.entity FROM journal j JOIN journal_metadata m ON m.event=j.id WHERE j.kind='assistant_turn' AND m.conversation=:conversation ORDER BY j.entity LIMIT :limit")
    suspend fun conversationErasurePage(conversation: String, limit: Int): List<String>

    @Query("SELECT COUNT(*) FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='assistant_turn' AND m.conversation=:conversation")
    suspend fun conversationTurnCount(conversation: String): Int

    @Query("SELECT m.conversation AS id, MAX(j.at) AS updatedAt, COUNT(*) AS turnCount, MIN(m.excerpt) AS excerpt FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='assistant_turn' GROUP BY m.conversation ORDER BY updatedAt DESC,id LIMIT :limit OFFSET :offset")
    suspend fun conversationSummaries(limit:Int,offset:Int): List<ConversationSummary>

    @Query("SELECT m.conversation AS id, MAX(j.at) AS updatedAt, COUNT(*) AS turnCount, MIN(m.excerpt) AS excerpt, MAX(meta.payload) AS metadataPayload FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id LEFT JOIN heads mh ON mh.key='conversation_meta:' || m.conversation LEFT JOIN journal meta ON meta.id=mh.event AND meta.deleted=0 WHERE j.deleted=0 AND j.kind='assistant_turn' AND (:filtered=0 OR m.conversation IN (SELECT COALESCE(sm.conversation,sj.entity) FROM journal_search s JOIN journal sj ON sj.rowid=s.rowid JOIN heads sh ON sh.event=sj.id LEFT JOIN journal_metadata sm ON sm.event=sj.id WHERE journal_search MATCH :query AND sj.deleted=0 AND sj.kind IN ('assistant_turn','conversation_meta'))) GROUP BY m.conversation ORDER BY updatedAt DESC,id LIMIT :limit OFFSET :offset")
    suspend fun findConversations(query:String,filtered:Boolean,limit:Int,offset:Int):List<ConversationSearchRow>

    @Query("SELECT j.* FROM journal_search s JOIN journal j ON j.rowid=s.rowid JOIN heads h ON h.event=j.id LEFT JOIN journal_metadata m ON m.event=j.id WHERE journal_search MATCH :query AND j.deleted=0 AND j.kind IN (:kinds) AND j.at>=:from AND j.at<=:until AND (:distanceM IS NULL OR (j.kind='activity' AND m.distanceM>=:distanceM*0.95 AND m.distanceM<=:distanceM*1.05)) ORDER BY j.at DESC,j.id LIMIT :limit OFFSET :offset")
    suspend fun searchMemory(query: String, kinds: List<String>, from: Long, until: Long, limit: Int, offset: Int, distanceM:Double?): List<EventRow>

    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id LEFT JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind IN (:kinds) AND j.at>=:from AND j.at<=:until AND (:distanceM IS NULL OR (j.kind='activity' AND m.distanceM>=:distanceM*0.95 AND m.distanceM<=:distanceM*1.05)) ORDER BY j.at DESC,j.id LIMIT :limit OFFSET :offset")
    suspend fun memoryPage(kinds: List<String>, from: Long, until: Long, limit: Int, offset: Int, distanceM:Double?): List<EventRow>

    @Query("SELECT * FROM health_sync WHERE slot=1")
    suspend fun healthCheckpoint(): HealthCheckpointRow?

    @Upsert suspend fun healthCheckpoint(row: HealthCheckpointRow)

    @Query(
        "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE j.deleted=0 ORDER BY j.at DESC, j.kind, j.entity"
    )
    fun observe(): Flow<List<EventRow>>

    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.kind=:kind AND j.entity=:entity LIMIT 1")
    fun observeEntity(kind:String,entity:String): Flow<EventRow?>

    @Query("SELECT h.event FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='session' ORDER BY j.entity")
    fun observeSessionRevisions(): Flow<List<String>>

    // IDs of current immutable journal heads only. Includes tombstones so deletion invalidates
    // search without decoding route geometry or copying private content into an index.
    @Query("SELECT j.id FROM journal j JOIN heads h ON h.event=j.id WHERE j.kind IN (:kinds) ORDER BY j.kind,j.entity")
    fun observeObjectSearchRevisions(kinds:List<String>): Flow<List<String>>

    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='session' ORDER BY j.entity LIMIT 100 OFFSET :offset")
    suspend fun sessionPage(offset: Int): List<EventRow>

    @Query(
        "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE j.deleted=0 ORDER BY j.at DESC, j.kind, j.entity"
    )
    suspend fun current(): List<EventRow>

    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind IN (:kinds) ORDER BY j.at DESC,j.kind,j.entity")
    suspend fun currentKinds(kinds:List<String>): List<EventRow>

    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='session' AND j.at<:until ORDER BY j.at DESC,j.entity DESC LIMIT :limit OFFSET :offset")
    suspend fun healthSessionPage(until:Long,limit:Int,offset:Int): List<EventRow>

    @Query(
        "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event ORDER BY j.at DESC, j.kind, j.entity"
    )
    suspend fun currentIncludingDeleted(): List<EventRow>

    @Query(
        "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE h.`key`=:key LIMIT 1"
    )
    suspend fun head(key: String): EventRow?

    @Query("SELECT * FROM journal WHERE kind='assessment_battery' ORDER BY recorded,id") suspend fun batteryHistory(): List<EventRow>
    @Query("SELECT * FROM journal ORDER BY recorded,id") suspend fun all(): List<EventRow>

    @Query("SELECT * FROM journal WHERE kind='activity' AND deleted=0 ORDER BY recorded,id")
    suspend fun historicalActivities(): List<EventRow>

    @Query(
        "SELECT DISTINCT sourceId FROM journal WHERE source IN ('health_connect', 'health_connect_separate') AND sourceId LIKE 'record/%'"
    )
    suspend fun healthSourceIds(): List<String>

    @Query("SELECT * FROM journal WHERE kind='goal' AND entity=:entity ORDER BY recorded DESC,id DESC LIMIT :limit OFFSET :offset")
    suspend fun goalHistory(entity: String, limit: Int, offset: Int): List<EventRow>

    @Query("SELECT * FROM journal WHERE kind='goal' AND entity=:entity ORDER BY recorded ASC, id ASC LIMIT 1")
    suspend fun firstRawGoal(entity: String): EventRow?

    @Query("SELECT * FROM journal WHERE kind=:kind AND entity=:entity ORDER BY recorded DESC,id DESC LIMIT :limit OFFSET :offset")
    suspend fun entityHistory(kind: String, entity: String, limit: Int, offset: Int): List<EventRow>

    @Query("SELECT * FROM journal WHERE id=:id") suspend fun byId(id: String): EventRow?

    @Query("SELECT * FROM journal WHERE id IN (:ids)") suspend fun byIds(ids: List<String>): List<EventRow>

    @Query("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=1")
    suspend fun deletedHeads(): List<EventRow>

    @Query("SELECT * FROM journal WHERE dedupe=:key LIMIT 1")
    suspend fun bySource(key: String): EventRow?

    @Query(
        "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE j.deleted=0 AND j.kind='activity' ORDER BY j.at DESC, j.kind, j.entity LIMIT :limit OFFSET :offset"
    )
    suspend fun page(limit: Int, offset: Int): List<EventRow>

    @Insert suspend fun metadata(row:JournalMetadata)

    @Query("DELETE FROM journal_metadata") suspend fun clearMetadata()

    @Insert suspend fun insert(row: EventRow)

    @Upsert suspend fun head(row: Head)

    @Query("DELETE FROM heads") suspend fun clearHeads()

    @Query("DELETE FROM journal") suspend fun clearEvents()

    /** Toutes les versions d'une clé, tombe comprise : la purge d'une donnée que la personne a supprimée. */
    @Query("DELETE FROM journal_metadata WHERE event IN (SELECT id FROM journal WHERE kind=:kind AND entity=:entity)")
    suspend fun purgeMetadata(kind: String, entity: String)

    @Query("DELETE FROM heads WHERE `key`=:key") suspend fun purgeHead(key: String)

    @Query("DELETE FROM journal WHERE kind=:kind AND entity=:entity") suspend fun purgeEvents(kind: String, entity: String)
}

@Database(
    entities = [EventRow::class, Head::class, HealthCheckpointRow::class, JournalSearch::class, JournalMetadata::class],
    version = 18,
    exportSchema = true,
)
abstract class LocalDatabase : RoomDatabase() {
    abstract fun events(): EventDao
    /** Registered only by the production encrypted owner; restore fails closed without it. */
    internal var automaticRestoreBackups: JournalRestoreBackups? = null
        private set
    // Production identity is known before opening JNI/Keystore. In-memory test databases stay distinct.
    internal var assistantStorageIdentity: String? = null
        private set

    companion object {
        val MIGRATION_17_18 = object:Migration(17,18) {
            override fun migrate(db:SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `journal_metadata` (`event` TEXT NOT NULL, `conversation` TEXT, `excerpt` TEXT, `routeName` TEXT, `distanceM` REAL, `computedAt` INTEGER, PRIMARY KEY(`event`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_metadata_conversation` ON `journal_metadata` (`conversation`)")
                db.query("SELECT j.id,j.kind,j.payload FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind IN ('route','assistant_turn','activity')").use {cursor ->
                    while(cursor.moveToNext()) {
                        // V1.1 lot 8 : cette table n'est qu'un index dérivé. Un événement illisible y reste absent (il est
                        // conservé tel quel dans le journal) au lieu d'empêcher l'ouverture de toute la base à la mise à jour.
                        val row=runCatching {JournalMetadata.from(cursor.getString(0),cursor.getString(1),cursor.getString(2))}.getOrNull() ?: continue
                        db.execSQL("INSERT INTO journal_metadata(event,conversation,excerpt,routeName,distanceM,computedAt) VALUES(?,?,?,?,?,?)",
                            arrayOf<Any?>(row.event,row.conversation,row.excerpt,row.routeName,row.distanceM,row.computedAt))
                    }
                }
            }
        }
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `journal_search` USING FTS4(`payload` TEXT NOT NULL, tokenize=unicode61, content=`journal`)")
                db.execSQL("INSERT INTO journal_search(journal_search) VALUES('rebuild')")
            }
        }
        val MIGRATION_15_16 =
            object : Migration(15, 16) {
                // Added versioned shuttle payloads; existing events are kept byte for byte.
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        val MIGRATION_14_15 =
            object : Migration(14, 15) {
                // New optional course fields and silent-by-default cues in event payloads.
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        val MIGRATION_13_14 =
            object : Migration(13, 14) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    /* Append-only test payloads. */
                }
            }
        val MIGRATION_12_13 =
            object : Migration(12, 13) {
                // Optional pain location/follow-up fields remain unknown in existing JSON events.
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        val MIGRATION_11_12 =
            object : Migration(11, 12) {
                // JSON fields default to null: existing inventories retain their exact lists.
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        val MIGRATION_10_11 =
            object : Migration(10, 11) {
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        val MIGRATION_9_10 =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        val MIGRATION_8_9 =
            object : Migration(8, 9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS health_sync (slot INTEGER NOT NULL PRIMARY KEY, revision TEXT NOT NULL, encrypted TEXT)"
                    )
                }
            }
        val MIGRATION_7_8 =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {}
            }
        val MIGRATION_6_7 =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        // SQLite layout unchanged. Version 4 protects the new journal payload contract from
        // downgrade.
        val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }

        val MIGRATION_4_5 =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    /* New JSON fields have backward-compatible defaults. */
                }
            }

        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) = Unit
            }
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE journal ADD COLUMN source TEXT NOT NULL DEFAULT 'manual'"
                    )
                    db.execSQL("ALTER TABLE journal ADD COLUMN sourceId TEXT")
                    db.execSQL("ALTER TABLE journal ADD COLUMN dedupe TEXT")
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS index_journal_dedupe ON journal(dedupe)"
                    )
                }
            }
        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE journal ADD COLUMN `schema` INTEGER NOT NULL DEFAULT 3")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS heads (`key` TEXT NOT NULL PRIMARY KEY, event TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_journal_kind_entity_recorded ON journal(kind,entity,recorded)"
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_at ON journal(at)")
                    db.execSQL(
                        "INSERT OR REPLACE INTO heads (`key`,event) SELECT kind || ':' || entity,id FROM journal ORDER BY recorded,id"
                    )
                }
            }

        fun open(context: Context) =
            Room.databaseBuilder(context, LocalDatabase::class.java, EncryptedDatabase.NAME)
                .openHelperFactory(EncryptedDatabase.factory(context.applicationContext))
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14,
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_17,
                    MIGRATION_17_18,
                )
                .build().also {
                    it.assistantStorageIdentity = context.applicationContext.getDatabasePath(EncryptedDatabase.NAME).canonicalPath
                    it.automaticRestoreBackups = JournalRestoreBackups(context.applicationContext)
                }
    }
}

/** Ephemeral receipt: not serialized, not a backup format, not a general restoration API. */
class JournalUndo internal constructor(internal val before: List<EventRow>, internal val expected: Map<String,String>, internal val expiresAt: Long, internal val created: List<EventRow> = emptyList(), internal val source:JournalUndoSource.Lease)

/** Ephemeral native review; only Repository can issue it, and a new review replaces it. */
class AmbitionReview internal constructor(
    goal: Goal,
    internal val previous: EventRow?,
    internal val guards: Map<String, String>,
    internal val turn: EventRow?,
    internal val issuedAt: Long,
    internal val heldPreview: HeldAmbitionPath?,
) {
    internal val goalPayload = Codec.json.encodeToString(goal)
    val goal: Goal get() = Codec.json.decodeFromString(goalPayload)
    val capability = "create_goal"
    val entity get() = goal.id
    val objectFr get() = goal.name
    val before = if (previous == null) "Cette ambition n’est pas enregistrée." else "Cette ambition est supprimée."
    val after = if (heldPreview != null) "1 ambition et son chemin conditionnel exact conservés volontairement. Aucune activité, séance ni jalon créé."
        else "1 ambition enregistrée ; chemin commun non adopté. Aucune activité, séance ni jalon créé."
    val provenance = "Chemin recalculé depuis le journal canonique · ${java.time.Instant.ofEpochMilli(issuedAt)}"
    val keptFr = "Les activités, séances, objectifs existants et leurs révisions sont conservés. Aucun créneau n’est adopté."
    fun changes(zone: ZoneId): List<ActionFieldChange> = listOf(
        ActionFieldChange("Ambition", before, goal.name),
        ActionFieldChange("Objectif libre", "non actif", "actif · cible chiffrée, unité et échéance non inventées"),
        ActionFieldChange("Notes du chemin", "non enregistrées", requireNotNull(goal.notes)),
        ActionFieldChange("Chemin conditionnel", "aucun chemin adopté", heldPreview?.let { held ->
            val project = HeldPathCodec.readProject(held)
            "${project.chapters.size} chapitre(s), ${project.milestones.size} critère(s) de jalon conditionnels. " +
                project.sessions.joinToString(" ; ") { candidate -> candidate.plan.name + " : " +
                    candidate.plan.steps.joinToString(" ; ") { it.label() } }.ifEmpty { "Aucune séance candidate qualifiée." }
        } ?: "Le chemin commun à plusieurs ambitions n’est pas adopté."),
        ActionFieldChange("Activités, séances et jalons", "inchangés", "inchangés"),
    )
    val request = GatewayRequest(AssistantOperation.WRITE_LOCAL, AssistantGateway.digest(
        Codec.json.encodeToString(listOf(UUID.randomUUID().toString(), capability,
            goalPayload, Codec.json.encodeToString(heldPreview), Codec.json.encodeToString(guards.entries.sortedBy { it.key }.map { listOf(it.key, it.value) }),
            previous?.id.orEmpty(), turn?.id.orEmpty(), issuedAt.toString())).toByteArray(Charsets.UTF_8)),
        DataSensitivity.PERSONAL)
}

/** One ephemeral P4 review for declared protocol context; never a saved permission/project. */
class AmbitionConfigurationReview internal constructor(
    internal val previous: EventRow, after: Goal,
    internal val guards: Map<String, String>, internal val issuedAt: Long, pack: Pack, facts: PathFacts? = null,
) {
    internal val afterPayload = Codec.json.encodeToString(after)
    internal val packFingerprint = AmbitionProtocols.packFingerprint(pack)
    val goalBefore: Goal get() = Codec.json.decodeFromString(previous.payload)
    val goalAfter: Goal get() = Codec.json.decodeFromString(afterPayload)
    val capability = "configure_ambition"
    val entity get() = previous.entity
    val objectFr get() = goalBefore.name
    val before = facts?.let { AmbitionProtocols.describe(goalBefore.ambitionConfiguration, it, setOf(goalBefore.id)) }
        ?: AmbitionProtocols.describe(goalBefore.ambitionConfiguration, pack)
    val after = facts?.let { AmbitionProtocols.describe(goalAfter.ambitionConfiguration, it, setOf(goalAfter.id)) }
        ?: AmbitionProtocols.describe(goalAfter.ambitionConfiguration, pack)
    val keptFr = "La phrase, les mesures et les prescriptions restent inchangées. Ces choix sont seulement déclarés."
    val provenance = "Objectif canonique relu ; protocole et catalogue vérifiés."
    fun changes(zone: ZoneId) = listOf(ActionFieldChange("Protocole et conditions déclarés", before, after),
        ActionFieldChange("Mesures, cible, activités et séances", "inchangées", "inchangées"))
    val request = GatewayRequest(AssistantOperation.WRITE_LOCAL, AssistantGateway.digest(
        Codec.json.encodeToString(listOf(UUID.randomUUID().toString(), previous.id, previous.payload, afterPayload,
            Codec.json.encodeToString(guards.entries.sortedBy { it.key }.map { listOf(it.key, it.value) }),
            issuedAt.toString())).toByteArray(Charsets.UTF_8)), DataSensitivity.PERSONAL)
}

class Repository(private val db: LocalDatabase, private val clock: Clock = Clock.systemUTC(),
    /** Ephemeral live protection only. The callback must not call this repository recursively. */
    private val readPracticeProtection: (suspend (PathFacts) -> D37PracticeRuntime?)? = null,
) : ActiveSessionStore {
    /** The repository clock is the single dating authority for assistant turns: a turn is
     * interpreted at the same instant the journal would record it, never at the wall clock. */
    fun nowMillis(): Long = clock.millis()
    private val mutex = Mutex()
    private val assistantCommitGate = AssistantCommitBoundary.forDatabase(db)
    private val dao = db.events()
    private var ambitionReview: AmbitionReview? = null
    private var pathDecisionReview: PathDecisionReview? = null
    private var ambitionConfigurationReview: AmbitionConfigurationReview? = null
    private var ambitionDeclarationReview: AmbitionDeclarationReview? = null
    val visible = dao.observe().map { it.map(EventRow::entry) }
    val dashboard = dao.observeDashboard().distinctUntilChanged().map {it.map(EventRow::entry)}
    val rawActivityCount = dao.observeRawCount()
    val routeHeads = dao.observeRouteHeads().distinctUntilChanged().map {it.map(EventRow::entry)}
    fun objectSearchRevisions(kinds:Set<String>): Flow<List<String>> = dao.observeObjectSearchRevisions(kinds.toList()).distinctUntilChanged()
    override fun observeActiveSession(): Flow<Session?> = dao.observeSessionRevisions().distinctUntilChanged()
        .map { activeSession() }.distinctUntilChanged()

    /**
     * The session observer collects this on the Android main dispatcher. Take and release the
     * repository lock on IO. Room's withTransaction resumes on the caller dispatcher before the
     * lock would otherwise be released, and a main thread blocked in runBlocking can never run
     * that resumption.
     */
    suspend fun activeSession(): Session? = withContext(Dispatchers.IO) {
        mutex.withLock {
            db.withTransaction {
                var active: Session? = null
                var offset = 0
                do {
                    val rows = dao.sessionPage(offset)
                    rows.forEach { row ->
                        val session = Codec.json.decodeFromString<Session>(row.payload)
                        if (session.finished == null) {
                            check(active == null) { "ACTIVE_SESSION_CONFLICT" }
                            active = session
                        }
                    }
                    offset = Math.addExact(offset, rows.size)
                } while (rows.size == 100)
                active
            }
        }
    }

    override suspend fun commitSession(command: SessionCommand) =
        act(command.action, command.journalRevisions, command.expectedRevision)

    suspend fun commitSession(command: SessionCommand, safety: (Session, Action, List<Pain>) -> Unit) =
        act(command.action, command.journalRevisions, command.expectedRevision, safety)
    fun routeSummaries(offset:Int,limit:Int=11):Flow<List<RouteSummary>> {
        require(offset>=0 && limit in 1..100)
        return dao.observeRouteSummaries(limit,offset)
    }
    /** Une révision canonique pour l'ouverture d'un éditeur, sans relire tout le journal ni restaurer un tombstone. */
    suspend fun activity(id:String):Activity? = dao.head("activity:$id")?.takeUnless {it.deleted}?.let {
        Codec.json.decodeFromString<Activity>(it.payload)
    }

    suspend fun route(id:String):RunningRoute? = dao.head("route:$id")?.takeUnless {it.deleted}?.let {
        Codec.json.decodeFromString<RunningRoute>(it.payload)
    }

    /** Tête courante d'une identité, sans tombstone ni historique. Jamais Santé ni conversations. */
    suspend fun currentHead(kind: String, entity: String): Entry? {
        require(kind in setOf("goal", "goal_program", "session", "activity", "route", "equipment"))
        require(entity.isNotBlank())
        return dao.head("$kind:$entity")?.takeUnless { it.deleted }?.entry()
    }

    /** Bounded retrieval with no retention cutoff; SQL/FTS operators cannot come from a prompt. */
    suspend fun retrieveMemory(query: MemoryQuery): List<Entry> {
        val match = MemoryQuery.match(query.text)
        val rows = if (match.isEmpty()) dao.memoryPage(query.kinds.toList(), query.from, query.until, query.limit, query.offset,query.distanceM)
            else dao.searchMemory(match, query.kinds.toList(), query.from, query.until, query.limit, query.offset,query.distanceM)
        return rows.map(EventRow::entry)
    }

    private suspend fun append(
        kind: String,
        entity: String,
        payload: String,
        at: Long,
        deleted: Boolean = false,
        source: String = "manual",
        sourceId: String? = null,
    ): Entry {
        val old = dao.head("$kind:$entity")
        if (
            sourceId != null &&
                old?.source == source &&
                old.sourceId == sourceId &&
                old.payload == payload &&
                old.deleted == deleted
        )
            return old.entry()
        if (sourceId != null && old == null)
            dao.bySource("$kind|$source|$sourceId")?.let {
                return it.entry()
            }
        val e =
            Entry(
                UUID.randomUUID().toString(),
                entity,
                kind,
                at,
                maxOf(clock.millis(), (old?.recorded ?: 0) + 1),
                ZoneId.systemDefault().id,
                payload,
                old?.id,
                deleted,
                source,
                sourceId,
            )
        require(
            Journal.validate(listOfNotNull(old?.entry()?.copy(supersedes = null), e)).isEmpty()
        ) {
            "Données invalides : vérifier la saisie"
        }
        dao.insert(EventRow.from(e))
                if(!e.deleted) JournalMetadata.from(e.id,e.kind,e.payload)?.let {dao.metadata(it)}
        dao.head(Head("$kind:$entity", e.id))
        return e
    }

    /** Exact C6 source revision; see AmbitionAdoption.revision for its stable wire contract. */
    suspend fun ambitionRevision(): String = mutex.withLock {
        db.withTransaction { AmbitionAdoption.revision(dao.currentIncludingDeleted().map { it.entry() }) }
    }

    /** Use this snapshot to compose the reviewed C4 project; no archive or health grant is read. */
    suspend fun ambitionFacts(pack: Pack, at: Long = clock.millis()): PathFacts = mutex.withLock {
        require(at in 0..clock.millis())
        db.withTransaction { withPracticeProtection(AmbitionAdoption.facts(pack, dao.currentIncludingDeleted().map { it.entry() }, at)) }
    }

    /** D-43: authorization is checked before the read and again before publishing its projection.
     * Unlike ambitionFacts, this callback never hands an unfiltered journal to the Assistant.
     */
    suspend fun authorizedAmbitionFacts(pack: Pack, healthAllowed: () -> Boolean,
        at: Long = clock.millis()): PathFacts = mutex.withLock {
        val permission = healthAllowed()
        require(at in 0..clock.millis())
        db.withTransaction {
            val heads = dao.currentIncludingDeleted().map { it.entry() }
            val storedAccess = heads.firstOrNull { it.kind == "settings" && !it.deleted }
                ?.let { Codec.json.decodeFromString<Settings>(it.payload).assistantHealthAccess } ?: false
            val facts = PathFacts.authorized(pack, heads, at, permission && storedAccess)
            check(healthAllowed() == permission) { "L’autorisation Santé a changé pendant la lecture." }
            facts
        }
    }

    private suspend fun withPracticeProtection(facts: PathFacts): PathFacts {
        val reader = readPracticeProtection ?: return facts
        val protection = reader(facts)
        // A live check cannot be attached to an older facts clock. No runtime/permission is stored.
        return facts.copy(at = clock.millis(), practiceRuntime = protection)
    }

    /** Read-only preparation of one selected ambition, never adoption of C4 session envelopes. */
    suspend fun prepareAmbition(project: PathProject, ambitionIndex: Int, pack: Pack,
        turnId: String? = null, configuration: AmbitionConfiguration? = null): AmbitionReview = mutex.withLock {
        ambitionReview = null
        db.withTransaction {
            val now = clock.millis()
            require(project.at in (now - AmbitionAdoption.REVIEW_MILLIS)..now) { "Le chemin a expiré : relisez une projection fraîche." }
            val heads = dao.currentIncludingDeleted()
            val facts = AmbitionAdoption.facts(pack, heads.map { it.entry() }, project.at)
            require(project.canonicalRevision == facts.canonicalRevision) { "Le journal a changé : recalculez le chemin." }
            val ambitions = project.ambitions.map { com.programmesport.chemin.AmbitionUnderstanding.understand(it.phrase) }
            require(ambitions == project.ambitions) { "La compréhension de l’ambition a changé : relisez-la." }
            require(ambitionIndex in ambitions.indices) { "Choisissez une ambition à adopter." }
            require(configuration == null || ambitions.size == 1 && ambitionIndex == 0) { "Précisez une seule ambition à la fois." }
            val configured = AmbitionProtocols.selections(ambitions[ambitionIndex].phrase, facts, configuration,
                setOf(AmbitionAdoption.goal(project, ambitionIndex, now).id))
            val rebuilt = CheminProjector.project(ambitions, facts, configured)
            require(rebuilt == project) { "Le chemin ne correspond pas aux faits canoniques : recalculez-le." }
            val frozenConfiguration = configuration?.let { AmbitionProtocols.configure(it.phrase, pack, it.choices) }
            val goal = AmbitionAdoption.goal(rebuilt, ambitionIndex, now).copy(ambitionConfiguration = frozenConfiguration)
            val previous = dao.head("goal:${goal.id}")
            require(previous == null || previous.deleted) { "Cette ambition est déjà adoptée. Relisez l’objectif existant." }
            val turn = turnId?.let { requireNotNull(dao.head("assistant_turn:$it")) }
            require(turn == null || !turn.deleted && !Codec.json.decodeFromString<AssistantTurn>(turn.payload).confirmed) { "Cette proposition a déjà été confirmée." }
            val held = if (ambitions.size == 1) HeldPathCodec.capture(rebuilt, facts.journal, pack, now, HeldPathDecision(
                UUID.randomUUID().toString(), "initial:${goal.id}", PathDecision.ADOPT, now,
                com.programmesport.chemin.c7.JournalFingerprint.of(facts.journal), AmbitionProtocols.packFingerprint(pack), "Première adoption volontaire du chemin relu.",
                rebuilt.capacities.states.flatMap { it.sources }.distinct().map {
                    HeldPathSourceRef(it.kind, it.id, it.revision, it.at) })) else null
            AmbitionReview(goal, previous, heads.associate { "${it.kind}:${it.entity}" to it.id },
                turn, now, held).also { ambitionReview = it }
        }
    }

    suspend fun cancelAmbitionReview(review: AmbitionReview) = mutex.withLock {
        if (ambitionReview === review) ambitionReview = null
    }

    /** UI validation issues a normal WRITE_LOCAL permit. Failed attempts consume this review too. */
    suspend fun confirmAmbition(review: AmbitionReview, gateway: AssistantGateway,
        permit: AssistantGateway.Permit?, pack: Pack? = null): ActionReceipt = mutex.withLock {
        require(ambitionReview === review) { "Cet aperçu n’est plus courant : relisez l’ambition." }
        ambitionReview = null
        require(gateway.consume(review.request, permit)) { "Confirmation absente, expirée ou déjà utilisée." }
        require(clock.millis() in review.issuedAt until review.issuedAt + AmbitionAdoption.REVIEW_MILLIS) { "Cet aperçu a expiré : relisez l’ambition." }
        db.withTransaction {
            val guards = dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id }
            require(guards == review.guards && dao.head("goal:${review.entity}") == review.previous) { "Le journal a changé : relisez l’ambition." }
            review.turn?.let { require(dao.head("assistant_turn:${it.entity}") == it) { "La conversation a changé." } }
            review.heldPreview?.let { held -> pack?.let {
                require(AmbitionProtocols.packFingerprint(it) == held.packFingerprint) { "Le catalogue a changé : relisez le chemin." }
            } }
            if (review.goal.ambitionConfiguration != null)
                AmbitionProtocols.selections(review.goal, AmbitionAdoption.facts(
                    requireNotNull(pack) { "Relisez le catalogue courant avant confirmation." },
                    dao.currentIncludingDeleted().map { it.entry() }, clock.millis()))
            val written = if (review.heldPreview != null) {
                // The baseline contains this Goal's REAL first event ID, never a fabricated one.
                // Failure of either revision rolls back both; the reviewed project remains exact.
                append("goal", review.entity, review.goalPayload, review.goal.created, sourceId = "chemin-c6:${review.entity}")
                val referenceHeads = dao.currentIncludingDeleted().map { it.entry() }
                val originalReference = heldBefore(review.heldPreview)
                val referenceGoals = referenceHeads.filter { it.kind == "goal" && !it.deleted }
                    .map { Codec.json.decodeFromString<Goal>(it.payload).copy(heldPath = null) }
                val referencePrograms = referenceHeads.filter { it.kind == "goal_program" && !it.deleted }
                    .map { Codec.json.decodeFromString<GoalProgram>(it.payload) }
                val reference = originalReference.copy(
                    input = originalReference.input.copy(goals = GoalPrograms.trainingGoals(referencePrograms, referenceGoals)),
                    entries = referenceHeads.filterNot { it.kind in setOf("assistant_turn", "conversation_meta") })
                val held = HeldPathCodec.withReference(review.heldPreview, reference)
                append("goal", review.entity, Codec.json.encodeToString(review.goal.copy(heldPath = held)),
                    review.goal.created, sourceId = "chemin-c6:${review.entity}")
            } else append("goal", review.entity, review.goalPayload, review.goal.created, sourceId = "chemin-c6:${review.entity}")
            val message = if (review.heldPreview != null) "Ambition et chemin conditionnel adoptés : 1 objectif libre, aucune activité, séance ni jalon créé."
                else "Ambition enregistrée ; chemin commun non adopté : aucune activité, séance ni jalon créé."
            val expected = mutableMapOf("goal:${review.entity}" to written.id)
            val before = listOfNotNull(review.previous, review.turn)
            review.turn?.let { previous ->
                val turn = Codec.json.decodeFromString<AssistantTurn>(previous.payload)
                val updated = turn.copy(confirmed = true, receipt = "$message · révision ${written.id}",
                    actions = (listOf(AssistantAction(AssistantActions.OPEN_GOAL, "Voir l’ambition", review.entity)) +
                        turn.actions.filterNot { it.kind == AssistantActions.REVIEW }).distinct())
                val receiptRow = append("assistant_turn", turn.id, Codec.json.encodeToString(updated), turn.at,
                    source = previous.source, sourceId = previous.sourceId)
                expected["assistant_turn:${turn.id}"] = receiptRow.id
            }
            val created = if (review.previous == null) listOf(requireNotNull(dao.head("goal:${review.entity}"))) else emptyList()
            ActionReceipt(review.capability, review.entity, written.id, message,
                issuedUndo(before, expected, clock.millis() + 8_000, created))
        }
    }

    suspend fun prepareAmbitionConfiguration(goalId: String, configuration: AmbitionConfiguration?,
        pack: Pack, expectedGoal: Goal? = null): AmbitionConfigurationReview {
        val expected = expectedGoal?.let { Codec.json.decodeFromString<Goal>(Codec.json.encodeToString(it)) }
        require(expected == null || expected.id == goalId) { "L’identité de l’ambition doit être conservée." }
        return mutex.withLock { db.withTransaction {
            val previous = requireNotNull(dao.head("goal:$goalId")) { "Ambition introuvable." }
            require(!previous.deleted) { "Cette ambition a été supprimée." }
            val goal = Codec.json.decodeFromString<Goal>(previous.payload)
            require(expected == null || goal == expected) { "Cette ambition a changé. Relis ses conditions avant de préparer une révision." }
            ambitionConfigurationReview = null
            require(AmbitionAdoption.isAmbition(goal)) { "Cet objectif n’est pas une ambition du Chemin." }
            val facts = AmbitionAdoption.facts(pack, dao.currentIncludingDeleted().map { it.entry() }, clock.millis())
            AmbitionProtocols.selections(goal.copy(ambitionConfiguration = configuration), facts)
            val frozen = configuration?.let { AmbitionProtocols.configure(goal.name, pack, it.choices) }
            require(frozen != goal.ambitionConfiguration) { "Aucun choix de protocole n’a changé." }
            val guards = dao.currentIncludingDeleted().filterNot { it.kind in setOf("assistant_turn", "conversation_meta") }
                .associate { "${it.kind}:${it.entity}" to it.id }
            AmbitionConfigurationReview(previous, goal.copy(ambitionConfiguration = frozen, modified = clock.millis()),
                guards, clock.millis(), pack, facts).also { ambitionConfigurationReview = it }
        } }
    }

    suspend fun cancelAmbitionConfigurationReview(review: AmbitionConfigurationReview) = mutex.withLock {
        if (ambitionConfigurationReview === review) ambitionConfigurationReview = null
    }

    suspend fun confirmAmbitionConfiguration(review: AmbitionConfigurationReview, gateway: AssistantGateway,
        permit: AssistantGateway.Permit?, pack: Pack): ActionReceipt = mutex.withLock {
        require(ambitionConfigurationReview === review) { "Cet aperçu n’est plus courant." }
        ambitionConfigurationReview = null
        require(gateway.consume(review.request, permit)) { "Confirmation absente, expirée ou déjà utilisée." }
        require(clock.millis() in review.issuedAt until review.issuedAt + AmbitionAdoption.REVIEW_MILLIS) { "Cet aperçu a expiré." }
        db.withTransaction {
            val guards = dao.currentIncludingDeleted().filterNot { it.kind in setOf("assistant_turn", "conversation_meta") }
                .associate { "${it.kind}:${it.entity}" to it.id }
            require(guards == review.guards && dao.head("goal:${review.entity}") == review.previous) { "Le journal ou l’ambition a changé : relisez les choix." }
            require(AmbitionProtocols.packFingerprint(pack) == review.packFingerprint) { "Le catalogue a changé : relisez la configuration." }
            AmbitionProtocols.selections(review.goalAfter,
                AmbitionAdoption.facts(pack, dao.currentIncludingDeleted().map { it.entry() }, clock.millis()))
            val written = append("goal", review.entity, review.afterPayload, review.goalAfter.created,
                source = review.previous.source, sourceId = review.previous.sourceId)
            ActionReceipt(review.capability, review.entity, written.id,
                "Protocole et conditions déclarés conservés. Aucune mesure ni séance ajoutée.", undoReceipt(listOf(review.previous)))
        }
    }

    /** Preparation only: this metadata source is never an adopted Goal or an automatic selection. */
    suspend fun prepareAmbitionDeclaration(configuration: AmbitionConfiguration, pack: Pack,
        sourceId: String? = null): AmbitionDeclarationReview = mutex.withLock {
        ambitionDeclarationReview = null
        db.withTransaction {
            AmbitionDeclarationDrafts.validate(configuration, pack)
            val id = sourceId ?: "declaration-${UUID.randomUUID()}"
            val previous = dao.head("${AmbitionDeclarationDrafts.SOURCE_KIND}:$id")
            require(sourceId == null || previous != null && !previous.deleted) { "Déclaration introuvable ou supprimée." }
            val frozen = Codec.json.decodeFromString<AmbitionConfiguration>(Codec.json.encodeToString(configuration))
            AmbitionDeclarationDrafts.validate(frozen, pack)
            require(previous == null || Codec.json.decodeFromString<AmbitionConfiguration>(previous.payload) != frozen) { "Aucune condition n’a changé." }
            AmbitionDeclarationReview(id, previous, frozen,
                dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id }, clock.millis(), pack)
                .also { ambitionDeclarationReview = it }
        }
    }

    suspend fun prepareDeleteAmbitionDeclaration(sourceId: String, pack: Pack): AmbitionDeclarationReview = mutex.withLock {
        ambitionDeclarationReview = null
        db.withTransaction {
            val previous = requireNotNull(dao.head("${AmbitionDeclarationDrafts.SOURCE_KIND}:$sourceId")) { "Déclaration introuvable." }
            require(!previous.deleted) { "Cette déclaration a déjà été supprimée." }
            require(Codec.json.decodeFromString<AmbitionConfiguration>(previous.payload).validShape()) { "Déclaration illisible." }
            AmbitionDeclarationReview(sourceId, previous, null,
                dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id }, clock.millis(), pack)
                .also { ambitionDeclarationReview = it }
        }
    }

    suspend fun cancelAmbitionDeclarationReview(review: AmbitionDeclarationReview) = mutex.withLock {
        if (ambitionDeclarationReview === review) ambitionDeclarationReview = null
    }

    suspend fun confirmAmbitionDeclaration(review: AmbitionDeclarationReview, gateway: AssistantGateway,
        permit: AssistantGateway.Permit?, pack: Pack): ActionReceipt = mutex.withLock {
        require(ambitionDeclarationReview === review) { "Cet aperçu n’est plus courant." }
        ambitionDeclarationReview = null
        require(gateway.consume(review.request, permit)) { "Confirmation absente, expirée ou déjà utilisée." }
        require(clock.millis() in review.issuedAt until review.issuedAt + AmbitionAdoption.REVIEW_MILLIS) { "Cet aperçu a expiré." }
        db.withTransaction {
            val kind = AmbitionDeclarationDrafts.SOURCE_KIND
            require(dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id } == review.guards &&
                dao.head("$kind:${review.entity}") == review.previous) { "Le journal a changé : relisez la déclaration." }
            require(AmbitionProtocols.packFingerprint(pack) == review.packFingerprint) { "Le catalogue a changé : relisez la déclaration." }
            review.configurationAfter?.let { AmbitionDeclarationDrafts.validate(it, pack) }
            val written = append(kind, review.entity, review.afterPayload ?: requireNotNull(review.previous).payload,
                review.previous?.at ?: clock.millis(), deleted = review.afterPayload == null,
                sourceId = "chemin-declaration:${review.entity}")
            val created = if (review.previous == null) listOf(requireNotNull(dao.head("$kind:${review.entity}"))) else emptyList()
            ActionReceipt(review.capability, review.entity, written.id,
                if (review.afterPayload == null) "Déclaration supprimée. Les choix qui la référencent doivent être relus."
                else "Déclaration enregistrée. Choisissez-la explicitement pour une ambition.",
                issuedUndo(listOfNotNull(review.previous), mapOf("$kind:${review.entity}" to written.id), clock.millis() + 8_000, created))
        }
    }

    /** One transaction supplies both the held history and the current sporting facts. */
    suspend fun readAmbitionPath(goalId: String, pack: Pack): HeldPathRead = mutex.withLock {
        db.withTransaction { readAmbitionPathInside(goalId, pack, clock.millis()) }
    }

    /** Assistant C7 counterpart: immutable references are filtered before sporting decoding.
     * The denied branch never decodes or returns the raw historical PathProject.
     */
    suspend fun readAuthorizedAmbitionPath(goalId: String, pack: Pack,
        healthAllowed: () -> Boolean): AuthorizedAmbitionPath = mutex.withLock {
        val permission = healthAllowed()
        db.withTransaction {
            val now = clock.millis()
            val heads = dao.currentIncludingDeleted().map { it.entry() }
            val storedAccess = heads.firstOrNull { it.kind == "settings" && !it.deleted }
                ?.let { Codec.json.decodeFromString<Settings>(it.payload).assistantHealthAccess } ?: false
            val allowed = permission && storedAccess
            val facts = PathFacts.authorized(pack, heads, now, allowed)
            val entry = requireNotNull(heads.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }) {
                "Cette ambition n’est plus disponible." }
            val goal = Codec.json.decodeFromString<Goal>(entry.payload)
            require(AmbitionAdoption.isAmbition(goal)) { "Cet objectif n’est pas une ambition du Chemin." }
            val held = goal.heldPath
            val stale = held?.packFingerprint?.let { it != AmbitionProtocols.packFingerprint(pack) } == true ||
                runCatching { AmbitionProtocols.selections(goal.copy(heldPath = null), facts) }.isFailure
            val references = held?.let { heldReferenceEntries(it) }.orEmpty()
            val before = held?.let { HeldPathCodec.readAuthorizedBefore(it, references, allowed) }
            val allowedReferenceIds = before?.entries.orEmpty().map { it.id }.toSet()
            val healthSourcesWithheld = !allowed && references.any {
                it.kind in setOf("observation", "activity", "raw_activity", "test") && it.id !in allowedReferenceIds
            }
            val current = if (held == null || stale) null else if (allowed) HeldPathCodec.readProject(held) else {
                val baseline = requireNotNull(before)
                val baselineGoal = requireNotNull(baseline.input.goals.singleOrNull { it.id == goalId }) {
                    "Les faits historiques de cette ambition sont incomplets." }
                val originalAt = requireNotNull(held.project["at"] as? kotlinx.serialization.json.JsonPrimitive)
                    .content.toLong().also { require(it in 0..held.adoptedAt) }
                val baselineFacts = PathFacts(pack, baseline, originalAt,
                    held.sourceRevision, true, assistantHealthAuthorized = false)
                CheminProjector.project(com.programmesport.chemin.AmbitionUnderstanding.understand(baselineGoal.name),
                    baselineFacts, AmbitionProtocols.selections(baselineGoal, baselineFacts))
            }
            // Decision metadata is independent from the historical prescriptions and facts.
            // Read every KEEP since the last adoption, including canonical undo semantics.
            val refused = authorizedRefusedProposals(requireNotNull(dao.byId(entry.id)))
            check(healthAllowed() == permission) { "L’autorisation Santé a changé pendant la lecture." }
            AuthorizedAmbitionPath(goal.copy(heldPath = null), current, before, facts, refused, held != null, stale,
                healthSourcesWithheld)
        }
    }

    private suspend fun authorizedRefusedProposals(row: EventRow): Set<String> {
        val reverse = mutableListOf<HeldPathDecision?>()
        val seen = mutableSetOf<String>()
        var event: EventRow? = row
        while (event != null) {
            val current = event
            require(seen.add(current.id) && seen.size <= 4096) { "L’historique de cette ambition est invalide ou trop volumineux." }
            reverse += if (current.deleted) null else Codec.json.decodeFromString<Goal>(current.payload).heldPath?.lastDecision
            event = current.supersedes?.let { id -> requireNotNull(dao.byId(id)) { "Une révision historique est manquante." } }
        }
        val history = mutableListOf<HeldPathDecision>()
        reverse.asReversed().forEach { decision ->
            if (decision == null) history.clear() else {
                val existing = history.indexOfFirst { it.id == decision.id }
                if (existing >= 0) while (history.lastIndex > existing) history.removeAt(history.lastIndex)
                else history += decision
            }
        }
        val lastAdopt = history.indexOfLast { it.decision != PathDecision.KEEP_CURRENT }
        return history.drop((lastAdopt + 1).coerceAtLeast(0)).filter { it.decision == PathDecision.KEEP_CURRENT }
            .map { it.proposalId }.toSet()
    }

    private suspend fun heldReferenceEntries(held: HeldAmbitionPath): List<Entry> =
        held.referenceEventIds.chunked(400).flatMap { ids -> dao.byIds(ids).map { it.entry() } }

    private suspend fun heldBefore(held: HeldAmbitionPath): SelfJournal =
        HeldPathCodec.readBefore(held, heldReferenceEntries(held))

    private suspend fun readAmbitionPathInside(goalId: String, pack: Pack, at: Long): HeldPathRead {
        val heads = dao.currentIncludingDeleted()
        val row = requireNotNull(heads.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }) {
            "Cette ambition n’est plus disponible." }
        val goal = Codec.json.decodeFromString<Goal>(row.payload)
        require(AmbitionAdoption.isAmbition(goal)) { "Cet objectif n’est pas une ambition du Chemin." }
        val held = goal.heldPath
        val history = mutableListOf<PathDecisionHistory>()
        // Follow actual supersedes, not recorded/UUID ordering: two atomic revisions can share a clock tick.
        val reverse = mutableListOf<PathDecisionHistory?>()
        val seen = mutableSetOf<String>()
        var event: EventRow? = row
        while (event != null) {
            val currentEvent = event
            require(seen.add(currentEvent.id) && seen.size <= 4096) { "L’historique de cette ambition est invalide ou trop volumineux." }
            val value = if (currentEvent.deleted) null else Codec.json.decodeFromString<Goal>(currentEvent.payload).heldPath?.lastDecision
            reverse += value?.let { PathDecisionHistory(currentEvent.id, currentEvent.recorded, it) }
            event = currentEvent.supersedes?.let { id -> requireNotNull(dao.byId(id)) { "Une révision historique est manquante." } }
        }
        reverse.asReversed().forEach { item ->
            if (item == null) history.clear() else {
                val existing = history.indexOfFirst { it.decision.id == item.decision.id }
                if (existing >= 0) {
                    // A canonical undo restores the earlier decision. Repeated business edits do not duplicate it.
                    while (history.lastIndex > existing) history.removeAt(history.lastIndex)
                } else history += item
            }
        }
        val lastAdopt = history.indexOfLast { it.decision.decision != PathDecision.KEEP_CURRENT }
        val refused = history.drop((lastAdopt + 1).coerceAtLeast(0))
            .filter { it.decision.decision == PathDecision.KEEP_CURRENT }.map { it.decision.proposalId }.toSet()
        val references = held?.let { heldReferenceEntries(it) }.orEmpty()
        return HeldPathRead(goal, held?.let(HeldPathCodec::readProject), held?.let { HeldPathCodec.readBefore(it, references) },
            withPracticeProtection(AmbitionAdoption.facts(pack, heads.map { it.entry() }, at)),
            held?.lastDecision, history.toList(), refused, references)
    }

    /** Rebuilds the native proposal from fresh facts. No caller-supplied plan/proposal is trusted. */
    suspend fun preparePathDecision(goalId: String, decision: PathDecision, pack: Pack): PathDecisionReview = mutex.withLock {
        pathDecisionReview = null
        db.withTransaction {
            val read = readAmbitionPathInside(goalId, pack, clock.millis())
            // The live protection check may advance the clock; adoption must follow its actual facts.
            val now = clock.millis()
            AmbitionProtocols.selections(read.goal, read.facts)
            val current = read.current
            val zone = ZoneId.of(read.facts.journal.input.settings.timeZoneId ?: ZoneId.systemDefault().id)
            val canonical = com.programmesport.programme.CanonicalProgramContext.read(goalId, read.facts, zone)
            val proposal = current?.let { com.programmesport.programme.CanonicalProgramContext.assess(canonical,
                it, requireNotNull(read.before), read.facts, read.refusedProposalIds).proposal }
            val reconfirming = decision == PathDecision.RECONFIRM_CURRENT
            // A reconfirmation is replayed exactly by its critic: it holds the undecorated projection.
            val chosen = if (reconfirming) com.programmesport.programme.CanonicalProgramContext.projectExact(canonical, read.facts)
                else if (current == null) com.programmesport.programme.CanonicalProgramContext.project(canonical, read.facts)
                else requireNotNull(proposal?.recomposed) { "Aucun nouveau fait admissible ne demande cette révision." }
            val reconfirmation = if (reconfirming) {
                require(current != null) { "Aucun chemin n’est adopté à relire." }
                require(com.programmesport.chemin.c7.JournalFingerprint.of(requireNotNull(read.before)) !=
                    com.programmesport.chemin.c7.JournalFingerprint.of(read.facts.journal)) { "Aucun nouveau fait ne demande cette relecture." }
                com.programmesport.chemin.c7.HeldPathReconfirmation.review(current, requireNotNull(read.before),
                    chosen, read.facts, requireNotNull(read.goal.heldPath).packFingerprint).also {
                    require(it.admissible) { it.reasonsFr.joinToString("\n") }
                }
            } else null
            if (current == null) require(decision == PathDecision.ADOPT) { "Aucun chemin n’est adopté à conserver." }
            require(com.programmesport.chemin.c4.reception.PathStructureCritic.check(chosen, read.facts).isEmpty()) {
                "Ce chemin ne passe pas la critique structurelle." }
            require(chosen.seal != com.programmesport.chemin.c4.PathSeal.REFUSED)
            require(proposal == null || proposal.proposedCanonicalRevision == read.facts.canonicalRevision &&
                proposal.criticFindings.isEmpty()) { "Le chemin n’est pas une proposition canonique courante." }
            val previousEntries = read.before?.entries.orEmpty().associateBy { it.kind to it.entity }
            val changedRefs = read.facts.journal.entries.filter { entry ->
                if (current == null) entry.kind == "goal" && entry.entity == goalId else {
                    val old = previousEntries[entry.kind to entry.entity]
                    old?.id != entry.id && !(entry.kind == "goal" && old != null && entry.deleted == old.deleted &&
                        com.programmesport.chemin.c7.JournalFingerprint.sameGoalFacts(
                            Codec.json.decodeFromString<Goal>(old.payload), Codec.json.decodeFromString<Goal>(entry.payload)))
                }
            }.map { SourceRef(it.kind, it.entity, it.id, it.recorded) }
            val sources = (proposal?.causes.orEmpty().flatMap { it.references } + changedRefs +
                if (current == null) chosen.capacities.states.flatMap { it.sources } else emptyList())
                .distinct().map { HeldPathSourceRef(it.kind, it.id, it.revision, it.at) }
            val why = reconfirmation?.reasonsFr?.joinToString("\n")
                ?: proposal?.whyFr?.joinToString("\n")?.takeIf { it.isNotBlank() }
                ?: "Première adoption volontaire du chemin actuel relu depuis les faits canoniques."
            val fingerprint = com.programmesport.chemin.c7.JournalFingerprint.of(read.facts.journal)
            val recordedDecision = HeldPathDecision(UUID.randomUUID().toString(),
                if (reconfirming) "reconfirm:$fingerprint" else proposal?.id ?: "initial:$goalId",
                decision, now, fingerprint, AmbitionProtocols.packFingerprint(pack), why, sources)
            val held = when (decision) {
                PathDecision.ADOPT -> HeldPathCodec.capture(chosen, read.facts.journal, pack, now, recordedDecision)
                PathDecision.KEEP_CURRENT -> requireNotNull(read.goal.heldPath).copy(lastDecision = recordedDecision)
                PathDecision.RECONFIRM_CURRENT -> HeldPathCodec.withReference(
                    requireNotNull(read.goal.heldPath).copy(lastDecision = recordedDecision), read.facts.journal)
            }
            require(held.validShape()) { "Cette décision dépasse le format durable pris en charge." }
            val previous = requireNotNull(dao.head("goal:$goalId"))
            val guards = dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id }
            PathDecisionReview(previous, read.goal.copy(heldPath = held), guards, now,
                AmbitionProtocols.packFingerprint(pack)).also { pathDecisionReview = it }
        }
    }

    suspend fun cancelPathDecisionReview(review: PathDecisionReview) = mutex.withLock {
        if (pathDecisionReview === review) pathDecisionReview = null
    }

    suspend fun confirmPathDecision(review: PathDecisionReview, gateway: AssistantGateway,
        permit: AssistantGateway.Permit?, pack: Pack): ActionReceipt = mutex.withLock {
        require(pathDecisionReview === review) { "Cet aperçu n’est plus courant." }
        pathDecisionReview = null
        require(gateway.consume(review.request, permit)) { "Confirmation absente, expirée ou déjà utilisée." }
        require(clock.millis() in review.issuedAt until review.issuedAt + AmbitionAdoption.REVIEW_MILLIS) {
            "Cet aperçu a expiré : relisez le chemin." }
        db.withTransaction {
            require(AmbitionProtocols.packFingerprint(pack) == review.packFingerprint) { "Le catalogue a changé : relisez le chemin." }
            val guards = dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id }
            require(guards == review.guards && dao.head("goal:${review.entity}") == review.previous) {
                "Le journal a changé : relisez le chemin." }
            val freshFacts = withPracticeProtection(AmbitionAdoption.facts(pack,
                dao.currentIncludingDeleted().map { it.entry() }, clock.millis()))
            // The current head is still goalBefore. Do not lend its event identity to a future DTO.
            AmbitionProtocols.selections(review.goalBefore, freshFacts)
            val held = requireNotNull(review.goalAfter.heldPath)
            val heldProject = HeldPathCodec.readProject(held)
            if (review.decision.decision != PathDecision.KEEP_CURRENT) {
                val nightCandidates = heldProject.sessions.filter { candidate -> candidate.plan.steps.any {
                    D37PracticeMarkers.read(it.id)?.kind == D37PracticeMarkers.Kind.NIGHT_REHEARSAL
                } }
                if (nightCandidates.isNotEmpty()) {
                    val source = freshFacts.practiceRuntime?.source(freshFacts)
                    require(source != null && nightCandidates.all { candidate ->
                        candidate.sources.filter { it.kind == "practice_runtime" }.singleOrNull() == source
                    }) { "Les protections ont changé : relis le chemin avant de l'adopter." }
                }
            }
            heldBefore(held)
            val written = append("goal", review.entity, review.afterPayload, review.goalAfter.created,
                source = review.previous.source, sourceId = review.previous.sourceId)
            ActionReceipt(review.capability, review.entity, written.id,
                when (review.decision.decision) {
                    PathDecision.ADOPT -> "Chemin adopté. Aucune séance placée ni modifiée."
                    PathDecision.KEEP_CURRENT -> "Chemin conservé. Cette proposition ne sera pas répétée sans nouveau fait."
                    PathDecision.RECONFIRM_CURRENT -> "Chemin inchangé relu et confirmé. Aucune progression, séance ou mesure ajoutée."
                }, undoReceipt(listOf(review.previous)))
        }
    }

    private suspend fun actionGuards(): Map<String,String> =
        dao.currentKinds(listOf("settings","pain","session","benchmark","goal","goal_program","availability","sport_engagement"))
            .associate { "${it.kind}:${it.entity}" to it.id }

    /** Local application P4 only. This operation has no CapabilityCatalog/cloud entry. */
    suspend fun prepareAmbitionDeadline(expected: Goal, deadline: Long?): ActionDraft = mutex.withLock {
        db.withTransaction {
            val row = requireNotNull(dao.head("goal:${expected.id}")?.takeUnless { it.deleted }) {
                "Cette ambition n'est plus disponible."
            }
            val goal = Codec.json.decodeFromString<Goal>(row.payload)
            require(goal == expected && Coach.active(goal) && AmbitionAdoption.isAmbition(goal) &&
                goal.metric == "free" && goal.quality == null) { "Ton ambition a changé : relis-la." }
            val after = com.programmesport.programme.CanonicalProgramContext.ownDeadline(goal, deadline)
            require(after != goal) { "Cette échéance propre est déjà enregistrée." }
            val programs = dao.currentKinds(listOf("goal_program")).map { Codec.json.decodeFromString<GoalProgram>(it.payload) }
            val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
            val metadata = com.programmesport.programme.CanonicalProgramContext.resolve(goal, programs, clock.millis(), zone)
            require(deadline == null || deadline > clock.millis()) { "Choisis une échéance à venir." }
            ActionDraft("set_ambition_deadline", goal.id,
                "Échéance actuelle", if (deadline == null) "Échéance retirée" else "Nouvelle échéance choisie",
                "Ton ambition relue avant validation", row.id, actionGuards(),
                goal = goal, goalAfter = after,
                reviewFactsFr = metadata.factsFr + "Choix propre confirmé : l’héritage de l’échéance sera désactivé ; les autres champs restent conservés.")
        }
    }

    private suspend fun requireDisplayedGoalProgram(goal: Goal, expectedProgram: GoalProgram?) {
        require(expectedProgram == null || expectedProgram.id == goal.programId)
        val parent = goal.programId?.let { id -> dao.head("goal_program:$id")?.takeUnless { it.deleted } }
            ?.let { Codec.json.decodeFromString<GoalProgram>(it.payload) }
        require(parent == expectedProgram) { "Le programme et ses valeurs héritées ont changé. Relis-les avant de confirmer." }
    }

    private suspend fun extendedGoalDeadline(goal: Goal, deadline: Long): Pair<Goal, List<String>> {
        val programs = dao.currentKinds(listOf("goal_program")).map { Codec.json.decodeFromString<GoalProgram>(it.payload) }
        val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
        val metadata = com.programmesport.programme.CanonicalProgramContext.resolve(goal, programs, clock.millis(), zone)
        val current = requireNotNull(metadata.resolved.deadline) { "Aucune échéance effective à prolonger. Choisis une échéance dans le formulaire." }
        require(deadline > current && deadline > clock.millis()) { "Choisis une échéance après l’échéance effective actuelle et à venir." }
        return com.programmesport.programme.CanonicalProgramContext.ownDeadline(goal, deadline) to
            (metadata.factsFr + "L’échéance choisie devient propre à l’objectif ; les autres champs sont conservés.")
    }

    suspend fun prepareGoalDeadlineExtension(id: String, deadline: Long, expectedGoal: Goal? = null,
        expectedProgram: GoalProgram? = null, guardExpectedProgram: Boolean = false,
        turnId: String? = null): ActionDraft = mutex.withLock {
        db.withTransaction {
            val row = requireNotNull(dao.head("goal:$id")?.takeUnless { it.deleted }) { "Cet objectif n’est plus disponible." }
            val goal = Codec.json.decodeFromString<Goal>(row.payload)
            require(Coach.active(goal) && (expectedGoal == null || expectedGoal == goal)) { "Cet objectif a changé depuis le formulaire." }
            if (guardExpectedProgram) requireDisplayedGoalProgram(goal, expectedProgram)
            val (after, facts) = extendedGoalDeadline(goal, deadline)
            require(Journal.validate(listOf(row.entry().copy(payload = Codec.json.encodeToString(after), supersedes = null))).isEmpty()) {
                "L’objectif doit être corrigé avant de prolonger cette échéance. Vérifie sa priorité et ses valeurs."
            }
            ActionDraft("extend_goal_deadline", goal.id, "Échéance effective relue", "Nouvelle échéance propre",
                "Objectif et programme relus avant validation", row.id, actionGuards(), goal = goal,
                goalAfter = after, turn = assistantActionTurn(turnId), reviewFactsFr = facts)
        }
    }

    private suspend fun assistantActionTurn(id: String?): EventRow? = id?.let {
        requireNotNull(dao.head("assistant_turn:$it")).also { row ->
            val turn = Codec.json.decodeFromString<AssistantTurn>(row.payload)
            require(!row.deleted && !turn.confirmed && turn.actions.any { it.kind == AssistantActions.REVIEW }) {
                "Cette proposition a déjà été confirmée ou retirée."
            }
        }
    }

    private suspend fun validateAssistantGoalTarget(goal: Goal, target: Double, pack: Pack?): List<String> {
        require(target != goal.target) { "Cette cible est déjà enregistrée." }
        val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
        return GoalTargetChange.validate(requireNotNull(pack) { "Relis le programme avant de changer sa cible." },
            goal, target, clock.millis(), zone)
    }

    /** Existing goal payload, reviewed numeric change only; no schema or journal kind added. */
    suspend fun prepareAssistantGoalTarget(expected: Goal, target: Double, turnId: String? = null,
        pack: Pack? = null): ActionDraft = mutex.withLock {
        db.withTransaction {
            val row = requireNotNull(dao.head("goal:${expected.id}")?.takeUnless { it.deleted }) { "Cet objectif n’est plus disponible." }
            val current = Codec.json.decodeFromString<Goal>(row.payload)
            require(current == expected && Coach.active(current)) { "Cet objectif a changé : relis sa cible." }
            val targetFacts = validateAssistantGoalTarget(current, target, pack)
            val turn = assistantActionTurn(turnId)
            ActionDraft("adjust_goal_target", current.id, "${current.target ?: "non renseignée"} ${current.unit}",
                "$target ${current.unit}", "Cible explicitement choisie · révision ${row.id}", row.id,
                actionGuards(), goal = current, goalAfter = current.copy(target = target), turn = turn, pack = pack, reviewFactsFr = targetFacts)
        }
    }

    private fun compositeTargetGoal(review: com.programmesport.programme.CompositeTargetRevision.Review,
        pack: Pack, heads: List<Entry>, at: Long, decisionId: String): Goal {
        require(review.canonicalCalendar) { "Relis cette cible avec le calendrier et la priorité effectifs avant adoption." }
        val facts = AmbitionAdoption.facts(pack, heads, review.preparedAt)
        val decision = HeldPathDecision(decisionId, "target:${review.sourceGoal.id}:${review.sourceHead.id}",
            PathDecision.ADOPT, at, com.programmesport.chemin.c7.JournalFingerprint.of(facts.journal),
            AmbitionProtocols.packFingerprint(pack), "Cible modifiée volontairement après relecture du programme complet.",
            review.project.capacities.states.flatMap { it.sources }.distinct().map {
                HeldPathSourceRef(it.kind, it.id, it.revision, it.at) })
        val held = HeldPathCodec.capture(review.project, facts.journal, pack, at, decision)
        return review.sourceGoal.copy(name = review.revisedPhrase, ambitionConfiguration = review.configuration,
            heldPath = held, modified = at)
    }

    /** The UI never substitutes a filtered dashboard for the canonical history used by replay. */
    suspend fun assistantCompositeTargetReview(expected: Goal,
        selection: com.programmesport.programme.CompositeTargetRevision.Selection, target: Double,
        pack: Pack): com.programmesport.programme.CompositeTargetRevision.Review = mutex.withLock {
        db.withTransaction {
            val heads = dao.currentIncludingDeleted().map { it.entry() }
            val source = requireNotNull(heads.singleOrNull { it.kind == "goal" && it.entity == expected.id && !it.deleted })
            require(Codec.json.decodeFromString<Goal>(source.payload) == expected) { "Cette ambition a changé : relis sa cible." }
            val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
            com.programmesport.programme.CompositeTargetRevision.prepareCanonical(pack, heads, expected.id, selection, target, clock.millis(), zone)
        }
    }

    /** One selected composite target, reviewed against all canonical facts and the existing format. */
    suspend fun prepareAssistantCompositeTarget(review: com.programmesport.programme.CompositeTargetRevision.Review,
        pack: Pack, turnId: String? = null): ActionDraft = mutex.withLock {
        db.withTransaction {
            val heads = dao.currentIncludingDeleted().map { it.entry() }
            val now = clock.millis()
            val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
            val checked = com.programmesport.programme.CompositeTargetRevision.replay(review, pack, heads, now, zone)
            val row = requireNotNull(dao.head("goal:${checked.sourceGoal.id}")?.takeUnless { it.deleted })
            val after = compositeTargetGoal(checked, pack, heads, now, UUID.randomUUID().toString())
            val turn = assistantActionTurn(turnId)
            ActionDraft("adjust_composite_target", checked.sourceGoal.id, checked.sourceGoal.name, after.name,
                "Programme complet relu · révision ${row.id}", row.id, actionGuards(),
                goal = checked.sourceGoal, goalAfter = after, turn = turn, pack = pack,
                reviewFactsFr = checked.factsFr, compositeTargetReview = checked)
        }
    }

    /** Domain placement review and canonical row are captured in the same repository transaction. */
    suspend fun prepareAssistantActivityMove(expected: Activity, at: Long, zone: String,
        turnId: String? = null, pack: Pack): ActionDraft = mutex.withLock {
        db.withTransaction {
            val snapshot = SportJournalSnapshot.fromCurrent(pack, dao.currentIncludingDeleted().map { it.entry() }, dao.batteryHistory().map { it.entry() })
            val move = PlannedActivityRelocation.prepare(pack, snapshot, expected.id, at, ZoneId.of(zone), clock.millis())
            require(move.before == expected) { "La séance a changé depuis ta demande : relis-la." }
            val row = requireNotNull(dao.head("activity:${expected.id}")?.takeUnless { it.deleted })
            val turn = assistantActionTurn(turnId)
            ActionDraft("move_planned_activity", expected.id,
                "${expected.at} · ${expected.zone}", "${move.after.at} · ${move.after.zone}",
                move.reasonsFr.joinToString(" · "), row.id, actionGuards(), activity = expected,
                turn = turn, pack = pack, plannedMove = move)
        }
    }

    /** A rest choice is a decision, never a fabricated activity or an implicit cancellation. */
    suspend fun prepareAssistantRestToday(turnId: String? = null): ActionDraft = mutex.withLock {
        db.withTransaction {
            val now = clock.millis()
            val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
            val current = dao.currentIncludingDeleted()
            val decisions = current.filter { !it.deleted && it.kind == "decision" }.map { Codec.json.decodeFromString<Decision>(it.payload) }
            val activities = current.filter { !it.deleted && it.kind == "activity" }.map { Codec.json.decodeFromString<Activity>(it.payload) }
            require(!DayRestDecision.declined(decisions, activities, now, zone)) { "Le repos est déjà choisi pour cette journée." }
            val turn = assistantActionTurn(turnId)
            val decision = DayRestDecision.rest(UUID.randomUUID().toString(), now)
            ActionDraft("choose_rest_today", decision.id, "Propositions habituelles", "Repos choisi pour cette journée",
                "Décision locale en jour civil · ${zone.id}", "", current.associate { "${it.kind}:${it.entity}" to it.id },
                turn = turn, decisionAfter = decision, decisionZone = zone.id)
        }
    }

    /** Read-only binding to canonical revisions, shared by the UI and Copilot. */
    suspend fun prepareAction(value: CapabilityValue, turnId:String?=null, pack:Pack?=null,
        practiceReview: PathPlacement.Review? = null, expectedGoal: Goal? = null,
        expectedProgram: GoalProgram? = null, guardExpectedProgram: Boolean = false): ActionDraft = mutex.withLock {
        db.withTransaction {
            if (guardExpectedProgram) requireDisplayedGoalProgram(requireNotNull(expectedGoal), expectedProgram)
            val week=(value as? CapabilityValue.WeekPlan)?.proposal
            val budget=value as? CapabilityValue.WeeklyBudget
            if(week!=null || budget!=null) {
                val current=dao.current()
                val guards=dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id }
                val turn=assistantActionTurn(turnId)
                require(turn==null || !turn.deleted && !Codec.json.decodeFromString<AssistantTurn>(turn.payload).confirmed) { "Cette proposition a déjà été confirmée." }
                if(week!=null) {
                    // Display-only entries (editorial shown, private workout draft) never make a week stale.
                    val sportRevisions=current.filterNot {it.kind=="editorial_shown" || it.kind=="workout_draft"}.map {it.id}.sorted()
                    require(current.map {it.id}.sorted()==week.journalRevisions || sportRevisions==week.journalRevisions) { "Le journal a changé : relisez la semaine." }
                    require(practiceReview == null || practiceReview.adoption == week) { "La revue ne correspond pas à la séance choisie." }
                    validateWeek(week,requireNotNull(pack),practiceReview)
                    return@withTransaction ActionDraft("accept_week","week-${week.from}","Aucune de ces séances n’est adoptée.",
                        "${week.activities.size} séance(s) prévue(s)","SportPlanner · créneaux et prescriptions calculés ; journal relu", "",guards,
                        turn=turn,week=week,pack=pack,practiceReview=practiceReview)
                }
                val change=requireNotNull(budget)
                val currentSettings=currentSettings()
                require(currentSettings==change.before) { "Les réglages ont changé." }
                val changed=WeeklyBudgets.replace(currentSettings,change.minutes)
                require(changed.receipt.accepted && changed.receipt.before!=changed.receipt.after) { changed.receipt.reason ?: "Aucune modification de disponibilité." }
                return@withTransaction ActionDraft("modify_weekly_budget","preferences","Disponibilités actuelles","Disponibilités choisies",
                    "WeeklyBudgets · réglages courants",dao.head("settings:preferences")?.id.orEmpty(),guards,
                    turn=turn,settingsBefore=currentSettings,weeklyMinutesAfter=change.minutes?.toMap())
            }
            val change = value as? CapabilityValue.GoalChange
            val goal = change?.before ?: (value as? CapabilityValue.Draft)?.proposal?.intents?.singleOrNull()
                ?.let { it as? AssistantIntent.GoalIdUpdate }?.takeIf { it.status==GoalStatus.PAUSED }?.expected
            var goalAfter = change?.after ?: goal?.copy(status=GoalStatus.PAUSED)
            var goalReviewFacts = emptyList<String>()
            require(expectedGoal == null || goal == expectedGoal) { "Cet objectif a changé depuis le formulaire. Relis sa version actuelle." }
            if(change!=null) require(when(change.operation) {
                "complete_goal" -> change.after == change.before.copy(status=GoalStatus.COMPLETE)
                "extend_goal_deadline" -> change.after.deadline!=null && change.after.deadline!! > clock.millis() &&
                    (change.after == change.before.copy(deadline=change.after.deadline) ||
                        change.after == com.programmesport.programme.CanonicalProgramContext.ownDeadline(change.before,change.after.deadline))
                else -> false
            }) { "Modification non déclarée." }
            if(change?.operation=="extend_goal_deadline") {
                val extended = extendedGoalDeadline(change.before, requireNotNull(change.after.deadline))
                goalAfter = extended.first
                goalReviewFacts = extended.second
            }
            val activity = (value as? CapabilityValue.PlannedCancellation)?.activity
            require(activity==null || !AssistantModelPrivacy.containsHealth(activity) || currentSettings().assistantHealthAccess) { "L’accès Santé a été révoqué." }
            require((goal!=null) xor (activity!=null)) { "Cette capacité ne prépare pas une action P4." }
            val kind=if(goal!=null) "goal" else "activity"
            val id=goal?.id ?: requireNotNull(activity).id
            val row=requireNotNull(dao.head("$kind:$id")) { "Objet introuvable." }
            require(!row.deleted)
            if(goal!=null) {
                require(Codec.json.decodeFromString<Goal>(row.payload)==goal && goal.status in setOf(GoalStatus.ACTIVE,GoalStatus.MAINTAIN)) { "L’objectif a changé." }
            } else {
                require(Codec.json.decodeFromString<Activity>(row.payload)==activity && activity?.state==ActivityState.PLANNED) { "L’activité a changé." }
            }
            val turn=assistantActionTurn(turnId)
            require(turn==null || !turn.deleted && !Codec.json.decodeFromString<AssistantTurn>(turn.payload).confirmed) { "Cette proposition a déjà été confirmée." }
            ActionDraft(change?.operation ?: if(goal!=null) "pause_goal" else "cancel_planned_activity",id,
                goal?.let { "${it.name} : ${if(it.status==GoalStatus.MAINTAIN) "maintien" else "actif"}" + if(change?.operation=="extend_goal_deadline") " · échéance ${it.deadline?.let(java.time.Instant::ofEpochMilli) ?: "absente"}" else "" } ?: "${activity!!.sport} · ${java.time.Instant.ofEpochMilli(activity.at).atZone(ZoneId.of(activity.zone)).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))} (${activity.zone}) : prévue",
                if(goal!=null) when(change?.operation) { "complete_goal" -> "État : terminé ; autres champs conservés."; "extend_goal_deadline" -> "Échéance : ${java.time.Instant.ofEpochMilli(goalAfter!!.deadline!!)} ; autres champs conservés."; else -> "État : en pause ; autres champs conservés." } else "État : annulée ; date, unités, sources et contenu conservés.",
                "Journal $kind · révision ${row.id}",row.id,actionGuards(),goal,activity,turn,goalAfter,
                reviewFactsFr=goalReviewFacts)
        }
    }

    /** Existing programme writers, prepared for one explicit field and an ordinary P4 permit. */
    suspend fun prepareAssistantProgramChange(expected: GoalProgram, after: GoalProgram, turnId: String? = null): ActionDraft {
        val before = Codec.json.decodeFromString<GoalProgram>(Codec.json.encodeToString(expected))
        val proposed = Codec.json.decodeFromString<GoalProgram>(Codec.json.encodeToString(after))
        return mutex.withLock { db.withTransaction {
            val row = requireNotNull(dao.head("goal_program:${before.id}")?.takeUnless { it.deleted }) { "Ce programme n’est plus disponible." }
            require(Codec.json.decodeFromString<GoalProgram>(row.payload) == before) { "Ce programme a changé. Relis sa fiche avant de préparer la modification." }
            val allGoals = dao.currentKinds(listOf("goal")).map { Codec.json.decodeFromString<Goal>(it.payload) }
            val children = allGoals.filter { it.programId == before.id }
            val settings = currentSettings()
            val zone = ZoneId.of(settings.timeZoneId ?: ZoneId.systemDefault().id)
            val reviewed = AssistantProgramChanges.review(before, proposed, allGoals, settings.assistantHealthAccess, clock.millis(), zone)
            val turn = assistantActionTurn(turnId)
            ActionDraft(reviewed.capability, before.id, "Programme relu : ${before.title}", "Un champ du programme à confirmer",
                "Journal goal_program · révision ${row.id}", row.id, actionGuards(), turn = turn,
                reviewFactsFr = reviewed.factsFr, program = before, programAfter = proposed, programGoals = children,
                programZone = zone.id, programSource = assistantCommitGate.undoSource.capture(), programRequestToken = UUID.randomUUID().toString())
        } }
    }

    /** Caller holds the shared source boundary, repository mutex and journal transaction. */
    private suspend fun confirmAssistantProgramChange(draft: ActionDraft): ActionReceipt {
        val source = requireNotNull(draft.programSource)
        require(assistantCommitGate.undoSource.accepts(source)) { "Les données ont été remplacées. Relis le programme." }
        require(actionGuards() == draft.guards) { "Le programme, ses objectifs ou les accords ont changé. Relis l’aperçu." }
        val before = requireNotNull(draft.program)
        val row = requireNotNull(dao.head("goal_program:${draft.entity}")?.takeUnless { it.deleted })
        require(row.id == draft.head && Codec.json.decodeFromString<GoalProgram>(row.payload) == before) { "Ce programme a changé depuis l’aperçu." }
        val allGoals = dao.currentKinds(listOf("goal")).map { Codec.json.decodeFromString<Goal>(it.payload) }
            val children = allGoals.filter { it.programId == before.id }
        require(children.associateBy { it.id } == draft.programGoals.associateBy { it.id }) { "Les objectifs rattachés ont changé. Relis l’aperçu." }
        val settings = currentSettings()
        val zone = ZoneId.of(settings.timeZoneId ?: ZoneId.systemDefault().id)
        require(zone.id == draft.programZone) { "Le fuseau a changé. Relis l’échéance avant de confirmer." }
        val reviewed = AssistantProgramChanges.review(before, requireNotNull(draft.programAfter), allGoals, settings.assistantHealthAccess, clock.millis(), zone)
        require(draft.capability == reviewed.capability && draft.programRequestToken != null)
        draft.turn?.let { previous ->
            require(dao.head("assistant_turn:${previous.entity}") == previous && !previous.deleted &&
                !Codec.json.decodeFromString<AssistantTurn>(previous.payload).confirmed) { "La proposition de l’Assistant a changé." }
        }
        val now = clock.millis()
        val written = append("goal_program", before.id, Codec.json.encodeToString(reviewed.after.copy(modified = now)), now,
            source = row.source, sourceId = row.sourceId)
        val message = when(draft.capability) { "pause_program" -> "Programme mis en pause"; "resume_program" -> "Programme réactivé"; else -> "Programme mis à jour" }
        draft.turn?.let { previous ->
            val turn = Codec.json.decodeFromString<AssistantTurn>(previous.payload)
            val result = AssistantAction(AssistantActions.OPEN_PROGRAM, "Voir le programme", before.id)
            val updated = turn.copy(confirmed = true, receipt = "$message · révision ${written.id}",
                actions = (listOf(result) + turn.actions.filterNot { it.kind == AssistantActions.REVIEW }).distinct())
            append("assistant_turn", turn.id, Codec.json.encodeToString(updated), turn.at, source = previous.source, sourceId = previous.sourceId)
        }
        val receipt = ActionReceipt(draft.capability, before.id, written.id, message, undoReceipt(listOfNotNull(row,draft.turn)))
        assistantCommitGate.undoSource.consume(source)
        return receipt
    }

    /** Permit is issued only by the application validation gesture. All checks and write are atomic. */
    suspend fun confirmAction(draft:ActionDraft, gateway:AssistantGateway, permit:AssistantGateway.Permit?):ActionReceipt {
        if(draft.program!=null) return mutex.withLock { assistantCommitGate.mutex.withLock {
            require(gateway.consume(draft.request,permit)) { "Confirmation absente, expirée ou déjà utilisée." }
            db.withTransaction { confirmAssistantProgramChange(draft) }
        } }
        return mutex.withLock {
        require(gateway.consume(draft.request,permit)) { "Confirmation absente, expirée ou déjà utilisée." }
        db.withTransaction {
            if(draft.decisionAfter != null) return@withTransaction confirmAssistantRestAction(draft)
            if(draft.week!=null || draft.settingsBefore!=null) return@withTransaction confirmWeekAction(draft)
            require(actionGuards()==draft.guards) { "Le contexte, les consentements ou la session ont changé. Relisez un nouvel aperçu." }
            val kind=if(draft.goal!=null) "goal" else "activity"
            val row=requireNotNull(dao.head("$kind:${draft.entity}"))
            require(!row.deleted && row.id==draft.head) { "L’objet a changé depuis l’aperçu." }
            draft.turn?.let { require(dao.head("assistant_turn:${it.entity}")?.id==it.id) { "La conversation a changé." } }
            val now=clock.millis()
            val written=if(draft.goal!=null) {
                val goal=Codec.json.decodeFromString<Goal>(row.payload)
                require(goal==draft.goal && goal.status in setOf(GoalStatus.ACTIVE,GoalStatus.MAINTAIN))
                if(draft.capability=="extend_goal_deadline") require(requireNotNull(draft.goalAfter?.deadline)>now) { "La nouvelle échéance est déjà passée." }
                if(draft.capability=="extend_goal_deadline") {
                    val expected = extendedGoalDeadline(goal, requireNotNull(draft.goalAfter?.deadline)).first
                    require(draft.goalAfter == expected) { "L’échéance ou son héritage ne correspond plus à l’aperçu." }
                }
                if(draft.capability == "adjust_composite_target") {
                    val review = requireNotNull(draft.compositeTargetReview)
                    val pack = requireNotNull(draft.pack)
                    val heads = dao.currentIncludingDeleted().map { it.entry() }
                    val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
                    val checked = com.programmesport.programme.CompositeTargetRevision.replay(review, pack, heads, now, zone)
                    val after = requireNotNull(draft.goalAfter)
                    val decision = requireNotNull(after.heldPath).lastDecision
                    require(after == compositeTargetGoal(checked, pack, heads, decision.at, decision.id)) {
                        "La cible ou le programme ne correspond plus à l’aperçu."
                    }
                    append(kind, goal.id, Codec.json.encodeToString(after.copy(modified = now)), row.at,
                        source = row.source, sourceId = row.sourceId)
                } else if(draft.capability == "adjust_goal_target") {
                    val after = requireNotNull(draft.goalAfter)
                    val target = requireNotNull(after.target)
                    require(after == goal.copy(target = target)) { "Seule la cible choisie peut être modifiée." }
                    validateAssistantGoalTarget(goal, target, draft.pack)
                    append(kind, goal.id, Codec.json.encodeToString(after.copy(modified = now)), row.at, source = row.source, sourceId = row.sourceId)
                } else if (draft.capability == "set_ambition_deadline") {
                    val after = requireNotNull(draft.goalAfter)
                    val chosenDeadline = after.deadline
                    require(Coach.active(goal) && AmbitionAdoption.isAmbition(goal) && goal.metric == "free" && goal.quality == null &&
                        after == com.programmesport.programme.CanonicalProgramContext.ownDeadline(goal, chosenDeadline) && after != goal) {
                        "Ton ambition a changé : relis-la."
                    }
                    require(chosenDeadline == null || chosenDeadline > now) { "Cette échéance est déjà passée : choisis-en une autre." }
                    append(kind, goal.id, Codec.json.encodeToString(after.copy(modified = now)), row.at, source = row.source, sourceId = row.sourceId)
                } else append(kind,goal.id,Codec.json.encodeToString(requireNotNull(draft.goalAfter).copy(modified=now)),goal.created)
            } else {
                val activity=Codec.json.decodeFromString<Activity>(row.payload)
                require(activity==draft.activity && activity.state==ActivityState.PLANNED)
                require(dao.currentKinds(listOf("session")).none { Codec.json.decodeFromString<Session>(it.payload).finished==null }) { "Une séance est active. Terminez-la avant de modifier la planification." }
                require(dao.currentKinds(listOf("benchmark")).none { Codec.json.decodeFromString<BenchmarkRun>(it.payload).finished==null }) { "Un test est actif. Terminez-le avant de modifier la planification." }
                if(draft.capability == "move_planned_activity") {
                    val move = requireNotNull(draft.plannedMove)
                    require(move.before == activity && move.after == activity.copy(at = move.after.at, zone = move.after.zone))
                    val pack = requireNotNull(draft.pack)
                    val snapshot = SportJournalSnapshot.fromCurrent(pack, dao.currentIncludingDeleted().map { it.entry() }, dao.batteryHistory().map { it.entry() })
                    PlannedActivityRelocation.validate(pack, snapshot, move, now)
                    append(kind, activity.id, Codec.json.encodeToString(move.after), move.after.at, source = row.source, sourceId = row.sourceId)
                } else append(kind,activity.id,Codec.json.encodeToString(activity.copy(state=ActivityState.CANCELLED)),activity.at,source=row.source,sourceId=row.sourceId)
            }
            val message=when(draft.capability) { "complete_goal" -> "Objectif terminé"; "extend_goal_deadline" -> "Échéance prolongée";
                "adjust_goal_target" -> "Cible de l’objectif modifiée";
                "adjust_composite_target" -> "Cible du programme modifiée, autres cibles conservées";
                "move_planned_activity" -> "Séance prévue déplacée, prescription conservée";
                "set_ambition_deadline" -> if (draft.goalAfter?.deadline == null) "Échéance retirée" else "Échéance enregistrée";
                "pause_goal" -> "Objectif mis en pause"; else -> "Activité planifiée annulée" }
            draft.turn?.let { previous ->
                val turn=Codec.json.decodeFromString<AssistantTurn>(previous.payload)
                val action=AssistantAction(if(draft.goal!=null) AssistantActions.OPEN_GOAL else AssistantActions.OPEN_ACTIVITY,"Voir le résultat",draft.entity)
                val updated=turn.copy(confirmed=true,receipt="$message · révision ${written.id}",
                    actions=(listOf(action)+turn.actions.filterNot {it.kind==AssistantActions.REVIEW}).distinct())
                append("assistant_turn",turn.id,Codec.json.encodeToString(updated),turn.at,source=previous.source,sourceId=previous.sourceId)
            }
            ActionReceipt(draft.capability,draft.entity,written.id,message,undoReceipt(listOfNotNull(row,draft.turn)))
        }
    }

    }

    /** Runs under the same mutex/transaction and single-use permit as other reviewed actions. */
    private suspend fun confirmAssistantRestAction(draft: ActionDraft): ActionReceipt {
        require(draft.capability == "choose_rest_today")
        val current = dao.currentIncludingDeleted()
        require(current.associate { "${it.kind}:${it.entity}" to it.id } == draft.guards) {
            "La journée ou les consentements ont changé : relis le repos proposé."
        }
        val prepared = requireNotNull(draft.decisionAfter)
        require(prepared == DayRestDecision.rest(prepared.id, prepared.at) && dao.head("decision:${prepared.id}") == null)
        val now = clock.millis()
        val zone = ZoneId.of(currentSettings().timeZoneId ?: ZoneId.systemDefault().id)
        require(zone.id == draft.decisionZone && java.time.Instant.ofEpochMilli(prepared.at).atZone(zone).toLocalDate() ==
            java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()) {
            "La journée a changé : choisis à nouveau si tu souhaites te reposer aujourd’hui."
        }
        val written = mutableListOf(append("decision", prepared.id,
            Codec.json.encodeToString(prepared.copy(at = now)), now))
        val message = "Repos choisi pour aujourd’hui. Aucune activité ni objectif modifié."
        draft.turn?.let { previous ->
            require(dao.head("assistant_turn:${previous.entity}")?.id == previous.id && !previous.deleted)
            val turn = Codec.json.decodeFromString<AssistantTurn>(previous.payload)
            require(!turn.confirmed)
            val after = turn.copy(confirmed = true, receipt = "$message · révision ${written.first().id}",
                actions = (listOf(AssistantActions.ask("Relire la journée", "Où j’en suis aujourd’hui ?")) +
                    turn.actions.filterNot { it.kind == AssistantActions.REVIEW }).distinct())
            written += append("assistant_turn", turn.id, Codec.json.encodeToString(after), turn.at,
                source = previous.source, sourceId = previous.sourceId)
        }
        val created = listOf(requireNotNull(dao.head("decision:${prepared.id}")))
        val undo = issuedUndo(listOfNotNull(draft.turn), written.associate { "${it.kind}:${it.entity}" to it.id },
            now + 8_000, created)
        return ActionReceipt(draft.capability, prepared.id, written.first().id, message, undo)
    }

    private suspend fun validateWeek(week:WeekAdoption,pack:Pack,practiceReview:PathPlacement.Review?=null) {
        val now=clock.millis()
        require(week.activities.isNotEmpty() && week.activities.size<=14 && week.activities.map {it.id}.distinct().size==week.activities.size)
        if (D37PracticeProjection.requiresPlacementReplay(week.activities)) {
            val review = requireNotNull(practiceReview) { "Relis la pratique et son créneau avant de confirmer." }
            require(review.adoption == week) { "La revue ne correspond plus à la séance choisie." }
            val facts = withPracticeProtection(AmbitionAdoption.facts(pack,
                dao.currentIncludingDeleted().map { it.entry() }, clock.millis()))
            val blockers = D37PracticeProjection.replayPlacement(review, facts,
                dao.current().map { it.id }.sorted(), AmbitionProtocols::selections)
            require(blockers.isEmpty()) { blockers.joinToString(" ") }
        }
        if (D41UltraMethods.requiresPlacementReplay(week.activities) || practiceReview?.candidate?.methodId == UltraRunning.METHOD) {
            val review = requireNotNull(practiceReview) { "Relis la sortie ultra et son créneau avant de confirmer." }
            require(review.adoption == week) { "La revue ne correspond plus à la sortie ultra choisie." }
            val currentFacts = AmbitionAdoption.facts(pack, dao.currentIncludingDeleted().map { it.entry() }, clock.millis())
            val facts = if (D37PracticeProjection.requiresPlacementReplay(week.activities))
                withPracticeProtection(currentFacts) else currentFacts
            val blockers = D41UltraMethods.replayPlacement(review, facts,
                dao.current().map { it.id }.sorted(), AmbitionProtocols::selections)
            require(blockers.isEmpty()) { blockers.joinToString(" ") }
        }
        if (D38LoadedMethods.requiresPlacementReplay(week.activities) || practiceReview?.candidate?.carriedKg != null ||
            practiceReview != null && week.activities.any { it.carriedKg != null }) {
            val review = requireNotNull(practiceReview) { "Relis le sac et le créneau de la sortie avant de confirmer." }
            require(review.adoption == week) { "La revue ne correspond plus à la sortie avec sac choisie." }
            val currentFacts = AmbitionAdoption.facts(pack, dao.currentIncludingDeleted().map { it.entry() }, clock.millis())
            val facts = if (D37PracticeProjection.requiresPlacementReplay(week.activities))
                withPracticeProtection(currentFacts) else currentFacts
            val blockers = D38LoadedMethods.replayPlacement(review, facts,
                dao.current().map { it.id }.sorted(), AmbitionProtocols::selections)
            require(blockers.isEmpty()) { blockers.joinToString(" ") }
        }
        require(dao.currentKinds(listOf("session")).none {Codec.json.decodeFromString<Session>(it.payload).finished==null}) { "Une séance est active." }
        require(dao.currentKinds(listOf("benchmark")).none {Codec.json.decodeFromString<BenchmarkRun>(it.payload).finished==null}) { "Un test est actif." }
        val pains=dao.currentKinds(listOf("pain")).map {Codec.json.decodeFromString<Pain>(it.payload)}
        val planned=dao.currentKinds(listOf("activity")).map {Codec.json.decodeFromString<Activity>(it.payload)}.filter(ActivityFacts::isIntent)
        week.activities.forEach { activity ->
            require(activity.state==ActivityState.PLANNED && activity.at>=now && activity.at in week.from until week.until && activity.targets.isNotEmpty())
            require(dao.head("activity:${activity.id}")?.deleted!=false) { "Cette séance est déjà prévue." }
            require(planned.none { it.at==activity.at }) { "Ce créneau comporte déjà une activité prévue." }
            val plan=Plan(activity.id,"Semaine proposée",activity.sport,activity.targets)
            activity.targets.forEach { step ->
                require(step.load.valid()) { "Charge non confirmée." }
                SessionActionSafety.check(Session(activity.id,plan,activity.at,step.id),
                    Action("week-safety",activity.id,ActionKind.VALIDATE,activity.at,0,"review"),pains,pack)
            }
        }
    }

    /** Runs inside the same P4 transaction, after the single-use permit was consumed. */
    private suspend fun confirmWeekAction(draft:ActionDraft):ActionReceipt {
        require(dao.currentIncludingDeleted().associate { "${it.kind}:${it.entity}" to it.id }==draft.guards) { "Le journal ou les consentements ont changé : relisez la proposition." }
        val before=mutableListOf<EventRow>()
        val created=mutableListOf<EventRow>()
        val written=mutableListOf<Entry>()
        val week=draft.week
        if(week!=null) {
            validateWeek(week,requireNotNull(draft.pack),draft.practiceReview)
            week.activities.forEach { activity ->
                val old=dao.head("activity:${activity.id}")
                if(old!=null) before+=old
                val row=append("activity",activity.id,Codec.json.encodeToString(activity),activity.at,source="manual",sourceId="week:${week.from}:${activity.id}")
                written+=row
                if(old==null) created+=requireNotNull(dao.head("${row.kind}:${row.entity}"))
                check(Codec.json.decodeFromString<Activity>(requireNotNull(dao.head("activity:${activity.id}")).payload)==activity)
            }
        } else {
            val settings=currentSettings()
            require(settings==draft.settingsBefore) { "Les réglages ont changé." }
            val changed=WeeklyBudgets.replace(settings,draft.weeklyMinutesAfter)
            require(changed.receipt.accepted && changed.receipt.before!=changed.receipt.after) { changed.receipt.reason ?: "Aucune modification." }
            val old=dao.head("settings:preferences")
            if(old!=null) before+=old
            val row=append("settings","preferences",Codec.json.encodeToString(changed.settings),clock.millis())
            written+=row
            if(old==null) created+=requireNotNull(dao.head("${row.kind}:${row.entity}"))
            check(WeeklyBudgets.declared(currentSettings().weeklyMinutes)==changed.receipt.after)
        }
        val message=if(week!=null) "Semaine adoptée : ${week.activities.size} séance(s) prévue(s), aucune activité réalisée ajoutée." else "Temps disponibles modifiés"
        draft.turn?.let { previous ->
            require(dao.head("assistant_turn:${previous.entity}")?.id==previous.id)
            before+=previous
            val turn=Codec.json.decodeFromString<AssistantTurn>(previous.payload)
            written+=append("assistant_turn",turn.id,Codec.json.encodeToString(turn.copy(confirmed=true,receipt=message,
                actions=((week?.activities.orEmpty().take(3).map { activity ->
                    AssistantAction(AssistantActions.OPEN_ACTIVITY,"Voir la séance prévue du ${java.time.Instant.ofEpochMilli(activity.at).atZone(ZoneId.of(activity.zone)).toLocalDate()}",activity.id)
                } + AssistantActions.ask("Relire la semaine","Fais la revue de ma semaine")) + turn.actions.filterNot {it.kind==AssistantActions.REVIEW}).distinct())),turn.at,source=previous.source,sourceId=previous.sourceId)
        }
        val undo=issuedUndo(before,written.associate { "${it.kind}:${it.entity}" to it.id },clock.millis()+8_000,created)
        return ActionReceipt(draft.capability,draft.entity,written.first().id,message,undo)
    }

    private suspend fun undoReceipt(before: List<EventRow>): JournalUndo {
        val changed=before.filter { dao.head("${it.kind}:${it.entity}")?.id != it.id }
        return issuedUndo(changed,changed.associate { row -> "${row.kind}:${row.entity}" to requireNotNull(dao.head("${row.kind}:${row.entity}")).id },clock.millis()+8_000)
    }

    private fun issuedUndo(before:List<EventRow>,expected:Map<String,String>,expiresAt:Long,
        created:List<EventRow> = emptyList()):JournalUndo = JournalUndo(before,expected,expiresAt,created,
            source=assistantCommitGate.undoSource.capture())

    /** RAM provenance only. Targeted privacy erasure also retires an explicit CSV intent. */
    val journalExportRevision get()=assistantCommitGate.exportSource.revision
    fun captureJournalSource():Any=assistantCommitGate.exportSource.capture()
    fun journalSourceCurrent(source:Any):Boolean=source is JournalExportSource.Lease && assistantCommitGate.exportSource.current(source)

    /** Same clock and deadline as the canonical undo transaction. No independent UI timer. */
    fun undoSecondsLeft(receipt:JournalUndo):Int = if(!assistantCommitGate.undoSource.accepts(receipt.source))0
        else ((receipt.expiresAt-clock.millis()).coerceAtLeast(0L).let { (it+999)/1000 }).toInt()

    suspend fun undoJournalChange(receipt: JournalUndo) = mutex.withLock {
        assistantCommitGate.mutex.withLock {
            require(assistantCommitGate.undoSource.accepts(receipt.source)) {
                "Le journal a changé. Ce reçu d’annulation n’est plus valable."
            }
            db.withTransaction {
                require(clock.millis() <= receipt.expiresAt && (receipt.before.isNotEmpty() || receipt.created.isNotEmpty())) { "Le délai d’annulation est terminé." }
                require(receipt.expected.all { (key,id) -> dao.head(key)?.id==id }) { "Un élément a changé depuis cette action. Aucune donnée n’a été remplacée." }
                receipt.before.forEach { row -> append(row.kind,row.entity,row.payload,row.at,deleted=row.deleted,source=row.source,sourceId=row.sourceId) }
                receipt.created.forEach { row -> append(row.kind,row.entity,row.payload,row.at,deleted=true,source=row.source,sourceId=row.sourceId) }
            }
            assistantCommitGate.undoSource.consume(receipt.source)
        }
    }

    /** A form edits exactly its displayed source; a concurrent change never becomes its new base. */
    suspend fun saveGoal(expected: Goal?, value: Goal): JournalUndo =
        saveGoalCompared(expected, value, null, false)

    suspend fun saveGoal(expected: Goal?, value: Goal, expectedProgram: GoalProgram?): JournalUndo =
        saveGoalCompared(expected, value, expectedProgram, true)

    private suspend fun saveGoalCompared(expected: Goal?, value: Goal,
        expectedProgram: GoalProgram?, checkProgram: Boolean): JournalUndo = mutex.withLock {
        require(expected == null || (expected.id == value.id && expected.created == value.created)) {
            "L’identité de cet objectif ne peut pas être modifiée."
        }
        db.withTransaction {
            if (checkProgram) {
                require(expected == null || value.programId == expected.programId) {
                    "Le rattachement se modifie depuis le programme."
                }
                val parentId = expected?.programId ?: value.programId
                require(expectedProgram == null || expectedProgram.id == parentId)
                val parent = parentId?.let { id -> dao.head("goal_program:$id")?.takeUnless { it.deleted } }
                    ?.let { Codec.json.decodeFromString<GoalProgram>(it.payload) }
                require(parent == expectedProgram) {
                    "Le programme et ses valeurs héritées ont changé. Relis-les avant d’enregistrer."
                }
            }
            val previous = dao.head("goal:${value.id}")
            require(if (expected == null) previous == null else previous != null && !previous.deleted &&
                Codec.json.decodeFromString<Goal>(previous.payload) == expected) {
                "Cet objectif a changé depuis l’ouverture du formulaire. Relis sa version actuelle avant d’enregistrer."
            }
            val written = append("goal", value.id, Codec.json.encodeToString(value), value.modified,
                source = previous?.source ?: "manual", sourceId = previous?.sourceId)
            issuedUndo(listOfNotNull(previous), mapOf("goal:${value.id}" to written.id), clock.millis() + 8_000,
                if (previous == null) listOf(EventRow.from(written)) else emptyList())
        }
    }

    /** A reviewed draft batch is all-or-nothing and can never replace an existing goal. */
    suspend fun createGoals(goals: List<Goal>) = mutex.withLock {
        require(goals.size in 1..10 && goals.map {it.id}.distinct().size==goals.size)
        db.withTransaction {
            require(goals.all { dao.head("goal:${it.id}")==null }) {"Cette proposition a déjà été enregistrée. Relisez les objectifs existants."}
            goals.forEach { append("goal",it.id,Codec.json.encodeToString(it),it.created) }
        }
    }

    /** Status commands change the current program head without restoring a stale screen copy. */
    suspend fun setGoalProgramStatus(id: String, status: GoalProgramStatus) = mutex.withLock {
        db.withTransaction {
            val head = dao.head("goal_program:$id")?.takeUnless { it.deleted }
                ?: error("Ce programme n’est plus disponible.")
            val current = Codec.json.decodeFromString<GoalProgram>(head.payload)
            check(current.id == id)
            val now = clock.millis()
            append("goal_program", id, Codec.json.encodeToString(current.copy(status = status, modified = now)), now)
            undoReceipt(listOf(head))
        }
    }

    /** An existing program and its complete displayed membership are one compare-and-save. */
    suspend fun editGoalProgram(expectedProgram: GoalProgram, value: GoalProgram,
        expectedGoals: List<Goal>, changedGoals: List<Goal>): JournalUndo = mutex.withLock {
        require(GoalPrograms.valid(value) && value.id == expectedProgram.id && value.created == expectedProgram.created)
        require(expectedGoals.map { it.id }.distinct().size == expectedGoals.size &&
            changedGoals.map { it.id }.distinct().size == changedGoals.size)
        val originals = expectedGoals.associateBy { it.id }
        require(expectedGoals.all { it.programId == null || it.programId == value.id })
        require(changedGoals.all { changed -> originals[changed.id]?.let { before ->
            before.created == changed.created && (changed.programId == null || changed.programId == value.id)
        } == true })
        db.withTransaction {
            val previous = requireNotNull(dao.head("goal_program:${value.id}")?.takeUnless { it.deleted }) {
                "Ce programme n’est plus disponible. Ton brouillon n’a pas été enregistré."
            }
            require(Codec.json.decodeFromString<GoalProgram>(previous.payload) == expectedProgram) {
                "Ce programme a changé depuis l’ouverture du brouillon. Relis sa version actuelle."
            }
            val children = dao.currentKinds(listOf("goal")).map { Codec.json.decodeFromString<Goal>(it.payload) }
                .filter { it.programId == value.id }
            require(children.associateBy { it.id } == expectedGoals.filter { it.programId == value.id }.associateBy { it.id }) {
                "Les objectifs de ce programme ont changé. Relis leur version actuelle."
            }
            val rows = expectedGoals.associate { expected ->
                val row = requireNotNull(dao.head("goal:${expected.id}")?.takeUnless { it.deleted }) {
                    "Un objectif n’est plus disponible. Aucune partie du brouillon n’a été enregistrée."
                }
                require(Codec.json.decodeFromString<Goal>(row.payload) == expected) {
                    "Un objectif a changé depuis le brouillon. Aucune partie n’a été enregistrée."
                }
                expected.id to row
            }
            val actualChanges = changedGoals.filter { it != originals[it.id] }
            require(value != expectedProgram || actualChanges.isNotEmpty()) { "Aucune modification à enregistrer." }
            if (value != expectedProgram) append("goal_program", value.id, Codec.json.encodeToString(value), value.modified,
                source = previous.source, sourceId = previous.sourceId)
            actualChanges.forEach { changed ->
                val row = requireNotNull(rows[changed.id])
                append("goal", changed.id, Codec.json.encodeToString(changed), changed.modified,
                    source = row.source, sourceId = row.sourceId)
            }
            undoReceipt(listOf(previous) + rows.values)
        }
    }

    /** Status changes also belong to the program actually displayed, without rewriting children. */
    suspend fun setGoalProgramStatus(expectedProgram: GoalProgram, status: GoalProgramStatus,
        verifySource: () -> Unit = {}): JournalUndo = mutex.withLock {
        db.withTransaction {
            verifySource()
            val previous = requireNotNull(dao.head("goal_program:${expectedProgram.id}")?.takeUnless { it.deleted }) {
                "Ce programme n’est plus disponible."
            }
            require(Codec.json.decodeFromString<GoalProgram>(previous.payload) == expectedProgram) {
                "Ce programme a changé. Relis sa version actuelle."
            }
            require(expectedProgram.status != status) { "Ce statut est déjà enregistré." }
            val now = clock.millis()
            append("goal_program", expectedProgram.id, Codec.json.encodeToString(expectedProgram.copy(status = status, modified = now)),
                now, source = previous.source, sourceId = previous.sourceId)
            val receipt = undoReceipt(listOf(previous))
            verifySource()
            receipt
        }
    }

    /** Program and child edits are one journal transaction; partial bulk edits are impossible. */
    suspend fun saveGoalProgram(program: GoalProgram, goals: List<Goal>, expectedGoals: Map<String, Goal?>? = null) = mutex.withLock {
        require(GoalPrograms.valid(program))
        require(goals.map { it.id }.distinct().size == goals.size)
        require(goals.all { it.programId == null || it.programId == program.id })
        db.withTransaction {
            require(dao.head("goal_program:${program.id}")?.deleted != true) { "Ce programme a été supprimé. Fermez ce brouillon." }
            require(goals.none { dao.head("goal:${it.id}")?.deleted == true }) { "Un objectif a été supprimé. Relisez le programme." }
            if (expectedGoals != null) {
                require(dao.head("goal_program:${program.id}") == null) { "Ce programme a déjà été créé." }
                require(expectedGoals.keys == goals.map { it.id }.toSet())
                expectedGoals.forEach { (id, expected) ->
                    val current = dao.head("goal:$id")
                    require(if(expected == null) current == null else current != null && !current.deleted &&
                        Codec.json.decodeFromString<Goal>(current.payload) == expected) {
                        "Un objectif a changé depuis le brouillon : retirez-le puis rattachez sa version actuelle."
                    }
                }
            }
            val previousProgram = dao.head("goal_program:${program.id}")
            append("goal_program", program.id, Codec.json.encodeToString(program), program.modified,
                source = previousProgram?.source ?: "manual", sourceId = previousProgram?.sourceId)
            goals.forEach { goal ->
                val previousGoal = dao.head("goal:${goal.id}")
                append("goal", goal.id, Codec.json.encodeToString(goal), goal.modified,
                    source = previousGoal?.source ?: "manual", sourceId = previousGoal?.sourceId)
            }
        }
    }

    /** One confirmed conversational proposal writes canonical models, never a chatbot database. */
    suspend fun confirmAssistant(proposal: AssistantProposal, pack: Pack, zone: ZoneId = ZoneId.systemDefault(), turnId: String? = null): Int = mutex.withLock {
        require(proposal.intents.isNotEmpty())
        val now=clock.millis()
        var written=0
        val savedLinks=mutableListOf<AssistantAction>()
        db.withTransaction {
            val turn=turnId?.let { id ->
                val row=requireNotNull(dao.head("assistant_turn:$id")) {"Conversation introuvable."}
                require(!row.deleted)
                Codec.json.decodeFromString<AssistantTurn>(row.payload).also {
                    require(!it.confirmed && it.userText==proposal.original) {"Cette proposition a déjà été confirmée ou a changé."}
                }
            }
            val current=dao.currentKinds(listOf("goal","goal_program"))
            val programs=current.filter {it.kind=="goal_program"}.map {Codec.json.decodeFromString<GoalProgram>(it.payload)}
            val goals=current.asSequence().filter {it.kind=="goal"}.map {Codec.json.decodeFromString<Goal>(it.payload)}.toList()
            val boundActivityIds = proposal.intents.filterIsInstance<AssistantIntent.CompletedActivity>().mapNotNull { it.canonicalId }.toSet()
            proposal.intents.filterIsInstance<AssistantIntent.CompletedActivity>().mapNotNull {it.canonicalId}.forEach { id ->
                require(dao.head("activity:$id")?.deleted == false) {"L’activité a changé depuis l’aperçu : relancez l’analyse."}
            }
            AssistantIntake.materialize(proposal,now,zone,pack,goals,programs).forEach { value ->
                when(value) {
                    is Observation -> {
                        append("observation",value.id,Codec.json.encodeToString(value),value.at,source="assistant",sourceId=value.id)
                        savedLinks+=AssistantAction(AssistantActions.OPEN_OBSERVATION,"Voir la mesure",value.id)
                    }
                    is Pain -> {
                        append("pain",value.id,Codec.json.encodeToString(value),value.at,source="assistant",sourceId=value.id)
                        savedLinks+=AssistantAction(AssistantActions.OPEN_PAIN,"Voir la déclaration",value.id)
                        if(value.status != "resolved") pauseForPain()
                    }
                    is Activity -> {
                        append("activity",value.id,Codec.json.encodeToString(value),value.at,source="assistant",sourceId=value.id)
                        savedLinks+=AssistantAction(AssistantActions.OPEN_ACTIVITY,"Voir la séance",value.id)
                    }
                    is RawActivityObservation -> {
                        append("raw_activity",value.id,Codec.json.encodeToString(value),value.receivedAt,source="assistant",sourceId=value.id)
                        val matches = dao.currentKinds(listOf("activity")).asSequence().map {Codec.json.decodeFromString<Activity>(it.payload)}
                            .filter { it.state == value.activity.state }
                            .filter {value.activity.id !in boundActivityIds || it.id == value.activity.id}
                            .map {it to RawActivityObservation("canonical:${it.id}",it,receivedAt=it.at)}
                            .filter {ActivityFusion.compatible(it.second,value)}
                            .sortedWith(compareBy<Pair<Activity,RawActivityObservation>> {kotlin.math.abs(it.first.at-value.activity.at)}.thenBy {it.first.id})
                            .toList()
                        require(matches.size<=1) {"Plusieurs activités correspondent : relancez l’analyse et choisissez celle à compléter."}
                        val compatible=matches.singleOrNull()
                        require(value.activity.id !in boundActivityIds || compatible != null) {"L’activité a changé depuis l’aperçu : relancez l’analyse."}
                        val canonical = if(compatible==null) value.activity.copy(rawObservationIds=setOf(value.id)) else
                            ActivityFusion.merge(listOf(compatible.second,value)).copy(
                                id=compatible.first.id,
                                rawObservationIds=(compatible.first.rawObservationIds+value.id).filterNot {it.startsWith("canonical:")}.toSet())
                        append("activity",canonical.id,Codec.json.encodeToString(canonical),canonical.at,source="assistant",sourceId=value.id)
                        savedLinks+=AssistantAction(AssistantActions.OPEN_ACTIVITY,"Voir l’activité",canonical.id)
                    }
                    is GoalProgram -> {
                        append("goal_program",value.id,Codec.json.encodeToString(value),value.modified,source="assistant",sourceId=value.id)
                        savedLinks+=AssistantAction(AssistantActions.OPEN_PROGRAM,"Voir le programme",value.id)
                    }
                    is Goal -> {
                        append("goal",value.id,Codec.json.encodeToString(value),value.created,source="assistant",sourceId=value.id)
                        if(value.programId==null)savedLinks+=AssistantActions.openGoal(value)
                    }
                }
                written++
            }
            turn?.let {
                // La réponse lue reste celle du fil : la remplacer par un reçu effaçait, à la
                // réouverture, ce que l'Assistant avait dit. Le reçu a son propre champ, et le
                // bouton « Enregistrer » disparaît pour ne pas pouvoir rejouer l'écriture.
                val receipt=when {
                    savedLinks.any { a->a.kind==AssistantActions.OPEN_PROGRAM }->"Programme enregistré. Retrouvez-le aussi dans Programmes."
                    savedLinks.any { a->a.kind==AssistantActions.OPEN_ACTIVITY }->"Séance enregistrée. Retrouvez-la dans le journal ; les séances prévues sont aussi dans Programmes."
                    savedLinks.any { a->a.kind==AssistantActions.OPEN_GOAL }->"Objectif enregistré. Retrouvez-le dans Entraînement."
                    else->"Informations enregistrées dans vos données locales. Ouvrez la fiche ci-dessous pour les retrouver."
                }
                val updated=it.copy(confirmed=true,answer=AssistantReplyComposer.confirmed(it.answer),receipt=receipt,
                    actions=(savedLinks+it.actions.filterNot {a -> a.kind==AssistantActions.REVIEW}).distinctBy { a->a.kind to a.target })
                append("assistant_turn",updated.id,Codec.json.encodeToString(updated),updated.at,source="assistant",sourceId=updated.id)
            }
        }
        written
    }

    /** Confirmed file import: idempotent raw observations, canonical enrichment, no manual overwrite. */
    suspend fun importActivityFile(observations: List<RawActivityObservation>): Int = mutex.withLock {
        require(observations.size in 1..200 && observations.map {it.id}.distinct().size==observations.size)
        var count=0
        db.withTransaction {
            val current=dao.currentKinds(listOf("activity")).map {Codec.json.decodeFromString<Activity>(it.payload)}.associateBy {it.id}.toMutableMap()
            observations.forEach {raw ->
                require(raw.id.startsWith("tcx:") && raw.activity.state==ActivityState.COMPLETED)
                // A tombstone also prevents automatic resurrection when the file is imported again.
                if(dao.head("raw_activity:${raw.id}")!=null) return@forEach
                val matches=current.values.filter {a -> ActivityFusion.compatible(RawActivityObservation("canonical:${a.id}",a,receivedAt=a.at),raw)}
                require(matches.size<=1) {"Plusieurs activités correspondent à cet import. Arbitrez le journal avant de réimporter."}
                val old=matches.singleOrNull()
                val canonical=if(old==null) raw.activity.copy(rawObservationIds=setOf(raw.id)) else ActivityFusion.merge(
                    listOf(RawActivityObservation("canonical:${old.id}",old,receivedAt=old.at),raw),preferFirst=true).copy(
                    id=old.id,rawObservationIds=old.rawObservationIds+raw.id)
                append("raw_activity",raw.id,Codec.json.encodeToString(raw),raw.receivedAt,source="tcx",sourceId=raw.id)
                append("activity",canonical.id,Codec.json.encodeToString(canonical),canonical.at,source="tcx",sourceId=raw.id)
                current[canonical.id]=canonical
                count++
            }
        }
        count
    }

    /** No source may be restored under an identity already linked to a different sporting fact. */
    suspend fun installOutdoorTrace(id:String,fingerprint:String,install:()->Boolean):Boolean =
        installOutdoorTraceResult(id,fingerprint,install).inserted

    /** Association et tombstone lus sous la même frontière que l'installation, sans écriture au journal. */
    suspend fun installOutdoorTraceResult(id:String,fingerprint:String,install:()->Boolean):com.programmesport.outing.OutdoorTraceRestoreResult = mutex.withLock {
        db.withTransaction {
            val link=dao.head("outdoor_activity_link:$id")?.takeUnless {it.deleted}
                ?.let {Codec.json.decodeFromString<OutdoorActivityLink>(it.payload)}
            if(link!=null && link.fingerprint!=fingerprint)
                throw com.programmesport.outing.OutdoorTraceFailure(com.programmesport.outing.OutdoorTraceProblem.IDENTITY_CONFLICT)
            if(link==null && dao.head("raw_activity:outdoor:$id")!=null)
                throw com.programmesport.outing.OutdoorTraceFailure(com.programmesport.outing.OutdoorTraceProblem.UNVERIFIABLE_LINK)
            val activity=link?.let {dao.head("activity:${it.activityId}")}?.takeUnless {it.deleted}
            val association=when {
                link==null -> com.programmesport.outing.RestoredTraceAssociation.NONE
                activity==null -> com.programmesport.outing.RestoredTraceAssociation.REMOVED
                else -> com.programmesport.outing.RestoredTraceAssociation.LINKED
            }
            // Hold the journal boundary until atomic private-file publication: concurrent confirmations cannot race it.
            com.programmesport.outing.OutdoorTraceRestoreResult(id,install(),association,link?.activityId)
        }
    }

    /** Watch current canonical revisions, including tombstones; never replays GPS for a journal edit. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun outdoorAssociation(id:String):Flow<OutdoorJournalReceipt?> = dao.observeEntity("outdoor_activity_link",id)
        .distinctUntilChanged().flatMapLatest {row ->
            if(row==null || row.deleted) flowOf(null) else {
                val link=Codec.json.decodeFromString<OutdoorActivityLink>(row.payload)
                dao.observeEntity("activity",link.activityId).map {activity ->
                    OutdoorJournalReceipt(link,activity?.takeUnless {it.deleted}?.let {Codec.json.decodeFromString<Activity>(it.payload)})
                }
            }
        }.distinctUntilChanged()

    /** Keep the confirmed association stable until the private trace is removed; no journal write. */
    suspend fun deleteOutdoorTraceIfUnchanged(id:String,expected:OutdoorJournalReceipt?,delete:()->Unit) = mutex.withLock {
        db.withTransaction {
            val link=dao.head("outdoor_activity_link:$id")?.takeUnless {it.deleted}
                ?.let {Codec.json.decodeFromString<OutdoorActivityLink>(it.payload)}
            val activity=link?.let {dao.head("activity:${it.activityId}")}?.takeUnless {it.deleted}
                ?.let {Codec.json.decodeFromString<Activity>(it.payload)}
            check(link?.let {OutdoorJournalReceipt(it,activity)}==expected) {"OUTDOOR_ASSOCIATION_CHANGED"}
            delete()
        }
    }

    private suspend fun outdoorReview(publication: OutdoorPublication): OutdoorJournalReview {
        val link=dao.head("outdoor_activity_link:${publication.recordingId}")?.takeUnless {it.deleted}
            ?.let {Codec.json.decodeFromString<OutdoorActivityLink>(it.payload)}
        val activity=link?.let {dao.head("activity:${it.activityId}")}?.takeUnless {it.deleted}
            ?.let {Codec.json.decodeFromString<Activity>(it.payload)}
        val candidates=if(link!=null) emptyList() else dao.currentKinds(listOf("activity"))
            .map {Codec.json.decodeFromString<Activity>(it.payload)}
            .filter {OutdoorJournal.plausible(it,publication.raw.activity)}.sortedBy {it.id}
        return OutdoorJournalReview(publication,candidates,link,activity)
    }

    suspend fun reviewOutdoor(publication: OutdoorPublication) = mutex.withLock {
        db.withTransaction {outdoorReview(publication)}
    }

    /** Explicit confirmation. Linking a plausible observation is always an explicit user choice. */
    suspend fun confirmOutdoor(publication: OutdoorPublication, target: String? = null,
        keepSeparate: Boolean = false): OutdoorJournalReceipt = mutex.withLock {
        db.withTransaction {
            val review=outdoorReview(publication)
            review.link?.let {
                com.programmesport.outing.requireSameOutdoorPublication(it.fingerprint,publication.fingerprint)
                return@withTransaction OutdoorJournalReceipt(it,review.activity) // Includes a deleted projection: never resurrect.
            }
            val raw=publication.raw
            require(raw.id=="outdoor:${publication.recordingId}" && raw.activity.rawObservationIds==setOf(raw.id))
            require(dao.head("raw_activity:${raw.id}")==null) {"Observation déjà présente ; association à vérifier."}
            val old=target?.let {id -> review.candidates.singleOrNull {it.id==id}
                ?: error("Correspondance modifiée : examinez de nouveau le journal.")}
            require(old!=null || review.candidates.isEmpty() || keepSeparate) {"Une activité proche exige votre choix."}
            val canonical=if(old==null) raw.activity else {
                require(ActivityFusion.compatible(RawActivityObservation("canonical:${old.id}",old,receivedAt=old.at),raw)) {
                    "Les données ne permettent pas ce rapprochement. Conservez les sorties distinctes et examinez leurs mesures."
                }
                OutdoorJournal.preserveCorrections(old,ActivityFusion.merge(listOf(RawActivityObservation("canonical:${old.id}",old,receivedAt=old.at),raw),preferFirst=true)
                    .copy(id=old.id,rawObservationIds=old.rawObservationIds+raw.id))
            }
            require(dao.head("activity:${canonical.id}")?.deleted!=true) {"Cette activité a été retirée du journal."}
            val link=OutdoorActivityLink(publication.recordingId,raw.id,canonical.id,publication.fingerprint,clock.millis(),publication.qualified)
            append("raw_activity",raw.id,Codec.json.encodeToString(raw),raw.receivedAt,source="outdoor",sourceId=raw.id)
            append("activity",canonical.id,Codec.json.encodeToString(canonical),canonical.at,source="outdoor",sourceId=raw.id)
            append("outdoor_activity_link",link.recordingId,Codec.json.encodeToString(link),link.confirmedAt,source="outdoor",sourceId=raw.id)
            OutdoorJournalReceipt(link,canonical)
        }
    }

    /** Instantané cohérent du journal, sans dépendance à AppModel ni à une interface. */
    suspend fun sportSnapshot(pack: Pack): SportJournalSnapshot = mutex.withLock {
        db.withTransaction { SportJournalSnapshot.fromCurrent(pack, dao.currentIncludingDeleted().map { it.entry() }, dao.batteryHistory().map { it.entry() }) }
    }

    private suspend fun appendSport(kind: String, entity: String, payload: String, at: Long): Entry {
        val old = dao.head("$kind:$entity")
        require(old?.deleted != true) { "Cette identité a été retirée du journal." }
        if (old != null && old.payload == payload) return old.entry()
        return append(kind, entity, payload, at)
    }

    /** Toute édition de plusieurs jours est atomique et refuse un état d'agenda périmé. */
    suspend fun replaceSportEngagements(expected: List<SportEngagement>, updated: List<SportEngagement>, zoneId: String,
        verifySource: () -> Unit = {}) = mutex.withLock {
        ZoneId.of(zoneId)
        require(updated.map { it.id }.distinct().size == updated.size && updated.all(SportJournalValidation::engagement))
        require(updated.map { it.id }.containsAll(expected.map { it.id }))
        db.withTransaction {
            verifySource()
            val current = dao.currentKinds(listOf("sport_engagement")).map { Codec.json.decodeFromString<SportEngagement>(it.payload) }
            require(current.associateBy { it.id } == expected.associateBy { it.id }) { "Le planning a changé ; relisez-le avant modification." }
            updated.forEach { appendSport("sport_engagement", it.id, Codec.json.encodeToString(it), clock.millis()) }
            val settings = dao.head("settings:preferences")?.takeUnless { it.deleted }?.let { Codec.json.decodeFromString<Settings>(it.payload) } ?: Settings()
            if (settings.timeZoneId == null) append("settings", "preferences", Codec.json.encodeToString(settings.copy(timeZoneId = zoneId)), clock.millis())
            verifySource()
        }
    }

    fun observeSportSnapshots(pack: Pack): Flow<SportJournalSnapshot> =
        objectSearchRevisions(Journal.kinds).mapLatest { withContext(Dispatchers.IO) { sportSnapshot(pack) } }

    suspend fun saveSportEngagement(value: SportEngagement): Entry = mutex.withLock {
        require(SportJournalValidation.engagement(value)) { "Engagement invalide : horaires, fuseau ou exceptions." }
        db.withTransaction { appendSport("sport_engagement", value.id, Codec.json.encodeToString(value), clock.millis()) }
    }

    /** Annuler/déplacer/rétablir UNE date ne change ni les autres occurrences ni une activité. */
    suspend fun changeSportEngagement(id: String, expected: SportEngagement,
        transform: (SportEngagement) -> SportEngagement): SportEngagement = mutex.withLock {
        db.withTransaction {
            val row = requireNotNull(dao.head("sport_engagement:$id")?.takeUnless { it.deleted })
            val old = Codec.json.decodeFromString<SportEngagement>(row.payload)
            require(old == expected) { "Le cours a changé ; relisez-le avant modification." }
            val next = transform(old)
            require(next.id == id && SportJournalValidation.engagement(next))
            appendSport("sport_engagement", id, Codec.json.encodeToString(next), clock.millis())
            next
        }
    }

    suspend fun saveAssessmentBattery(pack: Pack, battery: AssessmentBattery): Entry = mutex.withLock {
        require(SportJournalValidation.battery(battery))
        require(battery.items.all { item -> pack.tests.any { it.id == item.protocolId } }) { "Protocole absent du catalogue." }
        db.withTransaction {
            val old = dao.head("assessment_battery:${battery.id}")?.takeUnless { it.deleted }
                ?.let { Codec.json.decodeFromString<AssessmentBattery>(it.payload) }
            require(old?.status != AssessmentBattery.Status.ABANDONED || battery.status == AssessmentBattery.Status.ABANDONED)
            require(old == null || old.createdAt == battery.createdAt) { "La date de création est conservée." }
            val links = dao.currentKinds(listOf("battery_result_link")).map { Codec.json.decodeFromString<BatteryResultLink>(it.payload) }
                .filter { it.batteryId == battery.id }
            links.forEach { link ->
                val item = requireNotNull(battery.items.singleOrNull { it.id == link.itemId }) { "Une épreuve réalisée ne se retire pas de son historique." }
                val oldItem = old?.items?.singleOrNull { it.id == item.id }
                require(oldItem == null || oldItem.protocolId == item.protocolId) { "Un résultat conserve son protocole." }
            }
            if (battery.status == AssessmentBattery.Status.COMPLETED) require(battery.items.all { item ->
                links.singleOrNull { it.itemId == item.id }?.let { link -> dao.head("test:${link.testId}")?.deleted == false } == true
            }) { "Une batterie incomplète reste partielle." }
            appendSport("assessment_battery", battery.id, Codec.json.encodeToString(battery), battery.createdAt)
        }
    }

    /** Le résultat standard reste canonique : seule son association à la batterie est ajoutée. */
    suspend fun recordBatteryResult(pack: Pack, batteryId: String, itemId: String, result: TestResult): BatteryResultLink = mutex.withLock {
        require(BenchmarkReducer.validResult(result))
        db.withTransaction {
            val battery = requireNotNull(dao.head("assessment_battery:$batteryId")?.takeUnless { it.deleted })
                .let { Codec.json.decodeFromString<AssessmentBattery>(it.payload) }
            require(battery.status != AssessmentBattery.Status.ABANDONED)
            val item = requireNotNull(battery.items.singleOrNull { it.id == itemId })
            require(result.protocol == item.protocolId && pack.tests.any { it.id == result.protocol })
            val otherLinks = dao.currentKinds(listOf("battery_result_link")).map { Codec.json.decodeFromString<BatteryResultLink>(it.payload) }
            require(otherLinks.none { it.batteryId == batteryId && it.itemId != itemId && it.testId == result.id }) {
                "Une même mesure ne remplit pas deux épreuves de la batterie."
            }
            val canonical = dao.head("test:${result.id}")
            require(canonical?.deleted != true) { "Cette mesure a été supprimée." }
            require(canonical != null || result.attempt == null) { "Enregistrez d’abord la tentative avec le test guidé existant." }
            if (canonical != null) require(Codec.json.decodeFromString<TestResult>(canonical.payload) == result) {
                "La mesure a changé ; relisez le résultat canonique."
            } else append("test", result.id, Codec.json.encodeToString(result), result.at)
            linkBatteryResult(battery, itemId, result, result.at)
        }
    }

    /** Appel sous mutex et transaction : même résultat canonique, jamais une copie de score. */
    private suspend fun linkBatteryResult(battery: AssessmentBattery, itemId: String, result: TestResult, attemptedAt: Long): BatteryResultLink {
        require(BenchmarkReducer.validResult(result))
        val item = requireNotNull(battery.items.singleOrNull { it.id == itemId })
        require(item.protocolId == result.protocol)
        val link = BatteryResultLink(battery.id, itemId, result.id, attemptedAt)
        val links = dao.currentKinds(listOf("battery_result_link")).map { Codec.json.decodeFromString<BatteryResultLink>(it.payload) }
        require(links.none { it.batteryId == battery.id && it.itemId != itemId && it.testId == result.id })
        val previous = links.singleOrNull { it.batteryId == battery.id && it.itemId == itemId }
        require(previous == null || previous.testId == result.id || dao.head("test:${previous.testId}")?.deleted == true) {
            "Une autre tentative est déjà associée à cette épreuve."
        }
        if (previous?.testId != result.id)
            appendSport("battery_result_link", link.entity, Codec.json.encodeToString(link), result.at)
        val complete = battery.items.all { trial ->
            val id = if (trial.id == itemId) result.id else links.singleOrNull { it.batteryId == battery.id && it.itemId == trial.id }?.testId
            id?.let { dao.head("test:$it")?.takeUnless { row -> row.deleted }?.let { row ->
                BenchmarkReducer.validResult(Codec.json.decodeFromString<TestResult>(row.payload))
            } } == true
        }
        val status = if (complete) AssessmentBattery.Status.COMPLETED else AssessmentBattery.Status.IN_PROGRESS
        if (battery.status != status)
            appendSport("assessment_battery", battery.id, Codec.json.encodeToString(battery.copy(status = status)), battery.createdAt)
        return previous?.takeIf { it.testId == result.id } ?: link
    }

    /** Undo limité à la révision relue : ne retire jamais une épreuve ou un résultat arrivé depuis. */
    suspend fun undoAssessmentBattery(id: String, expectedRevision: String, restore: AssessmentBattery?) = mutex.withLock {
        db.withTransaction {
            val row = requireNotNull(dao.head("assessment_battery:$id")?.takeUnless { it.deleted })
            require(row.id == expectedRevision) { "La batterie a changé : relisez-la avant de l'annuler." }
            val current = Codec.json.decodeFromString<AssessmentBattery>(row.payload)
            if (restore == null) {
                require(current.status == AssessmentBattery.Status.PLANNED)
                require(dao.currentKinds(listOf("battery_result_link")).none { Codec.json.decodeFromString<BatteryResultLink>(it.payload).batteryId == id })
                append("assessment_battery", id, "null", clock.millis(), deleted = true)
            } else {
                require(restore.id == id && restore.copy(status = current.status) == current)
                require(current.status in setOf(AssessmentBattery.Status.PARTIAL, AssessmentBattery.Status.IN_PROGRESS))
                require(restore.status in setOf(AssessmentBattery.Status.PLANNED, AssessmentBattery.Status.PARTIAL, AssessmentBattery.Status.IN_PROGRESS))
                appendSport("assessment_battery", id, Codec.json.encodeToString(restore), restore.createdAt)
            }
        }
    }

    /** Interruption/reprise explicites, sans créer de résultat pour les épreuves manquantes. */
    suspend fun setAssessmentBatteryStatus(id: String, status: AssessmentBattery.Status): AssessmentBattery = mutex.withLock {
        db.withTransaction {
            val old = requireNotNull(dao.head("assessment_battery:$id")?.takeUnless { it.deleted })
                .let { Codec.json.decodeFromString<AssessmentBattery>(it.payload) }
            require(old.status != AssessmentBattery.Status.ABANDONED || status == AssessmentBattery.Status.ABANDONED)
            require(status != AssessmentBattery.Status.PLANNED || old.status == AssessmentBattery.Status.PLANNED)
            if (status == AssessmentBattery.Status.COMPLETED) {
                val links = dao.currentKinds(listOf("battery_result_link")).map { Codec.json.decodeFromString<BatteryResultLink>(it.payload) }
                require(old.items.all { item -> links.singleOrNull { it.batteryId == id && it.itemId == item.id }
                    ?.let { dao.head("test:${it.testId}")?.deleted == false } == true }) { "Les épreuves manquantes restent manquantes." }
            }
            val next = old.copy(status = status)
            if (old.status in setOf(AssessmentBattery.Status.PARTIAL, AssessmentBattery.Status.COMPLETED) && status == AssessmentBattery.Status.IN_PROGRESS)
                append("assessment_battery", id, Codec.json.encodeToString(next), old.createdAt, sourceId = "battery-resume:$id")
            else appendSport("assessment_battery", id, Codec.json.encodeToString(next), old.createdAt)
            next
        }
    }

    /** A dated learning report links facts without rewriting provider measures or creating a duplicate activity. */
    suspend fun saveAquaticLesson(lesson: AquaticLesson, expectedRevision: String?) = mutex.withLock {
        db.withTransaction {
            require(AquaticLearning.valid(lesson)) { "Vérifiez l’objectif et la provenance de l’observation." }
            val old = dao.head("aquatic_lesson:${lesson.id}")
            require(old?.id == expectedRevision && old?.deleted != true) { "Ce bilan a changé. Rouvrez-le avant de corriger." }
            lesson.activityId?.let { id ->
                val activity = dao.head("activity:$id")?.takeUnless { it.deleted }
                    ?.let { Codec.json.decodeFromString<Activity>(it.payload) }
                require(activity != null && activity.sport == "swim" && ActivityFacts.isObserved(activity)) {
                    "Choisissez une séance de natation réellement enregistrée dans le journal."
                }
            }
            append("aquatic_lesson", lesson.id, Codec.json.encodeToString(lesson), lesson.preparedAt)
        }
    }

    suspend fun saveActivity(activity: Activity, pack: Pack? = null) = mutex.withLock {
        db.withTransaction {
            val current=dao.head("activity:${activity.id}")
            require(current?.deleted != true) { "Cette séance a été supprimée. Fermez ce brouillon." }
            val oldCourse = current?.let { Codec.json.decodeFromString<Activity>(it.payload).course }
            if (activity.course != oldCourse) require(activity.fieldSources["course"]?.origin == Origin.MANUAL) {
                "Confirme toi-même le changement d'association au cours."
            }
            if (activity.course != null && activity.course != oldCourse) {
                require(ActivityFacts.isCompleted(activity)) { "Seule une activité réalisée peut confirmer un cours." }
                val content = requireNotNull(pack) { "Le calendrier doit être relu avant de confirmer ce cours." }
                val snapshot = SportJournalSnapshot.fromCurrent(content, dao.currentIncludingDeleted().map { it.entry() }, dao.batteryHistory().map { it.entry() })
                require(ActivityCourses.choices(content, snapshot.input, snapshot.engagements, activity.sport, activity.at).any { it.ref == activity.course }) {
                    "Ce cours n'est plus proposé à cette date. Relis ton choix."
                }
                require(snapshot.input.activities.none { it.id != activity.id && ActivityFacts.isCompleted(it) && it.course == activity.course }) {
                    "Ce cours a déjà une réalisation. Ouvre-la dans le journal pour la corriger."
                }
            }
            if(current!=null) {
                append("activity",activity.id,Codec.json.encodeToString(activity),activity.at,source="manual",sourceId=activity.id)
            } else {
                val raw=RawActivityObservation("manual:${activity.id}",activity,application="Programme Sport",receivedAt=clock.millis())
                append("raw_activity",raw.id,Codec.json.encodeToString(raw),raw.receivedAt,source="manual",sourceId=raw.id)
                val matches=dao.currentKinds(listOf("activity")).asSequence().map {Codec.json.decodeFromString<Activity>(it.payload)}
                    .filter {it.state==activity.state}.map {it to RawActivityObservation("canonical:${it.id}",it,receivedAt=it.at)}
                    .filter {ActivityFusion.compatible(it.second,raw)}
                    .sortedWith(compareBy<Pair<Activity,RawActivityObservation>> {kotlin.math.abs(it.first.at-activity.at)}.thenBy {it.first.id}).toList()
                require(matches.size<=1) {"Plusieurs activités correspondent : ouvrez celle à compléter dans le journal."}
                val match=matches.singleOrNull()
                require(match?.first?.course == null || activity.course == null || match.first.course == activity.course) {
                    "Cette activité a déjà un cours associé. Ouvre-la pour corriger ce choix."
                }
                val canonical=if(match==null) activity.copy(rawObservationIds=setOf(raw.id)) else ActivityFusion.merge(listOf(match.second,raw)).let { merged ->
                    // This validated human transaction, not a raw observation, owns a new explicit choice.
                    val declared = activity.fieldSources["course"]?.takeIf { it.origin == Origin.MANUAL }
                    merged.copy(id=match.first.id,
                        course=if(declared != null) activity.course else merged.course,
                        fieldSources=merged.fieldSources + if(declared != null) mapOf("course" to declared) else emptyMap(),
                        rawObservationIds=(match.first.rawObservationIds+raw.id).filterNot {it.startsWith("canonical:")}.toSet())
                }
                append("activity",canonical.id,Codec.json.encodeToString(canonical),canonical.at,source="manual",sourceId=raw.id)
            }
        }
    }

    /** Explicit form choice: keep this identity, without the legacy automatic rapprochement. */
    suspend fun saveActivity(expected: Activity?, value: Activity, pack: Pack? = null,
        verifySource: () -> Unit = {}): JournalUndo {
        require(expected == null || expected.id == value.id) { "L’identité de l’activité est conservée." }
        val before = expected?.let { Codec.json.decodeFromString<Activity>(Codec.json.encodeToString(it)) }
        val after = Codec.json.decodeFromString<Activity>(Codec.json.encodeToString(value))
        return mutex.withLock {
            db.withTransaction {
                verifySource()
                val previous = dao.head("activity:${after.id}")
                require(if (before == null) previous == null else previous != null && !previous.deleted &&
                    Codec.json.decodeFromString<Activity>(previous.payload) == before) {
                    "Cette activité a changé ou a déjà été enregistrée. Relis sa source avant de confirmer."
                }
                if (before != null) require(after.rawObservationIds == before.rawObservationIds) {
                    "Les sources enregistrées de cette activité sont conservées."
                }
                val oldCourse = before?.course
                if (after.course != oldCourse) require(after.fieldSources["course"]?.origin == Origin.MANUAL) {
                    "Confirme toi-même le changement d’association au cours."
                }
                if (after.course != null && (after.course != oldCourse ||
                    before?.let(ActivityFacts::isCompleted) != true && ActivityFacts.isCompleted(after))) {
                    require(ActivityFacts.isCompleted(after)) { "Seule une activité réalisée peut confirmer un cours." }
                    val content = requireNotNull(pack) { "Le calendrier doit être relu avant de confirmer ce cours." }
                    val snapshot = SportJournalSnapshot.fromCurrent(content, dao.currentIncludingDeleted().map { it.entry() },
                        dao.batteryHistory().map { it.entry() })
                    require(ActivityCourses.choices(content, snapshot.input, snapshot.engagements, after.sport, after.at).any { it.ref == after.course }) {
                        "Ce cours n’est plus proposé à cette date. Relis ton choix."
                    }
                    require(snapshot.input.activities.none { it.id != after.id && ActivityFacts.isCompleted(it) && it.course == after.course }) {
                        "Ce cours a déjà une réalisation. Ouvre-la dans le journal pour la corriger."
                    }
                }
                val created = mutableListOf<EventRow>()
                val written = if (previous == null) {
                    val raw = RawActivityObservation("manual:${after.id}", after, application = "Programme Sport", receivedAt = clock.millis())
                    require(dao.head("raw_activity:${raw.id}") == null) { "Cette saisie a déjà été utilisée. Ouvre un nouveau brouillon." }
                    val rawEntry = append("raw_activity", raw.id, Codec.json.encodeToString(raw), raw.receivedAt,
                        source = "manual", sourceId = raw.id)
                    val canonical = after.copy(rawObservationIds = after.rawObservationIds + raw.id)
                    val entry = append("activity", canonical.id, Codec.json.encodeToString(canonical), canonical.at,
                        source = "manual", sourceId = raw.id)
                    created += EventRow.from(entry)
                    created += EventRow.from(rawEntry)
                    entry
                } else append("activity", after.id, Codec.json.encodeToString(after), after.at,
                    source = previous.source, sourceId = previous.sourceId)
                verifySource()
                val expectedHeads = if (created.isEmpty()) mapOf("activity:${after.id}" to written.id)
                    else created.associate { "${it.kind}:${it.entity}" to it.id }
                issuedUndo(listOfNotNull(previous), expectedHeads, clock.millis() + 8_000, created)
            }
        }
    }

    private suspend fun currentSettings(): Settings =
        dao.head("settings:preferences")?.takeUnless { it.deleted }?.let { Codec.json.decodeFromString<Settings>(it.payload) } ?: Settings()

    /**
     * Budgets hebdomadaires déclarés, dans le journal `settings` / `preferences` existant.
     * Un refus ne crée aucune révision. Engagements, exceptions et activités ne sont pas lus pour être modifiés.
     */
    suspend fun consultWeeklyBudgets(): WeeklyBudgets.Receipt = mutex.withLock {
        WeeklyBudgets.consult(currentSettings())
    }

    /** Lecture cohérente du budget et de la révision qui le porte, y compris une tombe de réglages. */
    suspend fun weeklyBudgetState(): WeeklyBudgets.State = withContext(Dispatchers.IO) {
        mutex.withLock {
            db.withTransaction {
                val head = dao.head("settings:preferences")
                WeeklyBudgets.State(head?.id, WeeklyBudgets.declared(currentSettings().weeklyMinutes))
            }
        }
    }

    /** Une seule révision pour la carte confirmée, avec contrôle de concurrence dans la même transaction. */
    suspend fun replaceWeeklyBudgets(expected: WeeklyBudgets.State, minutes: Map<Int, Int>?): WeeklyBudgets.Write {
        val wanted = minutes?.toMap()
        val expectedState = expected.copy(minutes = expected.minutes?.toMap())
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                db.withTransaction {
                    val head = dao.head("settings:preferences")
                    val old = currentSettings()
                    val before = WeeklyBudgets.State(head?.id, WeeklyBudgets.declared(old.weeklyMinutes))
                    if (before != expectedState) return@withTransaction WeeklyBudgets.Write(before, before, false, WeeklyBudgets.STALE)
                    val change = WeeklyBudgets.replace(old, wanted)
                    if (!change.receipt.accepted) return@withTransaction WeeklyBudgets.Write(before, before, false, change.receipt.reason)
                    if (change.receipt.after == before.minutes) return@withTransaction WeeklyBudgets.Write(before, before, true, null)
                    val written = append("settings", "preferences", Codec.json.encodeToString(change.settings), clock.millis())
                    val durable = requireNotNull(dao.head("settings:preferences"))
                    check(durable.id == written.id) { "La révision des temps disponibles n'a pas été relue." }
                    val after = WeeklyBudgets.State(durable.id, WeeklyBudgets.declared(currentSettings().weeklyMinutes))
                    check(after.minutes == change.receipt.after) { "Les temps disponibles n'ont pas été relus à l'identique." }
                    WeeklyBudgets.Write(before, after, true, null)
                }
            }
        }
    }

    suspend fun recordWeeklyBudget(day: Int, minutes: Int): WeeklyBudgets.Receipt =
        writeWeeklyBudgets { WeeklyBudgets.record(it, day, minutes) }

    suspend fun clearWeeklyBudgetDay(day: Int): WeeklyBudgets.Receipt =
        writeWeeklyBudgets { WeeklyBudgets.clearDay(it, day) }

    suspend fun clearWeeklyBudgets(): WeeklyBudgets.Receipt =
        writeWeeklyBudgets { WeeklyBudgets.clearAll(it) }

    private suspend fun writeWeeklyBudgets(transform: (Settings) -> WeeklyBudgets.Change): WeeklyBudgets.Receipt = mutex.withLock {
        db.withTransaction {
            val old = currentSettings()
            val change = transform(old)
            if (change.receipt.accepted && change.receipt.before != change.receipt.after) {
                append("settings", "preferences", Codec.json.encodeToString(change.settings), clock.millis())
            }
            change.receipt
        }
    }

    /** Fusion de préférences Outdoor dans les réglages courants, sans écraser le fuseau ni le Coach. */
    suspend fun updateGuidanceSettings(voice: Boolean? = null, vibration: Boolean? = null, turns: Boolean? = null, waypoints: Boolean? = null) = mutex.withLock {
        db.withTransaction {
            val old = dao.head("settings:preferences")?.takeUnless { it.deleted }?.let { Codec.json.decodeFromString<Settings>(it.payload) } ?: Settings()
            val next = old.copy(guidanceVoice = voice ?: old.guidanceVoice, guidanceVibration = vibration ?: old.guidanceVibration,
                guidanceTurns = turns ?: old.guidanceTurns, guidanceWaypoints = waypoints ?: old.guidanceWaypoints)
            append("settings", "preferences", Codec.json.encodeToString(next), clock.millis())
        }
    }

    /** Apply a field change to the latest canonical preferences in the same transaction. */
    suspend fun updateSettings(transform: (Settings) -> Settings) = mutex.withLock {
        db.withTransaction {
            val old=dao.head("settings:preferences")?.takeUnless {it.deleted}?.let {Codec.json.decodeFromString<Settings>(it.payload)} ?: Settings()
            append("settings","preferences",Codec.json.encodeToString(transform(old)),clock.millis())
        }
    }

    /** A rendered grant owns its exact head. Only a field-exact local AI revocation
     * may cross a newer head; every unrelated setting remains byte-for-value equal.
     * verifySource must not re-enter this repository. It fences both sides of append. */
    suspend fun updateSettingsIfCurrent(expectedHeadId: String?, verifySource: () -> Boolean = {true},
        transform: (Settings) -> Settings): Boolean = mutex.withLock {
        db.withTransaction {
            if(!verifySource())return@withTransaction false
            val head=dao.head("settings:preferences")
            val old=head?.takeUnless {it.deleted}?.let {Codec.json.decodeFromString<Settings>(it.payload)} ?: Settings()
            val next=transform(old)
            if(head?.id!=expectedHeadId &&
                !(old.localAssistantEnabled && next==old.copy(localAssistantEnabled=false)))return@withTransaction false
            append("settings","preferences",Codec.json.encodeToString(next),clock.millis())
            check(verifySource()) {"CONSENT_SETTINGS_SOURCE_REPLACED"}
            true
        }
    }

    /** Existing Coach callers share the same canonical preference transaction. */
    suspend fun updateCoach(transform: (Settings) -> Settings) = updateSettings(transform)

    /** Earliest raw identity witness, including tombstones. Never infer completeness from a history page. */
    suspend fun goalIdentityCreation(entity: String): Long? = mutex.withLock {
        val first = dao.firstRawGoal(entity) ?: return@withLock null
        if (first.deleted) return@withLock null
        runCatching { Codec.json.decodeFromString<Goal>(first.payload) }.getOrNull()
            ?.takeIf { it.id == entity }?.created
    }

    suspend fun goalHistory(entity: String, offset: Int = 0, limit: Int = 20) = withContext(Dispatchers.Default) {
        require(offset >= 0 && limit in 1..100)
        val rows=dao.goalHistory(entity,limit+1,offset).map(EventRow::entry)
        CoachInsights.goalHistory(rows).let { if(rows.size>limit) it.dropLast(1) else it }
    }

    suspend fun goalProgramHistory(entity:String,offset:Int=0,limit:Int=50)=withContext(Dispatchers.Default) {
        require(offset>=0 && limit in 1..100)
        dao.entityHistory("goal_program",entity,limit,offset).map(EventRow::entry).mapNotNull {entry ->
            runCatching {GoalProgramRevision(entry.id,entry.recorded,Codec.json.decodeFromString<GoalProgram>(entry.payload))}.getOrNull()
        }
    }

    /** A model revision and its editor cursor commit together; stale editors cannot overwrite it. */
    suspend fun saveWorkoutTemplate(draft: WorkoutDraft): WorkoutDraft = mutex.withLock {
        require(WorkoutStudio.valid(draft)) { "Brouillon invalide." }
        db.withTransaction {
            val id = draft.templateId ?: java.util.UUID.randomUUID().toString()
            val old = dao.head("${WorkoutStudio.TEMPLATE}:$id")
            require(old?.takeUnless { it.deleted }?.id == draft.templateRevision &&
                (draft.templateId == null || old?.deleted == false)) {
                "Ce modèle a changé. Rouvrez-le ou créez une copie indépendante."
            }
            val template = WorkoutStudio.template(draft, id)
            val at = clock.millis()
            val entry = append(WorkoutStudio.TEMPLATE, id, Codec.json.encodeToString(template), at)
            val saved = draft.copy(templateId = id, templateRevision = entry.id)
            append(WorkoutStudio.DRAFT, WorkoutStudio.CURRENT, Codec.json.encodeToString(saved), at)
            saved
        }
    }

    /** Tombstone only the model; completed/live sessions own their immutable accepted plans. */
    suspend fun deleteWorkoutTemplate(id: String, expectedRevision: String): String = mutex.withLock {
        db.withTransaction {
            val current = requireNotNull(dao.head("${WorkoutStudio.TEMPLATE}:$id")?.takeUnless { it.deleted })
            require(current.id == expectedRevision) { "Ce modèle a changé. Relisez-le avant de le supprimer." }
            val at = clock.millis()
            val deleted = append(WorkoutStudio.TEMPLATE, id, "null", at, deleted = true)
            dao.head("${WorkoutStudio.DRAFT}:${WorkoutStudio.CURRENT}")?.takeUnless { it.deleted }?.let { row ->
                val draft = Codec.json.decodeFromString<WorkoutDraft>(row.payload)
                if (draft.templateId == id) append(WorkoutStudio.DRAFT, WorkoutStudio.CURRENT,
                    Codec.json.encodeToString(draft.copy(templateId = null, templateRevision = null)), at)
            }
            deleted.id
        }
    }

    suspend fun restoreWorkoutTemplate(template: WorkoutTemplate, deletedRevision: String) = mutex.withLock {
        require(WorkoutStudio.valid(template))
        db.withTransaction {
            val head = dao.head("${WorkoutStudio.TEMPLATE}:${template.id}")
            require(head?.deleted == true && head.id == deletedRevision) {
                "Cette suppression ne peut plus être annulée : le modèle a changé."
            }
            append(WorkoutStudio.TEMPLATE, template.id, Codec.json.encodeToString(template), clock.millis())
        }
    }

    /** Form submissions compare the displayed source inside the writing transaction. */
    private suspend fun saveComparedForm(kind: String, id: String, payload: String, at: Long,
        expectedPresent: Boolean, matchesExpected: (String) -> Boolean,
        verifySource: () -> Unit): JournalUndo = mutex.withLock {
        db.withTransaction {
            verifySource()
            val previous = dao.head("$kind:$id")
            require(if (expectedPresent) previous != null && !previous.deleted && matchesExpected(previous.payload)
                else previous == null) {
                "Cet élément a changé ou a déjà été enregistré. Relis sa source avant de confirmer."
            }
            val written = append(kind, id, payload, at,
                source = previous?.source ?: "manual", sourceId = previous?.sourceId)
            // Undoing a pain entry never resumes a workout or a benchmark automatically.
            if (kind == "pain" && Codec.json.decodeFromString<Pain>(payload).status != "resolved") pauseForPain()
            verifySource()
            issuedUndo(listOfNotNull(previous), mapOf("$kind:$id" to written.id), clock.millis() + 8_000,
                if (previous == null) listOf(EventRow.from(written)) else emptyList())
        }
    }

    suspend fun saveObservation(expected: Observation?, value: Observation,
        verifySource: () -> Unit = {}): JournalUndo {
        require(expected == null || expected.id == value.id) { "L’identité de la mesure est conservée." }
        val before = expected?.let { Codec.json.decodeFromString<Observation>(Codec.json.encodeToString(it)) }
        return saveComparedForm("observation", value.id, Codec.json.encodeToString(value), value.at,
            before != null, { Codec.json.decodeFromString<Observation>(it) == before }, verifySource)
    }

    suspend fun savePain(expected: Pain?, value: Pain, verifySource: () -> Unit = {}): JournalUndo {
        require(expected == null || expected.id == value.id) { "L’identité du signalement est conservée." }
        val before = expected?.let { Codec.json.decodeFromString<Pain>(Codec.json.encodeToString(it)) }
        return saveComparedForm("pain", value.id, Codec.json.encodeToString(value), value.at,
            before != null, { Codec.json.decodeFromString<Pain>(it) == before }, verifySource)
    }

    suspend fun saveEquipment(expected: Equipment?, value: Equipment, verifySource: () -> Unit = {}): JournalUndo {
        require(value.valid() && (expected == null || expected.id == value.id)) { "Relis les valeurs et l’identité de ce matériel." }
        val before = expected?.let { Codec.json.decodeFromString<Equipment>(Codec.json.encodeToString(it)) }
        return saveComparedForm("equipment", value.id, Codec.json.encodeToString(value), clock.millis(),
            before != null, { Codec.json.decodeFromString<Equipment>(it) == before }, verifySource)
    }

    suspend fun put(
        kind: String,
        entity: String,
        payload: String,
        at: Long = clock.millis(),
        source: String = "manual",
        sourceId: String? = null,
    ) = mutex.withLock {
        require(kind !in setOf("sport_engagement", "assessment_battery", "battery_result_link", "aquatic_lesson")) { "Utilisez les opérations Sport transactionnelles." }
        db.withTransaction {
            if (kind in setOf("goal", "goal_program", "activity", "session")) {
                require(dao.head("$kind:$entity")?.deleted != true) { "Cet élément a été supprimé. Fermez ce brouillon." }
            }
            if (
                kind in setOf("activity", "test") && dao.head("benchmark:$entity")?.deleted == false
            )
                error(
                    "Corrigez le score depuis le test guidé pour conserver la cohérence du journal."
                )
            if (kind == "test") {
                val result = Codec.json.decodeFromString<TestResult>(payload)
                dao.currentKinds(listOf("battery_result_link")).forEach { row ->
                    val link = Codec.json.decodeFromString<BatteryResultLink>(row.payload)
                    if (link.testId == entity) {
                        val battery = requireNotNull(dao.head("assessment_battery:${link.batteryId}")?.takeUnless { it.deleted })
                            .let { Codec.json.decodeFromString<AssessmentBattery>(it.payload) }
                        require(battery.items.single { it.id == link.itemId }.protocolId == result.protocol) { "Le protocole d'une mesure associée est conservé." }
                    }
                }
            }
            val entry = append(kind, entity, payload, at, source = source, sourceId = sourceId)
            if (kind == "pain" && Codec.json.decodeFromString<Pain>(payload).status != "resolved") {
                pauseForPain()
            }
            entry
        }
    }

    private suspend fun pauseForPain() {
                dao.current()
                    .filter { it.kind == "benchmark" }
                    .map { Codec.json.decodeFromString<BenchmarkRun>(it.payload) }
                    .filter { it.finished == null && it.stage != BenchmarkStage.REVIEW }
                    .forEach { run ->
                        val stopped =
                            BenchmarkReducer.apply(
                                run,
                                BenchmarkAction(
                                    UUID.randomUUID().toString(),
                                    run.id,
                                    BenchmarkActionKind.INTERRUPT,
                                    BenchmarkClock(
                                        clock.millis(),
                                        android.os.SystemClock.elapsedRealtime(),
                                        "unknown",
                                    ),
                                    note = "Un signalement de douleur a interrompu le test.",
                                ),
                            )
                        append("benchmark", run.id, Codec.json.encodeToString(stopped), run.created)
                    }
                Journal.visible(dao.all().map { it.entry() })
                    .filter { it.kind == "session" }
                    .map { Codec.json.decodeFromString<Session>(it.payload) }
                    .filter { it.finished == null && it.stage != Stage.PAUSED }
                    .forEach { s ->
                        val paused =
                            SessionReducer.apply(
                                s,
                                Action(
                                    UUID.randomUUID().toString(),
                                    s.id,
                                    ActionKind.PAUSE,
                                    clock.millis(),
                                    android.os.SystemClock.elapsedRealtime(),
                                    "unknown",
                                ),
                            )
                        append("session", s.id, Codec.json.encodeToString(paused), s.started)
                    }
    }

    suspend fun delete(kind: String, entity: String) = mutex.withLock {
        db.withTransaction {
            if (kind == "assessment_battery") {
                dao.currentKinds(listOf("battery_result_link")).forEach { row ->
                    val link = Codec.json.decodeFromString<BatteryResultLink>(row.payload)
                    if (link.batteryId == entity) append("battery_result_link", link.entity, "null", clock.millis(), deleted = true)
                }
            }
            val linkedRawIds=if(kind=="activity") dao.head("activity:$entity")?.takeUnless {it.deleted}
                ?.let {Codec.json.decodeFromString<Activity>(it.payload).rawObservationIds}.orEmpty() else emptySet()
            val benchmark =
                dao.head("benchmark:$entity")?.takeIf {
                    !it.deleted && kind in setOf("activity", "test", "benchmark")
                }
            if (benchmark != null) {
                require(
                    Codec.json.decodeFromString<BenchmarkRun>(benchmark.payload).finished != null
                ) {
                    "Terminez d’abord le test en cours."
                }
                listOf("activity", "test", "benchmark").forEach { linked ->
                    if (dao.head("$linked:$entity")?.deleted == false)
                        append(linked, entity, "null", clock.millis(), deleted = true)
                }
            } else append(kind, entity, "null", clock.millis(), deleted = true)
            linkedRawIds.forEach {rawId ->
                if(dao.head("raw_activity:$rawId")?.deleted==false)
                    append("raw_activity",rawId,"null",clock.millis(),deleted=true)
            }
        }
    }

    /**
     * Retire un entraînement précis : la séance guidée terminée et son activité.
     * Une séance encore ouverte est refusée. Les objectifs, programmes et autres séances restent.
     */
    suspend fun deleteWorkout(id: String, expectedHeads: Set<String>? = null, verifySource: () -> Boolean = { true }) = mutex.withLock {
        require(id.isNotBlank() && id.length <= 200)
        db.withTransaction {
            require(verifySource()) { "Les données ont été remplacées. Relisez le bilan avant de supprimer." }
            val before=listOf("activity","session","benchmark","test").mapNotNull { dao.head("$it:$id")?.takeUnless { row -> row.deleted } }.toMutableList()
            before.firstOrNull { it.kind=="activity" }?.let { row ->
                Codec.json.decodeFromString<Activity>(row.payload).rawObservationIds.forEach { rawId ->
                    dao.head("raw_activity:$rawId")?.takeUnless { it.deleted }?.let { before.add(it) }
                }
            }
            require(expectedHeads == null || expectedHeads == before.map { it.id }.toSet()) {
                "Cet entraînement a changé. Relisez son bilan avant de supprimer."
            }
            val now = clock.millis()
            val benchmark = dao.head("benchmark:$id")?.takeIf { !it.deleted }
            if (benchmark != null) {
                require(Codec.json.decodeFromString<BenchmarkRun>(benchmark.payload).finished != null) {
                    "Terminez d’abord le test en cours."
                }
                listOf("activity", "test", "benchmark").forEach { linked ->
                    if (dao.head("$linked:$id")?.deleted == false)
                        append(linked, id, "null", now, deleted = true)
                }
            } else {
                val sessionHead = dao.head("session:$id")?.takeUnless { it.deleted }
                if (sessionHead != null) {
                    val session = Codec.json.decodeFromString<Session>(sessionHead.payload)
                    require(session.finished != null) {
                        "Terminez ou annulez la séance en cours avant de la retirer de l’historique."
                    }
                    append("session", id, "null", now, deleted = true)
                }
                val activityHead = dao.head("activity:$id")?.takeUnless { it.deleted }
                val rawIds = activityHead?.let {
                    Codec.json.decodeFromString<Activity>(it.payload).rawObservationIds
                }.orEmpty()
                if (activityHead != null) append("activity", id, "null", now, deleted = true)
                rawIds.forEach { rawId ->
                    if (dao.head("raw_activity:$rawId")?.deleted == false)
                        append("raw_activity", rawId, "null", now, deleted = true)
                }
                require(sessionHead != null || activityHead != null) {
                    "Cet entraînement n’est plus dans l’historique."
                }
            }
            val receipt = undoReceipt(before)
            require(verifySource()) { "Les données ont été remplacées. Relisez le bilan avant de supprimer." }
            receipt
        }
    }

    /**
     * Supprime un objectif **et** les références qui le désignent, dans la même transaction.
     *
     * [delete] seul posait une pierre tombale sur l'entrée visée et laissait l'identifiant dans
     * le `goalOrder` de son programme et dans les objectifs suivis du coach : l'objectif était
     * invisible mais toujours cité. Le calcul de ce qu'il faut réécrire est une fonction pure
     * ([GoalLifecycle.deletingGoal]), testée à part ; ici on ne fait que l'appliquer.
     */
    suspend fun deleteGoal(id: String) = mutex.withLock {
        require(id.isNotBlank() && id.length <= 200)
        db.withTransaction {
            val now = clock.millis()
            val programs = dao.currentKinds(listOf("goal_program"))
                .mapNotNull { runCatching { Codec.json.decodeFromString<GoalProgram>(it.payload) }.getOrNull() }
            val settings = dao.head("settings:preferences")?.takeUnless { it.deleted }
                ?.let { Codec.json.decodeFromString<Settings>(it.payload) } ?: Settings()
            val cleanup = GoalLifecycle.deletingGoal(id, programs, settings.coachGoalIds, now)
            cleanup.programs.forEach { append("goal_program", it.id, Codec.json.encodeToString(it), now) }
            cleanup.focusedGoalIds?.let {
                append("settings", "preferences", Codec.json.encodeToString(settings.copy(coachGoalIds = it)), now)
            }
            append("goal", id, "null", now, deleted = true)
        }
    }

    /**
     * Supprime un programme et détache ses objectifs, dans la même transaction.
     *
     * Sans le détachement, les objectifs gardaient un `programId` orphelin et
     * [GoalPrograms.trainingGoals] les masquait : ils existaient encore, sans être atteignables
     * nulle part. Supprimer un classeur ne supprime pas ce qu'il contient.
     */
    suspend fun deleteGoalProgram(id: String) = mutex.withLock {
        require(id.isNotBlank() && id.length <= 200)
        db.withTransaction {
            val before=dao.currentKinds(listOf("goal")).filter { Codec.json.decodeFromString<Goal>(it.payload).programId==id } + listOfNotNull(dao.head("goal_program:$id")?.takeUnless { it.deleted })
            val now = clock.millis()
            val goals = dao.currentKinds(listOf("goal"))
                .mapNotNull { runCatching { Codec.json.decodeFromString<Goal>(it.payload) }.getOrNull() }
            GoalLifecycle.deletingProgram(id, goals, now).goals.forEach {
                append("goal", it.id, Codec.json.encodeToString(it), now)
            }
            append("goal_program", id, "null", now, deleted = true)
            undoReceipt(before)
        }
    }

    /** Compare the reviewed container before detaching its current children atomically. */
    suspend fun deleteGoalProgram(expectedProgram: GoalProgram, verifySource: () -> Unit = {}): JournalUndo {
        val expected = Codec.json.decodeFromString<GoalProgram>(Codec.json.encodeToString(expectedProgram))
        return mutex.withLock { db.withTransaction {
            verifySource()
            val parent = requireNotNull(dao.head("goal_program:${expected.id}")?.takeUnless { it.deleted }) {
                "Ce programme n’est plus disponible. Relis sa fiche avant de supprimer."
            }
            require(Codec.json.decodeFromString<GoalProgram>(parent.payload) == expected) {
                "Ce programme a changé. Relis sa fiche avant de supprimer."
            }
            val rows = dao.currentKinds(listOf("goal"))
            val goals = rows.map { Codec.json.decodeFromString<Goal>(it.payload) }
            val byId = rows.associateBy { it.entity }
            val before = goals.filter { it.programId == expected.id }.map { requireNotNull(byId[it.id]) } + parent
            val now = clock.millis()
            GoalLifecycle.deletingProgram(expected.id, goals, now).goals.forEach { goal ->
                val row = requireNotNull(byId[goal.id])
                append("goal", goal.id, Codec.json.encodeToString(goal), now, source = row.source, sourceId = row.sourceId)
            }
            append("goal_program", expected.id, "null", now, deleted = true, source = parent.source, sourceId = parent.sourceId)
            val receipt = undoReceipt(before)
            verifySource()
            receipt
        } }
    }

    /**
     * Efface une catégorie entière du journal, en posant une pierre tombale sur chaque entrée.
     *
     * Répond à « effacer les données de test sans désinstaller l'application » : créer des
     * objectifs et des programmes fictifs pour tester, puis devoir choisir entre les garder
     * pour toujours et tout perdre, n'était pas un choix raisonnable à proposer.
     *
     * Les `kind`s viennent de [DataInventory], jamais de l'appelant : un écran ne peut donc pas
     * effacer une catégorie qui n'existe pas, ni les réglages, que ce chemin ne touche jamais.
     * L'appelant reste tenu de passer par la couche d'authentification indépendante du modèle.
     *
     * @return le nombre d'entrées effacées.
     */
    suspend fun deleteCategory(categoryId: String): Int = mutex.withLock {
        val category = requireNotNull(DataInventory.categories.firstOrNull { it.id == categoryId }) {
            "Catégorie de données inconnue."
        }
        suspend fun erase() = db.withTransaction {
            val now = clock.millis()
            val targets = dao.currentKinds(category.kinds.toList())
            targets.forEach { append(it.kind, it.entity, "null", now, deleted = true) }
            targets.size
        }
        assistantCommitGate.invalidating {
            withContext(Dispatchers.IO) { db.automaticRestoreBackups?.purge() }
            erase()
        }
    }

    /** Archive un objectif : il quitte les propositions et la sélection du coach, sans partir. */
    /** Lifecycle actions change the current head, not a possibly stale screen copy. */
    suspend fun setGoalStatus(id: String, status: GoalStatus) = mutex.withLock {
        db.withTransaction {
            val head=dao.head("goal:$id")?.takeUnless {it.deleted}
                ?: error("Cet objectif n’est plus disponible.")
            val current=Codec.json.decodeFromString<Goal>(head.payload)
            check(current.id==id)
            append("goal",id,Codec.json.encodeToString(current.copy(status=status,modified=clock.millis())),clock.millis())
        }
    }

    suspend fun archiveGoal(goal: Goal, archived: Boolean = true) = mutex.withLock {
        db.withTransaction {
            val now = clock.millis()
            val settings = dao.head("settings:preferences")?.takeUnless { it.deleted }
                ?.let { Codec.json.decodeFromString<Settings>(it.payload) } ?: Settings()
            val head=dao.head("goal:${goal.id}")?.takeUnless {it.deleted}
                ?: error("Cet objectif n’est plus disponible.")
            val current=Codec.json.decodeFromString<Goal>(head.payload)
            check(current.id==goal.id)
            val (updated, cleanup) = if (archived) GoalLifecycle.archivingGoal(current, settings.coachGoalIds, now)
                else GoalLifecycle.reactivating(current, now) to GoalLifecycle.Cleanup()
            cleanup.focusedGoalIds?.let {
                append("settings", "preferences", Codec.json.encodeToString(settings.copy(coachGoalIds = it)), now)
            }
            append("goal", updated.id, Codec.json.encodeToString(updated), now)
        }
    }

    /** One committed snapshot, independent of when the UI receives Room's invalidation. */
    suspend fun conversations(offset:Int=0,limit:Int=11,query:String="",archived:Boolean?=null): List<ConversationSummary> = mutex.withLock {
        require(offset>=0 && limit in 1..100 && query.length<=200)
        val match=MemoryQuery.match(query)
        // FTS runs before paging. Archive metadata is decoded in bounded batches rather than
        // requiring SQLite JSON1 (not available on all supported Android SQLite runtimes).
        // Apply the requested offset after archive filtering, in one consistent snapshot.
        db.withTransaction {
            val result=mutableListOf<ConversationSummary>()
            var scanned=if(archived==null) offset else 0
            var accepted=0
            while(result.size<limit) {
                val page=dao.findConversations(match.ifBlank { "\"all\"" },match.isNotBlank(),100,scanned)
                for(row in page) {
                    val isArchived=row.metadataPayload?.let {
                        runCatching { Codec.json.decodeFromString<ConversationMeta>(it).archived }.getOrDefault(false)
                    } ?: false
                    if(archived!=null && isArchived!=archived) continue
                    if(archived!=null && accepted++<offset) continue
                    result+=row.summary
                    if(result.size==limit) break
                }
                if(page.size<100) break
                scanned+=page.size
            }
            result
        }
    }

    suspend fun conversation(conversation: String, limit: Int = 30, offset: Int = 0): List<AssistantTurn> = mutex.withLock {
        require(conversation.length in 1..200 && limit in 1..100 && offset >= 0)
        dao.conversationPage(conversation,limit,offset).map { Codec.json.decodeFromString<AssistantTurn>(it.payload) }.reversed()
    }

    /**
     * Le nombre total de tours d'un fil. La conversation du modèle local se reprend tant qu'elle
     * en a vu exactement autant : compter seulement la page chargée (12 tours) faisait croire,
     * au-delà de douze, qu'elle était toujours en retard — et la reconstruisait à chaque message.
     */
    suspend fun conversationTurnCount(conversation: String): Int = mutex.withLock {
        require(conversation.length in 1..200)
        dao.conversationTurnCount(conversation)
    }

    /** User-chosen title/archived flag for a conversation, stored as an ordinary journal
     *  entry (kind "conversation_meta") so no Room migration is needed. */
    suspend fun conversationMeta(conversation: String): ConversationMeta? = mutex.withLock {
        require(conversation.length in 1..200)
        dao.head("conversation_meta:$conversation")?.takeUnless { it.deleted }
            ?.let { runCatching { Codec.json.decodeFromString<ConversationMeta>(it.payload) }.getOrNull() }
    }

    suspend fun setConversationMeta(conversation: String, meta: ConversationMeta, at: Long = clock.millis()) {
        require(conversation.length in 1..200 && (meta.title?.length ?: 0) <= 120)
        put("conversation_meta", conversation, Codec.json.encodeToString(meta), at)
    }

    /**
     * Supprime RÉELLEMENT une conversation : chaque version de chaque tour, sa tête, ses
     * métadonnées et l'index plein texte, puis le titre du fil. Pages de 100 identités
     * dans une seule transaction ; aucune limite silencieuse sur le total.
     *
     * Jusqu'à la 0.42, la suppression posait une tombe dans le journal en ajout seul : le fil
     * disparaissait de l'écran, mais le texte des messages — douleurs, ressentis, santé — restait
     * dans la base, chiffré mais présent. La loi XI (conséquence 12) exige une suppression
     * effective. Une conversation n'a ni source externe ni doublon à protéger : rien ne justifie
     * d'en garder une trace. Les séances importées, elles, gardent leur tombe (voir
     * `docs/MODELE-DE-MENACE.md`) : c'est elle qui empêche une réimportation.
     */
    /** Every purge invalidates the current in-flight Assistant epoch, across Repository instances.
     * Future explicit sends acquire a fresh lease; no durable erasure metadata is introduced. */
    /** [send] : a request send, made obsolete by a later turn of the same thread. Reviews and screen gestures pass false. */
    fun beginAssistantCommit(conversation: String, send: Boolean = true): AssistantCommitLease = assistantCommitGate.open(conversation, send)
    fun closeAssistantCommit(lease: AssistantCommitLease) = assistantCommitGate.close(lease)
    fun assistantCommitCurrent(lease: AssistantCommitLease) = assistantCommitGate.accepts(lease)
    suspend fun commitAssistantTurn(lease: AssistantCommitLease, turn: AssistantTurn,
        replaces: AssistantTurn? = null) = mutex.withLock {
        assistantCommitGate.mutex.withLock {
            if (!assistantCommitGate.accepts(lease)) throw kotlinx.coroutines.CancellationException("ASSISTANT_COMMIT_INVALIDATED")
            require(lease.ticket.conversation == turn.conversation) { "Assistant conversation changed" }
            db.withTransaction {
                replaces?.let { expected ->
                    require(expected.id != turn.id && expected.conversation == turn.conversation && !expected.confirmed) {
                        "La proposition précédente ne peut plus être révisée."
                    }
                    val previous = requireNotNull(dao.head("assistant_turn:${expected.id}")?.takeUnless { it.deleted }) {
                        "La proposition précédente n’est plus disponible."
                    }
                    require(Codec.json.decodeFromString<AssistantTurn>(previous.payload) == expected) {
                        "La proposition précédente a changé. Relis la conversation avant de la corriger."
                    }
                    val retired = expected.copy(actions = expected.actions.filterNot {
                        it.kind == AssistantActions.REVIEW || it.kind == AssistantActions.ASK
                    })
                    append("assistant_turn", retired.id, Codec.json.encodeToString(retired), retired.at,
                        source = previous.source, sourceId = previous.sourceId)
                }
                append("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
            }
            assistantCommitGate.supersedeOlder(lease) // An older in-flight send can no longer write after this turn.
            assistantCommitGate.close(lease) // One successful callback consumes this send.
        }
    }

    suspend fun deleteConversation(conversation: String) = mutex.withLock { assistantCommitGate.invalidating(conversation) {
        require(conversation.length in 1..200)
        withContext(Dispatchers.IO) { db.automaticRestoreBackups?.purge() }
        db.withTransaction {
            suspend fun purge(kind: String, entity: String) {
                dao.purgeMetadata(kind, entity)
                dao.purgeHead("$kind:$entity")
                dao.purgeEvents(kind, entity)
            }
            while (true) {
                val page = dao.conversationErasurePage(conversation, 100)
                if (page.isEmpty()) break
                page.forEach { purge("assistant_turn", it) }
            }
            purge("conversation_meta", conversation)
        }
    } }

    suspend fun current(): List<Entry> = mutex.withLock { dao.current().map { it.entry() } }
    /** Read only explicitly requested current kinds, never revisions or tombstones. */
    suspend fun currentKinds(kinds: Set<String>): List<Entry> = mutex.withLock {
        if(kinds.isEmpty()) emptyList() else dao.currentKinds(kinds.toList()).map {it.entry()}
    }

    /** First committed selection wins, even across fresh Repository instances. No corpus dependency. */
    suspend fun recordEditorialShown(shown: EditorialShown): EditorialShown = mutex.withLock {
        require(EditorialUserData.valid(shown))
        db.withTransaction {
            val existing = dao.head("editorial_shown:${shown.key}")
            if (existing != null) {
                check(!existing.deleted) { "Cet affichage a été supprimé ; aucune recréation implicite." }
                Codec.json.decodeFromString<EditorialShown>(existing.payload)
            } else {
                val at = java.time.LocalDate.parse(shown.day).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                append("editorial_shown", shown.key, Codec.json.encodeToString(shown), at)
                shown
            }
        }
    }

    /** All-or-nothing interim migration. Conflicts and tombstones require explicit resolution;
     * they must never silently replace a displayed reference, discard provenance, or resurrect an erasure. */
    suspend fun importEditorialInterim(state: EditorialUserState) = mutex.withLock {
        require(state.history.all(EditorialUserData::valid) && state.favorites.all(EditorialUserData::valid))
        val shown = state.history.distinct()
        val favorites = state.favorites.distinct()
        require(shown.map { it.key }.distinct().size == shown.size) { "EDITORIAL_INTERIM_DUPLICATE_SELECTION" }
        require(favorites.map { it.entryId }.distinct().size == favorites.size) { "EDITORIAL_INTERIM_DUPLICATE_FAVORITE" }
        db.withTransaction {
            val newShown = shown.filter { item ->
                val old = dao.head("editorial_shown:${item.key}") ?: return@filter true
                check(!old.deleted && Codec.json.decodeFromString<EditorialShown>(old.payload) == item) { "EDITORIAL_INTERIM_SELECTION_CONFLICT" }
                false
            }
            val newFavorites = favorites.filter { item ->
                val old = dao.head("editorial_favorite:${item.entryId}") ?: return@filter true
                check(!old.deleted && Codec.json.decodeFromString<EditorialFavorite>(old.payload) == item) { "EDITORIAL_INTERIM_FAVORITE_CONFLICT" }
                false
            }
            newShown.forEach { item ->
                val at = java.time.LocalDate.parse(item.day).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                append("editorial_shown", item.key, Codec.json.encodeToString(item), at)
            }
            newFavorites.forEach { item ->
                append("editorial_favorite", item.entryId, Codec.json.encodeToString(item), EditorialUserData.instant(item.addedAt).toEpochMilli())
            }
        }
    }

    suspend fun editorialHistory(limit: Int = 100, offset: Int = 0): List<EditorialShown> {
        require(limit in 1..500 && offset >= 0)
        return dao.memoryPage(listOf("editorial_shown"), -62135596800000L, 253402300799999L, limit, offset, null)
            .map { Codec.json.decodeFromString<EditorialShown>(it.payload) }
    }

    suspend fun editorialFavorites(limit: Int = 100, offset: Int = 0): List<EditorialFavorite> {
        require(limit in 1..500 && offset >= 0)
        return dao.memoryPage(listOf("editorial_favorite"), -62135596800000L, 253402300799999L, limit, offset, null)
            .map { Codec.json.decodeFromString<EditorialFavorite>(it.payload) }
    }

    /** Consistent paged snapshot for Claude's List API; no arbitrary history retention cutoff. */
    suspend fun editorialState(): EditorialUserState = mutex.withLock {
        db.withTransaction {
            suspend fun rows(kind: String): List<EventRow> {
                val result = mutableListOf<EventRow>(); var offset = 0
                do {
                    val page = dao.memoryPage(listOf(kind), -62135596800000L, 253402300799999L, 500, offset, null)
                    result += page; offset += page.size
                } while (page.size == 500)
                return result
            }
            EditorialUserState(rows("editorial_shown").map { Codec.json.decodeFromString<EditorialShown>(it.payload) },
                rows("editorial_favorite").map { Codec.json.decodeFromString<EditorialFavorite>(it.payload) })
        }
    }

    suspend fun setEditorialFavorite(entryId: String, on: Boolean, at: String) = mutex.withLock {
        val favorite = EditorialFavorite(entryId, at)
        require(EditorialUserData.valid(favorite))
        db.withTransaction {
            val old = dao.head("editorial_favorite:$entryId")
            if (on) {
                if (old == null || old.deleted)
                    append("editorial_favorite", entryId, Codec.json.encodeToString(favorite), EditorialUserData.instant(at).toEpochMilli())
            } else if (old != null && !old.deleted)
                append("editorial_favorite", entryId, "null", EditorialUserData.instant(at).toEpochMilli(), deleted = true)
        }
    }
    suspend fun healthSessionEntries(from:Long,until:Long,limit:Int=200): List<Entry> = mutex.withLock {
        require(from<until && limit in 1..500)
        // Do not depend on optional SQLite JSON1. Decode bounded batches of current session
        // heads only, off the UI thread. No raw health history or unbounded journal read.
        val selected=mutableListOf<Entry>();var offset=0;var bytes=0L
        while(true) {
            val rows=dao.healthSessionPage(until,100,offset)
            if(rows.isEmpty())break
            check(offset+rows.size<=20_000) { "HEALTH_SESSION_CONTEXT_LIMIT" }
            rows.forEach { row->
                bytes+=row.payload.toByteArray().size
                check(bytes<=16L*1024*1024) { "HEALTH_SESSION_CONTEXT_LIMIT" }
                val session=Codec.json.decodeFromString<Session>(row.payload)
                if(session.started<until && (session.finished?.let { it>from } ?: true)) {
                    selected.add(row.entry());check(selected.size<=limit) { "HEALTH_SESSION_CONTEXT_LIMIT" }
                }
            }
            if(rows.size<100)break
            offset+=rows.size;kotlinx.coroutines.yield()
        }
        selected
    }

    suspend fun healthSnapshot(): HealthJournalSnapshot = mutex.withLock {
        db.withTransaction { healthJournal() }
    }

    private suspend fun healthJournal() =
        HealthJournalSnapshot(
            healthHeads(),
            HealthImport.associations(dao.historicalActivities().map { it.entry() }),
            dao.healthSourceIds().toSet(),
        )

    // Keep the tombstone's revision, but recover its former sources for duplicate protection.
    // This is a read projection only; no deleted payload is written back to the journal.
    private suspend fun healthHeads(): List<Entry> =
        dao.currentIncludingDeleted().map { row ->
            var previous = row
            while (previous.deleted && previous.supersedes != null) {
                previous = dao.byId(previous.supersedes!!) ?: break
            }
            row.entry().let {
                // An imported root tombstone has no validated former fact. Its payload is
                // not data and must never be decoded by the Health Connect projection.
                if (row.deleted)
                    it.copy(payload = if (previous.deleted) "null" else previous.payload)
                else it
            }
        }

    suspend fun healthCheckpoint(): HealthCheckpointRow = mutex.withLock {
        db.withTransaction {
            dao.healthCheckpoint()
                ?: HealthCheckpointRow(revision = UUID.randomUUID().toString(), encrypted = null)
                    .also { dao.healthCheckpoint(it) }
        }
    }

    suspend fun saveHealthCheckpoint(
        expectedRevision: String,
        encrypted: String,
    ): HealthCheckpointRow = mutex.withLock {
        db.withTransaction {
            require(dao.healthCheckpoint()?.revision == expectedRevision) {
                "Le suivi Health Connect a changé. Relancez l’aperçu."
            }
            HealthCheckpointRow(revision = UUID.randomUUID().toString(), encrypted = encrypted)
                .also { dao.healthCheckpoint(it) }
        }
    }

    suspend fun clearHealthCheckpoint() = mutex.withLock {
        db.withTransaction { invalidateHealthCheckpoint() }
    }

    private suspend fun invalidateHealthCheckpoint() {
        dao.healthCheckpoint(
            HealthCheckpointRow(revision = UUID.randomUUID().toString(), encrypted = null)
        )
    }

    suspend fun importHealth(
        review: HealthImportReview,
        choices: Map<String, HealthImportChoice>,
        beforeMutation: suspend () -> Unit = {},
    ): Int = mutex.withLock {
        db.withTransaction {
            if (review.checkpointRevision != null)
                require(dao.healthCheckpoint()?.revision == review.checkpointRevision) {
                    "Le suivi Health Connect a changé. Relancez l’aperçu."
                }
            val journal = healthJournal()
            val heads = journal.heads
            require(heads.map { it.id }.toSet() == review.revisions) {
                "Le journal a changé depuis l’aperçu. Relisez les données avant de confirmer l’import."
            }
            val checked = HealthImport.review(review.records, journal, review.deletions)
            require(
                choices.keys.all { key ->
                    checked.items.any { it.record.entity == key } ||
                        checked.deletionItems.any { it.entity == key }
                }
            )
            checked.deletionItems.forEach { item ->
                val action = choices[item.entity]?.action ?: HealthImportAction.SKIP
                require(
                    action == HealthImportAction.SKIP ||
                        (action == HealthImportAction.REMOVE_SOURCE_COPY && item.removable)
                )
            }
            checked.items.forEach { item ->
                HealthImport.validateChoice(
                    item,
                    choices[item.record.entity] ?: HealthImportChoice(HealthImportAction.SKIP),
                    heads,
                )
            }
            val preferredGroups =
                checked.items
                    .filter {
                        choices[it.record.entity]?.action == HealthImportAction.PREFER_SAMSUNG
                    }
                    .groupBy { requireNotNull(it.preferredEntity) }
            // Resolve the whole batch before the first write. A skipped preferred record must
            // never cause another source to disappear, nor can a "keep separate" be overridden.
            preferredGroups.forEach { (preferred, items) ->
                val incoming = checked.items.find { it.record.entity == preferred }
                val local = heads.find {
                    it.entity == preferred && !it.deleted && it.source == HealthImport.SOURCE
                }
                require(
                    (incoming != null &&
                        choices[preferred]?.action == HealthImportAction.PREFER_SAMSUNG) ||
                        (local != null &&
                            (incoming == null || incoming.record.payload == local.payload))
                ) {
                    "Sélectionnez aussi la donnée Samsung à conserver, ou ignorez cette priorité."
                }
                val duplicates = items.flatMap { it.duplicateEntities }.toSet()
                require(
                    duplicates.all { entity ->
                        val action = choices[entity]?.action ?: HealthImportAction.SKIP
                        action == HealthImportAction.SKIP ||
                            (action == HealthImportAction.PREFER_SAMSUNG &&
                                checked.items
                                    .find { it.record.entity == entity }
                                    ?.preferredEntity == preferred)
                    }
                ) {
                    "Un élément est choisi à la fois comme doublon et comme donnée distincte. Revoyez les choix."
                }
                require(
                    checked.deletionItems.none {
                        it.copy?.entity == preferred &&
                            choices[it.entity]?.action == HealthImportAction.REMOVE_SOURCE_COPY
                    }
                ) {
                    "La donnée Samsung à conserver est aussi sélectionnée pour suppression."
                }
            }
            // Provider confirmation may have waited for the repository/Room transaction and
            // the validation reads above. Local archive callers retain the no-provider default.
            beforeMutation()
            var count = 0
            checked.items.forEach { item ->
                val r = item.record
                val choice = choices[r.entity] ?: HealthImportChoice(HealthImportAction.SKIP)
                if (
                    choice.action in
                        setOf(HealthImportAction.SKIP, HealthImportAction.PREFER_SAMSUNG)
                )
                    return@forEach
                val outdoorPrevious=if(r.kind=="activity") dao.head("activity:${r.entity}")?.takeUnless {it.deleted}
                    ?.let {Codec.json.decodeFromString<Activity>(it.payload)}?.takeIf {a->a.sources.any {it.recordId?.startsWith("outdoor:")==true}} else null
                if (choice.action == HealthImportAction.LINK || outdoorPrevious!=null) {
                    val previous = requireNotNull(dao.head("activity:${choice.target ?: outdoorPrevious!!.id}"))
                    val a = Codec.json.decodeFromString<Activity>(previous.payload)
                    val incoming = Codec.json.decodeFromString<Activity>(r.payload)
                    val raw=RawActivityObservation("health:${r.entity}",incoming,application=incoming.sources.firstOrNull()?.name,receivedAt=clock.millis())
                    append("raw_activity",raw.id,Codec.json.encodeToString(raw),raw.receivedAt,source=HealthImport.SOURCE,sourceId=r.sourceId)
                    val hasOutdoor=a.sources.any {it.recordId?.startsWith("outdoor:")==true}
                    if(hasOutdoor) require(a.sport==incoming.sport && a.state==incoming.state) {"Une révision Santé ne peut pas changer silencieusement la discipline ou l’état de la sortie liée."}
                    val merged = ActivityFusion.merge(listOf(
                        RawActivityObservation("canonical:${a.id}",a,receivedAt=a.at),raw
                    ),preferFirst=true).copy(id=a.id,rawObservationIds=(a.rawObservationIds+raw.id).filterNot {it.startsWith("canonical:")}.toSet())
                    val linked=if(hasOutdoor) OutdoorJournal.preserveCorrections(a,merged) else merged
                    append("activity", a.id, Codec.json.encodeToString(linked), a.at)
                } else
                    append(
                        r.kind,
                        r.entity,
                        r.payload,
                        r.at,
                        source =
                            if (
                                choice.action == HealthImportAction.KEEP_SEPARATE ||
                                    (choice.action == HealthImportAction.IMPORT &&
                                        item.local?.source == HealthSourcePriority.SEPARATE)
                            )
                                HealthSourcePriority.SEPARATE
                            else HealthImport.SOURCE,
                        sourceId = r.sourceId,
                    )
                count++
            }
            preferredGroups.forEach { (preferred, items) ->
                checked.items
                    .find { it.record.entity == preferred }
                    ?.let { item ->
                        if (choices[preferred]?.action == HealthImportAction.PREFER_SAMSUNG) {
                            val r = item.record
                            append(
                                r.kind,
                                r.entity,
                                r.payload,
                                r.at,
                                source = HealthImport.SOURCE,
                                sourceId = r.sourceId,
                            )
                        }
                    }
                items
                    .flatMap { it.duplicateEntities }
                    .distinct()
                    .sorted()
                    .forEach { entity ->
                        // Preserve even a newly encountered duplicate in the raw audit, then retire
                        // it atomically. Nothing is deleted from Health Connect or another app.
                        checked.items
                            .find { it.record.entity == entity }
                            ?.record
                            ?.let { r ->
                                append(
                                    r.kind,
                                    r.entity,
                                    r.payload,
                                    r.at,
                                    source = HealthImport.SOURCE,
                                    sourceId = r.sourceId,
                                )
                            }
                        val duplicate =
                            requireNotNull(
                                heads.find { it.entity == entity }
                                    ?: checked.items
                                        .find { it.record.entity == entity }
                                        ?.record
                                        ?.let { r ->
                                            Entry(
                                                "candidate",
                                                r.entity,
                                                r.kind,
                                                r.at,
                                                r.at,
                                                "UTC",
                                                r.payload,
                                                null,
                                                false,
                                                HealthImport.SOURCE,
                                                r.sourceId,
                                            )
                                        }
                            )
                        append(
                            duplicate.kind,
                            entity,
                            "null",
                            clock.millis(),
                            deleted = true,
                            source = HealthSourcePriority.RETIRED + preferred,
                            sourceId = duplicate.sourceId,
                        )
                    }
                count++
            }
            checked.deletionItems
                .filterNot { it.acknowledged }
                .forEach { item ->
                    val removed =
                        choices[item.entity]?.action == HealthImportAction.REMOVE_SOURCE_COPY
                    if (removed) {
                        val copy = requireNotNull(item.copy)
                        append(
                            copy.kind,
                            copy.entity,
                            "null",
                            clock.millis(),
                            deleted = true,
                            source = HealthImport.SOURCE,
                            sourceId = item.deletion.sourceId,
                        )
                    }
                    val receipt =
                        HealthDeletionReceipt(
                            item.entity,
                            item.deletion.category,
                            item.deletion.sourceId,
                            item.deletion.detectedAt,
                            removed,
                            item.related.map { it.entity },
                        )
                    append(
                        "health_deletion",
                        item.entity,
                        Codec.json.encodeToString(receipt),
                        receipt.detectedAt,
                        source = HealthImport.SOURCE,
                        sourceId = receipt.sourceId,
                    )
                    count++
                }
            count
        }
    }

    suspend fun start(
        session: Session,
        decision: Decision,
        expectedRevisions: Set<String>? = null,
        expectedPlannedActivity: Activity? = null,
        verifyPreview: (List<Entry>) -> Unit = {},
    ) = mutex.withLock {
        db.withTransaction {
            val current = dao.current().map { it.entry() }
            verifyPreview(current)
            require(
                current
                    .filter { it.kind == "benchmark" }
                    .none { Codec.json.decodeFromString<BenchmarkRun>(it.payload).finished == null }
            ) {
                "Un test est déjà en cours."
            }
            require(
                expectedRevisions == null || current.map { it.id }.toSet() == expectedRevisions
            ) {
                "Le journal a changé pendant la vérification. Revenez aux propositions pour revoir la séance avant de commencer."
            }
            require(
                current
                    .filter { it.kind == "session" }
                    .none { Codec.json.decodeFromString<Session>(it.payload).finished == null }
            ) {
                "Une séance est déjà en cours"
            }
            require(dao.head("session:${session.id}")==null) { "Cette séance a déjà été commencée. Consultez son bilan." }
            expectedPlannedActivity?.let { expected ->
                val row=requireNotNull(dao.head("activity:${expected.id}"))
                require(!row.deleted && Codec.json.decodeFromString<Activity>(row.payload)==expected && expected.state==ActivityState.PLANNED &&
                    session.id==expected.id && session.plan==WeekActions.adoptedPlan(expected)) { "La séance prévue a changé : relisez son aperçu." }
            }
            append("decision", decision.id, Codec.json.encodeToString(decision), decision.at)
            append("session", session.id, Codec.json.encodeToString(session), session.started)
            expectedPlannedActivity?.let { planned ->
                val canonical = requireNotNull(dao.head("activity:${planned.id}"))
                append("activity", planned.id, Codec.json.encodeToString(planned.copy(state = ActivityState.STARTED)),
                    planned.at, source = canonical.source, sourceId = canonical.sourceId)
            }
        }
    }

    override suspend fun commitLiveBudget(review: LiveBudgetReview, expectedHeads: Set<String>, pack: Pack,
        readClock: () -> BenchmarkClock, actionIds: List<String>): SessionCommit = mutex.withLock {
        db.withTransaction {
            val old = requireNotNull(dao.head("session:${review.source.id}"))
            require(!old.deleted) { "SESSION_DELETED" }
            val source = Codec.json.decodeFromString<Session>(old.payload)
            require(actionIds.size == review.edits.size && actionIds.isNotEmpty() && actionIds.distinct().size == actionIds.size)
            if (actionIds.all { it in source.actions }) return@withTransaction SessionCommit.REPLAY
            if (source.finished != null) return@withTransaction SessionCommit.CLOSED
            if (source != review.source || SessionRevision.of(source) != SessionRevision.of(review.source))
                return@withTransaction SessionCommit.STALE
            val heads = dao.currentIncludingDeleted().map { it.entry() }
            if (heads.map { it.id }.toSet() != expectedHeads) return@withTransaction SessionCommit.STALE
            val input = SportJournalSnapshot.fromCurrent(pack, heads, dao.batteryHistory().map { it.entry() }).input
            val now = readClock()
            require(SessionTime.validClock(now))
            val final = LiveBudgetAdaptation.replay(pack, input, review, now, actionIds, current = source)
            var intermediate = source
            review.edits.forEachIndexed { index, edit ->
                val action = Action(actionIds[index], source.id, ActionKind.EDIT_PLAN, now.wall, now.mono, now.boot, edit = edit)
                SessionActionSafety.check(intermediate, action, input.pain, pack)
                intermediate = SessionReducer.apply(intermediate, action)
            }
            append("session", final.id, Codec.json.encodeToString(final), final.started,
                source = old.source, sourceId = old.sourceId)
            SessionCommit.APPLIED
        }
    }

    suspend fun act(action: Action, expectedRevisions: Set<String>? = null, expectedSessionRevision: String? = null,
        safety: (Session, Action, List<Pain>) -> Unit = { _, _, _ -> }): SessionCommit = mutex.withLock {
        db.withTransaction {
            val old = requireNotNull(dao.head("session:${action.session}"))
            require(!old.deleted) { "SESSION_DELETED" }
            val session = Codec.json.decodeFromString<Session>(old.payload)
            if (action.id in session.actions) return@withTransaction SessionCommit.REPLAY
            if ((action.kind == ActionKind.PAUSE && session.stage == Stage.PAUSED) ||
                (action.kind == ActionKind.RESUME && session.finished == null && session.stage != Stage.PAUSED) ||
                (action.kind == ActionKind.FINISH && session.stage == Stage.COMPLETE) ||
                (action.kind == ActionKind.ABORT && session.stage == Stage.ABORTED))
                return@withTransaction SessionCommit.NO_CHANGE
            if (action.kind == ActionKind.VALIDATE && action.result != null && session.actual.any { it == action.result })
                return@withTransaction SessionCommit.NO_CHANGE
            if (expectedSessionRevision != null && expectedSessionRevision != SessionRevision.of(session))
                return@withTransaction SessionCommit.STALE
            if (session.finished != null && action.kind !in setOf(ActionKind.RESET_STEP, ActionKind.RESET_SESSION, ActionKind.EDIT_RESULT))
                return@withTransaction SessionCommit.CLOSED
            val pains = if (action.kind in setOf(ActionKind.RESUME, ActionKind.READY, ActionKind.VALIDATE))
                dao.currentKinds(listOf("pain")).map { Codec.json.decodeFromString<Pain>(it.payload) } else emptyList()
            require(pains.none { it.status != "resolved" && it.redFlag && (it.until == null || it.until!! > action.at) })
            safety(session, action, pains)
            if (action.id !in session.actions) {
                if (action.kind in setOf(ActionKind.EDIT_PLAN, ActionKind.UNDO_PLAN_EDIT)) {
                    require(
                        expectedRevisions != null &&
                            dao.current().map { it.id }.toSet() == expectedRevisions
                    ) {
                        "La séance ou le journal a changé. Vérifiez à nouveau l’adaptation."
                    }
                }
                if (session.finished != null && action.kind == ActionKind.RESET_SESSION) {
                    require(
                        dao.current()
                            .filter { it.kind == "benchmark" }
                            .none {
                                Codec.json.decodeFromString<BenchmarkRun>(it.payload).finished ==
                                    null
                            }
                    ) {
                        "Terminez d’abord le test en cours."
                    }
                    require(
                        Journal.visible(dao.all().map { it.entry() })
                            .filter { it.kind == "session" }
                            .map { Codec.json.decodeFromString<Session>(it.payload) }
                            .none { it.id != session.id && it.finished == null }
                    ) {
                        "Terminez ou arrêtez la séance en cours avant de recommencer celle-ci"
                    }
                }
                val next = SessionReducer.apply(session, action)
                append("session", next.id, Codec.json.encodeToString(next), next.started)
                if (next.finished != null) {
                    val previousActivity =
                        dao.head("activity:${next.id}")
                            ?.takeIf { !it.deleted }
                            ?.let { Codec.json.decodeFromString<Activity>(it.payload) }
                    val activity =
                        if (session.finished != null && previousActivity != null)
                            previousActivity.copy(
                                sets = next.actual,
                                // A finished-step reset changes the outcome too. Preserve personal
                                // metadata while publishing the same state as the session reducer.
                                state = if (action.kind == ActionKind.RESET_STEP && previousActivity.state != ActivityState.CANCELLED)
                                    SessionReducer.activity(next, previousActivity.zone).state
                                else previousActivity.state,
                                corrected = true,
                                notes =
                                    listOfNotNull(
                                            previousActivity.notes,
                                            "Résultats corrigés dans la séance guidée.",
                                        )
                                        .joinToString(" "),
                            )
                        else SessionReducer.activity(next, previousActivity?.zone ?: ZoneId.systemDefault().id).let { performed ->
                            if(previousActivity != null && previousActivity.state in setOf(ActivityState.PLANNED, ActivityState.STARTED)) performed.copy(
                                sources = (performed.sources + previousActivity.sources).distinct(),
                                notes = listOfNotNull(previousActivity.notes, performed.notes).distinct().joinToString(" ").takeIf { it.isNotBlank() },
                                course = previousActivity.course ?: performed.course,
                            ) else performed
                        }
                    append(
                        "activity",
                        activity.id,
                        Codec.json.encodeToString(activity),
                        activity.at,
                    )
                } else if (
                    session.finished != null && dao.head("activity:${next.id}")?.deleted == false
                ) {
                    append("activity", next.id, "null", clock.millis(), deleted = true)
                }
            }
            SessionCommit.APPLIED
        }
    }

    suspend fun annotateInterruption(sessionId: String,annotation: SessionInterruption) = mutex.withLock {
        db.withTransaction {
            val head=requireNotNull(dao.head("session:$sessionId"))
            check(!head.deleted)
            val session=Codec.json.decodeFromString<Session>(head.payload)
            require(session.finished==null && annotation.at>=session.started)
            require(session.interruptions.size<1000)
            if(session.interruptions.none { it.id==annotation.id }) {
                val next=session.copy(interruptions=session.interruptions+annotation)
                append("session",next.id,Codec.json.encodeToString(next),next.started)
            }
        }
    }

    /** One reviewed manual protocol fact. No replacement, resurrection or guided-attempt identity reuse. */
    suspend fun appendManualTest(pack: Pack, result: TestResult): Entry = mutex.withLock {
        db.withTransaction {
            require(result.id.isNotBlank() && result.at in 0..clock.millis() && result.attempt == null &&
                com.programmesport.chemin.c5.ManualBenchmarkProtocols.qualified(pack, result, clock.millis()) != null) {
                "Ce résultat manuel et son protocole doivent être relus avant enregistrement." }
            require(dao.head("benchmark:${result.id}") == null) { "Cette identité appartient déjà à un test guidé." }
            val payload = Codec.json.encodeToString(result)
            val prior = dao.head("test:${result.id}")
            if (prior != null) {
                require(!prior.deleted && prior.source == "manual" && prior.sourceId == result.id && prior.payload == payload) {
                    "Ce résultat existe déjà ou a été supprimé. Aucun ancien relevé ne sera remplacé." }
                return@withTransaction prior.entry()
            }
            append("test", result.id, payload, result.at, source = "manual", sourceId = result.id)
        }
    }

    suspend fun startBenchmark(run: BenchmarkRun, expectedRevisions: Set<String>) = mutex.withLock {
        db.withTransaction {
            val entries = dao.current().map { it.entry() }
            require(entries.map { it.id }.toSet() == expectedRevisions) {
                "Le journal a changé. Vérifiez à nouveau le test."
            }
            require(
                entries
                    .filter { it.kind == "session" }
                    .none { Codec.json.decodeFromString<Session>(it.payload).finished == null }
            ) {
                "Une séance est déjà en cours."
            }
            require(
                entries
                    .filter { it.kind == "benchmark" }
                    .none { Codec.json.decodeFromString<BenchmarkRun>(it.payload).finished == null }
            ) {
                "Un test est déjà en cours."
            }
            require(
                dao.head("benchmark:${run.id}") == null &&
                    run.stage == BenchmarkStage.WARMUP &&
                    run.warmupFacts.isEmpty() &&
                    run.actions.isEmpty()
            )
            run.conditions.battery?.let { context ->
                val battery = requireNotNull(dao.head("assessment_battery:${context.batteryId}")?.takeUnless { it.deleted })
                    .let { Codec.json.decodeFromString<AssessmentBattery>(it.payload) }
                require(battery.status in setOf(AssessmentBattery.Status.PLANNED, AssessmentBattery.Status.IN_PROGRESS)) {
                    "Reprenez la batterie avant de préparer son épreuve."
                }
                require(battery.items.singleOrNull { it.id == context.itemId }?.protocolId == run.protocol.id)
                val tests = entries.filter { it.kind == "test" }
                    .map { Codec.json.decodeFromString<TestResult>(it.payload) }.associateBy { it.id }
                val results = entries.filter { it.kind == "battery_result_link" }
                    .map { Codec.json.decodeFromString<BatteryResultLink>(it.payload) }
                    .filter { it.batteryId == battery.id }.mapNotNull { link ->
                        val result = tests[link.testId] ?: return@mapNotNull null
                        BatteryResult(battery.id, link.itemId, result.protocol, result, link.attemptedAt)
                    }
                val attempts = entries.filter { it.kind == "benchmark" }
                    .map { Codec.json.decodeFromString<BenchmarkRun>(it.payload) }
                val sequence = BatterySequence.check(battery, context.itemId, results, attempts, run.created)
                require(sequence.blockers.isEmpty()) { sequence.blockers.joinToString(" ") }
                val linkId = BatteryResultLink(context.batteryId, context.itemId, run.id, run.created).entity
                val linked = dao.head("battery_result_link:$linkId")?.takeUnless { it.deleted }
                    ?.let { Codec.json.decodeFromString<BatteryResultLink>(it.payload) }
                require(linked == null || dao.head("test:${linked.testId}")?.deleted != false) {
                    "Un résultat est déjà associé à cette épreuve : consultez-le ou corrigez-le."
                }
            }
            append("benchmark", run.id, Codec.json.encodeToString(run), run.created)
        }
    }

    suspend fun actBenchmark(action: BenchmarkAction, expectedRevisions: Set<String>) =
        mutex.withLock {
            db.withTransaction {
                val row = requireNotNull(dao.head("benchmark:${action.run}"))
                require(!row.deleted)
                val old = Codec.json.decodeFromString<BenchmarkRun>(row.payload)
                if (action.id in old.actions) return@withTransaction
                require(dao.current().map { it.id }.toSet() == expectedRevisions) {
                    "Le journal a changé. Vérifiez à nouveau cette étape."
                }
                val next = BenchmarkReducer.apply(old, action)
                append("benchmark", next.id, Codec.json.encodeToString(next), next.created)
                if (next.finished != null) {
                    val activity = BenchmarkReducer.activity(next, ZoneId.systemDefault().id)
                    append("activity", next.id, Codec.json.encodeToString(activity), activity.at)
                    next.result?.let {
                        append("test", next.id, Codec.json.encodeToString(it), it.at)
                        next.conditions.battery?.let { context ->
                            // Un regroupement retiré/arrêté pendant le test n'efface jamais sa mesure.
                            val battery = dao.head("assessment_battery:${context.batteryId}")?.takeUnless { row -> row.deleted }
                                ?.let { row -> Codec.json.decodeFromString<AssessmentBattery>(row.payload) }
                            val entity = BatteryResultLink(context.batteryId, context.itemId, it.id, it.at).entity
                            val linked = dao.head("battery_result_link:$entity")?.takeUnless { row -> row.deleted }
                                ?.let { row -> Codec.json.decodeFromString<BatteryResultLink>(row.payload) }
                            val associationAvailable = linked == null || linked.testId == it.id || dao.head("test:${linked.testId}")?.deleted != false
                            if (associationAvailable && battery != null && battery.status != AssessmentBattery.Status.ABANDONED &&
                                battery.items.any { item -> item.id == context.itemId && item.protocolId == it.protocol })
                                linkBatteryResult(battery, context.itemId, it, next.effortClock?.wall ?: it.at)
                        }
                    }
                }
            }
        }

    /** Real predecessor source, compared under the same current programme context. No archive/report is written. */
    suspend fun sessionAmbitionContributions(activityId: String, pack: Pack,
        healthAllowed: (() -> Boolean)? = null): com.programmesport.programme.SessionAmbitionContributions.Reading = mutex.withLock {
        val permission = healthAllowed?.invoke()
        db.withTransaction {
            val current = requireNotNull(dao.head("activity:$activityId")) { "La réalisation de cette séance n’a plus de source canonique." }
            val previous = current.supersedes?.let { requireNotNull(dao.byId(it)) { "La révision précédente de la séance est manquante." } }
            val heads = dao.currentIncludingDeleted().map { it.entry() }
            val settings = currentSettings()
            val zone = ZoneId.of(settings.timeZoneId ?: ZoneId.systemDefault().id)
            val authorization = permission?.let { it && settings.assistantHealthAccess }
            val reading = com.programmesport.programme.SessionAmbitionContributions.fromRevision(pack, heads,
                previous?.entry(), activityId, clock.millis(), zone, authorization)
            if (healthAllowed != null) check(healthAllowed() == permission) { "L’autorisation Santé a changé pendant la lecture." }
            reading
        }
    }

    suspend fun backup() = mutex.withLock {
        Backup(Versions.DB, clock.millis(), dao.all().map { it.entry() })
    }

    /** Device audio facts must not be dropped by an unrelated UI edit or a late save. */
    suspend fun recordBenchmarkAudio(action: BenchmarkAction) = mutex.withLock {
        require(
            action.kind in
                setOf(BenchmarkActionKind.AUDIO_STARTED, BenchmarkActionKind.AUDIO_FAILED)
        )
        db.withTransaction {
            val row = dao.head("benchmark:${action.run}") ?: return@withTransaction
            if (row.deleted) return@withTransaction
            val old = Codec.json.decodeFromString<BenchmarkRun>(row.payload)
            if (
                old.protocol.guided?.mode != BenchmarkMode.SHUTTLE ||
                    action.id in old.actions ||
                    old.effortClock == null ||
                    old.stage == BenchmarkStage.ABORTED
            )
                return@withTransaction
            if (
                action.kind == BenchmarkActionKind.AUDIO_STARTED &&
                    (old.stage != BenchmarkStage.RUNNING ||
                        old.interrupted ||
                        old.audioClock != null)
            )
                return@withTransaction
            val next = BenchmarkReducer.apply(old, action)
            append("benchmark", next.id, Codec.json.encodeToString(next), next.created)
            if (next.finished != null) {
                val activity = BenchmarkReducer.activity(next, ZoneId.systemDefault().id)
                append("activity", next.id, Codec.json.encodeToString(activity), activity.at)
                next.result?.let { append("test", next.id, Codec.json.encodeToString(it), it.at) }
            }
        }
    }

    private fun restoreStagingDirectory(backup: Backup? = null): java.io.File {
        (backup?.entries as? StagedEntries)?.let { return it.directory }
        val databaseDirectory = db.openHelper.writableDatabase.path?.let { java.io.File(it).parentFile }
        return (databaseDirectory?.parentFile?.let { java.io.File(it, "cache/sport-backup-import") }
            ?: java.io.File(System.getProperty("java.io.tmpdir"), "sport-backup-import")).apply { mkdirs() }
    }

    /** CW068: exactly the admitted snapshot or an explicit refusal; never an implicit merge. */
    suspend fun restore(b: Backup): JournalRestoreReceipt = restoreWithCompletion(b,null)

    /** Ciphertext identity only. This marker commits with the exact admitted journal snapshot.
     * Ordinary edits keep it; another explicit restoration/reset replaces its lineage. */
    suspend fun hasUnifiedJournalRestored(digest:String):Boolean = mutex.withLock {withContext(Dispatchers.IO) {
        require(digest.matches(Regex("[0-9a-f]{64}")))
        val exists=db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='unified_restore_journal'",emptyArray()).use {it.moveToFirst()}
        exists && db.query("SELECT 1 FROM unified_restore_journal WHERE digest=?",arrayOf(digest)).use {it.moveToFirst()}
    }}
    suspend fun restoreWithUnifiedCompletion(b:Backup,digest:String):JournalRestoreReceipt {
        require(digest.matches(Regex("[0-9a-f]{64}")))
        return restoreWithCompletion(b,digest)
    }
    private suspend fun restoreWithCompletion(b:Backup,digest:String?):JournalRestoreReceipt = mutex.withLock {
        assistantCommitGate.invalidating {
            committingJournalRestore {checkActive->restoreLocked(b,checkActive,digest)}
        }
    }

    /** Preview only. The caller owns/cleans the returned staged entries like a normal import. */
    suspend fun prepareAutomaticJournalBackup(id: String): Backup = mutex.withLock {
        var prepared: Backup? = null
        try {
            val delivered = withContext(Dispatchers.IO) {
                val active = kotlinx.coroutines.currentCoroutineContext()
                val owner = requireNotNull(db.automaticRestoreBackups) { "AUTOMATIC_BACKUP_OWNER_UNAVAILABLE" }
                owner.read(id, restoreStagingDirectory()) { active.ensureActive() }.also { prepared = it }
            }
            // No suspension between handing off the resource and returning it to the caller.
            prepared = null
            delivered
        } finally { (prepared?.entries as? java.io.Closeable)?.close() }
    }

    /** Authenticated inventory remains available after a process restart; no RAM-only pointer. */
    suspend fun automaticJournalBackups(): List<AutomaticJournalBackup> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val active = kotlinx.coroutines.currentCoroutineContext()
            val owner = requireNotNull(db.automaticRestoreBackups) { "AUTOMATIC_BACKUP_OWNER_UNAVAILABLE" }
            owner.inventory(restoreStagingDirectory()) { active.ensureActive() }
        }
    }

    /** Re-read the immutable private archive under the same erasure gate at confirmation time.
     * A preview cannot resurrect an automatic archive purged by a later Assistant erasure. */
    suspend fun restoreAutomaticJournalBackup(id: String): JournalRestoreReceipt {
        return mutex.withLock {
            assistantCommitGate.invalidating {
                committingJournalRestore { checkActive ->
                    withContext(Dispatchers.IO) {
                        val owner = requireNotNull(db.automaticRestoreBackups) { "AUTOMATIC_BACKUP_OWNER_UNAVAILABLE" }
                        val backup = owner.read(id, restoreStagingDirectory(), checkActive)
                        finalizingJournalRestore(backup.entries as? java.io.Closeable) {
                            restoreLocked(backup, checkActive)
                        }
                    }
                }
            }
        }
    }

    private suspend fun restoreLocked(b: Backup, checkActive: () -> Unit, completionDigest:String?=null): JournalRestoreReceipt = withContext(Dispatchers.IO) {
        checkActive()
        (b.entries as? PreparedAutomaticJournalEntries)?.let { prepared ->
            requireNotNull(db.automaticRestoreBackups) { "AUTOMATIC_BACKUP_OWNER_UNAVAILABLE" }.validatePrepared(prepared)
        }
        require(b.schema in 1..Versions.DB && Journal.validate(b.entries, checkActive).isEmpty() &&
            Journal.heldPathReferenceIssues(b.entries, checkActive).isEmpty() &&
            SportJournalValidation.referenceIssues(b.entries).isEmpty() &&
            BenchmarkReducer.journalIssues(b.entries).isEmpty())
        data class Order(val index: Int, val recorded: Long, val id: String)
        val incomingById = HashMap<String, Int>()
        val order = b.entries.indices.map { index ->
            checkActive()
            b.entries[index].let { entry -> incomingById[entry.id] = index; Order(index, entry.recorded, entry.id) }
        }.sortedWith(compareBy<Order> { it.recorded }.thenBy { it.id })
        val incomingHeads = HashMap<Pair<String, String>, Int>()
        order.forEach { row -> checkActive(); b.entries[row.index].let { incomingHeads[it.kind to it.entity] = row.index } }
        val directory = restoreStagingDirectory(b)
        val local = StagedEntries.create(directory)
        finalizingJournalRestore(local) {
            db.withTransaction {
                val localHeads = HashMap<Pair<String, String>, Int>()
                db.query("SELECT * FROM journal ORDER BY recorded,id", emptyArray()).use { cursor ->
                    fun text(name: String) = cursor.getString(cursor.getColumnIndexOrThrow(name))
                    fun number(name: String) = cursor.getLong(cursor.getColumnIndexOrThrow(name))
                    while (cursor.moveToNext()) {
                        checkActive()
                        val entry = Entry(text("id"), text("entity"), text("kind"), number("at"),
                            number("recorded"), text("zone"), text("payload"), text("supersedes"),
                            number("deleted") != 0L, text("source"), text("sourceId"), number("schema").toInt())
                        incomingById[entry.id]?.let { index ->
                            require(b.entries[index] == entry) { "RESTORE_EVENT_ID_CONFLICT" }
                        }
                        local.append(entry)
                        localHeads[entry.kind to entry.entity] = local.size - 1
                    }
                }
                // Protected deletions are not silently erased by restoring an older snapshot.
                for ((key, index) in localHeads) {
                    checkActive()
                    val head = local[index]
                    if (head.deleted) {
                        val incoming = incomingHeads[key]?.let { b.entries[it] }
                        require(incoming == null || incoming.deleted) { "RESTORE_DELETED_ENTITY_CONFLICT" }
                        require(incomingById[head.id]?.let { b.entries[it] } == head) { "RESTORE_DELETION_HISTORY_REQUIRED" }
                    }
                }
                // An archive is not a fresh device consent. Preserve an explicit local
                // refusal without merging or rewriting the incoming exact snapshot.
                val settingsKey = "settings" to "preferences"
                val localSettings = localHeads[settingsKey]?.let { local[it] }
                val incomingSettings = incomingHeads[settingsKey]?.let { b.entries[it] }
                val locallyDenied = localSettings != null && (localSettings.deleted ||
                    !Codec.json.decodeFromString<Settings>(localSettings.payload).assistantHealthAccess)
                val incomingHealthAccess = incomingSettings != null && !incomingSettings.deleted &&
                    Codec.json.decodeFromString<Settings>(incomingSettings.payload).assistantHealthAccess
                require(!locallyDenied || !incomingHealthAccess) { "RESTORE_HEALTH_CONSENT_CONFLICT" }
                // The current transaction owns a coherent old snapshot until its encrypted,
                // authenticated private archive is durable. Every earlier archive is preserved.
                val owner = requireNotNull(db.automaticRestoreBackups) { "AUTOMATIC_BACKUP_OWNER_UNAVAILABLE" }
                val previous = owner.write(Backup(Versions.DB, clock.millis(), local), directory, checkActive)
                checkActive()
                dao.clearMetadata()
                dao.clearHeads()
                dao.clearEvents()
                invalidateHealthCheckpoint()
                for (row in order) {
                    checkActive()
                    val e = b.entries[row.index]
                    dao.insert(EventRow.from(e))
                    if (!e.deleted) JournalMetadata.from(e.id, e.kind, e.payload)?.let { dao.metadata(it) }
                    dao.head(Head("${e.kind}:${e.entity}", e.id))
                }
                checkActive()
                // Failure to save completion rolls back the journal itself. A later Health
                // failure can therefore never make an explicit retry replay this journal.
                db.openHelper.writableDatabase.execSQL("CREATE TABLE IF NOT EXISTS unified_restore_journal(digest TEXT NOT NULL PRIMARY KEY)")
                db.openHelper.writableDatabase.execSQL("DELETE FROM unified_restore_journal")
                if(completionDigest!=null)db.openHelper.writableDatabase.execSQL("INSERT INTO unified_restore_journal(digest) VALUES(?)",arrayOf(completionDigest))
                JournalRestoreReceipt(previous, b.entries.size)
            }
        }
    }

    suspend fun reset() = mutex.withLock { assistantCommitGate.invalidating {
        withContext(Dispatchers.IO) { db.automaticRestoreBackups?.purge() }
        db.withTransaction {
            dao.clearMetadata()
            dao.clearHeads()
            dao.clearEvents()
            invalidateHealthCheckpoint()
            val completion=db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='unified_restore_journal'",emptyArray()).use {it.moveToFirst()}
            if(completion)db.openHelper.writableDatabase.execSQL("DELETE FROM unified_restore_journal")
        }
    } }

    suspend fun historyPage(offset: Int, limit: Int = 50) =
        dao.page(limit.coerceIn(1, 100), offset.coerceAtLeast(0)).map {
            Codec.json.decodeFromString<Activity>(it.payload)
        }
}
