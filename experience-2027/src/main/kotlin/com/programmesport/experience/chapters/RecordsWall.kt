package com.programmesport.experience.chapters

import com.programmesport.LoadKind
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.Lane
import com.programmesport.experience.timeline.LifeTimeline
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Une valeur qui a battu toutes les précédentes de la même famille, avec ce qu'elle a battu. */
data class RecordStep(val day: LocalDate, val value: Double, val valueFr: String, val detailFr: String?, val node: SelfNode?, val sessionId: String?)

enum class RecordFamily(val labelFr: String) { LOAD("Charge"), DISTANCE("Distance"), TEST("Test") }

/**
 * Un record du mur : sa valeur actuelle, son unité dite à part (chiffre géant, unité plus petite), sa date, sa source et
 * l'historique de ses améliorations. [history] commence par la **première référence** (jamais un record), puis chaque
 * amélioration ; le record actuel est la dernière. Une famille sans amélioration n'a pas de record.
 */
data class WallRecord(
    val id: String,
    val family: RecordFamily,
    val titleFr: String,
    /** Le protocole comparé : jamais deux protocoles différents dans la même ligne. */
    val protocolFr: String,
    val valueFr: String,
    val unitFr: String,
    val day: LocalDate,
    val detailFr: String?,
    val sourceFr: String,
    val node: SelfNode?,
    /** Séance guidée d'origine, pour sa signature si elle existe. */
    val sessionId: String?,
    val history: List<RecordStep>,
    val lowerIsBetter: Boolean = false,
) {
    val previous: RecordStep get() = history[history.size - 2]
    val improvements: Int get() = history.size - 1
    val descriptionFr: String
        get() = "$titleFr : record de $valueFr $unitFr le ${RecordsWall.DAY.format(day)}, ${if(lowerIsBetter) "en dessous de" else "au-dessus de"} ${previous.valueFr} $unitFr. " +
            "$improvements amélioration${if (improvements > 1) "s" else ""} depuis la première référence du ${RecordsWall.DAY.format(history.first().day)}. $sourceFr."
}

data class RecordsWallScene(val records: List<WallRecord>, val emptyFr: String?, val ruleFr: String)

/**
 * Le mur des records (DIRECTION-CLAUDE §8.3). Uniquement des faits du journal, avec des règles plus strictes que les
 * moments des chapitres pour qu'aucune ligne ne compare l'incomparable :
 * - **charges** : séances closes, même exercice **et** même façon de charger (barre, haltère par main, poids du corps
 *   lesté…), charge déclarée ; la première série n'est qu'une référence ;
 * - **distances** : par famille (course, marche, vélo, nage…), activités observées ;
 * - **tests** : même protocole, protocole respecté seulement, dans le sens du protocole (plus bas est mieux ou non).
 */
