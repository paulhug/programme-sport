package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.HealthImportStatus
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
private fun syncTaskReason(task: HealthImportTask): String? = when (task.effectiveResult) {
    HealthTaskResult.MISSING_PERMISSION -> if (task.diagnostic?.fault?.code == HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED)
        "historique étendu non autorisé lors de la lecture" else "autorisation retirée"
    HealthTaskResult.UNAVAILABLE -> "non disponible sur ce téléphone"
    HealthTaskResult.SOURCE_ERROR -> if(task.diagnostic?.fault?.reason==HealthFailureReason.SDK_RECORD_INVALID_INTERVAL)
        "sources brutes non lues : intervalle fournisseur invalide" else "la source n'a pas terminé la lecture"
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
    val hcManual=HealthConnectDurableImport.latestManual(data)
    val dailyUnknown=mutableSetOf<String>()
    val dailyScopeMismatch=mutableSetOf<String>()
    val dailyProblems=mutableListOf<String>()
    val spans=hcManual?.dailyUntil.orEmpty().keys.mapNotNull {type->
        HealthManualDailyProgress.span(hcManual,type)?.let {type to it}
    }.toMap()
    val windows=spans.mapValues {(_,span)->HealthDailyCivilScope.Window(span.from,span.until,facts.zone)}
    val today=Instant.ofEpochMilli(facts.now).atZone(facts.zone).toLocalDate()
    val recent=HealthDailyCivilScope.Window(today.minusDays(1),today.plusDays(1),facts.zone)
    // Recent automatic totals need no manual ticket. Query the historical window separately
    // to avoid expanding an old receipt into an unbounded gap up to today.
    val ranges=buildList {
        if(spans.isNotEmpty())add(spans.values.minOf {it.from} to spans.values.maxOf {it.until})
        if(none {recent.from>=it.first && recent.until<=it.second})add(recent.from to recent.until)
    }
    val cached=linkedMapOf<Pair<String,String>,HealthConnectDailyTotal>()
    for((from,until) in ranges)try {
        data.healthConnectDailyTotals(from,until,facts.zone).forEach {cached[it.type to it.day]=it}
    } catch(error:Throwable) {
        if(error is CancellationException || ScreenFailures.fatal(error))throw error
        dailyUnknown+=HealthConnectDailyAggregateReader.types
        dailyProblems+="Health Connect : totaux journaliers conservés non vérifiables pour le moment"
    }
    val cachedRows=cached.values.toList()
    spans.forEach {(type,span)->
        if(!HealthDailyCivilScope.sameZone(java.time.ZoneId.of(span.zone),facts.zone) &&
            !HealthDailyCivilScope.covers(cachedRows,type,windows.getValue(type))) {
            dailyScopeMismatch+=type;dailyUnknown+=type
        }
    }
    cachedRows.forEach {row->
        if(!HealthDailyCivilScope.valid(row)) {
            dailyUnknown+=row.type
            dailyProblems+="Health Connect : un total journalier conservé n'est pas vérifiable"
            return@forEach
        }
        val window=windows[row.type]?.takeIf {HealthDailyCivilScope.contains(row,it)} ?: recent
        val day=HealthDailyCivilScope.measurementDay(row,window) ?: return@forEach
        val key="health_connect" to row.type
        // This is a calendar anchor only in the SAME zone, never a shifted day.
        dates[key]=maxOf(dates[key] ?: Long.MIN_VALUE,day.atStartOfDay(facts.zone).toInstant().toEpochMilli())
    }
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
    val errors = dailyProblems.toMutableList()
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
        val manual=latest?.takeIf {source==HealthImportSource.HEALTH_CONNECT && HealthConnectDurableImport.ownsRun(data,it.id)}
            ?.let {hcManual}
        val scopeMismatch=dailyScopeMismatch.takeIf {manual!=null}.orEmpty()
        if(manual!=null) {
                val priority=when(manual.phase) {
                    HealthManualImportPhase.RUNNING, HealthManualImportPhase.RETRYING, HealthManualImportPhase.WAITING_FOREGROUND -> 2
                    HealthManualImportPhase.FAILED -> 1
                    else -> 0
                }
                if(manualSummary==null || priority>manualSummaryPriority || priority==2) {
                    val rawIncomplete=latest?.tasks?.any {syncTaskReason(it)!=null}==true
                    val scopeIncomplete=scopeMismatch.isNotEmpty()
                    manualSummary=if(scopeIncomplete)"Les totaux conservés dans un autre fuseau ne certifient pas les jours du fuseau actuel. Relis cette période."
                        else if(manual.phase==HealthManualImportPhase.SUCCEEDED && rawIncomplete && HealthManualDailyProgress.hasProgress(manual))
                        "Lecture partielle : les totaux journaliers ont été vérifiés ; certaines sources brutes restent non lues."
                        else healthManualStatusFr(manual)
                    manualSummaryPriority=priority
                    manualSummaryIsSuccess=manual.phase==HealthManualImportPhase.SUCCEEDED && !rawIncomplete && !scopeIncomplete && manual.dailyFaults.isEmpty()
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
        reading = reading || (if(manual!=null)manual.phase in setOf(HealthManualImportPhase.RUNNING,HealthManualImportPhase.RETRYING)
            else latest?.status == com.programmesport.healtharchive.HealthImportStatus.READING) ||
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
            tasks.any { (type,family) -> family.all { syncTaskReason(it) == null } && manual?.dailyFaults?.get(type)==null && type !in scopeMismatch }
        if (latest != null && latest.tasks.isNotEmpty() &&
            (latest.tasks.all { syncTaskReason(it) == null } && manual?.dailyFaults.orEmpty().isEmpty() || hasConfirmedCompleteFamily)) {
            latest.finishedAt?.let { successes += Instant.parse(it).toEpochMilli() }
        }
        if (hasConfirmedCompleteFamily && latest?.finishedAt != null) {
            val selection = (latest.request["hcChoice"] as? JsonObject) ?: latest.request
            if (selection["automatic"]?.jsonPrimitive?.booleanOrNull != true) manualConfirmed = true
        }
        if (latest?.partial == true && tasks.isEmpty()) errors += "$name : lecture incomplète"
        val types = (sourceDates.keys.map { it.second } + tasks.keys + manual?.dailyFaults.orEmpty().keys + manual?.dailyUntil.orEmpty().keys).toMutableSet()
        if (provider == "health_connect") types += HealthCategory.entries.map { HealthPermissions.record(it).simpleName!! }
        types.forEach { type ->
            val familyTasks = tasks[type].orEmpty()
            val category = HealthCategory.entries.firstOrNull { HealthPermissions.record(it).simpleName == type }
            val access = category?.let { c -> facts.categories.firstOrNull { it.titleFr == c.title } }
            val dailyFault=manual?.dailyFaults?.get(type)
            val historyReason = dailyFault?.takeIf {it.code==HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED}
                ?.let {HealthManualDailyProgress.faultFr(it)} ?: familyTasks.firstOrNull { it.effectiveResult == HealthTaskResult.MISSING_PERMISSION &&
                it.diagnostic?.fault?.code == HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED }
                ?.let { "historique étendu non autorisé lors de la lecture" }
            val permissionLost = (access?.let { it.wanted && !it.granted }
                ?: (historyReason == null && familyTasks.any { it.effectiveResult == HealthTaskResult.MISSING_PERMISSION })) ||
                (dailyFault?.result==HealthTaskResult.MISSING_PERMISSION && dailyFault.code!=HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED)
            val unsupported = !permissionLost && familyTasks.isNotEmpty() && familyTasks.all {
                it.effectiveResult == HealthTaskResult.UNAVAILABLE && it.diagnostic?.fault?.reason == HealthFailureReason.SDK_UNSUPPORTED_OPERATION
            }
            // Recette S21+ : sans permission, Calories actives et Distance gardaient « ✓ jusqu'au… » d'une ancienne lecture.
            val complete = access?.granted != false && type !in scopeMismatch && (familyTasks.isNotEmpty() && familyTasks.all { syncTaskReason(it) == null } && dailyFault==null ||
                (dailyFault==null && familyTasks.isEmpty() && access?.granted == true && facts.lastSuccess != null && facts.error == null && facts.autoStatus == HealthAutoStatus.NO_CHANGES))
            val permissionReason = if (permissionLost) {
                if (familyTasks.any { it.diagnostic?.fault?.reason == HealthFailureReason.PERMISSION_REVOKED }) "autorisation retirée" else "non autorisé"
            } else null
            val scopeReason="totaux journaliers du fuseau actuel non vérifiés".takeIf {type in scopeMismatch}
            val issues=listOfNotNull(permissionReason,historyReason,scopeReason,dailyFault?.let(HealthManualDailyProgress::faultFr))+
                familyTasks.mapNotNull(::syncTaskReason)
            val issueFr=issues.distinct().joinToString(" ; ").replace("la source",name).takeIf {it.isNotEmpty()}
            val progress=HealthManualDailyProgress.span(manual,type)
            val reason=if(issueFr!=null && progress!=null)progress.phraseFr()+" ; "+issueFr else issueFr
            rows += SyncFamilyResult("$provider:$type", syncFamilyName(type), sourceDates[provider to type],
                if (permissionLost) false else access?.granted, complete, reason,
                wanted = if(type in manual?.choice?.types.orEmpty())true else access?.wanted ?: (tasks.isEmpty() || type in tasks), unsupported = unsupported,
                hasData = if(sourceDates.containsKey(provider to type))true else if(provider=="health_connect" && type in dailyUnknown && (type !in dailyScopeMismatch || type in scopeMismatch || dailyProblems.isNotEmpty()))null else false)
        }
    }
    facts.lastSuccess?.let(successes::add)
    // Recette S21+ (F1) : le résumé reflète le dernier essai. Un refus rendu par « Synchroniser maintenant » passe devant
    // l'état d'un ancien import manuel en échec ; mais un import manuel RÉUSSI depuis l'emporte (audit du 21/11 : « À jour
    // 17 h 05 » affichait encore « Lecture à vérifier »).
    if (!manualSummaryIsSuccess) facts.error?.let(errors::add)
    if (facts.error != null && manualSummaryPriority < 2 && !manualSummaryIsSuccess) { manualSummary = facts.error; manualSummaryIsSuccess = false }
    // Passe finale du S21+ : l'en-tête lisait l'erreur et la date de la synchronisation AUTOMATIQUE seules ; un import
    // manuel réussi (« À jour · 17 h 05 ») restait « Lecture à vérifier · date inconnue ». Il compte désormais pour les deux.
    val manualSuccessAt = hcManual?.takeIf { manualSummaryIsSuccess && it.phase == HealthManualImportPhase.SUCCEEDED }?.finishedAt
        ?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
    return facts.copy(error = if (manualSummaryIsSuccess) null else facts.error,
        lastSuccess = listOfNotNull(facts.lastSuccess, manualSuccessAt).maxOrNull(),
        openingSync = openings.channels, samsungDirectActive = openings.samsungDirectActive,
        readingNow = reading, manualReview = reviewWaiting, result = SyncResultFacts(activeSources.distinct().joinToString(" · ").ifEmpty { "Health Connect" },
            dates.values.maxOrNull(), successes.maxOrNull(), rows, pending, errors.distinct().joinToString(" ; ").takeIf { it.isNotEmpty() },
            automatic = openings.channels.isNotEmpty(), reviewSource = reviewSource, manualConfirmed = manualConfirmed, summaryFr=manualSummary, summaryIsSuccess=manualSummaryIsSuccess))
}

@Composable internal fun rememberHealthSyncResult(vm: AppModel, snapshot: Snapshot, facts: SyncFacts,
    dataOverride: HealthDataStore? = null, refreshToken: Int = 0,
    deviceClock:CivilClockReading?=null): SyncFacts {
    val context=LocalContext.current
    // Health remains DEVICE-scoped even when sport or Assistant presentation uses another zone.
    val civil=deviceClock ?: rememberCivilClock(Settings())
    val latestCivil by rememberUpdatedState(civil)
    var opened by remember(context,dataOverride) {mutableStateOf(dataOverride)}
    val storeRevision=opened?.changes?.collectAsState()?.value
    val presentation=opened?.presentationEpoch?.collectAsState()?.value
    val scopedFacts=remember(facts,civil.zone,civil.day,civil.refresh) {
        facts.copy(zone=civil.zone,now=civil.now,
            nextWindow=facts.nextWindow.takeIf {HealthDailyCivilScope.sameZone(facts.zone,civil.zone)})
    }
    fun unavailable(message:String)=scopedFacts.copy(result=SyncResultFacts("Health Connect",null,null,emptyList(),
        problemFr=message,journalKnown=false))
    // A new calendar/source owner starts with an empty synchronous slot. A late read
    // can only assign its retired slot, never display yesterday/another zone for a frame.
    val slot=remember(scopedFacts,snapshot.entries,opened,storeRevision,presentation,civil.resumed,refreshToken) {
        mutableStateOf(unavailable("Vérification des données locales…"))
    }
    // Passe 9 du S21+ : le pont D-61 ne tournait qu'à l'ouverture de l'écran. Dès qu'un import manuel se termine (ou que
    // l'archive change), les séances de l'archive rejoignent l'aperçu à confirmer, sans attendre une réouverture.
    // ANR du S21+ : cette lecture prenait le verrou Santé sur le fil principal, pendant la composition. Elle passe sur IO.
    val finished by produceState<String?>(null,opened,storeRevision) {
        val store=opened ?: return@produceState
        value=withContext(Dispatchers.IO) {HealthConnectDurableImport.latestManual(store)?.takeIf {
            it.phase==HealthManualImportPhase.SUCCEEDED || it.phase==HealthManualImportPhase.FAILED }?.finishedAt}
    }
    LaunchedEffect(finished) {
        if(finished!=null && dataOverride==null) runCatching {vm.refreshHealthPreview()}
            .onFailure {if(it is CancellationException)throw it}
    }
    LaunchedEffect(slot) {
        if(!civil.resumed)return@LaunchedEffect
        try {
            if(opened==null) {
                opened=withContext(Dispatchers.IO) {HealthDataFiles.open(context)}
                return@LaunchedEffect
            }
            val store=requireNotNull(opened)
            val lease=HealthDailyCivilScope.ReadLease(civil.zone,store.changes.value,store.presentationEpoch.value)
            val result=withContext(Dispatchers.IO) {healthSyncResultFacts(store,snapshot,scopedFacts)}
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if(!lease.current(latestCivil.zone,store.changes.value,store.presentationEpoch.value) ||
                latestCivil.day!=civil.day || latestCivil.refresh!=civil.refresh)return@LaunchedEffect
            slot.value=result
        } catch(error:CancellationException) {throw error}
          catch(error:Throwable) {
            if(ScreenFailures.fatal(error))throw error
            slot.value=unavailable("État local indisponible. Réessaie.")
        }
    }
    // Minute ticks update age labels without rereading unchanged archive metadata.
    return slot.value.copy(zone=civil.zone,now=civil.now,
        nextWindow=slot.value.nextWindow?.takeIf {it>=civil.now})
}
