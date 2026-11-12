package com.programmesport.programme

import com.programmesport.*
import java.text.Normalizer

/**
 * V1.1 — les repères d'un programme, sans nouveau type de donnée :
 *  - le niveau DÉCLARÉ vient de la phrase de l'ambition (« actuellement 5 tractions », « j'ai fait 100 kg ») ;
 *  - le niveau MESURÉ vient des séries réellement enregistrées et des tests du journal ;
 *  - le repère courant est le meilleur des deux : il se met à jour seul quand un palier ou un max est battu.
 * Une valeur absente reste absente : « je ne sais pas » donne une séance de mesure, jamais un zéro.
 */
object ProgramReferences {

    enum class Experience(val labelFr: String) {
        BEGINNER("Débutant"), REGULAR("Pratique régulière"), SHORT_BREAK("Reprise après une courte pause"),
        LONG_BREAK("Reprise après une longue pause"), UNKNOWN("Non précisé")
    }

    data class Reference(val goal: ProgramSheet.Goal, val declared: Double?, val measured: Double?, val measuredAt: Long?,
        val unitFr: String, val lowerIsBetter: Boolean = false) {
        val current: Double? get() = listOfNotNull(declared, measured).let { if (lowerIsBetter) it.minOrNull() else it.maxOrNull() }
        val improved: Boolean get() = measured != null && declared != null && (if (lowerIsBetter) measured < declared else measured > declared)
        val toMeasure: Boolean get() = current == null
    }

    data class Question(val id: String, val textFr: String, val answers: List<Pair<String, String>>)

