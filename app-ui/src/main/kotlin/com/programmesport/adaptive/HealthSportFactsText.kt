package com.programmesport.adaptive

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

internal object HealthSportFactsText {
    private fun number(value: BigDecimal) = value.stripTrailingZeros().toPlainString().replace('.', ',')
    private fun <T> refused(read: HealthFacts.Read<T>) = "Santé — lecture refusée ${read.window.labelFr} : ${read.refusalFr.orEmpty()} ${read.suggestionFr.orEmpty()}"
    fun catalog(read: HealthFacts.Read<List<HealthSportFacts.FamilyState>>): String {
        val states = read.data ?: return refused(read)
        return buildString {
            appendLine("Santé — catalogue des ${states.size} familles sport Health Connect ${read.window.labelFr} (${read.zone.id}) :")
            states.forEach { entry -> appendLine("- ${entry.family.label} [${entry.family.type}] : " + when (entry.state) {
                HealthSportFacts.State.OBSERVATIONS -> "total journalier reçu ; ${entry.records} enregistrement(s) source dans la fenêtre."
                HealthSportFacts.State.IMPORTED_WITHOUT_USABLE_FACT -> "${entry.records} enregistrement(s) reçu(s), mesures à relire séparément ; aucune valeur inférée."
                HealthSportFacts.State.NOT_RECEIVED -> "aucun enregistrement Health Connect reçu dans cette fenêtre ; ce n’est pas une valeur zéro."
            }) }
            append(read.limitsFr)
        }
    }
    fun facts(read: HealthFacts.Read<HealthSportFacts.Facts>): String {
        val facts = read.data ?: return refused(read)
        return buildString {
            appendLine("Santé — ${facts.family.label} ${read.window.labelFr} (${read.zone.id}) :")
            if (facts.state == HealthSportFacts.State.NOT_RECEIVED)
                appendLine("Aucune mesure reçue dans cette fenêtre ; absence ≠ zéro. Cela ne prouve pas l’absence de mesure chez le fournisseur.")
            if (facts.state == HealthSportFacts.State.IMPORTED_WITHOUT_USABLE_FACT)
                appendLine("${facts.importedRecords} enregistrement(s) importé(s), mais aucun fait scalaire exploitable ou total journalier reçu pour cette lecture. Rien n’est estimé à partir du brut.")
            facts.daily.forEach { day ->
                append("- ${day.day} : ")
                val value = day.value
                if (value == null) append("total non reçu ; aucune valeur zéro ajoutée")
                else append("${number(BigDecimal.valueOf(value))} ${day.unit} — total journalier Health Connect reçu")
                append(" ; lecture fournisseur ${day.readAt}")
                val end = LocalDate.parse(day.day).plusDays(1).atStartOfDay(read.zone).toInstant()
                if (Instant.parse(day.readAt) < end) append(" ; journée encore incomplète à cette lecture")
                appendLine(".")
            }
            facts.series.forEach { series ->
                appendLine("- ${series.label}, source ${series.source}, unité ${series.unit} : ${series.count} observation(s) sur ${series.days} jour(s) avec mesure.")
                appendLine("  Dernière valeur reçue : ${number(series.latest.value)} ${series.unit} à ${series.latest.at.atZone(read.zone)} ; " +
                    "minimum observé ${number(series.minimum)}, maximum observé ${number(series.maximum)} ${series.unit}. Aucune moyenne entre producteurs.")
                if (series.providerRevised) appendLine("  Révision fournie par la source présente ; têtes canoniques relues.")
                if (series.restored > 0) appendLine("  ${series.restored} observation(s) restaurée(s) par ta correction.")
            }
            facts.exclusions?.let { if (it > 0) appendLine("$it observation(s) exclue(s) par toi, non comptée(s).") }
            append(read.limitsFr)
        }
    }
}
