package com.programmesport

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.FtsTableInfo
import androidx.room.util.TableInfo
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass
import androidx.room.util.FtsTableInfo.Companion.read as ftsTableInfoRead
import androidx.room.util.TableInfo.Companion.read as tableInfoRead

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class LocalDatabase_Impl : LocalDatabase() {
  private val _eventDao: Lazy<EventDao> = lazy {
    EventDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(18, "a4538882603c1dad49f325aae56fc015", "e0eef39aaffa24880393505692bea275") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `journal` (`id` TEXT NOT NULL, `entity` TEXT NOT NULL, `kind` TEXT NOT NULL, `at` INTEGER NOT NULL, `recorded` INTEGER NOT NULL, `zone` TEXT NOT NULL, `payload` TEXT NOT NULL, `supersedes` TEXT, `deleted` INTEGER NOT NULL, `source` TEXT NOT NULL DEFAULT 'manual', `sourceId` TEXT, `dedupe` TEXT, `schema` INTEGER NOT NULL DEFAULT 3, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_kind_entity_recorded` ON `journal` (`kind`, `entity`, `recorded`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_at` ON `journal` (`at`)")
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_journal_dedupe` ON `journal` (`dedupe`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `heads` (`key` TEXT NOT NULL, `event` TEXT NOT NULL, PRIMARY KEY(`key`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `health_sync` (`slot` INTEGER NOT NULL, `revision` TEXT NOT NULL, `encrypted` TEXT, PRIMARY KEY(`slot`))")
        connection.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `journal_search` USING FTS4(`payload` TEXT NOT NULL, tokenize=unicode61, content=`journal`)")
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_BEFORE_UPDATE BEFORE UPDATE ON `journal` BEGIN DELETE FROM `journal_search` WHERE `docid`=OLD.`rowid`; END")
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_BEFORE_DELETE BEFORE DELETE ON `journal` BEGIN DELETE FROM `journal_search` WHERE `docid`=OLD.`rowid`; END")
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_AFTER_UPDATE AFTER UPDATE ON `journal` BEGIN INSERT INTO `journal_search`(`docid`, `payload`) VALUES (NEW.`rowid`, NEW.`payload`); END")
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_AFTER_INSERT AFTER INSERT ON `journal` BEGIN INSERT INTO `journal_search`(`docid`, `payload`) VALUES (NEW.`rowid`, NEW.`payload`); END")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `journal_metadata` (`event` TEXT NOT NULL, `conversation` TEXT, `excerpt` TEXT, `routeName` TEXT, `distanceM` REAL, `computedAt` INTEGER, PRIMARY KEY(`event`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_metadata_conversation` ON `journal_metadata` (`conversation`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'a4538882603c1dad49f325aae56fc015')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `journal`")
        connection.execSQL("DROP TABLE IF EXISTS `heads`")
        connection.execSQL("DROP TABLE IF EXISTS `health_sync`")
        connection.execSQL("DROP TABLE IF EXISTS `journal_search`")
        connection.execSQL("DROP TABLE IF EXISTS `journal_metadata`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_BEFORE_UPDATE BEFORE UPDATE ON `journal` BEGIN DELETE FROM `journal_search` WHERE `docid`=OLD.`rowid`; END")
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_BEFORE_DELETE BEFORE DELETE ON `journal` BEGIN DELETE FROM `journal_search` WHERE `docid`=OLD.`rowid`; END")
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_AFTER_UPDATE AFTER UPDATE ON `journal` BEGIN INSERT INTO `journal_search`(`docid`, `payload`) VALUES (NEW.`rowid`, NEW.`payload`); END")
        connection.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_journal_search_AFTER_INSERT AFTER INSERT ON `journal` BEGIN INSERT INTO `journal_search`(`docid`, `payload`) VALUES (NEW.`rowid`, NEW.`payload`); END")
      }

      public override fun onValidateSchema(connection: SQLiteConnection): RoomOpenDelegate.ValidationResult {
        val _columnsJournal: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsJournal.put("id", TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("entity", TableInfo.Column("entity", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("kind", TableInfo.Column("kind", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("at", TableInfo.Column("at", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("recorded", TableInfo.Column("recorded", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("zone", TableInfo.Column("zone", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("payload", TableInfo.Column("payload", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("supersedes", TableInfo.Column("supersedes", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("deleted", TableInfo.Column("deleted", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("source", TableInfo.Column("source", "TEXT", true, 0, "'manual'", TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("sourceId", TableInfo.Column("sourceId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("dedupe", TableInfo.Column("dedupe", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournal.put("schema", TableInfo.Column("schema", "INTEGER", true, 0, "3", TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysJournal: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesJournal: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesJournal.add(TableInfo.Index("index_journal_kind_entity_recorded", false, listOf("kind", "entity", "recorded"), listOf("ASC", "ASC", "ASC")))
        _indicesJournal.add(TableInfo.Index("index_journal_at", false, listOf("at"), listOf("ASC")))
        _indicesJournal.add(TableInfo.Index("index_journal_dedupe", true, listOf("dedupe"), listOf("ASC")))
        val _infoJournal: TableInfo = TableInfo("journal", _columnsJournal, _foreignKeysJournal, _indicesJournal)
        val _existingJournal: TableInfo = tableInfoRead(connection, "journal")
        if (!_infoJournal.equals(_existingJournal)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |journal(com.programmesport.EventRow).
              | Expected:
              |""".trimMargin() + _infoJournal + """
              |
              | Found:
              |""".trimMargin() + _existingJournal)
        }
        val _columnsHeads: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsHeads.put("key", TableInfo.Column("key", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHeads.put("event", TableInfo.Column("event", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysHeads: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesHeads: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoHeads: TableInfo = TableInfo("heads", _columnsHeads, _foreignKeysHeads, _indicesHeads)
        val _existingHeads: TableInfo = tableInfoRead(connection, "heads")
        if (!_infoHeads.equals(_existingHeads)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |heads(com.programmesport.Head).
              | Expected:
              |""".trimMargin() + _infoHeads + """
              |
              | Found:
              |""".trimMargin() + _existingHeads)
        }
        val _columnsHealthSync: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsHealthSync.put("slot", TableInfo.Column("slot", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHealthSync.put("revision", TableInfo.Column("revision", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsHealthSync.put("encrypted", TableInfo.Column("encrypted", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysHealthSync: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesHealthSync: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoHealthSync: TableInfo = TableInfo("health_sync", _columnsHealthSync, _foreignKeysHealthSync, _indicesHealthSync)
        val _existingHealthSync: TableInfo = tableInfoRead(connection, "health_sync")
        if (!_infoHealthSync.equals(_existingHealthSync)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |health_sync(com.programmesport.HealthCheckpointRow).
              | Expected:
              |""".trimMargin() + _infoHealthSync + """
              |
              | Found:
              |""".trimMargin() + _existingHealthSync)
        }
        val _columnsJournalSearch: MutableSet<String> = mutableSetOf()
        _columnsJournalSearch.add("payload")
        val _infoJournalSearch: FtsTableInfo = FtsTableInfo("journal_search", _columnsJournalSearch, "CREATE VIRTUAL TABLE IF NOT EXISTS `journal_search` USING FTS4(`payload` TEXT NOT NULL, tokenize=unicode61, content=`journal`)")
        val _existingJournalSearch: FtsTableInfo = ftsTableInfoRead(connection, "journal_search")
        if (!_infoJournalSearch.equals(_existingJournalSearch)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |journal_search(com.programmesport.JournalSearch).
              | Expected:
              |""".trimMargin() + _infoJournalSearch + """
              |
              | Found:
              |""".trimMargin() + _existingJournalSearch)
        }
        val _columnsJournalMetadata: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsJournalMetadata.put("event", TableInfo.Column("event", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournalMetadata.put("conversation", TableInfo.Column("conversation", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournalMetadata.put("excerpt", TableInfo.Column("excerpt", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournalMetadata.put("routeName", TableInfo.Column("routeName", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournalMetadata.put("distanceM", TableInfo.Column("distanceM", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsJournalMetadata.put("computedAt", TableInfo.Column("computedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysJournalMetadata: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesJournalMetadata: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesJournalMetadata.add(TableInfo.Index("index_journal_metadata_conversation", false, listOf("conversation"), listOf("ASC")))
        val _infoJournalMetadata: TableInfo = TableInfo("journal_metadata", _columnsJournalMetadata, _foreignKeysJournalMetadata, _indicesJournalMetadata)
        val _existingJournalMetadata: TableInfo = tableInfoRead(connection, "journal_metadata")
        if (!_infoJournalMetadata.equals(_existingJournalMetadata)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |journal_metadata(com.programmesport.JournalMetadata).
              | Expected:
              |""".trimMargin() + _infoJournalMetadata + """
              |
              | Found:
              |""".trimMargin() + _existingJournalMetadata)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    _shadowTablesMap.put("journal_search", "journal")
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "journal", "heads", "health_sync", "journal_search", "journal_metadata")
  }

  public override fun clearAllTables() {
    super.performClear(false, "journal", "heads", "health_sync", "journal_search", "journal_metadata")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(EventDao::class, EventDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>): List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun events(): EventDao = _eventDao.value
}