    private fun fold(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    fun experience(phrase: String): Experience {
        val f = fold(phrase)
        return when {
            Regex("""debutant|jamais (fait|pratique)|je commence""").containsMatchIn(f) -> Experience.BEGINNER
            Regex("""longue pause|plus de (6|six) mois|depuis (des annees|longtemps|\d+ ans)|apres (\d+ )?ans""").containsMatchIn(f) -> Experience.LONG_BREAK
            Regex("""reprise|reprends|je reprend|courte pause|quelques (semaines|mois)""").containsMatchIn(f) -> Experience.SHORT_BREAK
            Regex("""regulier|regulierement|je m'entraine|pratique reguliere""").containsMatchIn(f) -> Experience.REGULAR
            else -> Experience.UNKNOWN
        }
    }

    /** Ce qui manque pour personnaliser, en 4 questions au plus, chacune répondable d'un geste. */
    fun questions(phrase: String, sheet: ProgramSheet.Sheet): List<Question> {
        val f = fold(phrase)
        val list = mutableListOf<Question>()
        if (experience(phrase) == Experience.UNKNOWN) list += Question("experience", "Où en es-tu ?", listOf(
            "Débutant" to "Je suis débutant.", "Régulier" to "Je pratique régulièrement.",
            "Courte pause" to "Je reprends après une courte pause.", "Longue pause" to "Je reprends après une longue pause."))
        for (g in sheet.goals) {
            if (list.size >= 4) break
            val unknownSaid = Regex("""je (ne )?sais pas""").containsMatchIn(f) && g.labelFr.lowercase().let { fold(it) in f }
            if (g.start != null || g.peak != null || unknownSaid) continue
            when (g.kind) {
                ProgramSheet.Kind.LIFT -> list += Question("start-${g.exercise}", "${g.labelFr} : quelle charge fais-tu aujourd'hui ?", listOf(
                    "Je ne sais pas" to "${g.labelFr} : je ne sais pas mon niveau."))
                ProgramSheet.Kind.REPS -> list += Question("start-${g.exercise}", "${g.labelFr} : combien en fais-tu aujourd'hui ?", listOf(
                    "Je ne sais pas" to "${g.labelFr} : je ne sais pas mon niveau."))
                ProgramSheet.Kind.PACE -> list += Question("start-run", "Course : quelle est ton allure habituelle ?", listOf(
                    "Je ne sais pas" to "Course : je ne sais pas mon allure."))
                ProgramSheet.Kind.BODY_WEIGHT -> if (g.targets.isNotEmpty()) list += Question("start-weight", "Quel est ton poids aujourd'hui ?", emptyList())
                else -> {}
            }
        }
        return list.take(4)
    }

    /** Repères : déclaré (phrase) contre mesuré (séries et tests du journal), pour chaque objectif chiffrable. */
    fun read(sheet: ProgramSheet.Sheet, input: Input, tests: List<TestResult>, now: Long,
        observations: List<Observation> = emptyList()): List<Reference> = sheet.goals.mapNotNull { g ->
        when (g.kind) {
            // V1.1 : le poids suit la dernière pesée (balance, montre, saisie) ; plus bas est mieux quand la cible est sous le départ.
            ProgramSheet.Kind.BODY_WEIGHT -> {
                val last = observations.filter { it.metric == "weight" && it.unit == "kg" && it.at <= now && it.value in 30.0..300.0 }.maxByOrNull { it.at }
                if (g.start == null && last == null) null
                else Reference(g, g.start, last?.value, last?.at, "kg", lowerIsBetter = g.targets.firstOrNull()?.let { t -> g.start == null || t < g.start } ?: true)
            }
            ProgramSheet.Kind.LIFT -> {
                val best = input.activities.filter { it.at <= now && ActivityFacts.isCompleted(it) }.flatMap { a -> a.sets.map { a to it } }
                    .filter { (_, s) -> s.exercise == g.exercise && s.reps != null && s.reps!! in 1..10 && s.load.kg?.let { it > 0 } == true }
                    .maxByOrNull { (_, s) -> s.load.kg!! * (1 + s.reps!! / 30.0) }
                Reference(g, listOfNotNull(g.start, g.peak).maxOrNull(), best?.let { (_, s) -> Math.round(s.load.kg!! * (1 + s.reps!! / 30.0) * 2) / 2.0 },
                    best?.first?.at, "kg (maximum estimé)")
            }
            ProgramSheet.Kind.REPS -> {
                val fromSets = input.activities.filter { it.at <= now && ActivityFacts.isCompleted(it) }.flatMap { a -> a.sets.map { a to it } }
                    .filter { (_, s) -> s.exercise == g.exercise && s.reps != null }.maxByOrNull { (_, s) -> s.reps!! }
                val protocol = when (g.exercise) { "pullup" -> "pullup_max"; "pushup" -> "pushup_max"; "dips" -> "dips_max"; else -> null }
                val fromTest = tests.filter { it.protocol == protocol && it.at <= now }.maxByOrNull { it.value }
                val measured = listOfNotNull(fromSets?.second?.reps?.toDouble(), fromTest?.value).maxOrNull()
                val at = if (fromTest != null && fromTest.value == measured) fromTest.at else fromSets?.first?.at
                Reference(g, g.start, measured, at, "répétitions")
            }
            ProgramSheet.Kind.PACE -> {
                // Meilleure allure moyenne d'une course d'au moins 3 km réellement enregistrée.
                val best = input.activities.filter { it.at <= now && it.sport == "run" && ActivityFacts.isCompleted(it) &&
                    (it.distanceM ?: 0.0) >= 3000 && (it.duration ?: 0L) > 0 }
                    .minByOrNull { it.duration!! / (it.distanceM!! / 1000) }
                // Pour une allure, plus bas est meilleur : le repère est le plus rapide des deux.
                val measured = best?.let { it.duration!! / (it.distanceM!! / 1000) }
                Reference(g, g.start, measured, best?.at, "s/km", lowerIsBetter = true)
            }
            else -> null
        }
    }

    fun lineFr(r: Reference): String {
        fun pace(s: Double) = "${s.toInt() / 60}:${(s.toInt() % 60).toString().padStart(2, '0')}/km"
        fun v(x: Double) = if (r.goal.kind == ProgramSheet.Kind.PACE) pace(x) else if (x % 1.0 == 0.0) x.toInt().toString() else x.toString()
        val unit = if (r.goal.kind == ProgramSheet.Kind.PACE) "" else " " + r.unitFr.substringBefore(" (")
        return when {
            r.toMeasure -> "${r.goal.labelFr} : à mesurer lors des premières séances"
            r.improved -> "${r.goal.labelFr} : ${v(r.measured!!)}$unit (mesuré, mieux que ton niveau déclaré ${v(r.declared!!)})"
            r.measured != null -> "${r.goal.labelFr} : ${v(r.measured)}$unit (mesuré)"
            else -> "${r.goal.labelFr} : ${v(r.declared!!)}$unit (déclaré)"
        }
    }
}
