package com.programmesport.experience.outdoor

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/*
 * Univers Outdoor 2027 — ce que l'écran montre au premier regard, calculé seulement à partir de ce que la personne a
 * déclaré (états des journées, parcours rattachés, matériel coché) et de ce que le moteur a reçu (altitudes du maillage).
 * Aucune distance, durée ni altitude n'est ajoutée ici : les phrases de faits restent celles d'[Expedition2027].
 */

/** Où en est une expédition, d'après les seuls états déclarés de ses journées. */
enum class ExpeditionPhase { PREPARATION, ONGOING, ENDED }

/** La carte d'une expédition sur l'accueil de l'univers. */
data class ExpeditionCard2027(
    val id: String,
    val name: String,
    val kindFr: String,
    val phase: ExpeditionPhase,
    val phaseFr: String,
    /** Un état par journée, dans l'ordre : la bande de progression. */
    val statuses: List<DayStatus>,
    /** « 1 réalisée · 1 commencée · 2 prévues ». */
    val progressFr: String,
    /** « 3 journées sur 4 avec un parcours ». */
    val routesFr: String,
    /** La prochaine journée à vivre (commencée, sinon la première prévue) ; null quand il n'en reste pas. */
    val nextFr: String?,
)

data class UniverseHome2027(
    val ongoing: List<ExpeditionCard2027>,
    val preparing: List<ExpeditionCard2027>,
    val ended: List<ExpeditionCard2027>,
) {
    val isEmpty get() = ongoing.isEmpty() && preparing.isEmpty() && ended.isEmpty()
}

/** Un mois du carnet ; [titleFr] « Juillet 2027 », ou « Date inconnue » pour les sorties sans horodatage. */
data class JournalMonth2027(val key: String, val titleFr: String, val lines: List<TimelineLine>)

/** La légende du relief : les altitudes réellement reçues par le maillage affiché, rien d'autre. */
data class ReliefLegend2027(val minM: Int, val maxM: Int, val textFr: String)

object OutdoorUniverseScenes2027 {
    private val ENDED = setOf(DayStatus.DONE, DayStatus.SKIPPED, DayStatus.INTERRUPTED)
    private val FR = Locale.FRANCE

    fun phase(exp: Expedition): ExpeditionPhase = when {
        exp.days.isEmpty() || exp.days.all { it.status == DayStatus.PLANNED } -> ExpeditionPhase.PREPARATION
        exp.days.all { it.status in ENDED } -> ExpeditionPhase.ENDED
        else -> ExpeditionPhase.ONGOING
    }

    fun phaseFr(phase: ExpeditionPhase) = when (phase) {
        ExpeditionPhase.PREPARATION -> "En préparation"
        ExpeditionPhase.ONGOING -> "En cours"
        ExpeditionPhase.ENDED -> "Terminée"
    }

    /** Les comptes non nuls, dans l'ordre du voyage : réalisées, commencées, interrompues, non effectuées, prévues. */
    fun progressFr(statuses: List<DayStatus>): String {
        if (statuses.isEmpty()) return "Aucune journée"
        val order = listOf(DayStatus.DONE, DayStatus.STARTED, DayStatus.INTERRUPTED, DayStatus.SKIPPED, DayStatus.PLANNED)
        return order.mapNotNull { s ->
            val n = statuses.count { it == s }
            if (n == 0) null else "$n " + when (s) {
                DayStatus.DONE -> if (n > 1) "réalisées" else "réalisée"
                DayStatus.STARTED -> if (n > 1) "commencées" else "commencée"
                DayStatus.INTERRUPTED -> if (n > 1) "interrompues" else "interrompue"
                DayStatus.SKIPPED -> if (n > 1) "non effectuées" else "non effectuée"
                DayStatus.PLANNED -> if (n > 1) "prévues" else "prévue"
            }
        }.joinToString(" · ")
    }

    fun daysFr(n: Int) = if (n > 1) "$n journées" else "$n journée"

