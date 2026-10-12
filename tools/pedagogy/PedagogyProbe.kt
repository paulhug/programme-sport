package com.programmesport.pedagogy

import com.programmesport.*
import com.programmesport.anatomy.*
import com.programmesport.media.*
import com.programmesport.visual.*
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.guide.GuideRig
import com.programmesport.visual.explorer.RepTimeline
import kotlinx.serialization.json.*
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Tool-only, read-only facts. Synthetic inputs are NOT a person's journal or prescriptions. */
object PedagogyProbe {
    private const val NOW = 1800000000000L
    private fun strings(values: Iterable<String>) = JsonArray(values.map(::JsonPrimitive))

    @JvmStatic fun main(args: Array<String>) {
        val pack = ContentPack.load() // Actual decoder + checksum, never a hand-maintained catalogue.
        val anatomy = AnatomyV2.default
        val atlas = AnatomyAtlas2027.load(anatomy.taxonomy)
        val geometry = atlas.geometry()
        val highlighter = AnatomyHighlighter(anatomy.taxonomy, geometry)
        val visual = ExerciseVisual2027(anatomy.taxonomy, anatomy.exercises)
        val inventory = pack.equipment.map { e ->
            if (e.kind == LoadKind.BODYWEIGHT) e.copy(confirmed = true)
            else e.copy(confirmed = true, values = if (e.kind == LoadKind.BAR_TOTAL) listOf(e.tare!!, e.tare!! + 10) else listOf(5.0, 10.0))
        }
        fun load(e: Exercise): Load {
            val eq = e.equipment.map { id -> inventory.single { it.id == id } }.firstOrNull { it.kind != LoadKind.BODYWEIGHT }
            return if (eq == null) Load(LoadKind.BODYWEIGHT) else Load(eq.kind, eq.values.first(), eq.id, eq.tare)
        }
        val usages = mutableListOf<JsonObject>()
        val scenarios = mutableListOf<JsonObject>()
        fun step(s: Step, family: String, scenario: String, plan: String, source: String) {
            usages += buildJsonObject {
                put("exercise_id", s.exercise); put("kind", "generated_step"); put("family", family)
                put("scenario", scenario); put("container", plan); put("step_id", s.id); put("block", s.block.name); put("source", source)
                // Presence/types, not a generated training recommendation or fabricated user dose.
                put("parameter_fields", strings(listOfNotNull("load:${s.load.kind}", s.reps?.let { "reps" }, s.seconds?.let { "seconds" },
                    s.distanceM?.let { "distanceM" }, s.tempo?.let { "tempo" }, s.paceLow?.let { "paceLow" }, s.paceHigh?.let { "paceHigh" },
                    s.rir?.let { "rir" }, "rest", "instruction", "purpose", s.perSide.takeIf { it }?.let { "perSide" })))
                s.tempo?.let { put("tempo_notation", it) }
            }
        }
        fun plans(ps: List<Plan>, family: String, scenario: String, source: String) {
            scenarios += buildJsonObject { put("id", scenario); put("family", family); put("plan_count", ps.size); put("source", source) }
            ps.forEach { p -> p.steps.forEach { step(it, family, scenario, p.id, source) } }
        }
        val input = Input(emptyList(), emptyList(), emptyList(), inventory, Settings(easyPace = 390))
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC))
        plans(engine.recommend(input).plans, "engine", "cold-all-equipment", "engine-core/src/main/kotlin/com/programmesport/Engine.kt")
        plans(Coach.build(pack, input, emptyList(), NOW).candidates, "coach", "cold-all-equipment", "engine-core/src/main/kotlin/com/programmesport/Coach.kt")
        plans(Coach.build(pack, input, emptyList(), NOW, withoutEquipment = true).candidates, "coach", "cold-without-equipment", "engine-core/src/main/kotlin/com/programmesport/Coach.kt")
        val calibration = CalibrationPlanning(pack)
        calibration.exerciseIds.sorted().forEach { id ->
            val e = pack.exercises.single { it.id == id }
            val l = load(e)
            val p = calibration.create(id, id, l, l, inventory, acknowledged = true)
            plans(listOf(p), "calibration", "calibration:$id", "engine-core/src/main/kotlin/com/programmesport/CalibrationPlanning.kt")
            val main = p.steps.single { it.block == Block.MAIN }
            step(SpecificWarmup.create(pack, main, l, "specific:$id", inventory), "specific-warmup", "specific:$id", p.id,
                "engine-core/src/main/kotlin/com/programmesport/SpecificWarmup.kt")
        }
        RunningGoals.protocols(pack).forEach { p ->
            val goal = Goal("g-${p.id}", p.name, "run", p.metric, 1.0, RunningGoals.unit(p), 1.0, null, GoalStatus.ACTIVE, NOW-10000, NOW-10000)
            val shuttle = if (p.guided!!.mode == BenchmarkMode.SHUTTLE) ShuttleBenchmark.result(100) else null
            val value = when (p.guided!!.mode) { BenchmarkMode.RUN_TIME -> 1800.0; BenchmarkMode.RUN_DISTANCE -> 2500.0; else -> 100.0 }
            val result = TestResult("r-${p.id}", p.id, value, NOW-3600000, true, true,
                audio = shuttle?.let { ShuttleBenchmark.VERSION }, context = "standardized", version = p.version, attempt = "r-${p.id}",
                conditions = BenchmarkConditions("SYNTHETIC", warmupDose = 1, course = BenchmarkCourse("track", true, true, 300, 420), sound = shuttle != null, audioVersion = shuttle?.let { ShuttleBenchmark.VERSION }),
                seconds = when (p.guided!!.mode) { BenchmarkMode.RUN_TIME -> value; BenchmarkMode.RUN_DISTANCE -> 720.0; else -> 600.0 },
                distanceM = when (p.guided!!.mode) { BenchmarkMode.RUN_TIME -> p.guided!!.distanceM; BenchmarkMode.RUN_DISTANCE -> value; else -> shuttle!!.total*20.0 },
                lowerIsBetter = p.guided!!.mode == BenchmarkMode.RUN_TIME, shuttle = shuttle)
            val gi = input.copy(goals = listOf(goal))
            plans(RunningPrograms.build(pack, gi, emptyList(), NOW).plans, "running", "running:${p.id}:no-test", "engine-core/src/main/kotlin/com/programmesport/RunningPrograms.kt")
            plans(RunningPrograms.build(pack, gi, listOf(result), NOW).plans, "running", "running:${p.id}:standardized", "engine-core/src/main/kotlin/com/programmesport/RunningPrograms.kt")
        }
        // Existing private/history paths select arbitrary canonical IDs. A bounded probe reports
        // capabilities, not population frequency and not invented historical activity.
        val live = SessionReducer.start("fixture-live", pack.templates.first(), NOW - 10000)
        val capabilities = pack.exercises.sortedBy { it.id }.map { e ->
            val proposed = LiveSuggestions(pack, NOW).propose(input, live, PlanEditKind.ADD, e.id)
            buildJsonObject {
                put("exercise_id", e.id); put("manual_catalogue_selectable", true)
                put("live_add_has_values_in_cold_fixture", proposed.values != null)
                put("exercise_goal_model", buildJsonObject { GoalMeasure.entries.forEach { measure ->
                    put(measure.name, ExerciseGoalSpec(e.id, measure, load(e), reps = 6, perSide = e.unilateral).valid())
                } })
            }
        }
        // Round-trip facts about the existing model, no new dose is exported or prescribed.
        val shape = pack.templates.first().steps.first().copy(load = Load(LoadKind.BODYWEIGHT),
            tempo = "2 / 1 / 2", paceLow = 390, paceHigh = 410, perSide = true, distanceM = 40.0)
        check(Codec.json.decodeFromString(Step.serializer(), Codec.json.encodeToString(Step.serializer(), shape)) == shape)
        val prescriptionShape = buildJsonObject {
            put("step_round_trip", true); put("load_explicit", shape.load.valid())
            put("bodyweight_explicit", shape.load.label() == "poids du corps")
            put("pace_range_numeric", shape.paceLow != null && shape.paceHigh != null)
            put("instruction_and_purpose", shape.instruction.isNotBlank() && shape.purpose.isNotBlank())
            put("tempo_stored_without_reinterpretation", true); put("duration_distance_reps_optional", true)
            put("per_side_explicit", shape.perSide); put("warmup_cooldown_mobility_blocks", true)
        }
        val benchmarks = pack.tests.filter { it.guided != null }.flatMap { p ->
            BenchmarkPlanning.warmup(p, 1, BenchmarkCourse("track", true, true, 300, 420)).mapNotNull { w -> w.exercise?.let { id ->
                buildJsonObject { put("exercise_id", id); put("kind", "benchmark_warmup"); put("family", "benchmark"); put("container", p.id); put("step_id", w.id); put("block", "WARMUP"); put("source", "engine-core/src/main/kotlin/com/programmesport/BenchmarkEngine.kt") }
            } }
        }
        val anatomyFacts = pack.exercises.sortedBy { it.id }.map { e ->
            buildJsonObject {
                put("exercise_id", e.id)
                val ea = anatomy.exercises[e.id]
                put("mapped", ea != null)
                if (ea != null) {
                    put("pattern", ea.pattern.name)
                    put("muscles", buildJsonObject { ea.muscles.entries.sortedBy { it.key.value }.forEach { put(it.key.value, it.value.name) } })
                    put("joints", strings(ea.joints.map { it.value }.sorted()))
                }
            }
        }
        val drawability = buildJsonObject { anatomy.taxonomy.structures.sortedBy { it.id.value }.forEach { structure ->
            put(structure.id.value, buildJsonObject { BodyView.entries.forEach { view ->
                val (shapes, via) = highlighter.shapesFor(geometry[view], structure.id)
                put(view.name, buildJsonObject { put("shape_count", shapes.size); put("via_region", via != null) })
            } })
        } }
        val guideFacts = Guides.ALL.sortedBy { it.exerciseId }.map { g ->
            val motion = ExerciseMotions.of(g.exerciseId)
            buildJsonObject {
                put("exercise_id", g.exerciseId); put("parsed", true)
                put("rig", motion != null)
                put("rig_checks", JsonArray(if (motion == null) emptyList() else GuideRig.audit(g, motion).map { (cue, m) -> buildJsonObject {
                    put("cue_id", cue.id); put("resolved", m != null); m?.let { put("finite", it.value.isFinite()); put("within_declared_range", it.ok) }
                } }))
                if (motion != null) {
                    val scene = visual.render(motion, AnatomyTheme.LIGHT)
                    put("accessible_scene", scene.contentDescriptionFr.isNotBlank()); put("draw_ops", scene.ops.size)
                    put("timeline", runCatching { RepTimeline.of(g).durationS.isFinite() }.getOrDefault(false))
                }
            }
        }
        val tempoExamples = (pack.templates.flatMap { it.steps }.mapNotNull { it.tempo } + usages.mapNotNull { it["tempo_notation"]?.jsonPrimitive?.content }).distinct().sorted().map { text ->
            buildJsonObject { put("notation", text); put("input_valid", TempoInput.valid(text)); put("media_four_part", TempoSpec.parse(text) != null); put("explorer_session", RepTimeline.parseTempo(text) != null) }
        }
        val media = MediaCatalog.bundledManifest()
        val root = File(args[1])
        val mediaIssues = MediaValidator(anatomy.taxonomy, pack.exercises.map { it.id }.toSet()).validate(media) { location ->
            // Actual bundled byte validation; no download, no arbitrary outside-repository path.
            val path = location.path
            if (path.startsWith("/") || path.split('/').contains("..")) null
            else (root.listFiles()?.filter { it.isDirectory }?.map { File(it, "src/main/resources/$path") }.orEmpty() + File(root, "app-ui/src/main/assets/$path"))
                .firstOrNull { it.isFile }?.readBytes()
        }.map { buildJsonObject {
            put("asset_id", it.assetId); put("code", it.code); put("severity", it.severity.name)
        } }
        val out = buildJsonObject {
            put("schema", 1); put("fixture_clock_ms", NOW); put("pack_count", pack.exercises.size)
            put("anatomy_ids", strings(anatomy.taxonomy.structures.map { it.id.value }.sorted()))
            put("anatomy_mapping_ids", strings(anatomy.exercises.exerciseIds.sorted()))
            put("structure_drawability", drawability); put("selector_capabilities", JsonArray(capabilities))
            put("prescription_shape", prescriptionShape)
            put("catalogue_zone_discrepancies", JsonArray(CatalogueDiscrepancies.compute(anatomy, pack).map { d -> buildJsonObject {
                put("exercise_id", d.exerciseId); put("missing_legacy_zone", d.missingZone); put("joint_ids", strings(d.joints.map { it.value }))
            } }))
            put("anatomy", JsonArray(anatomyFacts)); put("guides", JsonArray(guideFacts)); put("renderer_ids", strings(ExerciseMotions.ALL.map { it.exerciseId }.sorted()))
            put("guide_registry_ids", strings(Guides.IDS.sorted())); put("generated_usages", JsonArray(usages)); put("scenarios", JsonArray(scenarios))
            put("benchmark_warmups", JsonArray(benchmarks)); put("tempo_compatibility", JsonArray(tempoExamples)); put("media_issues", JsonArray(mediaIssues))
        }
        File(args[0]).writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), out) + "\n")
    }
}
