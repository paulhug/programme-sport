package com.programmesport

import java.time.Instant
import java.time.ZoneId

/**
 * Périodes Corps (P8) projetées vers les fenêtres de DigitalBody, sans recopier l'écran.
 *
 * Types lus, non fusionnés, fichier
 * `experience-2027/src/main/kotlin/com/programmesport/experience/body/DigitalBody.kt` :
 * présent sur #165 (`9e118f18`), #207 (`3de621ee`, fichier identique) et #209 (`93b2371d`,
 * fichier identique). L'écran `app-ui/.../DigitalBody2027.kt` n'est pas copié.
 * #209 modifie cet écran de 22 lignes ; les types de fenêtre, non.
 *
 * [BodyWindow] y est `from` inclus, `until` exclus. [BodySpan.MONTH] y vaut 30 jours glissants,
 * pas un mois civil. Une période P8 reste donc `CIVIL_MONTH`, même quand le mois a 30 jours.
 * Aucun mois sans source. Aucune interpolation. Aucune scène dessinée.
 */
object DigitalBodyPeriods {
    const val SOURCE_COMMIT_165 = "9e118f188d91b67e30a3d5c1f2bf785ef6e720ca"
    const val SOURCE_COMMIT_207 = "3de621ee5ac8171fd765c02c86a8ad5929c5c6b7"
    const val SOURCE_COMMIT_209 = "93b2371d1bc0e606c1b242e3ec2964adce0ef86d"
    const val TYPE_FILE = "experience-2027/src/main/kotlin/com/programmesport/experience/body/DigitalBody.kt"
    const val BODY_SPAN_MONTH_DAYS = 30L

    fun adapt(years: BodyYears): List<DigitalBodyWindowSlot> {
        check(!years.interpolated) { "Une année interpolée ne se projette pas." }
        return years.months.map { month ->
            require(month.sources.isNotEmpty()) { "Mois sans source : ${month.yearMonth}" }
            require(month.sceneKey == "period:${month.from}/${month.until}")
            val zone = ZoneId.of(month.zoneId)
            val fromDate = Instant.ofEpochMilli(month.from).atZone(zone).toLocalDate()
            val untilDate = Instant.ofEpochMilli(month.until).atZone(zone).toLocalDate()
            DigitalBodyWindowSlot(
                sceneKey = month.sceneKey,
                zoneId = month.zoneId,
                yearMonth = month.yearMonth,
                fromInclusive = fromDate.toString(),
                untilExclusive = untilDate.toString(),
                fromMillis = month.from,
                untilMillis = month.until,
                spanCode = "CIVIL_MONTH",
                bodySpanMonthDays = BODY_SPAN_MONTH_DAYS,
                matchesBodySpanMonth = false,
                sourceCount = month.sources.size,
                interpolated = false,
                fromIncluded = true,
                untilIncluded = false,
            )
        }
    }
}

data class DigitalBodyWindowSlot(
    val sceneKey: String,
    val zoneId: String,
    val yearMonth: String,
    val fromInclusive: String,
    val untilExclusive: String,
    val fromMillis: Long,
    val untilMillis: Long,
    val spanCode: String,
    val bodySpanMonthDays: Long,
    val matchesBodySpanMonth: Boolean,
    val sourceCount: Int,
    val interpolated: Boolean,
    val fromIncluded: Boolean,
    val untilIncluded: Boolean,
)
