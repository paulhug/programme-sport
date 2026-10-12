package com.programmesport.healtharchive.samsung

import com.programmesport.healtharchive.*
import com.samsung.android.sdk.health.data.error.*
import java.util.concurrent.CancellationException

/** Per page, in memory while reading, saved encrypted only with its task/failure.
 * A stage is entered BEFORE the operation. No raw exception, UID or token is retained. */
class SamsungReadTrace {
    var stage = HealthImportStage.PREPARATION
    var requestStarted = false
    var responseReceived = false
    var responseRecords: Int? = null
    var mappingIndex: Int? = null

    inline fun <T> at(next: HealthImportStage, block: () -> T): T {
        stage=next
        if(next==HealthImportStage.SDK_READ)requestStarted=true
        try { return block() } catch(t: Throwable) { throw failure(t) }
    }
    fun response(size: Int, maximum: Int) {
        stage=HealthImportStage.SDK_RESPONSE;responseReceived=true;responseRecords=size
        if(size>maximum)throw HealthImportFailure(HealthImportFault(HealthImportCode.SAMSUNG_SDK_RESPONSE_ERROR,
            stage,HealthFailureReason.RESPONSE_LIMIT))
    }
    fun diagnostic(taskId: String,page: Long,fault: HealthImportFault?=null)=
        HealthTaskDiagnostic(taskId,page,stage,requestStarted,responseReceived,responseRecords,mappingIndex,fault)

    fun failure(t: Throwable): HealthImportFailure {
        if(t is CancellationException || t is VirtualMachineError || t is ThreadDeath)throw t
        if(t is HealthImportFailure)return t
        val sdk=(t as? HealthDataException)?.errorCode
        val knownSdk=sdk?.takeIf { it in setOf(1000,1001,1002,2000,2001,2002,2003,2004,2005,3000,3001,3002,3003,9000,9001,9002,9003,9004,9005,9006,9007) }
        val revoked=t.message=="SAMSUNG_PERMISSION_REVOKED"
        if(revoked || t.message=="SAMSUNG_PERMISSION_REQUIRED" || sdk==ErrorCode.ERR_NO_USER_PERMISSION || t is SecurityException) {
            val duringRead=revoked || responseReceived || stage!=HealthImportStage.PERMISSION
            return HealthImportFailure(HealthImportFault(
                if(duringRead)HealthImportCode.SAMSUNG_PERMISSION_REVOKED else HealthImportCode.SAMSUNG_PERMISSION_REQUIRED,
                stage,if(duringRead)HealthFailureReason.PERMISSION_REVOKED else HealthFailureReason.PERMISSION_ABSENT,
                HealthTaskResult.MISSING_PERMISSION,stopImport=duringRead,sdkCode=knownSdk))
        }
        val reason=when(sdk) {
            ErrorCode.ERR_UNSUPPORTED_OPERATION -> HealthFailureReason.SDK_UNSUPPORTED_OPERATION
            ErrorCode.ERR_INVALID_INPUT,ErrorCode.ERR_INVALID_UID -> HealthFailureReason.SDK_INVALID_INPUT
            ErrorCode.ERR_INVALID_CALLER,ErrorCode.ERR_ACCESS_CONTROL,ErrorCode.ERR_INVALID_PLATFORM_SIGNATURE,ErrorCode.ERR_CHILD_ACCOUNT_ACCESS -> HealthFailureReason.SDK_ACCESS_CONTROL
            ErrorCode.ERR_PLATFORM_NOT_INSTALLED,ErrorCode.ERR_OLD_VERSION_PLATFORM,ErrorCode.ERR_PLATFORM_DISABLED,ErrorCode.ERR_PLATFORM_NOT_INITIALIZED -> HealthFailureReason.SDK_UNAVAILABLE
            ErrorCode.ERR_CONNECTION_FAIL,ErrorCode.ERR_CONNECTION_TIMEOUT,ErrorCode.ERR_PLATFORM_DISCONNECTED,ErrorCode.ERR_INTERRUPTED -> HealthFailureReason.SDK_CONNECTION
            ErrorCode.ERR_DB_ERROR,ErrorCode.ERR_INVALID_ENCRYPTION_KEY,ErrorCode.ERR_INTERNAL_ERROR -> HealthFailureReason.SDK_DATABASE
            ErrorCode.ERR_OUT_OF_SPACE -> HealthFailureReason.SDK_OUT_OF_SPACE
            else -> when(t.message) {
                "SAMSUNG_RECORD_WITHOUT_UID","SAMSUNG_UPSERT_WITHOUT_DATA" -> HealthFailureReason.MISSING_UID
                "UNSUPPORTED_SAMSUNG_FIELD_TYPE" -> HealthFailureReason.UNSUPPORTED_FIELD
                "SAMSUNG_SERIES_REQUIRES_CHUNKING","SAMSUNG_ASSOCIATION_REQUIRES_CHUNKING" -> HealthFailureReason.SERIES_LIMIT
                "SAMSUNG_ASSOCIATION_PARENT_MISMATCH" -> HealthFailureReason.ASSOCIATION_MISMATCH
                "SAMSUNG_QUERY_TIMEZONE_CHANGED" -> HealthFailureReason.QUERY_TIMEZONE_CHANGED
                else -> if(t is IllegalArgumentException)HealthFailureReason.INVALID_ARGUMENT else HealthFailureReason.UNKNOWN
            }
        }
        val unavailable=reason in setOf(HealthFailureReason.SDK_UNSUPPORTED_OPERATION,HealthFailureReason.SDK_UNAVAILABLE)
        val code=when {
            unavailable -> HealthImportCode.SAMSUNG_NOT_AVAILABLE
            reason==HealthFailureReason.SDK_INVALID_INPUT -> HealthImportCode.SAMSUNG_REQUEST_ERROR
            else -> when(stage) {
                HealthImportStage.PERMISSION -> HealthImportCode.SAMSUNG_PERMISSION_CHECK_ERROR
                HealthImportStage.PREPARATION,HealthImportStage.REQUEST -> HealthImportCode.SAMSUNG_REQUEST_ERROR
                HealthImportStage.SDK_READ -> HealthImportCode.SAMSUNG_SDK_READ_ERROR
                HealthImportStage.SDK_RESPONSE -> HealthImportCode.SAMSUNG_SDK_RESPONSE_ERROR
                HealthImportStage.MAPPING -> HealthImportCode.SAMSUNG_MAPPING_ERROR
                HealthImportStage.PAGE_VALIDATION -> HealthImportCode.SAMSUNG_PAGE_VALIDATION_ERROR
                HealthImportStage.PAGE_ENCODING -> HealthImportCode.HEALTH_PAGE_ENCODING_ERROR
                else -> HealthImportCode.HEALTH_IMPORT_STATE_ERROR
            }
        }
        return HealthImportFailure(HealthImportFault(code,stage,reason,
            if(unavailable)HealthTaskResult.UNAVAILABLE else HealthTaskResult.SOURCE_ERROR,
            stopImport=reason in setOf(HealthFailureReason.SDK_ACCESS_CONTROL,HealthFailureReason.SDK_UNAVAILABLE,
                HealthFailureReason.SDK_CONNECTION,HealthFailureReason.SDK_DATABASE,HealthFailureReason.SDK_OUT_OF_SPACE,
                HealthFailureReason.QUERY_TIMEZONE_CHANGED) || stage==HealthImportStage.PERMISSION,
            sdkCode=knownSdk))
    }
}
