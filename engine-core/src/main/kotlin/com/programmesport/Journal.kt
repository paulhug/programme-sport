package com.programmesport

import java.time.ZoneId
import kotlinx.serialization.decodeFromString

object Journal {
    val kinds =
        setOf(
            "aquatic_lesson",
            "ambition_configuration",
            "workout_template",
            "workout_draft",
            "running_opponent",
            "sport_engagement",
            "assessment_battery",
            "battery_result_link",
            "activity",
            "raw_activity",
            "outdoor_activity_link",
            "observation",
            "goal",
            "goal_program",
            "assistant_turn",
            "conversation_meta",
            "editorial_shown",
            "editorial_favorite",
            "pain",
            "equipment",
            "settings",
            "session",
            "decision",
            "test",
            "benchmark",
            "route",
            "health_deletion",
            // Compte rendu de synchronisation. Absent de cet ensemble jusqu'a la 0.38 incluse,
            // alors que `AppModel.recordSyncRun` l'ecrivait : `append` refusait l'entree par
            // `require(Journal.validate(...).isEmpty())`, et l'exception remontait jusqu'en haut
            // du `scope.launch` du Centre de synchronisation. « Verifier maintenant » fermait
            // donc l'application a chaque pression, quel que soit l'etat de Health Connect.
            // `tools/check_journal_kinds.py` ferme cette famille de defaut.
            "sync_run",
        )

    fun visible(entries: List<Entry>): List<Entry> {
        val heads = visibleIncludingDeleted(entries)
        return heads.indexedView(heads.indices.filter { !heads[it].deleted })
    }

    fun visibleIncludingDeleted(entries: List<Entry>): List<Entry> {
        val heads = LinkedHashMap<Pair<String, String>, Int>()
        entries.forEachIndexed { index, entry ->
            val key = entry.kind to entry.entity
            val old = heads[key]?.let { entries[it] }
            if (old == null || entry.recorded > old.recorded ||
                (entry.recorded == old.recorded && entry.id > old.id)) heads[key] = index
        }
        return entries.indexedView(heads.values.toList())
    }

    /** Full-backup references, separately from the two-row append validator. Metadata-only index. */
    fun heldPathReferenceIssues(entries: List<Entry>, checkActive: () -> Unit = {}): List<String> {
        val byId = entries.indices.associateBy { checkActive(); entries[it].id }
        val errors = mutableListOf<String>()
        entries.forEach { entry ->
            checkActive()
            if (entry.kind == "goal" && !entry.deleted) try {
                Codec.json.decodeFromString<Goal>(entry.payload).heldPath?.let { held ->
                    require(held.referenceEventIds.all { id -> id != entry.id && byId[id]?.let { index ->
                        val ref = entries[index]
                        ref.kind != entry.kind || ref.entity != entry.entity || ref.recorded < entry.recorded
                    } == true })
                    com.programmesport.chemin.c6.HeldPathCodec.readBefore(held,
                        held.referenceEventIds.map { id -> entries[requireNotNull(byId[id])] })
                }
            } catch (_: IllegalArgumentException) { errors += "Faits du chemin adopté incomplets ou invalides : ${entry.id}" }
        }
        return errors
    }

