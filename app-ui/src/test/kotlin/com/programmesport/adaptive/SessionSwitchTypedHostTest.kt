package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.training.*
import org.junit.Assert.*
import org.junit.Test

/** Vrais moteurs et adaptation hôte ; aucune persistance ni charge inventée. */
class SessionSwitchTypedHostTest {
    private val pack = ContentPack.load()
    private val now = 1_792_339_200_000L
    private val facts = OnDemandLocalFacts(storedEquipment = pack.equipment.map { it.copy(confirmed = true) })
    @Test fun inventoryAndSessionEquipmentNeverCountAsPunctualConfirmation() {
        for (kind in listOf(SessionKind.SWIM, SessionKind.BIKE)) {
            val view = SessionChange.consult(pack, facts, now, kind, 45, false)
            assertFalse(view.confirmationAllowed())
            assertTrue(view.confirmationNotes().isEmpty())
            assertNull(SessionChange.accept(view, now).consultation.started)
            val bridge = SessionSwitchBinding.bridge(pack, facts, view, now)
            assertTrue(bridge.report.confirmations.isEmpty())
            if (bridge.plan != null) assertTrue(bridge.confirmation.missingBeforeStart.isNotEmpty())
        }
    }
    @Test fun proofComesOnlyFromConfirmedChoiceAndDoesNotSelectEquipment() {
        val choice = SwitchChoice(sport = "swim", confirmed = true)
        val pool = SessionSwitchBinding.proof(choice, SessionKind.SWIM)
        assertTrue(pool.supervisedPool)
        assertFalse(pool.indoorBike)
        assertNull(choice.equipment)
        assertTrue(choice.onSite.isEmpty())
        assertFalse(SessionSwitchBinding.proof(choice.copy(confirmed = null), SessionKind.SWIM).supervisedPool)
        assertFalse(SessionSwitchBinding.proof(choice.copy(confirmed = false), SessionKind.SWIM).supervisedPool)
    }
    @Test fun provenPoolDoesNotMakeUnavailableEquipmentAcceptable() {
        val absent = facts.copy(storedEquipment = pack.equipment.map { it.copy(confirmed = false) })
        val view = SessionChange.consult(pack, absent, now, SessionKind.SWIM, 45, false)
            .copy(confirmationProof = OnDemandTypedAdapter.SessionProof(supervisedPool = true))
        val bridge = SessionSwitchBinding.bridge(pack, absent, view, now)
        assertNull(bridge.plan)
        assertTrue(bridge.report.confirmations.isEmpty())
        assertNull(SessionChange.accept(view, now).consultation.started)
    }
    @Test fun realCatalogKeepsEveryRunFlavorAndRequiresAnExplicitBikeContinue() {
        val catalog = SessionSwitchBinding.catalog(pack, facts, now)
        val run = catalog.single { it.option.id == "run" }
        assertEquals(RunSessionsOnDemand.Kind.entries.size, run.types.size)
        val bike = catalog.single { it.option.id == "bike" }
        assertFalse(bike.confirmation!!.preChecked)
        val selected = SessionSwitch.pickSport(catalog, "bike")
        assertNull(selected.confirmed)
    }
}
