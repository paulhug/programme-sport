package com.programmesport.adaptive

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import com.programmesport.healtharchive.HealthDataStore
import java.time.Instant
import kotlinx.serialization.json.*

/** Diagnostic replay of the production read templates, never source payloads or bind values. */
internal object HealthReadPlans {
    fun collect(data:HealthDataStore,from:Instant,until:Instant):JsonObject {
        val field=HealthDataStore::class.java.getDeclaredField("db").apply {isAccessible=true}
        val db=field.get(data) as SupportSQLiteDatabase
        val args=listOf<Any?>(until.epochSecond+1,from.epochSecond,"HeartRateType","HeartRateRecord","ExerciseType")
        val evidence="(SELECT CASE WHEN SUM(decision='NEWER')>=2 THEN 1 WHEN COUNT(*)>100 THEN NULL ELSE 0 END FROM (SELECT decision FROM revisions WHERE recordKey=r.recordKey LIMIT 101))"
        val queries=mapOf(
            "overlap" to ("SELECT r.id,r.pageId,r.item FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (?,?,?) AND (r.pageId>? OR (r.pageId=? AND r.item>?)) ORDER BY r.pageId,r.item LIMIT ?" to (args+listOf("","",-1,33))),
            "stamp" to ("SELECT r.id,$evidence FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (?,?,?) AND r.id>? ORDER BY r.id LIMIT ?" to (args+listOf("",1025))),
            "chunks" to ("SELECT n,body FROM chunks WHERE pageId=? ORDER BY n" to listOf("SYNTHETIC")))
        fun version(sql:String):String?=db.query(sql).use {if(it.moveToFirst())it.getString(0) else null}
        return buildJsonObject {
            put("sqliteVersion",version("SELECT sqlite_version()"));put("cipherVersion",version("PRAGMA cipher_version"))
            put("plans",buildJsonObject {queries.forEach {(name,pair)->
                put(name,buildJsonArray {db.query(SimpleSQLiteQuery("EXPLAIN QUERY PLAN "+pair.first,pair.second.toTypedArray())).use {c->while(c.moveToNext())add(c.getString(3))}})
            }})
        }
    }
}
