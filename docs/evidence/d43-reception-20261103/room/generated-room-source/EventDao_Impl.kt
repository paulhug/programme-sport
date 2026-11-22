package com.programmesport

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.EntityUpsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Double
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlin.text.StringBuilder
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class EventDao_Impl(
  __db: RoomDatabase,
) : EventDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfJournalMetadata: EntityInsertAdapter<JournalMetadata>

  private val __insertAdapterOfEventRow: EntityInsertAdapter<EventRow>

  private val __upsertAdapterOfHealthCheckpointRow: EntityUpsertAdapter<HealthCheckpointRow>

  private val __upsertAdapterOfHead: EntityUpsertAdapter<Head>
  init {
    this.__db = __db
    this.__insertAdapterOfJournalMetadata = object : EntityInsertAdapter<JournalMetadata>() {
      protected override fun createQuery(): String = "INSERT OR ABORT INTO `journal_metadata` (`event`,`conversation`,`excerpt`,`routeName`,`distanceM`,`computedAt`) VALUES (?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: JournalMetadata) {
        statement.bindText(1, entity.event)
        val _tmpConversation: String? = entity.conversation
        if (_tmpConversation == null) {
          statement.bindNull(2)
        } else {
          statement.bindText(2, _tmpConversation)
        }
        val _tmpExcerpt: String? = entity.excerpt
        if (_tmpExcerpt == null) {
          statement.bindNull(3)
        } else {
          statement.bindText(3, _tmpExcerpt)
        }
        val _tmpRouteName: String? = entity.routeName
        if (_tmpRouteName == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmpRouteName)
        }
        val _tmpDistanceM: Double? = entity.distanceM
        if (_tmpDistanceM == null) {
          statement.bindNull(5)
        } else {
          statement.bindDouble(5, _tmpDistanceM)
        }
        val _tmpComputedAt: Long? = entity.computedAt
        if (_tmpComputedAt == null) {
          statement.bindNull(6)
        } else {
          statement.bindLong(6, _tmpComputedAt)
        }
      }
    }
    this.__insertAdapterOfEventRow = object : EntityInsertAdapter<EventRow>() {
      protected override fun createQuery(): String = "INSERT OR ABORT INTO `journal` (`id`,`entity`,`kind`,`at`,`recorded`,`zone`,`payload`,`supersedes`,`deleted`,`source`,`sourceId`,`dedupe`,`schema`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: EventRow) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.entity)
        statement.bindText(3, entity.kind)
        statement.bindLong(4, entity.at)
        statement.bindLong(5, entity.recorded)
        statement.bindText(6, entity.zone)
        statement.bindText(7, entity.payload)
        val _tmpSupersedes: String? = entity.supersedes
        if (_tmpSupersedes == null) {
          statement.bindNull(8)
        } else {
          statement.bindText(8, _tmpSupersedes)
        }
        val _tmp: Int = if (entity.deleted) 1 else 0
        statement.bindLong(9, _tmp.toLong())
        statement.bindText(10, entity.source)
        val _tmpSourceId: String? = entity.sourceId
        if (_tmpSourceId == null) {
          statement.bindNull(11)
        } else {
          statement.bindText(11, _tmpSourceId)
        }
        val _tmpDedupe: String? = entity.dedupe
        if (_tmpDedupe == null) {
          statement.bindNull(12)
        } else {
          statement.bindText(12, _tmpDedupe)
        }
        statement.bindLong(13, entity.schema.toLong())
      }
    }
    this.__upsertAdapterOfHealthCheckpointRow = EntityUpsertAdapter<HealthCheckpointRow>(object : EntityInsertAdapter<HealthCheckpointRow>() {
      protected override fun createQuery(): String = "INSERT INTO `health_sync` (`slot`,`revision`,`encrypted`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: HealthCheckpointRow) {
        statement.bindLong(1, entity.slot.toLong())
        statement.bindText(2, entity.revision)
        val _tmpEncrypted: String? = entity.encrypted
        if (_tmpEncrypted == null) {
          statement.bindNull(3)
        } else {
          statement.bindText(3, _tmpEncrypted)
        }
      }
    }, object : EntityDeleteOrUpdateAdapter<HealthCheckpointRow>() {
      protected override fun createQuery(): String = "UPDATE `health_sync` SET `slot` = ?,`revision` = ?,`encrypted` = ? WHERE `slot` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: HealthCheckpointRow) {
        statement.bindLong(1, entity.slot.toLong())
        statement.bindText(2, entity.revision)
        val _tmpEncrypted: String? = entity.encrypted
        if (_tmpEncrypted == null) {
          statement.bindNull(3)
        } else {
          statement.bindText(3, _tmpEncrypted)
        }
        statement.bindLong(4, entity.slot.toLong())
      }
    })
    this.__upsertAdapterOfHead = EntityUpsertAdapter<Head>(object : EntityInsertAdapter<Head>() {
      protected override fun createQuery(): String = "INSERT INTO `heads` (`key`,`event`) VALUES (?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: Head) {
        statement.bindText(1, entity.key)
        statement.bindText(2, entity.event)
      }
    }, object : EntityDeleteOrUpdateAdapter<Head>() {
      protected override fun createQuery(): String = "UPDATE `heads` SET `key` = ?,`event` = ? WHERE `key` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: Head) {
        statement.bindText(1, entity.key)
        statement.bindText(2, entity.event)
        statement.bindText(3, entity.key)
      }
    })
  }

  public override suspend fun metadata(row: JournalMetadata): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfJournalMetadata.insert(_connection, row)
  }

  public override suspend fun insert(row: EventRow): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfEventRow.insert(_connection, row)
  }

  public override suspend fun healthCheckpoint(row: HealthCheckpointRow): Unit = performSuspending(__db, false, true) { _connection ->
    __upsertAdapterOfHealthCheckpointRow.upsert(_connection, row)
  }

  public override suspend fun head(row: Head): Unit = performSuspending(__db, false, true) { _connection ->
    __upsertAdapterOfHead.upsert(_connection, row)
  }

  public override fun observeDashboard(): Flow<List<EventRow>> {
    val _sql: String = "SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind NOT IN ('route','raw_activity','outdoor_activity_link','assistant_turn','editorial_shown','editorial_favorite') ORDER BY j.at DESC,j.kind,j.entity"
    return createFlow(__db, false, arrayOf("journal", "heads")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeRawCount(): Flow<Int> {
    val _sql: String = "SELECT COUNT(*) FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='raw_activity'"
    return createFlow(__db, false, arrayOf("journal", "heads")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeRouteSummaries(limit: Int, offset: Int): Flow<List<RouteSummary>> {
    val _sql: String = "SELECT j.entity AS id, m.routeName AS name, m.distanceM AS distanceM, m.computedAt AS computedAt FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='route' ORDER BY j.at DESC,j.entity LIMIT ? OFFSET ?"
    return createFlow(__db, false, arrayOf("journal", "heads", "journal_metadata")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 2
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = 0
        val _columnIndexOfName: Int = 1
        val _columnIndexOfDistanceM: Int = 2
        val _columnIndexOfComputedAt: Int = 3
        val _result: MutableList<RouteSummary> = mutableListOf()
        while (_stmt.step()) {
          val _item: RouteSummary
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpDistanceM: Double
          _tmpDistanceM = _stmt.getDouble(_columnIndexOfDistanceM)
          val _tmpComputedAt: Long
          _tmpComputedAt = _stmt.getLong(_columnIndexOfComputedAt)
          _item = RouteSummary(_tmpId,_tmpName,_tmpDistanceM,_tmpComputedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun conversationPage(
    conversation: String,
    limit: Int,
    offset: Int,
  ): List<EventRow> {
    val _sql: String = "SELECT j.* FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='assistant_turn' AND m.conversation=? ORDER BY j.at DESC,j.id LIMIT ? OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, conversation)
        _argIndex = 2
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 3
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun conversationErasurePage(conversation: String, limit: Int): List<String> {
    val _sql: String = "SELECT DISTINCT j.entity FROM journal j JOIN journal_metadata m ON m.event=j.id WHERE j.kind='assistant_turn' AND m.conversation=? ORDER BY j.entity LIMIT ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, conversation)
        _argIndex = 2
        _stmt.bindLong(_argIndex, limit.toLong())
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item: String
          _item = _stmt.getText(0)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun conversationTurnCount(conversation: String): Int {
    val _sql: String = "SELECT COUNT(*) FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='assistant_turn' AND m.conversation=?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, conversation)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun conversationSummaries(limit: Int, offset: Int): List<ConversationSummary> {
    val _sql: String = "SELECT m.conversation AS id, MAX(j.at) AS updatedAt, COUNT(*) AS turnCount, MIN(m.excerpt) AS excerpt FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind='assistant_turn' GROUP BY m.conversation ORDER BY updatedAt DESC,id LIMIT ? OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 2
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = 0
        val _columnIndexOfUpdatedAt: Int = 1
        val _columnIndexOfTurnCount: Int = 2
        val _columnIndexOfExcerpt: Int = 3
        val _result: MutableList<ConversationSummary> = mutableListOf()
        while (_stmt.step()) {
          val _item: ConversationSummary
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpUpdatedAt: Long
          _tmpUpdatedAt = _stmt.getLong(_columnIndexOfUpdatedAt)
          val _tmpTurnCount: Int
          _tmpTurnCount = _stmt.getLong(_columnIndexOfTurnCount).toInt()
          val _tmpExcerpt: String
          _tmpExcerpt = _stmt.getText(_columnIndexOfExcerpt)
          _item = ConversationSummary(_tmpId,_tmpUpdatedAt,_tmpTurnCount,_tmpExcerpt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findConversations(
    query: String,
    filtered: Boolean,
    limit: Int,
    offset: Int,
  ): List<ConversationSearchRow> {
    val _sql: String = "SELECT m.conversation AS id, MAX(j.at) AS updatedAt, COUNT(*) AS turnCount, MIN(m.excerpt) AS excerpt, MAX(meta.payload) AS metadataPayload FROM journal j JOIN heads h ON h.event=j.id JOIN journal_metadata m ON m.event=j.id LEFT JOIN heads mh ON mh.key='conversation_meta:' || m.conversation LEFT JOIN journal meta ON meta.id=mh.event AND meta.deleted=0 WHERE j.deleted=0 AND j.kind='assistant_turn' AND (?=0 OR m.conversation IN (SELECT COALESCE(sm.conversation,sj.entity) FROM journal_search s JOIN journal sj ON sj.rowid=s.rowid JOIN heads sh ON sh.event=sj.id LEFT JOIN journal_metadata sm ON sm.event=sj.id WHERE journal_search MATCH ? AND sj.deleted=0 AND sj.kind IN ('assistant_turn','conversation_meta'))) GROUP BY m.conversation ORDER BY updatedAt DESC,id LIMIT ? OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (filtered) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, query)
        _argIndex = 3
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 4
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = 0
        val _columnIndexOfUpdatedAt: Int = 1
        val _columnIndexOfTurnCount: Int = 2
        val _columnIndexOfExcerpt: Int = 3
        val _columnIndexOfMetadataPayload: Int = 4
        val _result: MutableList<ConversationSearchRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: ConversationSearchRow
          val _tmpMetadataPayload: String?
          if (_stmt.isNull(_columnIndexOfMetadataPayload)) {
            _tmpMetadataPayload = null
          } else {
            _tmpMetadataPayload = _stmt.getText(_columnIndexOfMetadataPayload)
          }
          val _tmpSummary: ConversationSummary
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpUpdatedAt: Long
          _tmpUpdatedAt = _stmt.getLong(_columnIndexOfUpdatedAt)
          val _tmpTurnCount: Int
          _tmpTurnCount = _stmt.getLong(_columnIndexOfTurnCount).toInt()
          val _tmpExcerpt: String
          _tmpExcerpt = _stmt.getText(_columnIndexOfExcerpt)
          _tmpSummary = ConversationSummary(_tmpId,_tmpUpdatedAt,_tmpTurnCount,_tmpExcerpt)
          _item = ConversationSearchRow(_tmpSummary,_tmpMetadataPayload)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun searchMemory(
    query: String,
    kinds: List<String>,
    from: Long,
    until: Long,
    limit: Int,
    offset: Int,
    distanceM: Double?,
  ): List<EventRow> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT j.* FROM journal_search s JOIN journal j ON j.rowid=s.rowid JOIN heads h ON h.event=j.id LEFT JOIN journal_metadata m ON m.event=j.id WHERE journal_search MATCH ")
    _stringBuilder.append("?")
    _stringBuilder.append(" AND j.deleted=0 AND j.kind IN (")
    val _inputSize: Int = kinds.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(") AND j.at>=")
    _stringBuilder.append("?")
    _stringBuilder.append(" AND j.at<=")
    _stringBuilder.append("?")
    _stringBuilder.append(" AND (")
    _stringBuilder.append("?")
    _stringBuilder.append(" IS NULL OR (j.kind='activity' AND m.distanceM>=")
    _stringBuilder.append("?")
    _stringBuilder.append("*0.95 AND m.distanceM<=")
    _stringBuilder.append("?")
    _stringBuilder.append("*1.05)) ORDER BY j.at DESC,j.id LIMIT ")
    _stringBuilder.append("?")
    _stringBuilder.append(" OFFSET ")
    _stringBuilder.append("?")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, query)
        _argIndex = 2
        for (_item: String in kinds) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        _argIndex = 2 + _inputSize
        _stmt.bindLong(_argIndex, from)
        _argIndex = 3 + _inputSize
        _stmt.bindLong(_argIndex, until)
        _argIndex = 4 + _inputSize
        if (distanceM == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindDouble(_argIndex, distanceM)
        }
        _argIndex = 5 + _inputSize
        if (distanceM == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindDouble(_argIndex, distanceM)
        }
        _argIndex = 6 + _inputSize
        if (distanceM == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindDouble(_argIndex, distanceM)
        }
        _argIndex = 7 + _inputSize
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 8 + _inputSize
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item_1 = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun memoryPage(
    kinds: List<String>,
    from: Long,
    until: Long,
    limit: Int,
    offset: Int,
    distanceM: Double?,
  ): List<EventRow> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id LEFT JOIN journal_metadata m ON m.event=j.id WHERE j.deleted=0 AND j.kind IN (")
    val _inputSize: Int = kinds.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(") AND j.at>=")
    _stringBuilder.append("?")
    _stringBuilder.append(" AND j.at<=")
    _stringBuilder.append("?")
    _stringBuilder.append(" AND (")
    _stringBuilder.append("?")
    _stringBuilder.append(" IS NULL OR (j.kind='activity' AND m.distanceM>=")
    _stringBuilder.append("?")
    _stringBuilder.append("*0.95 AND m.distanceM<=")
    _stringBuilder.append("?")
    _stringBuilder.append("*1.05)) ORDER BY j.at DESC,j.id LIMIT ")
    _stringBuilder.append("?")
    _stringBuilder.append(" OFFSET ")
    _stringBuilder.append("?")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in kinds) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        _argIndex = 1 + _inputSize
        _stmt.bindLong(_argIndex, from)
        _argIndex = 2 + _inputSize
        _stmt.bindLong(_argIndex, until)
        _argIndex = 3 + _inputSize
        if (distanceM == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindDouble(_argIndex, distanceM)
        }
        _argIndex = 4 + _inputSize
        if (distanceM == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindDouble(_argIndex, distanceM)
        }
        _argIndex = 5 + _inputSize
        if (distanceM == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindDouble(_argIndex, distanceM)
        }
        _argIndex = 6 + _inputSize
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 7 + _inputSize
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item_1 = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun healthCheckpoint(): HealthCheckpointRow? {
    val _sql: String = "SELECT * FROM health_sync WHERE slot=1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfSlot: Int = getColumnIndexOrThrow(_stmt, "slot")
        val _columnIndexOfRevision: Int = getColumnIndexOrThrow(_stmt, "revision")
        val _columnIndexOfEncrypted: Int = getColumnIndexOrThrow(_stmt, "encrypted")
        val _result: HealthCheckpointRow?
        if (_stmt.step()) {
          val _tmpSlot: Int
          _tmpSlot = _stmt.getLong(_columnIndexOfSlot).toInt()
          val _tmpRevision: String
          _tmpRevision = _stmt.getText(_columnIndexOfRevision)
          val _tmpEncrypted: String?
          if (_stmt.isNull(_columnIndexOfEncrypted)) {
            _tmpEncrypted = null
          } else {
            _tmpEncrypted = _stmt.getText(_columnIndexOfEncrypted)
          }
          _result = HealthCheckpointRow(_tmpSlot,_tmpRevision,_tmpEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observe(): Flow<List<EventRow>> {
    val _sql: String = "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE j.deleted=0 ORDER BY j.at DESC, j.kind, j.entity"
    return createFlow(__db, false, arrayOf("journal", "heads")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeEntity(kind: String, entity: String): Flow<EventRow?> {
    val _sql: String = "SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.kind=? AND j.entity=? LIMIT 1"
    return createFlow(__db, false, arrayOf("journal", "heads")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, kind)
        _argIndex = 2
        _stmt.bindText(_argIndex, entity)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: EventRow?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _result = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeSessionRevisions(): Flow<List<String>> {
    val _sql: String = "SELECT h.event FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='session' ORDER BY j.entity"
    return createFlow(__db, false, arrayOf("journal", "heads")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item: String
          _item = _stmt.getText(0)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeObjectSearchRevisions(kinds: List<String>): Flow<List<String>> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT j.id FROM journal j JOIN heads h ON h.event=j.id WHERE j.kind IN (")
    val _inputSize: Int = kinds.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(") ORDER BY j.kind,j.entity")
    val _sql: String = _stringBuilder.toString()
    return createFlow(__db, false, arrayOf("journal", "heads")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in kinds) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: String
          _item_1 = _stmt.getText(0)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun sessionPage(offset: Int): List<EventRow> {
    val _sql: String = "SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='session' ORDER BY j.entity LIMIT 100 OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun current(): List<EventRow> {
    val _sql: String = "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE j.deleted=0 ORDER BY j.at DESC, j.kind, j.entity"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun currentKinds(kinds: List<String>): List<EventRow> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind IN (")
    val _inputSize: Int = kinds.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(") ORDER BY j.at DESC,j.kind,j.entity")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in kinds) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item_1 = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun healthSessionPage(
    until: Long,
    limit: Int,
    offset: Int,
  ): List<EventRow> {
    val _sql: String = "SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=0 AND j.kind='session' AND j.at<? ORDER BY j.at DESC,j.entity DESC LIMIT ? OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, until)
        _argIndex = 2
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 3
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun currentIncludingDeleted(): List<EventRow> {
    val _sql: String = "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event ORDER BY j.at DESC, j.kind, j.entity"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun head(key: String): EventRow? {
    val _sql: String = "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE h.`key`=? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, key)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: EventRow?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _result = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun batteryHistory(): List<EventRow> {
    val _sql: String = "SELECT * FROM journal WHERE kind='assessment_battery' ORDER BY recorded,id"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun all(): List<EventRow> {
    val _sql: String = "SELECT * FROM journal ORDER BY recorded,id"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun historicalActivities(): List<EventRow> {
    val _sql: String = "SELECT * FROM journal WHERE kind='activity' AND deleted=0 ORDER BY recorded,id"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun healthSourceIds(): List<String> {
    val _sql: String = "SELECT DISTINCT sourceId FROM journal WHERE source IN ('health_connect', 'health_connect_separate') AND sourceId LIKE 'record/%'"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item: String
          _item = _stmt.getText(0)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun goalHistory(
    entity: String,
    limit: Int,
    offset: Int,
  ): List<EventRow> {
    val _sql: String = "SELECT * FROM journal WHERE kind='goal' AND entity=? ORDER BY recorded DESC,id DESC LIMIT ? OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, entity)
        _argIndex = 2
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 3
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun firstRawGoal(entity: String): EventRow? {
    val _sql: String = "SELECT * FROM journal WHERE kind='goal' AND entity=? ORDER BY recorded ASC, id ASC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, entity)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: EventRow?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _result = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun entityHistory(
    kind: String,
    entity: String,
    limit: Int,
    offset: Int,
  ): List<EventRow> {
    val _sql: String = "SELECT * FROM journal WHERE kind=? AND entity=? ORDER BY recorded DESC,id DESC LIMIT ? OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, kind)
        _argIndex = 2
        _stmt.bindText(_argIndex, entity)
        _argIndex = 3
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 4
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun byId(id: String): EventRow? {
    val _sql: String = "SELECT * FROM journal WHERE id=?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: EventRow?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _result = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun byIds(ids: List<String>): List<EventRow> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT * FROM journal WHERE id IN (")
    val _inputSize: Int = ids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in ids) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item_1 = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deletedHeads(): List<EventRow> {
    val _sql: String = "SELECT j.* FROM journal j JOIN heads h ON h.event=j.id WHERE j.deleted=1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun bySource(key: String): EventRow? {
    val _sql: String = "SELECT * FROM journal WHERE dedupe=? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, key)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: EventRow?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _result = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun page(limit: Int, offset: Int): List<EventRow> {
    val _sql: String = "SELECT j.* FROM journal j INNER JOIN heads h ON j.id=h.event WHERE j.deleted=0 AND j.kind='activity' ORDER BY j.at DESC, j.kind, j.entity LIMIT ? OFFSET ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 2
        _stmt.bindLong(_argIndex, offset.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfEntity: Int = getColumnIndexOrThrow(_stmt, "entity")
        val _columnIndexOfKind: Int = getColumnIndexOrThrow(_stmt, "kind")
        val _columnIndexOfAt: Int = getColumnIndexOrThrow(_stmt, "at")
        val _columnIndexOfRecorded: Int = getColumnIndexOrThrow(_stmt, "recorded")
        val _columnIndexOfZone: Int = getColumnIndexOrThrow(_stmt, "zone")
        val _columnIndexOfPayload: Int = getColumnIndexOrThrow(_stmt, "payload")
        val _columnIndexOfSupersedes: Int = getColumnIndexOrThrow(_stmt, "supersedes")
        val _columnIndexOfDeleted: Int = getColumnIndexOrThrow(_stmt, "deleted")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfSourceId: Int = getColumnIndexOrThrow(_stmt, "sourceId")
        val _columnIndexOfDedupe: Int = getColumnIndexOrThrow(_stmt, "dedupe")
        val _columnIndexOfSchema: Int = getColumnIndexOrThrow(_stmt, "schema")
        val _result: MutableList<EventRow> = mutableListOf()
        while (_stmt.step()) {
          val _item: EventRow
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpEntity: String
          _tmpEntity = _stmt.getText(_columnIndexOfEntity)
          val _tmpKind: String
          _tmpKind = _stmt.getText(_columnIndexOfKind)
          val _tmpAt: Long
          _tmpAt = _stmt.getLong(_columnIndexOfAt)
          val _tmpRecorded: Long
          _tmpRecorded = _stmt.getLong(_columnIndexOfRecorded)
          val _tmpZone: String
          _tmpZone = _stmt.getText(_columnIndexOfZone)
          val _tmpPayload: String
          _tmpPayload = _stmt.getText(_columnIndexOfPayload)
          val _tmpSupersedes: String?
          if (_stmt.isNull(_columnIndexOfSupersedes)) {
            _tmpSupersedes = null
          } else {
            _tmpSupersedes = _stmt.getText(_columnIndexOfSupersedes)
          }
          val _tmpDeleted: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDeleted).toInt()
          _tmpDeleted = _tmp != 0
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpSourceId: String?
          if (_stmt.isNull(_columnIndexOfSourceId)) {
            _tmpSourceId = null
          } else {
            _tmpSourceId = _stmt.getText(_columnIndexOfSourceId)
          }
          val _tmpDedupe: String?
          if (_stmt.isNull(_columnIndexOfDedupe)) {
            _tmpDedupe = null
          } else {
            _tmpDedupe = _stmt.getText(_columnIndexOfDedupe)
          }
          val _tmpSchema: Int
          _tmpSchema = _stmt.getLong(_columnIndexOfSchema).toInt()
          _item = EventRow(_tmpId,_tmpEntity,_tmpKind,_tmpAt,_tmpRecorded,_tmpZone,_tmpPayload,_tmpSupersedes,_tmpDeleted,_tmpSource,_tmpSourceId,_tmpDedupe,_tmpSchema)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearMetadata() {
    val _sql: String = "DELETE FROM journal_metadata"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearHeads() {
    val _sql: String = "DELETE FROM heads"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearEvents() {
    val _sql: String = "DELETE FROM journal"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun purgeMetadata(kind: String, entity: String) {
    val _sql: String = "DELETE FROM journal_metadata WHERE event IN (SELECT id FROM journal WHERE kind=? AND entity=?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, kind)
        _argIndex = 2
        _stmt.bindText(_argIndex, entity)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun purgeHead(key: String) {
    val _sql: String = "DELETE FROM heads WHERE `key`=?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, key)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun purgeEvents(kind: String, entity: String) {
    val _sql: String = "DELETE FROM journal WHERE kind=? AND entity=?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, kind)
        _argIndex = 2
        _stmt.bindText(_argIndex, entity)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
