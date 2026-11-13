package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.HealthDataStore

/** Real SQLite transaction tests with SYNTHETIC data; production uses the same schema in SQLCipher.
 * Framework SQLite is injected here only. This does not claim Android Keystore/device validation. */
internal class SyntheticHealthDatabase(private val name:String="h-${databaseIds.incrementAndGet()}.db") {
    private companion object {
        // Each instance remains distinct; keep the filename short under Robolectric's
        // per-method Windows sandbox so native SQLite can open the real database.
        val databaseIds = java.util.concurrent.atomic.AtomicLong()
    }
    private fun create()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
        .name(name).callback(object: SupportSQLiteOpenHelper.Callback(1) {
            override fun onConfigure(db: SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db: SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db: SupportSQLiteDatabase,a: Int,b: Int)=error("TEST-NO-UPGRADE")
        }).build())
    var helper=create();private set
    var data=HealthDataStore(helper.writableDatabase);private set
    fun reopen() { helper.close();helper=create();data=HealthDataStore(helper.writableDatabase) }
}