    fun validate(entries: List<Entry>, checkActive: () -> Unit = {}): List<String> {
        if (entries.size > InputLimits.MAX_JOURNAL_ENTRIES)
            return listOf("Journal trop volumineux pour cette version")
        val errors = mutableListOf<String>()
        val byId = entries.indices.associateBy { checkActive(); entries[it].id }
        if (byId.size != entries.size) errors += "Identifiants d’événements dupliqués"
        entries.forEach { e ->
            checkActive()
            try {
                require(
                    e.id.isNotBlank() &&
                        e.entity.isNotBlank() &&
                        e.kind in kinds &&
                        e.schema in 1..Versions.DB
                )
                ZoneId.of(e.zone)
                // Bound revision arithmetic and presentation to representable civil dates.
                // In particular Long.MAX_VALUE must not permanently prevent the next edit.
                require(e.at in -62135596800000L..253402300799999L)
                require(e.recorded in 0L..253402300799999L)
                if (e.supersedes != null) {
                    val old = byId[e.supersedes]?.let { entries[it] }
                    require(
                        old != null &&
                            old.entity == e.entity &&
                            old.kind == e.kind &&
                            old.recorded < e.recorded
                    )
                }
                if (!e.deleted) InputLimits.json(e.payload, InputLimits.BACKUP_BYTES)
                if (!e.deleted)
                    when (e.kind) {
                        "ambition_configuration" -> {
                            val value = Codec.json.decodeFromString<AmbitionConfiguration>(e.payload)
                            require(value.validShape() && value.choices.size == 1)
                            val choice = value.choices.single()
                            require(choice.protocolId == null && choice.protocolVersion == null && choice.declarationRef == null)
                            val scope = requireNotNull(choice.conditions["scope_id"])
                            val fields = choice.conditions.filterKeys { it != "scope_id" }.mapValues { requireNotNull(it.value) }
                            require(com.programmesport.chemin.c5.D35CanonicalDeclarations.validDefinitionFields(scope, fields))
                        }
                        "aquatic_lesson" -> {
                            val value = Codec.json.decodeFromString<AquaticLesson>(e.payload)
                            require(value.id == e.entity && AquaticLearning.valid(value))
                        }
                        "running_opponent" -> {
                            val value = Codec.json.decodeFromString<RunningOpponent>(e.payload)
                            require(value.recordingId == e.entity && RunningOpponentEngine.valid(value))
                        }
                        "workout_template" -> {
                            val value = Codec.json.decodeFromString<WorkoutTemplate>(e.payload)
                            require(value.id == e.entity && WorkoutStudio.valid(value))
                        }
                        "workout_draft" -> {
                            val value = Codec.json.decodeFromString<WorkoutDraft>(e.payload)
                            require(e.entity == WorkoutStudio.CURRENT && WorkoutStudio.valid(value))
                        }
                        "sport_engagement" -> {
                            val value = Codec.json.decodeFromString<SportEngagement>(e.payload)
                            require(value.id == e.entity && SportJournalValidation.engagement(value))
                        }
                        "assessment_battery" -> {
                            val value = Codec.json.decodeFromString<AssessmentBattery>(e.payload)
                            require(value.id == e.entity && SportJournalValidation.battery(value))
                        }
                        "battery_result_link" -> {
                            val value = Codec.json.decodeFromString<BatteryResultLink>(e.payload)
                            require(value.entity == e.entity && SportJournalValidation.link(value))
                        }
                        "outdoor_activity_link" -> {
                            val link = Codec.json.decodeFromString<OutdoorActivityLink>(e.payload)
                            require(link.recordingId.matches(Regex("[a-zA-Z0-9-]{1,100}")) &&
                                e.entity == link.recordingId && link.rawId == "outdoor:${link.recordingId}" &&
                                link.activityId.isNotBlank() && link.activityId.length <= 200 &&
                                link.fingerprint.matches(Regex("[a-f0-9]{64}")) && link.confirmedAt >= 0)
                        }
                        "editorial_shown" -> {
                            val shown = Codec.json.decodeFromString<EditorialShown>(e.payload)
                            require(EditorialUserData.valid(shown) && e.entity == shown.key && e.at ==
                                java.time.LocalDate.parse(shown.day).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
                        }
                        "editorial_favorite" -> {
                            val favorite = Codec.json.decodeFromString<EditorialFavorite>(e.payload)
                            require(EditorialUserData.valid(favorite) && e.entity == favorite.entryId &&
                                e.at == EditorialUserData.instant(favorite.addedAt).toEpochMilli())
                        }
                        "assistant_turn" -> {
                            val t = Codec.json.decodeFromString<AssistantTurn>(e.payload)
                            require(t.id == e.entity && t.conversation.isNotBlank() && t.userText.length in 1..4000 &&
                                t.answer.length <= 16000 && t.model.length in 1..200 && t.evidenceIds.size <= 100)
                        }
                        "conversation_meta" -> {
                            val m = Codec.json.decodeFromString<ConversationMeta>(e.payload)
                            require((m.title?.length ?: 0) <= 120)
                        }
                        "health_deletion" -> {
                            val d = Codec.json.decodeFromString<HealthDeletionReceipt>(e.payload)
                            require(
                                d.id == e.entity &&
                                    d.id == HealthImport.id("health_deletion", d.sourceId)
                            )
                            require(
                                d.sourceId.startsWith("record/") &&
                                    d.sourceId.length > 7 &&
                                    d.detectedAt > 0
                            )
                            require(
                                d.category !in setOf(HealthCategory.STEPS, HealthCategory.SLEEP)
                            )
                            require(
                                d.relatedEntities.size <= 3 &&
                                    d.relatedEntities.all { it.isNotBlank() }
                            )
                        }
                        "activity" -> {
                            val a = Codec.json.decodeFromString<Activity>(e.payload)
                            ZoneId.of(a.zone)
                            require(
                                a.id == e.entity &&
                                    a.duration?.let { it > 0 } != false &&
                                    a.activeDuration?.let { it > 0 } != false &&
                                    a.distanceM?.let { it.isFinite() && it > 0 } != false &&
                                    a.rpe?.let { it.isFinite() && it in 0.0..10.0 } != false &&
                                    a.sets.all { ResultValidation.valid(it) } &&
                                    a.targets.all { AdjustmentValidation.valid(it) } &&
                                    a.sets.map { it.id }.distinct().size == a.sets.size
                            )
                        }
                        "raw_activity" -> {
                            val raw = Codec.json.decodeFromString<RawActivityObservation>(e.payload)
                            ZoneId.of(raw.activity.zone)
                            require(raw.id == e.entity && raw.activity.id.isNotBlank() && raw.receivedAt >= 0 &&
                                raw.activity.duration?.let {it>0} != false &&
                                raw.activity.distanceM?.let {it.isFinite() && it>0} != false &&
                                raw.activity.rpe?.let {it.isFinite() && it in 0.0..10.0} != false &&
                                raw.activity.sets.all {ResultValidation.valid(it)})
                        }
                        "observation" -> {
                            val o = Codec.json.decodeFromString<Observation>(e.payload)
                            ZoneId.of(o.zone)
                            require(o.id == e.entity && o.value.isFinite() && o.unit.isNotBlank())
                        }
                        "goal" -> {
                            val g = Codec.json.decodeFromString<Goal>(e.payload)
                            g.heldPath?.let { held ->
                                com.programmesport.chemin.c6.HeldPathCodec.readProject(held)
                                com.programmesport.chemin.c6.HeldPathCodec.checkReferenceShape(held)
                            }
                            require(
                                g.id == e.entity &&
                                    g.name.isNotBlank() &&
                                    listOfNotNull(g.created,g.modified,g.deadline,g.baselineAt).all { it in -62135596800000L..253402300799999L } &&
                                    g.baseline?.isFinite() != false &&
                                    g.ambitionConfiguration?.validShape() != false &&
                                    g.heldPath?.validShape() != false &&
                                    g.priority in 0.5..1.5 &&
                                    g.target?.isFinite() != false &&
                                    g.exerciseTarget?.valid() != false &&
                                    (g.exerciseTarget == null || g.unit == g.exerciseTarget!!.measure.unit) &&
                                    g.exerciseTarget?.acceptsTarget(g.target) != false
                            )
                        }
                        "goal_program" -> {
                            val program = Codec.json.decodeFromString<GoalProgram>(e.payload)
                            require(program.id == e.entity && GoalPrograms.valid(program))
                        }
                        "pain" -> {
                            val p = Codec.json.decodeFromString<Pain>(e.payload)
                            require(p.id == e.entity && BodyLocation.valid(p))
                        }
                        "equipment" -> {
                            val v = Codec.json.decodeFromString<Equipment>(e.payload)
                            require(v.id == e.entity && v.valid())
                        }
                        "settings" -> {
                            val settings = Codec.json.decodeFromString<Settings>(e.payload)
                            settings.timeZoneId?.let { ZoneId.of(it) }
                            require(settings.interfaceLevel in setOf("simple", "advanced", "expert"))
                            require(settings.departure?.valid() != false)
                            require(settings.easyPace == null || settings.easyPace in PaceInput.range(TravelMode.RUN))
                            require(CoachPreferences.valid(settings))
                            require(WeeklyBudgets.issues(settings.weeklyMinutes).isEmpty())
                        }
                        "route" -> {
                            val route = Codec.json.decodeFromString<RunningRoute>(e.payload)
                            require(route.id == e.entity && RouteMath.valid(route))
                        }
                        "session" -> {
                            val s = Codec.json.decodeFromString<Session>(e.payload)
                            require(s.timing == null || SessionTime.valid(s.timing!!))
                            require(
                                s.id == e.entity &&
                                    s.actual.all { ResultValidation.valid(it) } &&
                                    s.plan.steps.all { AdjustmentValidation.valid(it) }
                            )
                            val ids = s.plan.steps.map { it.id }.toSet()
                            require(ids.isNotEmpty() && ids.size == s.plan.steps.size)
                            val prior = mutableSetOf<String>()
                            require(
                                s.plan.steps.all { step ->
                                    val valid = prior.containsAll(step.dependsOn)
                                    prior.add(step.id)
                                    valid
                                }
                            )
                            require(s.current == null || s.current in ids)
                            require(ids.containsAll(s.done + s.pending + s.skipped))
                            require(
                                s.skipped.containsAll(s.retired) &&
                                    SpecificWarmup.validLinks(s.plan.steps) &&
                                    LiveSessionEditing.validUndo(s)
                            )
                            require(LiveSessionEditing.validReference(s.plan, s.plannedReference))
                            require(
                                (s.done intersect s.pending).isEmpty() &&
                                    (s.done intersect s.skipped).isEmpty()
                            )
                            require(
                                s.plan.steps.all { step ->
                                    val dose =
                                        listOfNotNull(
                                            step.reps?.toDouble(),
                                            step.seconds?.toDouble(),
                                            step.distanceM,
                                        )
                                    step.sets > 0 &&
                                        step.rest >= 0 &&
                                        step.load.valid() &&
                                        dose.isNotEmpty() &&
                                        dose.all { it.isFinite() && it > 0 }
                                }
                            )
                            require(
                                listOfNotNull(s.timer, s.workTimer).all { t ->
                                    SessionTime.valid(t)
                                }
                            )
                            require(s.actual.map { it.id }.distinct().size == s.actual.size)
                            require(
                                s.actual.map { it.step to it.ordinal }.distinct().size ==
                                    s.actual.size
                            )
                            require(
                                s.actual.all { r ->
                                    val dose =
                                        listOfNotNull(
                                            r.reps?.toDouble(),
                                            r.seconds?.toDouble(),
                                            r.distanceM,
                                        )
                                    val target = s.plan.steps.find { it.id == r.step }
                                    target != null &&
                                        r.exercise == target.exercise &&
                                        r.block == target.block &&
                                        r.ordinal > 0 &&
                                        dose.isNotEmpty() &&
                                        dose.all { it.isFinite() && it > 0 }
                                }
                            )
                        }
                        "decision" -> {
                            val d = Codec.json.decodeFromString<Decision>(e.payload)
                            require(d.id == e.entity && (d.deferredPlan == null || !d.applied && d.chosen == null && d.deferredPlan!!.isNotBlank()))
                        }
                        "test" -> {
                            val t = Codec.json.decodeFromString<TestResult>(e.payload)
                            require(t.id == e.entity && BenchmarkReducer.validResult(t))
                        }
                        "benchmark" -> {
                            val r = Codec.json.decodeFromString<BenchmarkRun>(e.payload)
                            require(r.id == e.entity && BenchmarkReducer.valid(r))
                        }
                        "sync_run" -> {
                            val r = Codec.json.decodeFromString<SyncRun>(e.payload)
                            // L'identifiant du connecteur est la cle : une source ne garde
                            // qu'un compte rendu, le dernier, et le journal ne grossit pas
                            // d'une entree par appui sur le bouton.
                            require(r.connectorId == e.entity && r.connectorId.isNotBlank())
                            require(r.at in -62135596800000L..253402300799999L)
                            require(r.itemsSeen >= 0 && r.detail.length <= 400)
                            // Un nom d'issue inconnu se lirait « echec » a l'affichage sans
                            // que rien n'ait echoue : une affirmation non mesuree, ce que la
                            // regle de provenance du projet interdit.
                            require(SyncRunOutcome.entries.any { it.name == r.outcomeName })
                            // L'historique vit dans l'entree : il doit donc etre borne ici,
                            // sinon une source bavarde ferait grossir le journal par un
                            // chemin detourne — exactement ce que la cle par connecteur
                            // evite par ailleurs.
                            require(r.history.size <= SyncRuns.MAX_HISTORY)
                            require(r.history.all { event ->
                                event.itemsSeen >= 0 &&
                                    event.detail.length <= 400 &&
                                    event.at in -62135596800000L..253402300799999L &&
                                    SyncRunOutcome.entries.any { it.name == event.outcomeName }
                            })
                        }
                    }
            } catch (_: Exception) {
                errors += "Événement invalide : ${e.id.take(12)}"
            }
        }
        val imports =
            entries.asSequence()
                .filter { it.sourceId != null && it.supersedes == null }
                .map { Triple(it.kind, it.source, it.sourceId) }.toList()
        if (imports.size != imports.toSet().size) errors += "Doublons de source"
        return errors.distinct()
    }

    fun inspect(text: String): Backup {
        InputLimits.json(text, InputLimits.BACKUP_BYTES)
        val b = Codec.json.decodeFromString<Backup>(text)
        require(b.schema in 1..Versions.DB) { "Version de sauvegarde incompatible" }
        val errors = validate(b.entries) + heldPathReferenceIssues(b.entries) + BenchmarkReducer.journalIssues(b.entries)
        require(errors.isEmpty()) { errors.joinToString(" ; ") }
        return b
    }

    fun csv(entries: List<Entry>): String {
        fun cell(s: String): String {
            // CSV quotes alone do not prevent spreadsheet formula evaluation.
            val first = s.trimStart { it.isWhitespace() || it == '\uFEFF' }.firstOrNull()
            val dangerous =
                first in setOf('=', '+', '-', '@', '＝', '＋', '－', '＠') ||
                    s.firstOrNull() in setOf('\t', '\r', '\n')
            val safe = if (dangerous) "'" + s else s
            return "\"" + safe.replace("\"", "\"\"") + "\""
        }
        return "id;entité;type;instant_epoch_ms;fuseau;source;supprime;donnees_json\r\n" +
            entries.joinToString("\r\n") { e ->
                listOf(
                        e.id,
                        e.entity,
                        e.kind,
                        e.at.toString(),
                        e.zone,
                        e.source,
                        e.deleted.toString(),
                        e.payload,
                    )
                    .joinToString(";", transform = ::cell)
            }
    }
}
