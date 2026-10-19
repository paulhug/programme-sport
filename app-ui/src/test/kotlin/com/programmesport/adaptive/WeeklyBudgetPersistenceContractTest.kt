package com.programmesport.adaptive

import com.programmesport.WeeklyBudgets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** Contrat du reçu UI ; ces doubles ne prétendent pas qualifier Room. */
class WeeklyBudgetPersistenceContractTest {
    private val before = WeeklyBudgets.State("revision-a", null)
    private val after = WeeklyBudgets.State("revision-b", mapOf(2 to 45))
    private val written = WeeklyBudgets.Write(before, after, true, null)
    @Test fun successRequiresCommitThenDurableReadInThatOrder() = runBlocking {
        val phases = mutableListOf<String>()
        val result = WeeklyBudgetPersistence.confirm(before, after.minutes,
            { expected, minutes -> assertEquals(before, expected); assertEquals(after.minutes, minutes); phases += "commit"; written },
            { assertEquals(listOf("commit"), phases); phases += "read"; after })
        assertEquals(listOf("commit", "read"), phases)
        assertEquals(WeeklyBudgetPersistence.Outcome.Saved(written), result)
    }
    @Test fun storageFailureNeverBecomesSuccess() = runBlocking {
        val result = WeeklyBudgetPersistence.confirm(before, after.minutes,
            { _, _ -> throw java.io.IOException("SYNTHETIC") }, { fail("Lecture après échec"); before })
        assertEquals(WeeklyBudgetPersistence.Outcome.Refused(WeeklyBudgetPersistence.FAILED), result)
    }
    @Test fun readFailureAfterCommitIsNotReportedAsConfirmed() = runBlocking {
        val result = WeeklyBudgetPersistence.confirm(before, after.minutes, { _, _ -> written }, { throw java.io.IOException("SYNTHETIC") })
        assertEquals(WeeklyBudgetPersistence.Outcome.Refused(WeeklyBudgetPersistence.FAILED), result)
    }
    @Test fun concurrentRevisionAfterCommitIsNotReportedAsTheConfirmedState() = runBlocking {
        val result = WeeklyBudgetPersistence.confirm(before, after.minutes, { _, _ -> written }, { after.copy(revision = "revision-c") })
        assertEquals(WeeklyBudgetPersistence.Outcome.Refused(WeeklyBudgetPersistence.CHANGED_AGAIN), result)
    }
    @Test fun refusalDoesNotReadOrShowSuccess() = runBlocking {
        val result = WeeklyBudgetPersistence.confirm(before, after.minutes,
            { _, _ -> WeeklyBudgets.Write(after, after, false, WeeklyBudgets.STALE) }, { fail("Lecture après refus"); after })
        assertEquals(WeeklyBudgetPersistence.Outcome.Refused(WeeklyBudgets.STALE), result)
    }
    @Test fun cancellationIsPropagated() = runBlocking {
        try {
            WeeklyBudgetPersistence.confirm(before, after.minutes, { _, _ -> throw CancellationException("SYNTHETIC") }, { after })
            fail("Annulation masquée")
        } catch (_: CancellationException) { }
    }
}
