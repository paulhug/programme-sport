package com.programmesport.healtharchive

import android.database.sqlite.*
import java.util.concurrent.CancellationException

/** Bound local failures at their operation, never by displaying a database/SDK message. */
internal fun healthStorageFailure(t: Throwable,stage: HealthImportStage): HealthImportFailure {
    if(t is CancellationException || t is VirtualMachineError || t is ThreadDeath)throw t
    if(t is HealthImportFailure)return t
    val reason=when {
        t is SQLiteFullException -> HealthFailureReason.SQLITE_FULL
        t is SQLiteDiskIOException -> HealthFailureReason.SQLITE_IO
        t is SQLiteConstraintException -> HealthFailureReason.SQLITE_CONSTRAINT
        t is SQLiteException -> HealthFailureReason.SQLITE_ERROR
        else -> when(t.message) {
            "HEALTH_IMPORT_STORAGE_LIMIT" -> HealthFailureReason.ARCHIVE_LIMIT
            "HEALTH_IMPORT_PAGE_LIMIT" -> HealthFailureReason.PAGE_COUNT
            "HEALTH_IMPORT_TASK_LIMIT" -> HealthFailureReason.TASK_BUDGET
            "HEALTH_PAGE_TOO_LARGE" -> HealthFailureReason.PAGE_BYTES
            "HEALTH_PAGE_NODE_LIMIT" -> HealthFailureReason.PAGE_NODES
            "HEALTH_CURSOR_CYCLE" -> HealthFailureReason.CURSOR_CYCLE
            else -> if(t is IllegalArgumentException)HealthFailureReason.INVALID_ARGUMENT else HealthFailureReason.UNKNOWN
        }
    }
    val quota=reason in setOf(HealthFailureReason.SQLITE_FULL,HealthFailureReason.ARCHIVE_LIMIT,
        HealthFailureReason.PAGE_COUNT,HealthFailureReason.TASK_BUDGET)
    val code=when {
        quota -> HealthImportCode.HEALTH_STORAGE_QUOTA_ERROR
        reason in setOf(HealthFailureReason.CURSOR_CYCLE,HealthFailureReason.PAGE_BYTES,HealthFailureReason.PAGE_NODES) || stage==HealthImportStage.PAGE_VALIDATION -> HealthImportCode.HEALTH_PAGE_VALIDATION_ERROR
        stage==HealthImportStage.PAGE_ENCODING -> HealthImportCode.HEALTH_PAGE_ENCODING_ERROR
        stage==HealthImportStage.STORAGE_READ -> HealthImportCode.HEALTH_STORAGE_READ_ERROR
        else -> HealthImportCode.HEALTH_STORAGE_APPEND_ERROR
    }
    val sourcePage=code in setOf(HealthImportCode.HEALTH_PAGE_VALIDATION_ERROR,HealthImportCode.HEALTH_PAGE_ENCODING_ERROR)
    return HealthImportFailure(HealthImportFault(code,stage,reason,
        if(sourcePage)HealthTaskResult.SOURCE_ERROR else HealthTaskResult.LOCAL_ERROR,stopImport=!sourcePage))
}
