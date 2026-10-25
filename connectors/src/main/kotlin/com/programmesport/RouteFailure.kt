package com.programmesport

/** Stable code for Codex to show. The French message is already specific; the code does not change. */
enum class RouteFailureCode {
    PAS_DE_RESEAU,
    SERVICE_INDISPONIBLE,
    PAS_DE_CHEMIN_PROCHE,
    DISTANCE_INATTEIGNABLE,
    CONSENTEMENT_ABSENT,
    HORS_COUVERTURE,
}

class RouteFailure(val code: RouteFailureCode, message: String) : IllegalStateException(message) {
    companion object {
        /** Also classifies the exceptions this engine already threw before the code existed. */
        fun codeOf(error: Throwable): RouteFailureCode = when (error) {
            is RouteFailure -> error.code
            is MapServiceUnavailable -> RouteFailureCode.SERVICE_INDISPONIBLE
            is java.io.IOException -> RouteFailureCode.PAS_DE_RESEAU
            else -> RouteFailureCode.PAS_DE_CHEMIN_PROCHE
        }
    }
}
