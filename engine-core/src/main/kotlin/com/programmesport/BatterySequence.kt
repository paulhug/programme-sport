package com.programmesport

/** Order and declared recovery share the persisted attempts; this owns no running timer. */
object BatterySequence {
    data class Check(val blockers: List<String>, val recoveryUntil: Long? = null)

    fun completedAt(result: BatteryResult, runs: List<BenchmarkRun>): Long =
        runs.firstOrNull { it.result?.id == result.result.id }?.finished
            ?.coerceAtLeast(result.attemptedAt ?: result.result.at) ?: result.result.at

    fun check(battery: AssessmentBattery, itemId: String, results: List<BatteryResult>,
              runs: List<BenchmarkRun>, now: Long): Check {
        val item = battery.items.singleOrNull { it.id == itemId }
            ?: return Check(listOf("Cette épreuve n’appartient plus à la batterie."))
        val previous = battery.items.filter { it.order < item.order }
        val done = results.filter { it.batteryId == battery.id && BenchmarkReducer.validResult(it.result) }
            .associateBy { it.itemId }
        val missing = previous.filter { it.id !in done }
        if (missing.isNotEmpty()) return Check(listOf(
            "Terminez ou corrigez d’abord l’épreuve ${missing.minOf { it.order }}. Un résultat manquant ou invalidé ne vaut pas zéro."))
        val last = previous.mapNotNull { done[it.id] }.maxOfOrNull { completedAt(it, runs) }
        val until = last?.let { it + item.restMinutesBefore * 60_000L }
        return Check(if (until != null && now < until) listOf(
            "Récupération prévue en cours : encore ${((until - now + 59_999) / 60_000)} minute(s) avant cette épreuve.")
            else emptyList(), until)
    }
}
