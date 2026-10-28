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
        get() = "$titleFr : record de $valueFr $unitFr le ${RecordsWall.DAY.format(day)}, au-dessus de ${previous.valueFr} $unitFr. " +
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

    private fun num(v: Double) = if (v == Math.rint(v)) v.toLong().toString() else "%.1f".format(FR, v)

    /** Tare inconnue, matériel inconnu ou élastique : la charge déclarée ne se compare pas d'une séance à l'autre. */
    private val UNCOMPARABLE = setOf(LoadKind.ADDED_UNKNOWN_TARE, LoadKind.EQUIPMENT_UNKNOWN, LoadKind.BAND)

    private fun km(m: Double) = LifeTimeline.distanceFr(m).removeSuffix(" km")

    private fun loadKindFr(k: LoadKind) = when (k) {
        LoadKind.BODYWEIGHT -> "poids du corps"
        LoadKind.BAR_TOTAL -> "barre, charge totale"
        LoadKind.PAIR -> "paire, charge par main"
        LoadKind.OBJECT -> "objet"
        LoadKind.MACHINE -> "machine"
        LoadKind.BODYWEIGHT_PLUS -> "poids du corps lesté"
        else -> k.name.lowercase(FR).replace('_', ' ')
    }

    fun scene(w: SelfWorld): RecordsWallScene {
        val out = loads(w) + distances(w) + tests(w)
        val sorted = out.sortedWith(compareByDescending<WallRecord> { it.day }.thenBy { it.titleFr })
        val empty = when {
            sorted.isNotEmpty() -> null
            w.facts.isEmpty() && w.tests.isEmpty() -> "Ton journal est vide : aucun record ne s'invente. Le premier sera une référence, le suivant qui la dépasse un record."
            else -> "Aucun record pour l'instant : chaque exercice, sortie ou test a sa référence, aucune n'a encore été dépassée."
        }
        return RecordsWallScene(sorted, empty, RULE_FR)
    }

    private fun improvements(steps: List<RecordStep>, better: (Double, Double) -> Boolean): List<RecordStep> {
        val out = mutableListOf<RecordStep>()
        steps.forEach { s -> if (out.isEmpty() || better(s.value, out.last().value)) out += s }
        return out
    }

    private fun loads(w: SelfWorld): List<WallRecord> {
        val sets = w.sessions.filter { it.finished != null }.flatMap { s -> s.actual.filter { it.load.kg != null && it.load.kind !in UNCOMPARABLE }.map { s to it } }.sortedBy { it.second.at }
        return sets.groupBy { it.second.exercise to it.second.load.kind }.mapNotNull { (key, list) ->
            val (ex, kind) = key
            val steps = list.map { (s, r) ->
                RecordStep(w.day(r.at), r.load.kg!!, num(r.load.kg!!), r.reps?.let { "× $it" }, SelfNode.SetRecord(s.id, r.id), s.id)
            }
            val h = improvements(steps) { a, b -> a > b }
            if (h.size < 2) return@mapNotNull null
            val top = h.last()
            WallRecord("load-$ex-${kind.name}", RecordFamily.LOAD, w.exerciseFr(ex), loadKindFr(kind), top.valueFr, "kg", top.day,
                top.detailFr, "Journal de séance · charge déclarée", top.node, top.sessionId, h)
        }
    }

    private fun distances(w: SelfWorld): List<WallRecord> =
        w.facts.filter { (it.distanceM ?: 0.0) > 0 }.sortedBy { it.at }.groupBy { Lane.of(it.sport) }.mapNotNull { (lane, list) ->
            val steps = list.map { a ->
                val guided = w.sessions.any { it.id == a.id && it.finished != null }
                RecordStep(w.day(a.at), a.distanceM!!, km(a.distanceM!!), null,
                    if (guided) SelfNode.Session(a.id) else SelfNode.Activity(a.id), a.id.takeIf { guided })
            }
            val h = improvements(steps) { a, b -> a > b }
            if (h.size < 2) return@mapNotNull null
            val top = h.last()
            WallRecord("dist-${lane.name}", RecordFamily.DISTANCE, "Plus longue sortie · ${lane.labelFr.lowercase(FR)}", lane.labelFr,
                top.valueFr, "km", top.day, null, "Distance enregistrée", top.node, top.sessionId, h)
        }

    private fun tests(w: SelfWorld): List<WallRecord> =
        w.tests.filter { it.respected }.sortedBy { it.at }.groupBy { it.protocol }.mapNotNull { (p, list) ->
            val lower = list.first().lowerIsBetter
            val steps = list.map { t -> RecordStep(w.day(t.at), t.value, num(t.value), null, SelfNode.Test(t.id), null) }
            val h = improvements(steps) { a, b -> if (lower) a < b else a > b }
            if (h.size < 2) return@mapNotNull null
            val top = h.last()
            val unit = w.pack?.tests?.firstOrNull { it.id == p }?.unit.orEmpty()
            WallRecord("test-$p", RecordFamily.TEST, w.testFr(p), "protocole ${w.testFr(p)}", top.valueFr, unit, top.day,
                if (lower) "plus bas est meilleur" else null, "Test enregistré · protocole respecté", top.node, null, h, lower)
        }
}
