package com.programmesport.adaptive

import com.programmesport.WeeklyBudgets
import kotlinx.coroutines.CancellationException

/** Publication uniquement après retour de transaction et relecture durable ; aucune copie optimiste de Settings. */
internal object WeeklyBudgetPersistence {
    sealed interface Outcome {
        data class Saved(val write: WeeklyBudgets.Write) : Outcome
        data class Refused(val reason: String) : Outcome
    }
    const val FAILED = "Enregistrement impossible : les temps disponibles n'ont pas été confirmés. Réessayez."
    const val CHANGED_AGAIN = "Les réglages ont changé pendant l'enregistrement. Relisez les temps disponibles."

    suspend fun confirm(expected: WeeklyBudgets.State, minutes: Map<Int, Int>?,
        write: suspend (WeeklyBudgets.State, Map<Int, Int>?) -> WeeklyBudgets.Write,
        read: suspend () -> WeeklyBudgets.State): Outcome = try {
        val result = write(expected, minutes)
        when {
            !result.accepted -> Outcome.Refused(result.reason ?: WeeklyBudgets.STALE)
            read() != result.after -> Outcome.Refused(CHANGED_AGAIN)
            else -> Outcome.Saved(result)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Outcome.Refused(FAILED)
    }
}
