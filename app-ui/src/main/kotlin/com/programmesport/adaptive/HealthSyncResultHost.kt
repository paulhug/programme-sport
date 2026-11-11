package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.SamsungPresentation
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

private val samsungSyncTypes = mapOf(
    "EXERCISE" to "ExerciseType", "SLEEP" to "SleepType", "HEART_RATE" to "HeartRateType",
    "BODY_COMPOSITION" to "BodyCompositionType", "BLOOD_GLUCOSE" to "BloodGlucoseType",
    "BLOOD_OXYGEN" to "BloodOxygenType", "BLOOD_PRESSURE" to "BloodPressureType",
    "WATER_INTAKE" to "WaterIntakeType", "ENERGY_SCORE" to "EnergyScoreType",
    "SKIN_TEMPERATURE" to "SkinTemperatureType", "BODY_TEMPERATURE" to "BodyTemperatureType",
    "NUTRITION" to "NutritionType", "FLOORS_CLIMBED" to "FloorsClimbedType",
    "SLEEP_APNEA" to "SleepApneaType", "IRREGULAR_HEART_RHYTHM_NOTIFICATION" to "IrregularHeartRhythmNotificationType")
private val samsungSyncNames = mapOf(
    "ExerciseType" to "Séances", "SleepType" to "Sommeil", "HeartRateType" to "Fréquence cardiaque",
    "BodyCompositionType" to "Composition corporelle", "BloodGlucoseType" to "Glycémie",
    "BloodOxygenType" to "Oxygène sanguin", "BloodPressureType" to "Tension", "WaterIntakeType" to "Hydratation",
    "EnergyScoreType" to "Énergie", "SkinTemperatureType" to "Température cutanée",
    "BodyTemperatureType" to "Température corporelle", "NutritionType" to "Nutrition", "FloorsClimbedType" to "Étages",
    "SleepApneaType" to "Apnée du sommeil", "IrregularHeartRhythmNotificationType" to "Rythme cardiaque irrégulier",
    "ProviderAggregate" to "Totaux Samsung Health")
private fun syncFamilyName(type: String): String = samsungSyncNames[type] ?: SamsungPresentation.healthConnectFamilies[type]
    ?: if (type.startsWith("TOTAL:")) "Totaux · ${type.substringAfter(':').lowercase().replace('_', ' ')}" else HealthCoverage.category(type)
private fun syncTaskType(task: HealthImportTask): String = task.spec["type"]?.jsonPrimitive?.contentOrNull
    ?: task.spec["kind"]?.jsonPrimitive?.contentOrNull?.let { kind ->
        if (kind.startsWith("TOTAL:")) "ProviderAggregate" else samsungSyncTypes[kind.substringAfter(':')] ?: kind
    } ?: "Autres mesures"
private fun syncTaskReason(task: HealthImportTask): String? =
    // V1.1 lot 5 : une page brute refusée pour un intervalle vide (Samsung) est couverte par les totaux journaliers
    // de la même famille : ce n'est pas une « lecture incomplète ».
    if (task.diagnostic?.fault?.reason == HealthFailureReason.SDK_RECORD_INVALID_INTERVAL &&
        syncTaskType(task) in com.programmesport.healtharchive.HealthConnectDailyAggregateReader.types) null
    else when (task.effectiveResult) {
    HealthTaskResult.MISSING_PERMISSION -> if (task.diagnostic?.fault?.code == HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED)
        "historique étendu non autorisé lors de la lecture" else "autorisation retirée"
    HealthTaskResult.UNAVAILABLE -> "non disponible sur ce téléphone"
    HealthTaskResult.SOURCE_ERROR -> "la source n'a pas terminé la lecture"
    HealthTaskResult.LOCAL_ERROR -> "enregistrement interrompu, réessaie"
    HealthTaskResult.PENDING -> "lecture incomplète, reprise automatique"
    HealthTaskResult.SUCCESS, HealthTaskResult.EMPTY -> if (task.cursor?.complete != true) "lecture incomplète, reprise automatique" else null
}

/** These receipts survive the job ticket. They identify already admitted HC families,
 * never a Samsung preview still requiring its existing confirmation. */
internal fun healthConnectHasPublishedFamilies(run:HealthImportRun):Boolean =
    HealthImportIdentity.source(run)==HealthImportSource.HEALTH_CONNECT &&
        (run.request["hcCommittedFamilies"] as? JsonObject)?.isNotEmpty()==true

