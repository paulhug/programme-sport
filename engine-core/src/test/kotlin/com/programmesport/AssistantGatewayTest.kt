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

    private class Store:CloudBudgetStore {
        var state=CloudBudgetState()
        override fun read()=state
        override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean {
            if(state.revision!=expectedRevision) return false
            state=next;return true
        }
    }
    @Test fun `cloud requires durable budget and separate health consent across restarts`() {
        assertThrows(IllegalArgumentException::class.java) {
            AssistantGateway(clock).configureCloud(Long.MAX_VALUE,1,1000,setOf(endpoint))
        }
        val store=Store()
        val gateway=AssistantGateway(clock,CloudBudgetLedger(store,clock))
        gateway.configureCloud(Long.MAX_VALUE,1,1000,setOf(endpoint))
        val first=request(AssistantOperation.CLOUD,700)
        assertNull(gateway.approveReviewed(first,true))
        val permit=gateway.approveReviewed(first,true,healthCloudConsent=true)!!
        assertTrue(gateway.consume(first,permit))
        assertEquals(1,store.state.reservations.size)
        val restarted=AssistantGateway(clock,CloudBudgetLedger(store,clock))
        assertEquals(GatewayDecision.CLOUD_DISABLED,restarted.inspect(first))
        restarted.configureCloud(Long.MAX_VALUE,1,1000,setOf(endpoint))
        assertEquals(GatewayDecision.BUDGET_EXCEEDED,restarted.inspect(first))
        gateway.settle(permit,500)
        assertEquals(GatewayDecision.REQUIRE_SYSTEM_AUTH,restarted.inspect(first.copy(maximumCostMicros=500)))
    }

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
        val gateway = AssistantGateway(clock,CloudBudgetLedger(Store(),clock))
        val first = request(AssistantOperation.CLOUD, 700)
        assertNull(gateway.approveReviewed(first, true, healthCloudConsent=true))
        gateway.configureCloud(clock.millis() + 100_000, 3, 1000, setOf(endpoint))
        val p1 = gateway.approveReviewed(first, true, healthCloudConsent=true)!!
        val p2 = gateway.approveReviewed(first, true, healthCloudConsent=true)!!
        assertTrue(gateway.consume(first, p1))
        assertFalse(gateway.consume(first, p2))
        gateway.settle(p1, 500)
        assertEquals(GatewayDecision.BUDGET_EXCEEDED, gateway.inspect(first))
        assertEquals(GatewayDecision.REQUIRE_SYSTEM_AUTH, gateway.inspect(first.copy(maximumCostMicros = 500)))
        gateway.disableCloud()
        assertEquals(GatewayDecision.CLOUD_DISABLED, gateway.inspect(first))
    }
}
