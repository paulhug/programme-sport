package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
fun RunningBenchmarkSetup(
    vm: AppModel,
    state: Snapshot,
    protocol: TestProtocol,
    started: () -> Unit,
    batteryContext: BenchmarkBatteryContext? = null,
) {
    val shuttle = protocol.guided!!.mode == BenchmarkMode.SHUTTLE
    val now = System.currentTimeMillis()
    val reference = RunningBenchmark.reference(protocol, state.input(vm.pack), now)
    val previous =
        state.benchmarks.filter { it.protocol.id == protocol.id }.maxByOrNull { it.created }
    var description by
        rememberSaveable(protocol.id) { mutableStateOf(previous?.conditions?.description ?: "") }
    var surface by
        rememberSaveable(protocol.id) {
            mutableStateOf(previous?.conditions?.course?.surface ?: "track")
        }
    var measured by rememberSaveable(protocol.id) { mutableStateOf(false) }
    var flat by rememberSaveable(protocol.id) { mutableStateOf(false) }
    var sound by rememberSaveable(protocol.id) { mutableStateOf(false) }
    var ready by rememberSaveable(protocol.id) { mutableStateOf(false) }
    var weather by rememberSaveable(protocol.id) { mutableStateOf("") }
    var elevation by rememberSaveable(protocol.id) { mutableStateOf("") }
    var target by
        rememberSaveable(protocol.id, reference?.activity) {
            mutableStateOf(reference?.pace?.let(PaceInput::minutesText) ?: "")
        }
    var error by rememberSaveable(protocol.id) { mutableStateOf<String?>(null) }
    val busy by vm.busy.collectAsState()
    val pace = runCatching { PaceInput.parseMinutes(target) }.getOrNull()
    val easy = state.settings.easyPace
    val course =
        if (pace != null && easy != null)
            BenchmarkCourse(
                surface,
                measured,
                flat,
                pace,
                maxOf(easy, pace + 45),
                weather.takeIf { it.isNotBlank() },
                decimal(elevation),
            )
        else null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SignatureSurface(SignatureTone.CALM) {
            Text("Préparation de course", style = MaterialTheme.typography.headlineSmall)
            Text(protocol.warmup)
        }
        Text("01 · Retrouver le parcours", style = MaterialTheme.typography.titleMedium)
        reference?.let {
            Empty(
                "Allure proposée d’après la course du ${date(it.at)} : ${com.programmesport.pace(it.pace)}. Repère de départ, sans extrapolation d’un maximum ; vous pouvez ralentir de 1 min/km au maximum."
            )
        }
        Field(
            "Parcours et conditions à reproduire",
            description,
            { description = it },
            help =
                "Nom du parcours ou de la piste, longueur mesurée, surface. Aucun GPS n’est requis.",
        )
        Choose(
            "Surface du test",
            surface,
            mapOf(
                    "track" to "Piste extérieure",
                    "road" to "Route extérieure",
                    "treadmill" to "Tapis",
                )
                .filterKeys { !shuttle || it != "treadmill" },
        ) {
            surface = it
        }
        FilterChip(
            measured,
            { measured = !measured },
            label = { Text("Distance du parcours mesurée") },
            modifier = Modifier.testTag("benchmark-measured"),
        )
        FilterChip(
            flat,
            { flat = !flat },
            label = { Text("Parcours plat vérifié") },
            modifier = Modifier.testTag("benchmark-flat"),
        )
        Text("02 · Préparer l’effort", style = MaterialTheme.typography.titleMedium)
        PaceField("Allure repère de départ · min/km", target, { target = it })
        Field("Météo · facultative", weather, { weather = it })
        Field(
            "Dénivelé positif relevé · mètres · facultatif",
            elevation,
            { elevation = it },
            keyboardType = KeyboardType.Decimal,
        )
        if (shuttle) ShuttleSoundOption(sound, { sound = it })
        else BenchmarkSoundOption(sound, { sound = it })
        course?.takeIf(RunningBenchmark::valid)?.let { c ->
            Text(
                if (shuttle)
                    "La cadence du test vient des bips. L’allure récente sert à la préparation ci-dessous."
                else
                    "Allure de départ : ${com.programmesport.pace(c.targetPace)} à ${com.programmesport.pace(c.targetPace+20)}"
            )
            SignatureSurface(SignatureTone.AURORA) {
                Text("Échauffement prévu", style = MaterialTheme.typography.titleMedium)
                BenchmarkPlanning.warmup(protocol, 1, c).forEachIndexed { i, s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(benchmarkWarmupLabel(s), Modifier.weight(1f))
                    }
                }
            }
        }
        Text("03 · Confirmer le départ", style = MaterialTheme.typography.titleMedium)
        FilterChip(
            ready,
            { ready = !ready },
            label = { Text("Course connue, préparation facile et conditions vérifiées") },
            modifier = Modifier.testTag("benchmark-ready"),
        )
        val problems =
            BenchmarkPlanning(vm.pack, now).errors(protocol, state.input(vm.pack), state.benchmarks)
        problems.forEach { Empty(it) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        WideButton(
            "Commencer la préparation",
            !busy && ready && problems.isEmpty() && (!shuttle || sound),
        ) {
            if (
                description.isBlank() ||
                    description.length > 500 ||
                    course == null ||
                    !RunningBenchmark.valid(course) ||
                    (elevation.isNotBlank() && decimal(elevation) == null)
            )
                error = "Vérifiez le parcours, l’allure et les conditions."
            else if (reference == null || course.targetPace !in reference.pace..reference.pace + 60)
                error = "L’allure doit rester dans la plage issue de votre course récente."
            else
                vm.startBenchmark(
                    protocol,
                    BenchmarkConditions(
                        description.trim(),
                        warmupDose = 1,
                        course = course,
                        sound = sound,
                        battery = batteryContext,
                        audioVersion = if (shuttle) ShuttleBenchmark.VERSION else null,
                    ),
                    started,
                )
        }
    }
}

fun benchmarkWarmupLabel(s: BenchmarkWarmup): String =
    s.label +
        " : " +
        (s.reps?.let { "$it répétitions" }
            ?: s.distanceM?.let { "${number(it)} m" }
            ?: HumanDuration.seconds(s.seconds?.toDouble(), HumanDuration.Precision.SECONDS)) +
        (s.paceLow?.let { " · ${pace(it)} à ${pace(s.paceHigh ?: it)}" } ?: "")