internal fun samsungManualStatusFr(state:SamsungManualImportState):String {
    val families=state.failedFamilies.sorted().take(3).map { key->
        if(key.startsWith("TOTAL:"))"Totaux Samsung Health"
        else samsungSyncTypes[key.substringAfter(':')]?.let(::syncFamilyName) ?: "Données Samsung Health"
    }.distinct().joinToString(", ").ifEmpty {"La lecture"}
    return when(state.phase) {
        SamsungManualImportPhase.RUNNING -> "Synchronisation en cours."
        SamsungManualImportPhase.RETRYING -> "$families : nouvel essai automatique."
        SamsungManualImportPhase.FAILED -> "$families : lecture non terminée. Réessaie."
        SamsungManualImportPhase.CANCELLED -> "Synchronisation arrêtée."
        SamsungManualImportPhase.SUCCEEDED -> "À jour"+(state.finishedAt?.let { value->
            runCatching {Instant.parse(value).atZone(java.time.ZoneId.systemDefault()).format(
                java.time.format.DateTimeFormatter.ofPattern("d MMM · HH 'h' mm",java.util.Locale.FRENCH))}.getOrNull()
        }?.let {" · $it"} ?: "")
    }
}

internal fun samsungHasPublishedFamilies(run:HealthImportRun):Boolean =
    HealthImportIdentity.source(run)==HealthImportSource.SAMSUNG_DIRECT &&
        (run.request["samsungCommittedFamilies"] as? JsonObject)?.isNotEmpty()==true

