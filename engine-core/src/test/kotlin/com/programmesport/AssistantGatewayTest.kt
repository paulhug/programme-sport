package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class AssistantGatewayTest {
    private val clock = Clock.fixed(Instant.parse("2026-09-19T12:00:00Z"), ZoneOffset.UTC)
    private val endpoint = "https://example.com/inference"
    private fun request(op: AssistantOperation, cost: Long = 0) = GatewayRequest(op,
        AssistantGateway.digest("synthetic fixture".toByteArray()), DataSensitivity.HEALTH, endpoint, cost)

    @Test fun `prompt cannot grant export permission and a reviewed permit cannot be replayed`() {
        val gateway = AssistantGateway(clock)
        val request = request(AssistantOperation.EXPORT)
        assertFalse(gateway.consume(request, null))
        assertNull(gateway.approveReviewed(request, false))
        val permit = gateway.approveReviewed(request, true)!!
        assertTrue(gateway.consume(request, permit))
        assertFalse(gateway.consume(request, permit))
    }

    @Test fun `changing data or destination invalidates authenticated permission`() {
        val gateway = AssistantGateway(clock)
        val request = request(AssistantOperation.EXPORT)
        val permit = gateway.approveReviewed(request, true)!!
        assertFalse(gateway.consume(request.copy(destination = "https://example.org/upload"), permit))
        assertFalse(gateway.consume(request, permit))
    }

    @Test fun `cloud remains off even with system authentication and requests reserve concurrent budget`() {
        val gateway = AssistantGateway(clock)
        val first = request(AssistantOperation.CLOUD, 700)
        assertNull(gateway.approveReviewed(first, true))
        gateway.configureCloud(clock.millis() + 100_000, 3, 1000, setOf(endpoint))
        val p1 = gateway.approveReviewed(first, true)!!
        val p2 = gateway.approveReviewed(first, true)!!
        assertTrue(gateway.consume(first, p1))
        assertFalse(gateway.consume(first, p2))
        gateway.settle(p1, 500)
        assertEquals(GatewayDecision.BUDGET_EXCEEDED, gateway.inspect(first))
        assertEquals(GatewayDecision.REQUIRE_SYSTEM_AUTH, gateway.inspect(first.copy(maximumCostMicros = 500)))
        gateway.disableCloud()
        assertEquals(GatewayDecision.CLOUD_DISABLED, gateway.inspect(first))
    }
}
