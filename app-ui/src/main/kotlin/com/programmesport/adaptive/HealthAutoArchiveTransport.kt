package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Delegation must not bypass auto consent at the return/publication boundary. */
internal fun healthAutoArchiveTransport(actual:HealthConnectArchiveTransport,
    allowed:suspend ()->Boolean):HealthConnectArchiveTransport = object:HealthConnectArchiveTransport by actual {
    private suspend fun current() {
        currentCoroutineContext().ensureActive()
        check(allowed()) {"HEALTH_PERMISSION_REVOKED"}
        currentCoroutineContext().ensureActive()
    }
    override suspend fun allowed(type:String):Boolean {
        currentCoroutineContext().ensureActive()
        if(!allowed())return false
        val result=actual.allowed(type)
        currentCoroutineContext().ensureActive()
        val current=result && allowed()
        currentCoroutineContext().ensureActive()
        return current
    }
    override suspend fun reserve(type:String):String {
        current();return actual.reserve(type).also {current()}
    }
    override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
        current();return actual.snapshot(type,from,until,cursor).also {current()}
    }
    override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
        current();return actual.changes(type,token).also {current()}
    }
    override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
        current();return actual.dailyTotals(type,from,until,zone).also {current()}
    }
    override suspend fun requireHistoryAccess(from:Instant) {
        current();actual.requireHistoryAccess(from);current()
    }
    override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {
        current();actual.requirePublicationAccess(types,from);current()
    }
}