/** Metadata and committed journal heads only. No SDK call, permission request or import. */
internal fun healthSyncResultFacts(data: HealthDataStore, snapshot: Snapshot, facts: SyncFacts): SyncFacts {
    val dates = data.latestJournalMeasurements().mapValues { it.value.toEpochMilli() }.toMutableMap()
    // The older Health Connect importer writes into the sports journal, not the raw archive.
    snapshot.entries.filter { !it.deleted && it.source == HealthImport.SOURCE }.forEach { entry ->
        val typeAndAt = when (entry.kind) {
            "activity" -> Codec.json.decodeFromString<Activity>(entry.payload).let { "ExerciseSessionRecord" to it.at }
            "observation" -> Codec.json.decodeFromString<Observation>(entry.payload).let { observation ->
                val type = when (observation.metric) {
                    "weight" -> "WeightRecord"; "steps" -> "StepsRecord"; "sleep" -> "SleepSessionRecord"
                    "rhr", "resting_heart_rate" -> "RestingHeartRateRecord"; "hrv", "hrv_rmssd" -> "HeartRateVariabilityRmssdRecord"
                    else -> observation.metric
                }
                type to observation.at
            }
            else -> null
        }
        typeAndAt?.let { (type, at) -> val key = "health_connect" to type; dates[key] = maxOf(dates[key] ?: Long.MIN_VALUE, at) }
    }
    val milestones = data.importMilestones()
    val openings = healthOpeningFacts(data)
    val rows = mutableListOf<SyncFamilyResult>()
    var pending = facts.pending
    var reviewWaiting = facts.manualReview
    var reviewSource = "health_connect_legacy".takeIf { facts.manualReview || facts.pending > 0 }
    val successes = mutableListOf<Long>()
    val errors = mutableListOf<String>()
    val samsungManual=SamsungManualImports.latest(data)
    val samsungRunning=samsungManual?.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING)
    var reading = facts.readingNow || samsungRunning
    var manualConfirmed = false
    val activeSources = mutableListOf<String>()
    var manualSummary:String?=samsungManual?.takeIf {samsungRunning}?.let(::samsungManualStatusFr)
    // Global card: active work > terminal failure > historical success/stop.
    var manualSummaryPriority=if(samsungRunning)2 else -1
    var manualSummaryIsSuccess=false
    val samsungActive = dates.keys.any { it.first == "samsung_direct" } ||
        milestones[com.programmesport.healtharchive.HealthImportSource.SAMSUNG_DIRECT].orEmpty().isNotEmpty() ||
        BackfillChannel.SAMSUNG_DIRECT in openings.channels
    HealthCoverage.sources.forEach { source ->
        val provider = if (source == com.programmesport.healtharchive.HealthImportSource.SAMSUNG_DIRECT) "samsung_direct" else "health_connect"
        val name = if (provider == "samsung_direct") "Samsung Health" else "Health Connect"
        val queue = data.pendingImports(source)
        val latest = HealthCoverage.latestAttempt(milestones[source].orEmpty() + queue.mapNotNull { it.run })
        val sourceDates = dates.filterKeys { it.first == provider }
        if(latest?.let {HealthConnectDurableImport.ownsRun(data,it.id)}==true) {
            val manual=HealthConnectDurableImport.latestManual(data)
            if(manual!=null) {
                val priority=when(manual.phase) {
                    HealthManualImportPhase.RUNNING, HealthManualImportPhase.RETRYING, HealthManualImportPhase.WAITING_FOREGROUND -> 2
                    HealthManualImportPhase.FAILED -> 1
                    else -> 0
                }
                if(manualSummary==null || priority>manualSummaryPriority || priority==2) {
                    manualSummary=healthManualStatusFr(manual);manualSummaryPriority=priority
                    manualSummaryIsSuccess=manual.phase==HealthManualImportPhase.SUCCEEDED
                }
            }
        }
        if(provider=="samsung_direct" && latest?.let {SamsungManualImports.ownsRun(data,it.id)}==true && samsungManual!=null) {
            val priority=when(samsungManual.phase) {
                SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING -> 2
                SamsungManualImportPhase.FAILED -> 1
                else -> 0
            }
            if(manualSummary==null || priority>manualSummaryPriority || priority==2) {
                manualSummary=samsungManualStatusFr(samsungManual);manualSummaryPriority=priority
                manualSummaryIsSuccess=samsungManual.phase==SamsungManualImportPhase.SUCCEEDED
            }
        }
        if (latest == null && sourceDates.isEmpty() && provider == "samsung_direct" && BackfillChannel.SAMSUNG_DIRECT !in openings.channels && !samsungRunning) return@forEach
        if (latest == null && sourceDates.isEmpty() && provider == "health_connect" && samsungActive && !facts.autoEnabled &&
            !facts.manualReview && facts.pending == 0 &&
            BackfillChannel.HEALTH_CONNECT !in openings.channels) return@forEach
        activeSources += name
        if (queue.any { it.problem != null }) errors += "$name : état local indisponible"
        if (latest?.status in setOf(com.programmesport.healtharchive.HealthImportStatus.CANCELLED,
                com.programmesport.healtharchive.HealthImportStatus.PAUSED)) errors += "$name : synchronisation interrompue"
        val reviews = queue.mapNotNull { it.run }.filter {
            it.status == com.programmesport.healtharchive.HealthImportStatus.REVIEW &&
                !HealthConnectDurableImport.ownsRun(data,it.id) && !healthConnectHasPublishedFamilies(it) &&
                !(provider=="samsung_direct" && SamsungManualImports.ownsRun(data,it.id)) && !samsungHasPublishedFamilies(it)
        }
        reviewWaiting = reviewWaiting || reviews.isNotEmpty()
        if (reviewSource == null && reviews.isNotEmpty()) reviewSource = provider
        pending += reviews.sumOf { it.records + it.deletions }
        reading = reading || latest?.status == com.programmesport.healtharchive.HealthImportStatus.READING ||
            (latest?.let {HealthConnectDurableImport.ownsRun(data,it.id)}==true &&
                HealthConnectDurableImport.latestManual(data)?.phase in setOf(HealthManualImportPhase.RUNNING,HealthManualImportPhase.RETRYING)) ||
            (provider=="samsung_direct" && latest?.let {SamsungManualImports.ownsRun(data,it.id)}==true &&
                SamsungManualImports.latest(data)?.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING))
        val tasks = latest?.tasks.orEmpty().groupBy(::syncTaskType)
        if(latest!=null && latest.status==HealthImportStatus.REVIEW && healthConnectHasPublishedFamilies(latest)) {
            val failed=tasks.mapNotNull { (type,family)->
                family.mapNotNull(::syncTaskReason).distinct().takeIf {it.isNotEmpty()}?.let {
                    "${syncFamilyName(type)} : ${it.joinToString(" ; ")}"
                }
            }
            errors+=failed.ifEmpty {listOf("Health Connect : lecture incomplète")}
            if(manualSummary==null)manualSummary=(failed.firstOrNull() ?: "Lecture incomplète")+". Reprends la synchronisation."
        }
        if(latest!=null && latest.status==HealthImportStatus.REVIEW && samsungHasPublishedFamilies(latest)) {
            val failed=tasks.mapNotNull { (type,family)->
                family.mapNotNull(::syncTaskReason).distinct().takeIf {it.isNotEmpty()}?.let {
                    "${syncFamilyName(type)} : ${it.joinToString(" ; ")}"
                }
            }
            errors+=failed.ifEmpty {listOf("Samsung Health : lecture incomplète")}
            if(manualSummary==null)manualSummary=(failed.firstOrNull() ?: "Lecture incomplète")+". Reprends la synchronisation."
        }
        val hasConfirmedCompleteFamily = latest?.status == com.programmesport.healtharchive.HealthImportStatus.CONFIRMED &&
            tasks.values.any { family -> family.all { syncTaskReason(it) == null } }
        if (latest != null && latest.tasks.isNotEmpty() &&
            (latest.tasks.all { syncTaskReason(it) == null } || hasConfirmedCompleteFamily)) {
            latest.finishedAt?.let { successes += Instant.parse(it).toEpochMilli() }
        }
        if (hasConfirmedCompleteFamily && latest?.finishedAt != null) {
            val selection = (latest.request["hcChoice"] as? JsonObject) ?: latest.request
            if (selection["automatic"]?.jsonPrimitive?.booleanOrNull != true) manualConfirmed = true
        }
        if (latest?.partial == true && tasks.isEmpty()) errors += "$name : lecture incomplète"
        val types = (sourceDates.keys.map { it.second } + tasks.keys).toMutableSet()
        if (provider == "health_connect") types += HealthCategory.entries.map { HealthPermissions.record(it).simpleName!! }
        types.forEach { type ->
            val familyTasks = tasks[type].orEmpty()
            val category = HealthCategory.entries.firstOrNull { HealthPermissions.record(it).simpleName == type }
            val access = category?.let { c -> facts.categories.firstOrNull { it.titleFr == c.title } }
            val historyReason = familyTasks.firstOrNull { it.effectiveResult == HealthTaskResult.MISSING_PERMISSION &&
                it.diagnostic?.fault?.code == HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED }
                ?.let { "historique étendu non autorisé lors de la lecture" }
            val permissionLost = access?.let { it.wanted && !it.granted }
                ?: (historyReason == null && familyTasks.any { it.effectiveResult == HealthTaskResult.MISSING_PERMISSION })
            val unsupported = !permissionLost && familyTasks.isNotEmpty() && familyTasks.all {
                it.effectiveResult == HealthTaskResult.UNAVAILABLE && it.diagnostic?.fault?.reason == HealthFailureReason.SDK_UNSUPPORTED_OPERATION
            }
            val complete = familyTasks.isNotEmpty() && familyTasks.all { syncTaskReason(it) == null } ||
                (familyTasks.isEmpty() && access?.granted == true && facts.lastSuccess != null && facts.error == null && facts.autoStatus == HealthAutoStatus.NO_CHANGES)
            val permissionReason = if (permissionLost) {
                if (familyTasks.any { it.diagnostic?.fault?.reason == HealthFailureReason.PERMISSION_REVOKED }) "autorisation retirée" else "non autorisé"
            } else null
            val reason = if (historyReason != null) listOfNotNull(permissionReason, historyReason).joinToString(" ; ")
                else if (permissionReason != null) permissionReason else familyTasks.mapNotNull(::syncTaskReason).distinct()
                .joinToString(" ; ").replace("la source", name).takeIf { it.isNotEmpty() }
            rows += SyncFamilyResult("$provider:$type", syncFamilyName(type), sourceDates[provider to type],
                if (permissionLost) false else access?.granted, complete, reason,
                wanted = access?.wanted ?: (tasks.isEmpty() || type in tasks), unsupported = unsupported,
                hasData = sourceDates.containsKey(provider to type))
        }
    }
    facts.lastSuccess?.let(successes::add)
    facts.error?.let(errors::add)
    return facts.copy(openingSync = openings.channels, samsungDirectActive = openings.samsungDirectActive,
        readingNow = reading, manualReview = reviewWaiting, result = SyncResultFacts(activeSources.distinct().joinToString(" · ").ifEmpty { "Health Connect" },
            dates.values.maxOrNull(), successes.maxOrNull(), rows, pending, errors.distinct().joinToString(" ; ").takeIf { it.isNotEmpty() },
            automatic = openings.channels.isNotEmpty(), reviewSource = reviewSource, manualConfirmed = manualConfirmed, summaryFr=manualSummary, summaryIsSuccess=manualSummaryIsSuccess))
}

@Composable internal fun rememberHealthSyncResult(vm: AppModel, snapshot: Snapshot, facts: SyncFacts,
    dataOverride: HealthDataStore? = null, refreshToken: Int = 0): SyncFacts {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) revision++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val enriched by produceState(facts.copy(result = SyncResultFacts("Health Connect", null, null, emptyList(), problemFr = "Vérification des données locales…", journalKnown = false)),
        facts, snapshot.entries, revision, dataOverride, refreshToken) {
        value = try { withContext(Dispatchers.IO) { healthSyncResultFacts(dataOverride ?: HealthDataFiles.open(context), snapshot, facts) } }
        catch (c: CancellationException) { throw c }
        catch (t: Throwable) {
            if (ScreenFailures.fatal(t)) throw t
            facts.copy(result = SyncResultFacts("Health Connect", null, null, emptyList(), problemFr = "État local indisponible. Réessaie.", journalKnown = false))
        }
    }
    return enriched
}
