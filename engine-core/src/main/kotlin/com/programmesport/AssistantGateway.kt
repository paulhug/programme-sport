package com.programmesport

import java.security.MessageDigest
import java.time.Clock
import java.util.UUID

enum class AssistantOperation { READ_LOCAL, NAVIGATE, ANALYSE_LOCAL, WRITE_LOCAL, EXPORT, DELETE, CLOUD }
enum class DataSensitivity { PUBLIC, PERSONAL, HEALTH, MEDICAL }

/** Supplied by trusted application code, never deserialized from model output. */
data class GatewayRequest(
    val operation: AssistantOperation,
    val payloadDigest: String,
    val sensitivity: DataSensitivity,
    val destination: String? = null,
    val maximumCostMicros: Long = 0,
) {
    init {
        require(payloadDigest.matches(Regex("[0-9a-f]{64}")))
        require(maximumCostMicros >= 0)
    }
}

enum class GatewayDecision { ALLOW_LOCAL, REQUIRE_REVIEW, REQUIRE_SYSTEM_AUTH, CLOUD_DISABLED, DESTINATION_BLOCKED, BUDGET_EXCEEDED }

/** No network client, database mutator, prompt permissions or model-supplied authority. */
class AssistantGateway(private val clock: Clock = Clock.systemUTC(), private val cloudBudget: CloudBudgetLedger? = null) {
    class Permit internal constructor(internal val id: String)
    private data class Approval(val request: GatewayRequest, val expires: Long)
    private val approvals = mutableMapOf<String, Approval>()
    private var cloudUntil = 0L
    private var cloudRequests = 0
    private val reservations = mutableMapOf<String, String>()
    private var destinations = emptySet<String>()

    @Synchronized fun configureCloud(until: Long, requests: Int, monthlyBudgetMicros: Long, allowedDestinations: Set<String>) {
        require(requests >= 0 && monthlyBudgetMicros >= 0)
        require(allowedDestinations.all { it.matches(Regex("https://[a-z0-9.-]+(?::443)?/[^?#]*")) })
        requireNotNull(cloudBudget) {"Un registre durable est requis avant toute activation cloud."}.setCeiling(monthlyBudgetMicros)
        cloudUntil = until
        cloudRequests = requests
        destinations = allowedDestinations.toSet()
        approvals.clear()
    }

    @Synchronized fun disableCloud() {
        cloudUntil = 0; cloudRequests = 0; approvals.clear()
    }

    @Synchronized fun inspect(request: GatewayRequest): GatewayDecision {
        return when (request.operation) {
            AssistantOperation.READ_LOCAL, AssistantOperation.NAVIGATE, AssistantOperation.ANALYSE_LOCAL -> GatewayDecision.ALLOW_LOCAL
            AssistantOperation.WRITE_LOCAL -> GatewayDecision.REQUIRE_REVIEW
            AssistantOperation.DELETE, AssistantOperation.EXPORT -> GatewayDecision.REQUIRE_SYSTEM_AUTH
            AssistantOperation.CLOUD -> when {
                cloudBudget == null || clock.millis() >= cloudUntil || cloudRequests == 0 -> GatewayDecision.CLOUD_DISABLED
                request.destination !in destinations -> GatewayDecision.DESTINATION_BLOCKED
                !hasBudget(request.maximumCostMicros) -> GatewayDecision.BUDGET_EXCEEDED
                request.sensitivity != DataSensitivity.PUBLIC -> GatewayDecision.REQUIRE_SYSTEM_AUTH
                else -> GatewayDecision.REQUIRE_REVIEW
            }
        }
    }

    private fun hasBudget(maximum:Long): Boolean = runCatching {
        val state=requireNotNull(cloudBudget).snapshot()
        val reserved=state.reservations.values.fold(0L) {a,r->Math.addExact(a,r.maximumMicros)}
        maximum<=Math.subtractExact(Math.subtractExact(state.ceilingMicros,state.spentMicros),reserved)
    }.getOrDefault(false)

    /** Application calls this ONLY after its separate review/system-auth callback. Not a tool. */
    @Synchronized fun approveReviewed(request: GatewayRequest, systemAuthenticated: Boolean, healthCloudConsent: Boolean = false): Permit? {
        val decision = inspect(request)
        if (decision !in setOf(GatewayDecision.REQUIRE_REVIEW, GatewayDecision.REQUIRE_SYSTEM_AUTH)) return null
        if (decision == GatewayDecision.REQUIRE_SYSTEM_AUTH && !systemAuthenticated) return null
        if(request.operation==AssistantOperation.CLOUD && request.sensitivity in setOf(DataSensitivity.HEALTH,DataSensitivity.MEDICAL) && !healthCloudConsent) return null
        val permit = Permit(UUID.randomUUID().toString())
        approvals[permit.id] = Approval(request, clock.millis() + 60_000)
        return permit
    }

    /** Atomic, one use, bound to exact data, destination, action, sensitivity and cost ceiling. */
    @Synchronized fun consume(request: GatewayRequest, permit: Permit?): Boolean {
        val decision = inspect(request)
        if (decision == GatewayDecision.ALLOW_LOCAL) return true
        val approved = permit?.let { approvals.remove(it.id) } ?: return false
        if (approved.request != request || clock.millis() >= approved.expires) return false
        if (decision !in setOf(GatewayDecision.REQUIRE_REVIEW, GatewayDecision.REQUIRE_SYSTEM_AUTH)) return false
        if (request.operation == AssistantOperation.CLOUD) {
            val reservation=runCatching {requireNotNull(cloudBudget).reserve(request.maximumCostMicros)}.getOrNull() ?: return false
            cloudRequests--
            reservations[permit.id] = reservation
        }
        return true
    }

    /** The transport must enforce this reserved maximum before submitting any paid request. */
    @Synchronized fun settle(permit: Permit, actualCostMicros: Long) {
        val reservation=reservations[permit.id] ?: error("Unknown reservation")
        requireNotNull(cloudBudget).settle(reservation,actualCostMicros)
        reservations.remove(permit.id)
    }

    companion object {
        fun digest(payload: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(payload)
            .joinToString("") { "%02x".format(it) }
    }
}
