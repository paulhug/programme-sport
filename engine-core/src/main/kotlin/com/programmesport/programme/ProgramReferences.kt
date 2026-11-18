package com.programmesport.programme

import com.programmesport.*
import java.text.Normalizer

/**
 * V1.1 — les repères d'un programme, sans nouveau type de donnée :
 *  - le niveau DÉCLARÉ vient de la phrase de l'ambition (« actuellement 5 tractions », « j'ai fait 100 kg ») ;
 *  - le niveau MESURÉ vient des séries réellement enregistrées et des tests du journal ;
 *  - un repère enregistré remplace le niveau déclaré, même lorsque le niveau observé a baissé.
 * Une valeur absente reste absente : « je ne sais pas » donne une séance de mesure, jamais un zéro.
 */
object ProgramReferences {

    enum class Experience(val labelFr: String) {
        BEGINNER("Débutant"), REGULAR("Pratique régulière"), SHORT_BREAK("Reprise après une courte pause"),
        LONG_BREAK("Reprise après une longue pause"), UNKNOWN("Non précisé")
    }

    data class Reference(val goal: ProgramSheet.Goal, val declared: Double?, val measured: Double?, val measuredAt: Long?,
        val unitFr: String, val lowerIsBetter: Boolean = false) {
        val current: Double? get() = measured ?: declared
        val improved: Boolean get() = measured != null && declared != null && (if (lowerIsBetter) measured < declared else measured > declared)
        val toMeasure: Boolean get() = current == null
    }

    data class Question(val id: String, val textFr: String, val answers: List<Pair<String, String>>)

    /** A reply to a present-level question declares a departure, never another target. */
    fun declaredAnswer(question: Question, answer: String): String {
        val subject = if (question.id == "start-weight") "Poids" else question.textFr.substringBefore(':').trim()
        return "$subject : actuellement ${answer.trim()}"
    }

    private fun fold(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    fun experience(phrase: String): Experience {
        val f = fold(phrase)
        return when {
            Regex("""debutant|\bje debute\b|\bnovice\b|jamais (fait|pratique)|je commence""").containsMatchIn(f) -> Experience.BEGINNER
            Regex("""longue pause|plus de (6|six) mois|depuis (des annees|longtemps|\d+ ans)|arrete depuis \d+\s*ans?|apres (\d+ )?ans""").containsMatchIn(f) -> Experience.LONG_BREAK
            Regex("""reprise|reprends|je reprend|courte pause|quelques (semaines|mois)|arrete depuis quelques (semaines|mois)""").containsMatchIn(f) -> Experience.SHORT_BREAK
            Regex("""regulier|regulierement|je m'entraine|pratique reguliere|\b\d+\s*fois par semaine\b""").containsMatchIn(f) -> Experience.REGULAR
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

    /** Repères comparables : aucun échauffement, résultat futur ou charge d'un autre appareil. */
    fun read(sheet: ProgramSheet.Sheet, input: Input, tests: List<TestResult>, now: Long,
        observations: List<Observation> = emptyList()): List<Reference> =
        fromReadings(ProgramProgress.read(sheet, input, tests, now, observations))

    /** Reuse this exact factual reading when the caller also displays its progression.
     * No cache, source identity shortcut or clock is introduced between the two views. */
    fun fromReadings(readings: List<ProgramProgress.Reading>): List<Reference> =
        readings.mapNotNull { reading ->
            val g = reading.goal
            if (g.kind !in setOf(ProgramSheet.Kind.BODY_WEIGHT, ProgramSheet.Kind.LIFT,
                    ProgramSheet.Kind.REPS, ProgramSheet.Kind.PACE, ProgramSheet.Kind.TIME, ProgramSheet.Kind.DISTANCE, ProgramSheet.Kind.GRIP))
                return@mapNotNull null
            val latest = reading.points.lastOrNull()
            val comparable = reading.points.filter { it.comparisonKey == latest?.comparisonKey }
            val best = if (g.kind == ProgramSheet.Kind.BODY_WEIGHT) latest
                else if (reading.lowerIsBetter) comparable.minByOrNull { it.value }
                else comparable.maxByOrNull { it.value }
            if (g.kind == ProgramSheet.Kind.BODY_WEIGHT && g.start == null && best == null)
                return@mapNotNull null
            // Preserve the existing estimate: equipment may have fractional graduations.
            // Display choices must not alter the value compared with the declared level.
            val measured = best?.value
            Reference(g, if (g.kind == ProgramSheet.Kind.LIFT) listOfNotNull(g.start, g.peak).maxOrNull() else g.start,
                measured, best?.at,
                if (g.kind == ProgramSheet.Kind.LIFT) "${reading.unitFr} (maximum estimé)" else reading.unitFr,
                reading.lowerIsBetter)
        }

    fun lineFr(r: Reference): String {
        fun pace(s: Double) = com.programmesport.pace(s)
        fun v(x: Double) = if (r.goal.kind == ProgramSheet.Kind.PACE) pace(x) else if (x % 1.0 == 0.0) x.toInt().toString() else String.format(java.util.Locale.FRENCH, "%.2f", x).trimEnd('0').trimEnd(',')
        val unit = if (r.goal.kind == ProgramSheet.Kind.PACE) "" else " " + r.unitFr.substringBefore(" (")
        val origin = if (r.goal.kind == ProgramSheet.Kind.LIFT) "estimé depuis tes séries" else "mesuré"
        return when {
            r.toMeasure -> "${r.goal.labelFr} : à mesurer lors des premières séances"
            r.improved -> "${r.goal.labelFr} : ${v(r.measured!!)}$unit ($origin, mieux que ton niveau déclaré ${v(r.declared!!)})"
            r.measured != null -> "${r.goal.labelFr} : ${v(r.measured)}$unit ($origin)"
            else -> "${r.goal.labelFr} : ${v(r.declared!!)}$unit (déclaré)"
        }
    }
}
