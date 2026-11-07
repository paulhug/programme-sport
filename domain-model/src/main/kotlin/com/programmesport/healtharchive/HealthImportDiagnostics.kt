package com.programmesport.healtharchive

import kotlinx.serialization.Serializable

/** Closed vocabulary only. Neither exception messages nor source IDs/tokens belong here. */
@Serializable enum class HealthImportStage {
    PREPARATION, PERMISSION, REQUEST, SDK_READ, SDK_RESPONSE, MAPPING,
    PAGE_VALIDATION, PAGE_ENCODING, STORAGE_READ, STORAGE_QUOTA,
    STORAGE_APPEND, STORAGE_CHUNKS, STORAGE_CURSOR, PUBLISH_STATE
}
@Serializable enum class HealthImportCode {
    SAMSUNG_PERMISSION_REQUIRED, SAMSUNG_PERMISSION_REVOKED, SAMSUNG_PERMISSION_CHECK_ERROR,
    SAMSUNG_REQUEST_ERROR, SAMSUNG_SDK_READ_ERROR, SAMSUNG_SDK_RESPONSE_ERROR,
    SAMSUNG_MAPPING_ERROR, SAMSUNG_PAGE_VALIDATION_ERROR, SAMSUNG_NOT_AVAILABLE,
    HEALTH_PAGE_VALIDATION_ERROR, HEALTH_PAGE_ENCODING_ERROR,
    HEALTH_STORAGE_READ_ERROR, HEALTH_STORAGE_APPEND_ERROR, HEALTH_STORAGE_QUOTA_ERROR,
    HEALTH_IMPORT_STATE_ERROR, HEALTH_IMPORT_UI_ERROR,
    HEALTH_CONNECT_PERMISSION_REQUIRED, HEALTH_CONNECT_SOURCE_ERROR, CHANGE_TOKEN_EXPIRED,
    HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED
}
@Serializable enum class HealthFailureReason {
    UNKNOWN, INVALID_ARGUMENT, PERMISSION_ABSENT, PERMISSION_REVOKED,
    SDK_INVALID_INPUT, SDK_UNSUPPORTED_OPERATION, SDK_ACCESS_CONTROL, SDK_UNAVAILABLE,
    SDK_CONNECTION, SDK_DATABASE, SDK_OUT_OF_SPACE, SDK_OTHER,
    MISSING_UID, UNSUPPORTED_FIELD, SERIES_LIMIT, RESPONSE_LIMIT, ASSOCIATION_MISMATCH,
    QUERY_TIMEZONE_CHANGED, CURSOR_CYCLE, PAGE_BYTES, PAGE_NODES, PAGE_COUNT, TASK_BUDGET,
    ARCHIVE_LIMIT, ENCODING, SQLITE_FULL, SQLITE_IO, SQLITE_CONSTRAINT, SQLITE_ERROR
}
@Serializable enum class HealthTaskResult {
    PENDING, SUCCESS, EMPTY, MISSING_PERMISSION, UNAVAILABLE, SOURCE_ERROR, LOCAL_ERROR
}
@Serializable data class HealthImportFault(val code: HealthImportCode, val stage: HealthImportStage,
    val reason: HealthFailureReason = HealthFailureReason.UNKNOWN,
    val result: HealthTaskResult = HealthTaskResult.SOURCE_ERROR,
    val stopImport: Boolean = false, val sdkCode: Int? = null) {
    init { require(result !in setOf(HealthTaskResult.PENDING,HealthTaskResult.SUCCESS,HealthTaskResult.EMPTY)) }
}

/** Intentionally no original cause: generic exception renderers must not leak SDK payloads. */
class HealthImportFailure(val fault: HealthImportFault) : IllegalStateException(fault.code.name)

@Serializable data class HealthTaskDiagnostic(val taskId: String, val page: Long,
    val stage: HealthImportStage = HealthImportStage.PREPARATION,
    val requestStarted: Boolean = false,
    val responseReceived: Boolean = false, val responseRecords: Int? = null,
    val mappingIndex: Int? = null, val fault: HealthImportFault? = null) {
    override fun toString() = "HealthTaskDiagnostic(REDACTED)"
}

val HealthImportTask.settled: Boolean get() = cursor?.complete==true || result!=HealthTaskResult.PENDING
val HealthImportTask.failed: Boolean get() = result in setOf(HealthTaskResult.MISSING_PERMISSION,
    HealthTaskResult.UNAVAILABLE,HealthTaskResult.SOURCE_ERROR,HealthTaskResult.LOCAL_ERROR)
val HealthImportTask.effectiveResult: HealthTaskResult get() =
    if(result==HealthTaskResult.PENDING && cursor?.complete==true)HealthTaskResult.SUCCESS else result
val HealthImportRun.partial: Boolean get() = tasks.any { it.failed }

val HealthImportTask.validResult: Boolean get() =
    (records==null || records>=0) && (deletions==null || deletions>=0) && requests>=responses && responses>=0 &&
        (result !in setOf(HealthTaskResult.SUCCESS,HealthTaskResult.EMPTY) || cursor?.complete==true) &&
        (!failed || cursor?.complete!=true && diagnostic?.fault?.result==result) &&
        (diagnostic==null || diagnostic.taskId==id && diagnostic.page>=1)
