package com.programmesport.programme

import com.programmesport.ContentPack
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** Des phrases écrites autrement que celles du propriétaire : la fiche doit tenir pour toutes les configurations. */
class ProgramSheetCorpusTest {
    private val today = LocalDate.of(2026, 11, 12)
    private val catalog = ContentPack.load().exercises
    private fun goals(p: String) = ProgramSheet.parse(p, today, catalog).goals

    private data class Want(val exercise: String?, val kind: ProgramSheet.Kind, val start: Double?, val target: Double?, val peak: Double? = null)

    private val corpus = listOf(
        "Squat à 120 kg, aujourd'hui je suis à 90" to Want("back_squat", ProgramSheet.Kind.LIFT, 90.0, 120.0),
        "je veux tenir la planche 3 min, actuellement 1 min" to Want("front_plank", ProgramSheet.Kind.TIME, 60.0, 180.0),
        "soulevé de terre : record 140 kg, objectif 180 kg" to Want("deadlift", ProgramSheet.Kind.LIFT, null, 180.0, 140.0),
        "faire 20 dips, j'en fais 8" to Want("dips", ProgramSheet.Kind.REPS, 8.0, 20.0),
        "passer de 10 à 30 burpees" to Want("burpee", ProgramSheet.Kind.REPS, 10.0, 30.0),
        "hip thrust 100 kg (actuellement 60kg)" to Want("hip_thrust", ProgramSheet.Kind.LIFT, 60.0, 100.0),
        "développé militaire 60 kg, je fais 40 kg" to Want("strict_press", ProgramSheet.Kind.LIFT, 40.0, 60.0),
        "rameur 2000 m en moins de 8 min" to Want("rower", ProgramSheet.Kind.DISTANCE, null, 2000.0),
        "corde à sauter 5 min sans m'arrêter" to Want(null, ProgramSheet.Kind.TIME, null, 300.0),
        "kettlebell swing 100 répétitions" to Want("kb_swing", ProgramSheet.Kind.REPS, null, 100.0),
        "tractions : actuellement 3, objectif 15" to Want("pullup", ProgramSheet.Kind.REPS, 3.0, 15.0),
        "je veux passer de 5 tractions à 25" to Want("pullup", ProgramSheet.Kind.REPS, 5.0, 25.0),
        "passer de 5 à 25 tractions" to Want("pullup", ProgramSheet.Kind.REPS, 5.0, 25.0),
        "maigrir de 95 kg à 85 kg" to Want(null, ProgramSheet.Kind.BODY_WEIGHT, 95.0, 85.0),
        "passer de 60 kg à 100 kg au développé couché" to Want("bench", ProgramSheet.Kind.LIFT, 60.0, 100.0),
        "de 80 à 120 kg au squat" to Want("back_squat", ProgramSheet.Kind.LIFT, 80.0, 120.0),
        "rowing à la barre 90 kg, départ à 65 kg" to Want("bar_row", ProgramSheet.Kind.LIFT, 65.0, 90.0),
        "strict press 65 kg, je soulève 45 kg" to Want("strict_press", ProgramSheet.Kind.LIFT, 45.0, 65.0),
        "objectif 20 tractions, départ 5" to Want("pullup", ProgramSheet.Kind.REPS, 5.0, 20.0),
        // Décision Claude (15/11) : « courir/course D km en T » est une allure cible T/D sans départ ;
        // « et <verbe d'objectif> » sépare deux objectifs comme une virgule.
        "courir 10 km en 45 minutes" to Want("run", ProgramSheet.Kind.PACE, null, 270.0),
        "une course de 5 km en 30 min" to Want("run", ProgramSheet.Kind.PACE, null, 360.0),
        "courir 21,1 km en 1h45" to Want("run", ProgramSheet.Kind.PACE, null, 299.0),
        "je veux faire 20 tractions, courir 10 km en 45 minutes et perdre 5 kg" to Want("run", ProgramSheet.Kind.PACE, null, 270.0),
        "je veux faire 20 tractions, courir 10 km en 45 minutes et perdre 5 kg" to Want("pullup", ProgramSheet.Kind.REPS, null, 20.0),
        "soulever 100 kg au squat et perdre du poids" to Want(null, ProgramSheet.Kind.BODY_WEIGHT, null, null),
        "soulever 100 kg au squat et perdre du poids" to Want("back_squat", ProgramSheet.Kind.LIFT, null, 100.0),
    )

    @Test fun variedPhrasingsAreReadGoalByGoal() {
        val failures = corpus.mapNotNull { (phrase, want) ->
            val g = goals(phrase).firstOrNull { it.kind == want.kind && (want.exercise == null || it.exercise == want.exercise) }
            val ok = g != null && g.start == want.start && g.targets.firstOrNull() == want.target && (want.peak == null || g.peak == want.peak)
            if (ok) null else "$phrase → ${goals(phrase)}"
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
