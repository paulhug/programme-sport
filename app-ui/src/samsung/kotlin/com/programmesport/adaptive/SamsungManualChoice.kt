package com.programmesport.adaptive

import kotlinx.serialization.json.*

/** Actual Samsung serializers/enums validate metadata, without a client or permissions call. */
internal fun samsungManualChoiceValid(value:JsonObject):Boolean = try {
    Json.decodeFromJsonElement(SamsungImportChoice.serializer(),value);true
} catch(_:Exception) {false}

internal fun samsungManualTicketValid(value:JsonObject):Boolean = try {
    Json.decodeFromJsonElement(SamsungManualTicket.serializer(),value);true
} catch(_:Exception) {false}