object RecordsWall {
    private val FR = Locale.FRENCH
    internal val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)
    const val RULE_FR = "Un record bat toutes les valeurs antérieures du même exercice et de la même façon de charger, de la même famille de sortie, " +
        "ou du même test au protocole respecté. La première valeur n'est qu'une référence, jamais un record."

    private fun num(v: Double) = java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString().replace('.',',')

    fun scene(w: SelfWorld): RecordsWallScene {
        val rows = com.programmesport.JournalNovelties.recordsWall(w.facts, w.sessions, w.tests, w.zone).rows
        val records = rows.filter { it.status == com.programmesport.RecordStatus.FIRST_MARK || it.status == com.programmesport.RecordStatus.BEATEN }
            .groupBy { it.kind to it.protocol }.values.mapNotNull { history ->
                val chain = history.sortedWith(compareBy({ it.at }, { it.sourceId }))
                if (chain.size < 2 || chain.last().status != com.programmesport.RecordStatus.BEATEN) return@mapNotNull null
                val first = chain.first()
                val top = chain.last()
                val family = when (top.kind) {
                    "STRENGTH" -> RecordFamily.LOAD
                    "DISTANCE" -> RecordFamily.DISTANCE
                    "TEST" -> RecordFamily.TEST
                    else -> return@mapNotNull null // pace remains available in P8, not mislabeled as distance
                }
                val set = w.sessions.flatMap { it.actual }.firstOrNull { it.id == top.sourceId }
                    ?: w.facts.flatMap { it.sets }.firstOrNull { it.id == top.sourceId }
                val kind = set?.load?.kind
                val lane = Lane.entries.firstOrNull { it.name == top.exerciseOrDiscipline }
                fun step(row: com.programmesport.RecordRow): RecordStep {
                    val session = w.sessions.firstOrNull { s -> s.finished != null && (s.id == row.sourceId || s.actual.any { it.id == row.sourceId }) }
                    val activity = w.facts.firstOrNull { a -> a.id == row.sourceId || a.sets.any { it.id == row.sourceId } }
                    val node = when {
                        row.kind == "TEST" -> SelfNode.Test(row.sourceId)
                        session != null && row.kind == "STRENGTH" -> SelfNode.SetRecord(session.id, row.sourceId)
                        session != null -> SelfNode.Session(session.id)
                        activity != null -> SelfNode.Activity(activity.id)
                        else -> null
                    }
                    val value = requireNotNull(row.value)
                    val formatted = if (family == RecordFamily.DISTANCE) java.math.BigDecimal.valueOf(value).movePointLeft(3).stripTrailingZeros().toPlainString().replace('.',',') else num(value)
                    return RecordStep(w.day(row.at), value, formatted, set?.reps?.let { "× $it" }, node, session?.id)
                }
                val steps = chain.map(::step)
                val last = steps.last()
                val title = when (family) {
                    RecordFamily.LOAD -> w.exerciseFr(top.exerciseOrDiscipline)
                    RecordFamily.DISTANCE -> "Plus longue sortie · ${(lane?.labelFr ?: top.exerciseOrDiscipline).lowercase(FR)}"
                    RecordFamily.TEST -> w.testFr(top.exerciseOrDiscipline)
                }
                val id = when (family) {
                    RecordFamily.LOAD -> "load-${top.exerciseOrDiscipline}" +
                        (if(rows.filter {it.kind=="STRENGTH" && it.exerciseOrDiscipline==top.exerciseOrDiscipline}.map {it.protocol}.distinct().size>1) "-${top.protocol}" else "") + "-${kind?.name}"
                    RecordFamily.DISTANCE -> "dist-${top.exerciseOrDiscipline}"
                    RecordFamily.TEST -> "test-${top.exerciseOrDiscipline}" + if(rows.filter {it.kind=="TEST" && it.exerciseOrDiscipline==top.exerciseOrDiscipline}.map {it.protocol}.distinct().size>1) "-${top.protocol}" else ""
                }
                val protocol = when (family) {
                    RecordFamily.LOAD -> when (kind) {
                        LoadKind.BAR_TOTAL -> "barre, charge totale"
                        LoadKind.PAIR -> "paire, charge par main"
                        LoadKind.MACHINE -> "machine"
                        LoadKind.BODYWEIGHT -> "poids du corps"
                        else -> kind?.name?.lowercase(FR).orEmpty()
                    } + " · " + top.protocol
                    RecordFamily.DISTANCE -> lane?.labelFr ?: top.exerciseOrDiscipline
                    RecordFamily.TEST -> "protocole ${w.testFr(top.exerciseOrDiscipline)}"
                }
                val lower = top.kind == "TEST" && top.protocol.endsWith("lower:true")
                WallRecord(id, family, title, protocol, last.valueFr,
                    when (family) { RecordFamily.DISTANCE -> "km"; RecordFamily.LOAD -> if(top.unit == "repetitions") "répétitions" else "kg"; RecordFamily.TEST -> w.pack?.tests?.find { it.id == top.exerciseOrDiscipline }?.unit.orEmpty() },
                    last.day, if(lower) "plus bas est meilleur" else last.detailFr,
                    when(family) { RecordFamily.LOAD -> "Journal · charge déclarée"; RecordFamily.DISTANCE -> "Distance enregistrée"; RecordFamily.TEST -> "Test enregistré · protocole respecté" },
                    last.node, last.sessionId, steps, lower)
            }.sortedWith(compareByDescending<WallRecord> { it.day }.thenBy { it.titleFr })
        val empty = when {
            records.isNotEmpty() -> null
            w.facts.isEmpty() && w.tests.isEmpty() && w.sessions.isEmpty() -> "Ton journal est vide : aucun record ne s'invente. Le premier sera une référence, le suivant qui la dépasse un record."
            else -> "Aucun record pour l'instant : chaque exercice, sortie ou test a sa référence, aucune n'a encore été dépassée."
        }
        return RecordsWallScene(records, empty, RULE_FR)
    }
}
