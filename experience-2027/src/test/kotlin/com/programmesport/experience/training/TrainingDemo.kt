package com.programmesport.experience.training

import com.programmesport.Action
import com.programmesport.ActionKind
import com.programmesport.Block
import com.programmesport.Codec
import com.programmesport.Exercise
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Pack
import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.SessionReducer
import com.programmesport.SetResult
import com.programmesport.Step
import java.time.ZoneId

/**
 * DÉMONSTRATION — séances synthétiques construites sur le vrai catalogue d'exercices, pilotées
 * par le vrai réducteur. Aucune donnée personnelle ; les charges sont des exemples.
 */
object TrainingDemo {
    val zone: ZoneId = ZoneId.of("Europe/Paris")
    val pack: Pack by lazy {
        Codec.json.decodeFromString(Pack.serializer(),
            requireNotNull(TrainingDemo::class.java.getResourceAsStream("/base-fr.json")).use { it.readBytes().toString(Charsets.UTF_8) })
    }
    val exercises: Map<String, Exercise> by lazy { pack.exercises.associateBy { it.id } }
    const val START = 1_791_540_000_000L // jeudi 8 octobre 2026, ≈ 18:00 à Paris
    const val BOOT = "7"

    private fun step(id: String, exercise: String, block: Block, sets: Int, reps: Int? = null, seconds: Int? = null,
        load: Load = Load(LoadKind.BODYWEIGHT), rest: Int, tempo: String? = null, rir: Int? = null, perSide: Boolean = false,
        dependsOn: Set<String> = emptySet(), prepares: String? = null, paceLow: Int? = null, paceHigh: Int? = null) =
        Step(id, exercise, block, sets, reps, seconds, load = load, rest = rest, tempo = tempo, rir = rir, perSide = perSide,
            paceLow = paceLow, paceHigh = paceHigh,
            instruction = exercises.getValue(exercise).technique.execution.ifBlank { "Exécution contrôlée." },
            purpose = "Démonstration", dependsOn = dependsOn, prepares = prepares)

    val bar60 = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)

    /** Haut du corps : échauffement général et spécifique, trois exercices de travail, gainage, retour au calme. */
    val upper: Plan by lazy {
        Plan("demo-upper", "Haut du corps (démonstration)", "strength", listOf(
            step("w1", "arm_circle", Block.WARMUP, 1, seconds = 60, rest = 0),
            step("w2", "bench", Block.WARMUP, 1, reps = 4, load = Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0), rest = 90,
                tempo = "2 / 1 / 2", prepares = "m1"),
            step("m1", "bench", Block.MAIN, 3, reps = 8, load = bar60, rest = 120, tempo = "3/1/1", rir = 2, dependsOn = setOf("w2")),
            step("m2", "db_row", Block.MAIN, 3, reps = 10, load = Load(LoadKind.OBJECT, 22.0, "single_db"), rest = 90, rir = 2, perSide = true),
            step("m3", "pullup", Block.MAIN, 3, reps = 6, rest = 120, rir = 1),
            step("c1", "front_plank", Block.CORE, 2, seconds = 40, rest = 45),
            step("cd", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0),
        ), reasons = listOf("Démonstration : séance construite pour les tests."))
    }

    /** Course facile : allures chiffrées partout, sauf une étape volontairement incomplète. */
    val run: Plan by lazy {
        Plan("demo-run", "Course facile (démonstration)", "run", listOf(
            step("r1", "run", Block.WARMUP, 1, seconds = 420, rest = 0, paceLow = 390, paceHigh = 410),
            step("r2", "run", Block.MAIN, 1, seconds = 1200, rest = 0, paceLow = 345, paceHigh = 365),
            step("r3", "run", Block.COOLDOWN, 1, seconds = 300, rest = 0),
        ))
    }

    /** Séance enchaînée de démonstration (D1) : course ↔ stations, une transition fondée, deux inconnues. */
    val hyrox: Plan by lazy {
        Plan("demo-hyrox", "Course et stations (démonstration)", "hyrox", listOf(
            step("hw", "run", Block.WARMUP, 1, seconds = 300, rest = 0, paceLow = 390, paceHigh = 410),
            step("h1", "run", Block.MAIN, 1, seconds = 300, rest = 0, paceLow = 330, paceHigh = 345),
            step("h2", "wall_ball", Block.MAIN, 2, reps = 15, rest = 60),
            step("h3", "run", Block.MAIN, 1, seconds = 300, rest = 0, paceLow = 330, paceHigh = 345),
            step("h4", "burpee", Block.MAIN, 2, reps = 10, rest = 60),
            step("hc", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0),
        ))
    }
    val hyroxChain: ChainedPlan by lazy {
        ChainedPlan(listOf(
            ChainedPhase("p1", 1, "run", "Course 1", listOf("h1"), "5:30 à 5:45 /km"),
            ChainedPhase("p2", 2, "hyrox", "Station · Wall ball", listOf("h2")),
            ChainedPhase("p3", 3, "run", "Course 2", listOf("h3"), "5:30 à 5:45 /km"),
            ChainedPhase("p4", 4, "hyrox", "Station · Burpees", listOf("h4"), chainedNoteFr = "après plus d'une heure d'effort : endurance seulement"),
        ), listOf(ChainedTransition("p1", "p2", 30, "objectif explicite")))
    }

    class Driver(plan: Plan) {
        var session: Session = SessionReducer.start("demo-session", plan, START)
        var wall = START
        var mono = 50_000L
        private var n = 0
        val probe get() = ProbeClock(wall, mono, BOOT)
        fun wait(seconds: Int) { wall += seconds * 1000L; mono += seconds * 1000L }
        fun act(kind: ActionKind, result: SetResult? = null, target: String? = null): Session {
            session = SessionReducer.apply(session, Action("a${++n}", session.id, kind, wall, mono, BOOT, result, target))
            return session
        }
        fun edit(e: com.programmesport.PlanEdit): Session {
            session = SessionReducer.apply(session, Action("a${++n}", session.id, ActionKind.EDIT_PLAN, wall, mono, BOOT, edit = e))
            return session
        }
        fun scene(restrictions: Map<String, String> = emptyMap()) = LiveSessions.scene(LiveInputs(session, exercises, probe, restrictions))
        /** Valide la série en cours telle que préparée par la scène (après d'éventuels réglages). */
        fun validate(adjust: (SetDraft) -> SetDraft = { it }): Session {
            val work = scene().focus as Focus.Work
            val r = requireNotNull(adjust(work.draft).build("r${++n}", wall))
            return act(ActionKind.VALIDATE, r)
        }
    }
}