    fun card(exp: Expedition): ExpeditionCard2027 {
        val phase = phase(exp)
        val withRoute = exp.days.count { it.routeId != null }
        val next = exp.days.withIndex().firstOrNull { it.value.status == DayStatus.STARTED }
            ?: exp.days.withIndex().firstOrNull { it.value.status == DayStatus.PLANNED }
        return ExpeditionCard2027(
            id = exp.id,
            name = exp.name,
            kindFr = Expedition2027.kindFr(exp.kind),
            phase = phase,
            phaseFr = phaseFr(phase),
            statuses = exp.days.map { it.status },
            progressFr = progressFr(exp.days.map { it.status }),
            routesFr = "$withRoute ${if (exp.days.size > 1) "journées" else "journée"} sur ${exp.days.size} avec un parcours",
            nextFr = next?.let { (i, d) -> (if (d.status == DayStatus.STARTED) "En cours : " else "Prochaine : ") + "journée ${i + 1} · ${d.title}" },
        )
    }

    /** L'accueil : en cours d'abord, puis en préparation, puis les souvenirs ; chaque groupe du plus récent au plus ancien. */
    fun home(expeditions: List<Expedition>): UniverseHome2027 {
        val sorted = expeditions.sortedByDescending { it.updatedAt }.map(::card)
        return UniverseHome2027(
            sorted.filter { it.phase == ExpeditionPhase.ONGOING },
            sorted.filter { it.phase == ExpeditionPhase.PREPARATION },
            sorted.filter { it.phase == ExpeditionPhase.ENDED },
        )
    }

    /** « 12 juil. 2027 » dans le fuseau donné ; null sans horodatage. */
    fun dateFr(atMillis: Long?, zone: ZoneId): String? =
        atMillis?.let { DateTimeFormatter.ofPattern("d MMM yyyy", FR).format(Instant.ofEpochMilli(it).atZone(zone)) }

    /** Le carnet par mois, dans l'ordre déjà chronologique de [AdventureBook2027.timeline] ; les sorties sans date à la fin. */
    fun months(lines: List<TimelineLine>, zone: ZoneId): List<JournalMonth2027> {
        val dated = lines.filter { it.atMillis != null }.groupBy { line ->
            val z = Instant.ofEpochMilli(line.atMillis!!).atZone(zone)
            "%04d-%02d".format(z.year, z.monthValue)
        }.map { (key, items) ->
            val z = Instant.ofEpochMilli(items.first().atMillis!!).atZone(zone)
            JournalMonth2027(key, DateTimeFormatter.ofPattern("LLLL yyyy", FR).format(z).replaceFirstChar { it.titlecase(FR) }, items)
        }
        val undated = lines.filter { it.atMillis == null }
        return dated + listOfNotNull(undated.takeIf { it.isNotEmpty() }?.let { JournalMonth2027("sans-date", "Date inconnue", it) })
    }

    /** « 1 sortie vécue » / « 3 sorties vécues ». */
    fun livedFr(n: Int) = when (n) {
        0 -> "Aucune sortie vécue pour l'instant"
        1 -> "1 sortie vécue"
        else -> "$n sorties vécues"
    }

    fun countFr(n: Int, one: String, many: String, none: String) = when (n) {
        0 -> none
        1 -> "1 $one"
        else -> "$n $many"
    }

    /** Le matériel coché : un compte, jamais une promesse de suffisance. */
    fun gearFr(exp: Expedition): String {
        val packed = exp.gear.count { it.packed }
        return if (exp.gear.isEmpty()) "Aucun objet déclaré. Une liste ne serait de toute façon pas suffisante."
        else "$packed pris sur ${exp.gear.size}. Cette liste n'est pas suffisante."
    }

    /** Les altitudes extrêmes des sommets du maillage, telles que reçues ; null sans maillage. */
    fun legend(model: TerrainModel): ReliefLegend2027? {
        val zs = model.vertices.map { it.zM }.filter { it.isFinite() }
        if (zs.isEmpty()) return null
        val lo = zs.min().roundToInt()
        val hi = zs.max().roundToInt()
        val text = if (lo == hi) "Altitude reçue : ${metres(lo)}. Les zones sans altitude restent vides."
        else "Altitudes reçues : ${metres(lo)} à ${metres(hi)}. Les zones sans altitude restent vides."
        return ReliefLegend2027(lo, hi, text)
    }

    fun metres(m: Int): String = "%,d m".format(FR, m).replace('\u202F', '\u00A0')
}
