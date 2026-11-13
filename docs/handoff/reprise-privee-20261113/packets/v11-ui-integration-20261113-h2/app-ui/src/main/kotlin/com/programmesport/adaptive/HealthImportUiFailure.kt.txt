package com.programmesport.adaptive

import com.programmesport.healtharchive.*

/** A provider owns its Throwable's text, class and stack frames. Only closed categories
 * can cross into a technical log, including for a failure before a run exists.
 * The real fault's stage/reason/class stay available without copying its payload or cause. */
internal fun healthImportUiFailureLog(error:Throwable):String {
    val fault=(error as? HealthImportFailure)?.fault
    val stage=fault?.stage ?: HealthImportStage.PREPARATION
    val code=fault?.code ?: HealthImportCode.HEALTH_IMPORT_UI_ERROR
    val reason=fault?.reason ?: HealthFailureReason.UNKNOWN
    val exception=fault?.exceptionClass ?: healthExceptionClass(error)
    return "stage=${stage.name} code=${code.name} reason=${reason.name} exception=${exception.className} site=UI_ACTION"
}
