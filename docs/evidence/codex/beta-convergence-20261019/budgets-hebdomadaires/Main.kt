package com.programmesport.adaptive

import com.programmesport.experience.planning.*
import com.programmesport.WeeklyBudgets as DomainBudgets
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.ZoneId

fun main() = runBlocking {
    var tests = 0
    fun pass(name: String, block: () -> Unit) { block(); tests++; println("OK $name") }
    pass("sept jours inconnus, jamais zéro") {
        val s = WeeklyBudgets.section(WeeklyBudget2027())
        check(s.rows.map { it.dayIso } == (1..7).toList())
        check(s.rows.all { !it.declared && it.valueFr == "Non renseigné" })
    }
    pass("intention carte entière, brouillon séparé et confirmation") {
        val saved = WeeklyBudget2027(mapOf(1 to 30))
        val d = BudgetDraft(saved).set(2,45).set(4,60)
        check(saved.minutesByDay == mapOf(1 to 30))
        check(WeeklyBudgets.save(d)!!.budget.minutesByDay == mapOf(1 to 30,2 to 45,4 to 60))
        check(WeeklyBudgets.confirm(d)!!.changesFr.size == 2)
        check(WeeklyBudgets.save(BudgetDraft(saved)) == null)
        check(WeeklyBudgets.rows(d)[1].accessibilityFr == "Mardi, 45 minutes, modifié, non enregistré")
    }
    pass("bornes et effacement du dernier jour") {
        listOf("0","9","181","-2","1.5","").forEach { check(WeeklyBudgets.parse(it) is BudgetEntry.Invalid) }
        listOf("10","45","180").forEach { check(WeeklyBudgets.parse(it) is BudgetEntry.Valid) }
        check(WeeklyBudgets.save(BudgetDraft(WeeklyBudget2027(mapOf(2 to 45))).clear(2))!!.budget.minutesByDay.isEmpty())
    }
    pass("budget du vrai dimanche civil aux deux transitions Paris") {
        val zone = ZoneId.of("Europe/Paris")
        listOf("2026-10-25", "2027-03-28").forEach { date ->
            val at = LocalDate.parse(date).atTime(0,30).atZone(zone).toInstant().toEpochMilli()
            check(WeeklyBudgets.fitsFr(45,at,zone) == "Tient dans vos 45 min du dimanche")
            check(WeeklyBudgets.fitsFr(null,at,zone) == null)
        }
    }
    pass("validation atomique et conservation des autres réglages") {
        val old = com.programmesport.Settings(theme="dark",timeZoneId="Europe/Paris",weeklyMinutes=mapOf(1 to 30))
        val refused = DomainBudgets.replace(old,mapOf(2 to 45,3 to 9))
        check(!refused.receipt.accepted && refused.settings === old)
        val next = DomainBudgets.replace(old,mapOf(2 to 45,4 to 60))
        check(next.receipt.accepted && next.settings == old.copy(weeklyMinutes=mapOf(2 to 45,4 to 60)))
        check(DomainBudgets.replace(next.settings,emptyMap()).settings == old.copy(weeklyMinutes=null))
        check(DomainBudgets.replace(next.settings,next.settings.weeklyMinutes).receipt.before == next.receipt.after)
    }
    val before = DomainBudgets.State("a",null)
    val after = DomainBudgets.State("b",mapOf(2 to 45))
    val write = DomainBudgets.Write(before,after,true,null)
    val phases = mutableListOf<String>()
    val success = WeeklyBudgetPersistence.confirm(before,after.minutes,
        { _, _ -> phases += "commit"; write }, { check(phases == listOf("commit")); phases += "read"; after })
    pass("succès seulement après commit puis relecture") { check(success == WeeklyBudgetPersistence.Outcome.Saved(write) && phases == listOf("commit","read")) }
    val failed = WeeklyBudgetPersistence.confirm(before,after.minutes,{_,_->throw java.io.IOException("SYNTHETIC")},{error("lecture après échec")})
    pass("panne écriture sans faux succès") { check(failed == WeeklyBudgetPersistence.Outcome.Refused(WeeklyBudgetPersistence.FAILED)) }
    val readFailed = WeeklyBudgetPersistence.confirm(before,after.minutes,{_,_->write},{throw java.io.IOException("SYNTHETIC")})
    pass("panne relecture sans reçu confirmé") { check(readFailed is WeeklyBudgetPersistence.Outcome.Refused) }
    val changed = WeeklyBudgetPersistence.confirm(before,after.minutes,{_,_->write},{after.copy(revision="c")})
    pass("concurrence après commit détectée") { check(changed == WeeklyBudgetPersistence.Outcome.Refused(WeeklyBudgetPersistence.CHANGED_AGAIN)) }
    var cancelled=false
    try { WeeklyBudgetPersistence.confirm(before,after.minutes,{_,_->throw CancellationException()},{after}) } catch(_:CancellationException) { cancelled=true }
    pass("annulation coroutine propagée") { check(cancelled) }
    println("$tests contre-épreuves Kotlin autonomes réussies. Ni Gradle, ni JUnit, ni Room, ni Compose exécutés.")
}
