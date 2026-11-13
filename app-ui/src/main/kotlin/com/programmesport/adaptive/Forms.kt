package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.*
import java.time.ZoneId
import java.util.UUID

/** Ends text editing before a deliberate navigation or confirmation gesture; never submits a form. */
@Composable
internal fun rememberClearInputFocus(): () -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(focus, keyboard) { { focus.clearFocus(); keyboard?.hide(); Unit } }
}

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    hint: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    help: String? = null,
    invalid: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 6,
) {
    val clearInput = rememberClearInputFocus()
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = hint?.let { { Text(it) } },
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = { clearInput() }),
        supportingText = help?.let { { Text(it) } },
        isError = invalid,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

@Composable
fun PaceField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    travel: TravelMode = TravelMode.RUN,
) {
    val parsed = runCatching { PaceInput.parseMinutes(value, travel) }
    val help =
        if (value.isBlank()) {
            "Temps pour parcourir 1 km. Exemple : 5,5 min/km = 5 min 30 s par kilomètre."
        } else if (parsed.isSuccess) {
            parsed.getOrNull()?.let(PaceInput::explanation)
        } else {
            parsed.exceptionOrNull()?.message ?: "Saisis une allure en minutes par km."
        }
    Field(label, value, onChange, "Ex. : 5 ou 5,5", KeyboardType.Decimal, help, parsed.isFailure)
}

@Composable
fun Choose(label: String, value: String, options: Map<String, String>, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val clearInput = rememberClearInputFocus()
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedButton(
            { clearInput(); expanded = true },
            Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics {
                contentDescription = "$label : ${options[value] ?: value}"
                stateDescription = if (expanded) "Options ouvertes" else "Options fermées"
            }.testTag("choice-$label"),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text(options[value] ?: value, Modifier.weight(1f))
            Icon(SportIcons.ChevronDown, null, Modifier.size(20.dp).rotate(if (expanded) 180f else 0f))
        }
        DropdownMenu(expanded, { expanded = false }) {
            options.forEach { (k, v) ->
                DropdownMenuItem(
                    text = { Text(v) },
                    onClick = {
                        if (k != value && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChange(k)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * A dialog sized by its content.
 *
 * Until 0.33 this imposed `fillMaxHeight(.93f)` on *every* modal, so a one-line review such as
 * "Course prévue" filled almost the whole screen — point 7 of the Galaxy recette. The defect was
 * in this shared primitive, not in any one caller, so it is fixed once here: the surface now
 * wraps its content and only starts scrolling when it would exceed [maxHeightFraction].
 */
@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    maxHeightFraction: Float = .9f,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog({ if (dismissEnabled) onDismiss() }, properties = DialogProperties(dismissOnBackPress = dismissEnabled, dismissOnClickOutside = dismissEnabled, usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val clearInput = rememberClearInputFocus()
        val dismiss = { if (dismissEnabled) { clearInput(); onDismiss() } }
        // A single scroll owns title, inputs and actions. A large footer cannot starve the form
        // of its viewport when the keyboard or accessibility text consumes most of the window.
        BoxWithConstraints(Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime)).padding(12.dp), contentAlignment = Alignment.Center) {
            Surface(
                Modifier.fillMaxWidth().heightIn(max = maxHeight * maxHeightFraction)
                    .semantics { paneTitle = title; isTraversalGroup = true }.testTag("form-dialog"),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                val compact = maxHeight < 240.dp
                Column(Modifier.padding(if (compact) 12.dp else 22.dp)) {
                    if (!compact) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(dismiss, Modifier.heightIn(min = 48.dp), enabled = dismissEnabled) { Text("Fermer") }
                    }
                    // The body keeps the same composition owner when IME height changes.
                    // Raw field state inside a caller's content must not be recreated by a layout branch.
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(title, Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                        if (compact) TextButton(dismiss, Modifier.heightIn(min = 48.dp), enabled = dismissEnabled) { Text("Fermer") }
                        content()
                        actions?.invoke(this)
                    }
                }
            }
        }
    }
}

/**
 * A primary action that always says why it cannot be used.
 *
 * Point 8 of the Galaxy recette: "Ne jamais laisser un bouton essentiel grisé sans dire
 * pourquoi." The reason is rendered next to the button, not somewhere above in a scrolling area
 * where it can be off screen.
 */
@Composable
fun ExplainedAction(
    label: String,
    blockedBecause: List<String>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
            onClick,
            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("action-$label"),
            enabled = blockedBecause.isEmpty(),
        ) { Text(label) }
        blockedBecause.forEach {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("blocked-reason"),
            )
        }
    }
}

@Composable
fun Confirm(title: String, text: String, action: String, dismiss: () -> Unit, confirm: () -> Unit) =
    Confirm(title, text, action, dismiss, busy = false, confirm = confirm)

/** [busy] : une opération longue de données (restauration, effacement complet) rend le dialogue
 * inerte et montre une progression, au lieu d'un dialogue figé dont l'action semble disponible. */
@Composable
fun Confirm(title: String, text: String, action: String, dismiss: () -> Unit, busy: Boolean, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        title = { Text(title) },
        text = {
            Column {
                Text(text)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = confirm) { Text(action) } },
        dismissButton = { TextButton(enabled = !busy, onClick = dismiss) { Text("Annuler") } },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    )
}

@Composable
fun ActivityForm(old: Activity?, history: List<Activity>, dismiss: () -> Unit,
    openTrace: ((String) -> Unit)? = null, traceAvailable: Boolean? = null, remove: (() -> Unit)? = null,
    initialSport: String = "strength", courseOptions: (String, Long, ActivityCourseRef?) -> List<ActivityCourses.Choice> = { _, _, _ -> emptyList() },
    save: (Activity) -> Unit,
) = JournalFormHost("activity", "Cette activité", old, old, old, { it.id }, dismiss, save) { source, close, submit ->
    ActivityFormEditor(source, history, close, openTrace, traceAvailable, remove, initialSport, courseOptions, submit)
}

@Composable
internal fun ActivityFormWithReceipt(initial: Activity?, current: Activity?, history: List<Activity>, dismiss: () -> Unit,
    canonicalSource: Activity? = initial, openTrace: ((String) -> Unit)? = null, traceAvailable: Boolean? = null,
    remove: (() -> Unit)? = null, initialSport: String = "strength",
    courseOptions: (String, Long, ActivityCourseRef?) -> List<ActivityCourses.Choice> = { _, _, _ -> emptyList() },
    save: JournalFormSave<Activity>,
) {
    val completing = canonicalSource?.state == ActivityState.PLANNED && initial?.state == ActivityState.COMPLETED
    JournalFormHost("activity", "Cette activité", initial, canonicalSource, current?.takeIf { !completing || it.state == ActivityState.PLANNED }, { it.id }, dismiss, {}, save,
        reloadDisplay = { latest -> if (completing) PlannedActivityRealization.prepare(latest, requireNotNull(initial).at, initial.zone).initial else latest },
    ) { source, close, submit ->
        ActivityFormEditor(source, history, close, openTrace, traceAvailable, remove, initialSport, courseOptions, submit, completing)
    }
}

@Composable
private fun ActivityFormEditor(
    old: Activity?,
    history: List<Activity>,
    dismiss: () -> Unit,
    openTrace: ((String) -> Unit)? = null,
    traceAvailable: Boolean? = null,
    remove: (() -> Unit)? = null,
    initialSport: String = "strength",
    courseOptions: (String, Long, ActivityCourseRef?) -> List<ActivityCourses.Choice> = { _, _, _ -> emptyList() },
    save: (Activity) -> Unit,
    completing: Boolean = false,
) {
    val entryId = rememberSaveable { old?.id ?: UUID.randomUUID().toString() }
    val openingZone = LocalGoalFormZone.current
    val civilTime = rememberSaveable { GoalFormCivilTime(openingZone) }

    var sport by rememberSaveable { mutableStateOf(old?.sport ?: initialSport) }
    val originalDate = rememberSaveable { civilTime.measuredAt(old?.at ?: System.currentTimeMillis()) }
    var at by rememberSaveable { mutableStateOf(originalDate) }
    var minutes by rememberSaveable {
        mutableStateOf(old?.duration?.let { number(it / 60.0) } ?: "")
    }
    var km by rememberSaveable { mutableStateOf(old?.distanceM?.let { number(it / 1000) } ?: "") }
    var rpe by rememberSaveable { mutableStateOf(old?.rpe?.let(::number) ?: "") }
    var carried by rememberSaveable { mutableStateOf(old?.carriedKg?.let(::number) ?: "") }
    var note by rememberSaveable { mutableStateOf(old?.notes ?: "") }
    var context by rememberSaveable { mutableStateOf(old?.context ?: "normal") }
    var error by remember { mutableStateOf<String?>(null) }
    var candidate by rememberSaveable { mutableStateOf<Activity?>(null) }
    var removing by remember {mutableStateOf(false)}
    var courseKey by rememberSaveable { mutableStateOf(old?.course?.let(ActivityCourses::key).orEmpty()) }
    fun currentCourses(): List<ActivityCourses.Choice> {
        val existingCourse = old?.course?.takeIf { sport == old.sport && at == originalDate }
        return runCatching { courseOptions(sport, ObservationFormValues.measuredAt(old?.at, originalDate, at, civilTime::parseMeasuredAt), existingCourse) }.getOrDefault(emptyList())
        .ifEmpty { existingCourse?.let { listOf(ActivityCourses.Choice(it, "Cours déjà associé · voir le planning")) } ?: emptyList() }
    }
    val courses = currentCourses()
    val selectedCourse = courses.firstOrNull { it.key == courseKey }?.ref
    fun editedFields(course: ActivityCourseRef?) = buildSet {
        if (course != old?.course) add("course")
        if (sport != old?.sport) add("sport")
        if (old == null || at != originalDate) add("at")
        if (minutes != (old?.duration?.let { number(it / 60.0) } ?: "")) add("duration")
        if (km != (old?.distanceM?.let { number(it / 1000) } ?: "")) add("distanceM")
        if (rpe != (old?.rpe?.let(::number) ?: "")) add("rpe")
        if (carried != (old?.carriedKg?.let(::number) ?: "")) add("carriedKg")
        if (note != (old?.notes ?: "")) add("notes")
        if (context != (old?.context ?: "normal")) add("context")
    }

    val edited = editedFields(selectedCourse)

    FormDialog(if (completing) "Saisir la réalisation" else if (old == null) "Ajouter une activité" else "Corriger cette activité", dismiss) {
        if (completing) Empty("La séance prévue reste la source. Renseigne uniquement ce que tu as réellement fait : les objectifs prévus ne sont pas des mesures.")
        old?.sources?.firstOrNull {it.recordId?.startsWith("outdoor:")==true}?.let {source ->
            Empty("Source GPS conservée séparément. Corriger cette fiche ne modifie pas les positions enregistrées.")
            Text(old.sources.map(OutdoorPresentation::source).distinct().joinToString(" · "),style=MaterialTheme.typography.bodySmall)
            Empty("La durée GPS va du départ à la fin, pauses incluses. Une durée ou une distance corrigée ici reste une déclaration distincte des mesures source.")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("distanceM" to "Distance","duration" to "Durée","sport" to "Type").forEach {(field,label)->
                    val present=when(field) {"distanceM"->old.distanceM!=null;"duration"->old.duration!=null;else->true}
                    if(present) {
                        val provenance=old.fieldSources[field]
                        val value=if(field=="sport" && provenance?.origin!=Origin.MANUAL)"ton choix" else provenance?.let(OutdoorPresentation::source) ?: "source non précisée"
                        Surface(shape=MaterialTheme.shapes.small,color=MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text("$label · $value",Modifier.padding(6.dp),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            if(ActivityFacts.outdoorNeedsReview(old)) {Text("À relire",style=MaterialTheme.typography.labelLarge);Empty(OutdoorPresentation.REVIEW)}
            val app=LocalContext.current.applicationContext as SportApplication
            val id=source.recordId!!.removePrefix("outdoor:")
            var traceError by remember(id) {mutableStateOf(false)}
            val available by produceState<Boolean?>(traceAvailable,id,traceAvailable) {
                traceError=false
                try {value=traceAvailable ?: app.outdoorRecording.hasTrace(id)}
                catch(c:kotlinx.coroutines.CancellationException) {throw c}
                catch(_:Exception) {traceError=true}
            }
            when(available) {
                true->openTrace?.let {open -> TextButton({open(id)}) {Text("Voir la trace")}}
                false->Empty("trace indisponible sur cet appareil")
                null->Empty(if(traceError)"Lecture de la trace GPS non confirmée." else "Vérification de la trace GPS…")
            }
            if(remove!=null) {
                TextButton({removing=true},Modifier.testTag("activity-outdoor-remove")) {Text("Retirer du journal sportif")}
                Empty(if(available==true)"La trace GPS reste sur l’appareil." else "Le retrait ne supprime aucune trace GPS.")
            }
        }
        Choose("Discipline", sport, sports) { sport = it }
        Field("Date et heure locales", at, { at = it }, "AAAA-MM-JJ HH:MM")
        Empty("Dates saisies dans le fuseau ${civilTime.zone.id}. Une date inchangée conserve son instant et son fuseau d’origine.")
        Choose("Cours réalisé", selectedCourse?.let(ActivityCourses::key).orEmpty(),
            linkedMapOf("" to "Aucun cours confirmé").apply { courses.forEach { put(it.key, it.labelFr) } }) { courseKey = it }
        Text("Seul ton choix confirme un cours précis. Une activité importée n'est jamais associée automatiquement.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("activity-course-help"))

        Field("Durée en minutes · facultatif", minutes, { minutes = it },
            keyboardType = KeyboardType.Number)
        Field("Distance en kilomètres · facultatif", km, { km = it },
            keyboardType = KeyboardType.Decimal)
        Field("${EffortScale.RPE_LABEL} pour la séance · facultatif (0–10)", rpe, { rpe = it },
            keyboardType = KeyboardType.Decimal)
        EffortHelp("seance")
        if (sport == "ruck")
            Field("Charge portée en kg · facultatif", carried, { carried = it },
                keyboardType = KeyboardType.Decimal)
        Choose(
            "Contexte",
            context,
            linkedMapOf(
                "normal" to "Habituel",
                "light" to "Allégé volontairement",
                "pain" to "Douleur",
                "calibration" to "Prise de repères",
            ),
        ) {
            context = it
        }
        Field("Note · facultatif", note, { note = it })
        Empty(
            "Les champs vides restent inconnus. Une musculation saisie sans séries ne crée pas de performance d’exercice."
        )
        if (old?.sets?.isNotEmpty() == true)
            Empty(
                "Les ${old.sets.size} séries guidées sont conservées. Cet écran corrige les informations générales de l’activité."
            )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (remove != null && old?.sources?.none { it.recordId?.startsWith("outdoor:") == true } == true) {
            TextButton({ removing = true }, Modifier.testTag("activity-remove")) { Text("Retirer du journal sportif") }
        }
        ExplainedAction("Enregistrer", if (!completing && old != null && edited.isEmpty()) listOf("Aucune modification") else emptyList()) {
            try {
                // Re-read the complete draft at invocation: an older rendered click may follow a field event before the next frame.
                val selectedCourse = currentCourses().firstOrNull { it.key == courseKey }?.ref
                val currentEdited = editedFields(selectedCourse)
                val duration = minutes.takeIf { it.isNotBlank() }?.let(::decimal)
                val distance = km.takeIf { it.isNotBlank() }?.let(::decimal)
                val effort = rpe.takeIf { it.isNotBlank() }?.let(::decimal)
                val load = carried.takeIf { it.isNotBlank() }?.let(::decimal)
                require(minutes.isBlank() || duration != null && duration > 0)
                require(km.isBlank() || distance != null && distance > 0)
                require(rpe.isBlank() || effort != null && effort in 0.0..10.0)
                require(carried.isBlank() || load != null && load >= 0)
                val time = ObservationFormValues.measuredAt(old?.at, originalDate, at, civilTime::parseMeasuredAt)
                require(time <= System.currentTimeMillis() + 60000) {
                    "Une activité réalisée ne peut pas être datée dans le futur"
                }
                val a =
                    Activity(
                        entryId,
                        sport,
                        time,
                        civilTime.zone.id,
                        duration?.let { (it * 60).toLong() },
                        distance?.times(1000),
                        effort,
                        if (sport == "ruck") load else null,
                        (old?.sources ?: emptyList()) +
                            Source(
                                Origin.MANUAL,
                                if (completing) "réalisation saisie" else if (old == null) "saisie manuelle" else "correction manuelle",
                                at = System.currentTimeMillis(),
                            ),
                        old?.sets ?: emptyList(),
                        old?.planned ?: emptyMap(),
                        context,
                        note.takeIf { it.isNotBlank() },
                        old?.targets ?: emptyList(),
                        course = selectedCourse,
                        state = old?.state ?: ActivityState.COMPLETED,
                        corrected = old != null && !completing,
                        rawObservationIds = old?.rawObservationIds ?: emptySet(),
                        fieldSources = (old?.fieldSources ?: emptyMap()) + buildMap {
                            val manual=Source(Origin.MANUAL,"Arbitrage utilisateur",at=System.currentTimeMillis())
                            if(selectedCourse != old?.course) put("course",manual)
                            if(duration?.let {(it*60).toLong()} != old?.duration) put("duration",manual)
                            if(distance?.times(1000) != old?.distanceM) put("distanceM",manual)
                            if(effort != old?.rpe) put("rpe",manual)
                            if((if(sport=="ruck") load else null) != old?.carriedKg) put("carriedKg",manual)
                            if(note.takeIf {it.isNotBlank()} != old?.notes) put("notes",manual)
                        },
                        reviewState = old?.reviewState ?: ReviewState.VERIFIED,
                        conflicts = old?.conflicts ?: emptyMap(),
                    )
                val corrected = if (completing) a else ActivityFormCorrection.apply(old, a, currentEdited)
                if (Deduplication.candidates(corrected, history).isNotEmpty()) candidate = corrected else save(corrected)
            } catch (e: Exception) {
                error =
                    e.message?.takeIf { it.startsWith("Une activité") }
                        ?: "Vérifie la date et les valeurs positives. RPE entre 0 et 10."
            }
        }
    }
    if(removing) Confirm("Retirer du journal sportif ?","Cette activité sera retirée des calculs de progression et du Coach. Cette action ne supprime aucune trace GPS.","Retirer",{removing=false}) {remove?.invoke();removing=false}
    candidate?.let { a ->
        Confirm(
            "Activité proche détectée",
            "Le journal contient une activité du même sport à un horaire et une durée proches. Aucun rapprochement automatique n’est effectué.",
            "Conserver les deux",
            { candidate = null },
        ) {
            save(a)
            candidate = null
        }
    }
}

val metrics =
    linkedMapOf(
        "weight" to ("Poids" to "kg"),
        "sleep" to ("Sommeil" to "h"),
        "rhr" to ("Fréquence cardiaque au repos" to "bpm"),
        "hrv" to ("VFC / HRV" to "ms"),
        "steps" to ("Pas" to "pas"),
        "spo2" to ("SpO₂" to "%"),
        "fat" to ("Masse grasse estimée par BIA" to "kg"),
        "muscle" to ("Masse musculaire estimée par BIA" to "kg"),
        "water" to ("Eau corporelle estimée par BIA" to "kg"),
        "fat_pct" to ("Masse grasse estimée · taux" to "%"),
        "muscle_pct" to ("Masse musculaire estimée · taux" to "%"),
        "water_pct" to ("Eau corporelle estimée · taux" to "%"),
        "waist" to ("Tour de taille" to "cm"),
        "run_5k_seconds" to ("5 km · temps réalisé" to "s"),
        "pullup_reps" to ("Tractions strictes · répétitions réalisées" to "répétitions"),
        "pushup_reps" to ("Pompes · répétitions réalisées" to "répétitions"),
        "plank_seconds" to ("Gainage · durée réalisée" to "s"),
    )

val biaMetrics = setOf("fat", "muscle", "water", "fat_pct", "muscle_pct", "water_pct")

/**
 * Saisir une mesure, ou corriger une mesure déjà enregistrée.
 *
 * `old` est la seule nouveauté du cycle 0.39, et elle ferme un manque identifié au cycle
 * 0.35 : les mesures étaient créables, et ni modifiables ni supprimables à l'unité. Une
 * valeur saisie de travers n'avait alors que deux issues — la laisser fausser toutes les
 * tendances, ou effacer la catégorie entière.
 *
 * **L'identifiant est conservé** : corriger une mesure produit une révision de la même
 * entrée, pas un doublon. Le journal garde l'ancienne version, comme pour tout le reste.
 *
 * **La provenance aussi.** Une mesure importée que l'on corrige à la main devient une
 * saisie manuelle — le dire serait faux autrement — mais une mesure déjà manuelle garde la
 * sienne, et une estimation BIA reste une estimation. Une donnée dont l'origine changerait
 * en silence est exactement ce que la règle de provenance interdit.
 */
@Composable
fun ObservationForm(old: Observation? = null, known: List<Observation> = emptyList(), dismiss: () -> Unit, save: (Observation) -> Unit) =
    JournalFormHost("observation", "Cette mesure", old, old, old, { it.id }, dismiss, save) { source, close, submit ->
        ObservationFormEditor(source, known, close, submit)
    }

@Composable
internal fun ObservationFormWithReceipt(initial: Observation?, current: Observation?, known: List<Observation>,
    dismiss: () -> Unit, save: JournalFormSave<Observation>,
) = JournalFormHost("observation", "Cette mesure", initial, initial, current, { it.id }, dismiss, {}, save) { source, close, submit ->
    ObservationFormEditor(source, known, close, submit)
}

@Composable
private fun ObservationFormEditor(
    old: Observation? = null,
    /**
     * Les mesures déjà enregistrées, pour comparer à la dernière valeur connue.
     *
     * Sert la remarque de vraisemblance ci-dessous : un écart de douze kilos en trois jours
     * n'est pas refusé — refuser du plausible serait pire — mais il est signalé, parce que
     * c'est presque toujours une virgule mal placée.
     */
    known: List<Observation> = emptyList(),
    dismiss: () -> Unit,
    save: (Observation) -> Unit,
) {
    val entryId = rememberSaveable { old?.id ?: UUID.randomUUID().toString() }
    val openingZone = LocalGoalFormZone.current
    val civilTime = rememberSaveable { GoalFormCivilTime(openingZone) }

    var metric by rememberSaveable { mutableStateOf(old?.metric ?: "weight") }
    var value by rememberSaveable { mutableStateOf(old?.let { ObservationFormValues.editableValue(it.value) } ?: "") }
    val originalDate = rememberSaveable { civilTime.measuredAt(old?.at ?: System.currentTimeMillis()) }
    var at by rememberSaveable { mutableStateOf(originalDate) }
    var context by rememberSaveable { mutableStateOf(old?.context.orEmpty()) }
    var error by remember { mutableStateOf(false) }
    val valuesByMetric = rememberSaveable { mutableMapOf(metric to value) }
    FormDialog(if (old == null) "Ajouter une mesure" else "Corriger la mesure", dismiss) {
        if (old != null) Empty(
            "Mesure enregistrée le ${GoalDates.display(old.at, runCatching { ZoneId.of(old.zone) }.getOrDefault(civilTime.zone))} (${old.zone}) · origine ${old.source.name}. " +
                "La corriger conserve son identifiant : le journal garde la version précédente."
        )
        Choose("Mesure", metric, metrics.mapValues { it.value.first }) { next ->
            if (next != metric) { valuesByMetric[metric] = value; metric = next; value = valuesByMetric[next].orEmpty(); error = false }
        }
        Field("Valeur en ${metrics.getValue(metric).second}", value, { value = it },
            keyboardType = KeyboardType.Decimal)
        Field("Date et heure locales", at, { at = it }, "AAAA-MM-JJ HH:MM")
        Text("Dates saisies dans le fuseau ${civilTime.zone.id}. Une date inchangée conserve son instant et son fuseau d’origine.", style = MaterialTheme.typography.bodySmall)
        Field("Appareil ou contexte · facultatif", context, { context = it })
        if (metric in biaMetrics)
            Empty(
                "La BIA est conservée comme estimation issue d’un appareil. Elle ne détermine pas seule les charges d’entraînement."
            )
        // Remarque de vraisemblance, non bloquante. Le contrôle vit dans le moteur
        // ([MeasurementIntake]) parce qu'il servira la même chose à toute valeur venue
        // d'ailleurs — un fichier, un appareil, une lecture automatique. Il signale, il ne
        // corrige pas : corriger à la place de quelqu'un, c'est inventer une donnée.
        val typed = decimal(value)
        // Rien ne s'affiche tant que la valeur ressemble à une saisie en cours. Voir
        // [MeasurementIntake.looksIncomplete] : sinon la remarque clignote à chaque frappe,
        // et une remarque qui clignote est une remarque qu'on cesse de lire.
        if (typed != null && !MeasurementIntake.looksIncomplete(metric, typed)) {
            val doubts = MeasurementIntake.examine(
                MeasurementCandidate(
                    metric, typed, metrics.getValue(metric).second,
                    runCatching { civilTime.parseMeasuredAt(at) }.getOrDefault(System.currentTimeMillis()),
                    sourceLabel = context.ifBlank { "saisie manuelle" },
                ),
                known,
            ).doubts
            doubts.forEach { Empty("À vérifier : ${it.label}.") }
        }
        if (error) Text("Valeur ou date invalide", color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("observation-form-error").semantics { liveRegion = LiveRegionMode.Polite })
        WideButton("Enregistrer la mesure") {
            try {
                val v = requireNotNull(decimal(value))
                require(v >= 0)
                if (metric == "weight") require(v > 0)
                if (metrics.getValue(metric).second == "%") require(v in 0.0..100.0)
                if (metric == "sleep") require(v <= 24)
                val time = ObservationFormValues.measuredAt(old?.at, originalDate, at, civilTime::parseMeasuredAt)
                require(time <= System.currentTimeMillis() + 60000)
                val unit = metrics.getValue(metric).second
                val origin = when {
                    metric in biaMetrics -> Origin.ESTIMATED
                    // Une mesure corrigée à la main n'est plus la mesure importée : le dire
                    // autrement ferait passer une saisie pour une lecture d'appareil.
                    else -> Origin.MANUAL
                }
                val corrected = old != null &&
                    (old.value != v || old.at != time || old.metric != metric || old.unit != unit)
                save(
                    Observation(
                        entryId,
                        metric,
                        v,
                        unit,
                        time,
                        if (old != null && time == old.at) old.zone else civilTime.zone.id,
                        if (old != null && !corrected) {
                            if (context == old.context.orEmpty()) old.source else old.source.copy(name = context.ifBlank { old.source.name })
                        } else Source(
                            origin,
                            when {
                                context.isNotBlank() -> context
                                corrected -> "saisie manuelle · valeur corrigée"
                                old != null -> old.source.name
                                else -> "saisie manuelle"
                            },
                            at = time,
                        ),
                        context.takeIf { it.isNotBlank() },
                    )
                )
            } catch (_: Exception) {
                error = true
            }
        }
    }
}

@Composable
fun GoalForm(old: Goal?, pack: Pack, dismiss: () -> Unit, save: (Goal) -> Unit) =
    GoalFormWithSource(old, old, pack, dismiss) { _, value -> save(value) }

/** The host supplies a live canonical source; the callback carries the exact displayed source for CAS. */
@Composable
internal fun GoalFormWithSource(
    initial: Goal?, latest: Goal?, pack: Pack, dismiss: () -> Unit,
    ownerIdentity: String? = initial?.id, save: (Goal?, Goal) -> Unit,
) = GoalEditorContinuityHost(initial, latest, "goal-form", dismiss, save, ownerIdentity) { source, close, submit ->
    GoalFormEditor(source, pack, close, submit)
}

/** Exact parent is retained with the raw source and compared again by the caller's transaction. */
@Composable
internal fun GoalFormWithInheritedContext(
    initial: Goal?, latest: Goal?, programs: List<GoalProgram>, pack: Pack, dismiss: () -> Unit,
    ownerIdentity: String? = initial?.id,
    save: (Goal?, GoalProgram?, Goal, (String) -> Unit) -> Unit,
) = GoalEditorContinuityHost(initial, latest, "goal-form", dismiss, { _, _ -> }, ownerIdentity,
    programs = programs, saveWithParent = save) { source, close, submit -> GoalFormEditor(source, pack, close, submit) }

/** The current composition closes only after this exact source-bound submission is acknowledged. */
@Composable
internal fun GoalFormWithReceipt(initial: Goal?, latest: Goal?, programs: List<GoalProgram>, pack: Pack,
    dismiss: () -> Unit, ownerIdentity: String? = initial?.id, save: GoalEditorReceiptSave,
) = GoalEditorWithReceipt(initial, latest, "goal-form-receipt", dismiss, programs, ownerIdentity, save) { source, close, submit ->
    GoalFormEditor(source, pack, close, submit)
}

@Composable
private fun GoalFormEditor(old: Goal?, pack: Pack, dismiss: () -> Unit, save: (Goal) -> Unit) {
    if (old != null && com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(old)) {
        AmbitionProgramMetadataForm(old, dismiss, draftOnly = false, save = save)
        return
    }
    if (old?.exerciseTarget != null) { ExerciseGoalForm(old,pack,pack.equipment,dismiss,save); return }
    if (old?.metric?.startsWith("general_") == true) { GeneralGoalForm(old,pack,dismiss,save); return }
    val running = old?.let { RunningGoals.protocol(pack, it) }
    if (running != null) {
        RunningGoalForm(old, running, dismiss, save)
        return
    }
    val metadata = rememberGoalInheritedMetadata(old)
    val civilTime = metadata.civilTime
    val priority = metadata.priority
    val deadline = metadata.deadline
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var quality by rememberSaveable { mutableStateOf(old?.quality ?: "") }
    var metric by rememberSaveable { mutableStateOf(old?.metric ?: "weight") }
    var target by rememberSaveable { mutableStateOf(old?.target?.let(ObservationFormValues::editableValue) ?: "") }
    var unit by rememberSaveable { mutableStateOf(old?.unit ?: "kg") }
    var baseline by rememberSaveable { mutableStateOf(old?.baseline?.let(ObservationFormValues::editableValue) ?: "") }
    var baselineAt by rememberSaveable { mutableStateOf(old?.baselineAt?.let(civilTime::measuredAt) ?: "") }
    var status by rememberSaveable { mutableStateOf(old?.status?.name ?: "ACTIVE") }
    var lower by rememberSaveable { mutableStateOf(old?.lowerIsBetter?.toString().orEmpty()) }
    var error by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val newGoalId = rememberSaveable { UUID.randomUUID().toString() }
    val newGoalCreated = rememberSaveable { System.currentTimeMillis() }
    val valueDrafts = rememberSaveable { mutableMapOf<String, List<String>>() }
    val metricUnits = rememberSaveable { mutableMapOf(metric to unit) }
    var measureNotice by remember { mutableStateOf<String?>(null) }
    fun retainValues() { valueDrafts["$metric|$unit"] = listOf(target, baseline, baselineAt, lower); metricUnits[metric] = unit }
    fun restoreValues(defaultSense: String = "") {
        val kept = valueDrafts["$metric|$unit"]
        target = kept?.get(0).orEmpty(); baseline = kept?.get(1).orEmpty(); baselineAt = kept?.get(2).orEmpty()
        lower = kept?.get(3) ?: defaultSense
        measureNotice = "Chaque mesure et chaque unité gardent leurs propres valeurs. Aucune valeur n’a été convertie."
    }
    fun dirtyNow() = name != (old?.name ?: "") || quality != (old?.quality ?: "") ||
        metric != (old?.metric ?: "weight") || target != (old?.target?.let(ObservationFormValues::editableValue) ?: "") ||
        unit != (old?.unit ?: "kg") || metadata.changed || baseline != (old?.baseline?.let(ObservationFormValues::editableValue) ?: "") ||
        baselineAt != (old?.baselineAt?.let(civilTime::measuredAt) ?: "") || status != (old?.status?.name ?: "ACTIVE") ||
        lower != old?.lowerIsBetter?.toString().orEmpty()
    val close = { if (dirtyNow()) discard = true else dismiss() }
    FormDialog(if (old == null) "Nouvel objectif" else "Modifier l’objectif", close, actions = {
        val clearInput = rememberClearInputFocus()
        if (error) Text("Vérifie le nom, l’unité, le sens de progression, les valeurs et les dates.",
            Modifier.testTag("goal-form-error").semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
        Text("Enregistrer confirme uniquement cet objectif.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton("Enregistrer l’objectif") {
            clearInput()
            try {
                require(name.isNotBlank() && unit.isNotBlank() && metric.isNotBlank() && lower.toBooleanStrictOrNull() != null)
                val t = target.takeIf { it.isNotBlank() }?.let(::decimal)
                require(target.isBlank() || t != null)
                val base = baseline.takeIf { it.isNotBlank() }?.let(::decimal)
                require(baseline.isBlank() || base != null && baselineAt.isNotBlank())
                val now = System.currentTimeMillis()
                val savedPriority = old?.priority ?: priority.toDouble()
                val savedDeadline = old?.deadline // Field intent is applied once by the shared metadata draft.
                val savedBaselineAt = baselineAt.takeIf { base != null && it.isNotBlank() }?.let {
                    ObservationFormValues.measuredAt(old?.takeIf { it.metric == metric && it.unit == unit }?.baselineAt,
                        old?.baselineAt?.let(civilTime::measuredAt).orEmpty(), baselineAt, civilTime::parseMeasuredAt)
                }
                val source = old ?: Goal(newGoalId, name, quality.takeIf(String::isNotBlank), metric, null, unit, 1.0, null, GoalStatus.ACTIVE, newGoalCreated, now)
                save(source.copy(name = name, quality = quality.takeIf(String::isNotBlank), metric = metric, target = t, unit = unit,
                    priority = savedPriority, deadline = savedDeadline, status = GoalStatus.valueOf(status), modified = now,
                    baseline = base, baselineAt = savedBaselineAt, lowerIsBetter = lower.toBooleanStrict(),
                    inheritProgramPriority = old?.inheritProgramPriority == true && savedPriority == old.priority,
                    inheritProgramDeadline = old?.inheritProgramDeadline == true && savedDeadline == old.deadline))
            } catch (_: IllegalArgumentException) {
                error = true
            } catch (_: java.time.DateTimeException) {
                error = true
            }
        }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("TON REPÈRE")
            Text(name.ifBlank { "Une mesure, un cap." }, style = MaterialTheme.typography.headlineSmall)
            Text(metrics[metric]?.first ?: metric, style = MaterialTheme.typography.titleMedium)
            Text(if (target.isBlank()) "Cible chiffrée non renseignée" else "Cible saisie : $target $unit",
                style = MaterialTheme.typography.bodyLarge)
            Text(when (lower) { "true" -> "Progression vers une valeur plus basse."; "false" -> "Progression vers une valeur plus haute."; else -> "Le sens de progression reste à choisir." },
                style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("Ce que tu suis")
        Field("Nom", name, { name = it })
        Choose("Capacité à développer", quality, mapOf("" to "Suivi sans capacité d’entraînement") + pack.qualities.associate { it.id to it.name }) { quality = it }
        Choose("Mesure suivie", metric, metrics.mapValues { it.value.first }) {
            if (metric != it) {
                retainValues(); metric = it; unit = metricUnits[it] ?: metrics.getValue(it).second; restoreValues()
            }
        }
        Choose("Sens de l’objectif", lower, linkedMapOf("" to "Choisir le sens de progression", "true" to "Diminuer la valeur", "false" to "Augmenter la valeur")) { lower = it }
        Field("Cible chiffrée · facultatif", target, { target = it })
        Field("Unité", unit, { next ->
            if (next != unit) { val sense = lower; retainValues(); unit = next; restoreValues(sense) }
        })
        measureNotice?.let { Text(it, Modifier.testTag("goal-measure-change-notice"), style = MaterialTheme.typography.bodyMedium) }
        SectionHeader("Ton point de départ")
        Text("Une référence datée permet de comparer les valeurs réelles. Laisse-la vide si elle est inconnue.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Field("Référence initiale · facultatif", baseline, { baseline = it })
        Text("Dates dans le fuseau ${civilTime.zone.id}", style = MaterialTheme.typography.labelMedium)
        Field("Date de la référence", baselineAt, { baselineAt = it }, "AAAA-MM-JJ HH:MM")
        SectionHeader("Place dans ton entraînement")
        GoalInheritedMetadataNotice(metadata)
        Choose("Priorité", priority, linkedMapOf("0.5" to "FAIBLE", "1.0" to "MOYENNE", "1.5" to "HAUTE")) { metadata.choosePriority(it) }
        Field("Échéance facultative", deadline, metadata::editDeadline, "JJ/MM/AAAA")
        Choose("Statut", status, linkedMapOf("ACTIVE" to "Actif", "MAINTAIN" to "Entretien", "PAUSED" to "En pause",
            "COMPLETE" to "Atteint", "ABANDONED" to "Abandonné", "ARCHIVED" to "Archivé")) { status = it }
    }
    if (discard) Confirm("Abandonner les modifications ?", "Les valeurs saisies n’ont pas été enregistrées.",
        "Abandonner", { discard = false }, dismiss)
}

@Composable
fun PainForm(old: Pain?, dismiss: () -> Unit, save: (Pain) -> Unit) = PainForm(old, dismiss, null, null, save)

@Composable
fun PainForm(old: Pain?, dismiss: () -> Unit, initialSpot: BodyLocation.Spot?, initialZone: String? = null, save: (Pain) -> Unit) =
    JournalFormHost("pain", "Ce signalement", old, old, old, { it.id }, dismiss, save) { source, close, submit ->
        PainFormEditor(source, close, initialSpot, initialZone, submit)
    }

@Composable
internal fun PainFormWithReceipt(initial: Pain?, current: Pain?, dismiss: () -> Unit,
    initialSpot: BodyLocation.Spot? = null, initialZone: String? = null, save: JournalFormSave<Pain>,
) = JournalFormHost("pain", "Ce signalement", initial, initial, current, { it.id }, dismiss, {}, save) { source, close, submit ->
    PainFormEditor(source, close, initialSpot, initialZone, submit)
}

@Composable
private fun PainFormEditor(old: Pain?, dismiss: () -> Unit, initialSpot: BodyLocation.Spot?, initialZone: String? = null, save: (Pain) -> Unit) {
    val entryId = rememberSaveable { old?.id ?: UUID.randomUUID().toString() }
    val openingZone = LocalGoalFormZone.current
    val civilTime = rememberSaveable { GoalFormCivilTime(openingZone) }

    var zone by rememberSaveable { mutableStateOf(old?.zone ?: initialSpot?.zone ?: initialZone ?: "") }
    var side by rememberSaveable { mutableStateOf(old?.side ?: initialSpot?.side ?: "") }
    var bodyView by rememberSaveable { mutableStateOf(old?.bodyView ?: initialSpot?.view) }
    var kind by rememberSaveable { mutableStateOf(old?.perceivedKind ?: "") }
    var trigger by rememberSaveable { mutableStateOf(old?.trigger ?: "") }
    var advice by rememberSaveable { mutableStateOf(old?.medicalAdvice ?: "") }
    val originalReview = rememberSaveable { old?.reviewAt?.let(civilTime::measuredAt).orEmpty() }
    var review by rememberSaveable { mutableStateOf(originalReview) }
    var details by rememberSaveable {
        mutableStateOf(
            old?.let {
                it.perceivedKind != null ||
                    it.trigger != null ||
                    it.medicalAdvice != null ||
                    it.reviewAt != null
            } ?: false
        )
    }
    var intensity by rememberSaveable { mutableStateOf(old?.intensity?.toString() ?: "") }
    var context by rememberSaveable { mutableStateOf(old?.context ?: "") }
    var note by rememberSaveable { mutableStateOf(old?.note ?: "") }
    var status by rememberSaveable { mutableStateOf(old?.status ?: "active") }
    val originalDate = rememberSaveable { civilTime.measuredAt(old?.at ?: System.currentTimeMillis()) }
    var at by rememberSaveable { mutableStateOf(originalDate) }
    var red by rememberSaveable { mutableStateOf(old?.redFlag ?: false) }
    var rules by rememberJsonDraft(old?.rules ?: setOf("zone"))
    var error by remember { mutableStateOf(false) }
    FormDialog("Douleur ou restriction", dismiss) {
        Text("Dates saisies dans le fuseau ${civilTime.zone.id}.", style = MaterialTheme.typography.bodySmall)
        Empty("Cette saisie adapte les propositions ; elle ne pose pas de diagnostic.")
        BodyMap(zone, side, bodyView) {
            zone = it.zone
            side = it.side
            bodyView = it.view
        }
        Choose(
            "Zone",
            zone,
            mapOf("" to "Choisir une zone") +
                BodyLocation.zones +
                (old?.zone?.takeIf { it !in BodyLocation.zones }?.let { mapOf(it to it) }
                    ?: emptyMap()),
        ) {
            if (zone != it) bodyView = null
            zone = it
        }
        Choose(
            "Côté",
            side,
            mapOf("" to "Choisir ton côté") +
                BodyLocation.sides +
                (old?.side?.takeIf { it !in BodyLocation.sides }?.let { mapOf(it to it) }
                    ?: emptyMap()),
        ) {
            side = it
        }
        if ("zone" in rules) BodyLocation.restrictionScope(zone)?.let { Empty(it) }
        Field("Intensité de 0 à 10", intensity, { intensity = it }, help = "Facultative : vide signifie inconnue, jamais zéro.")
        Field("Date et heure", at, { at = it })
        Field("Contexte d’apparition", context, { context = it })
        Field("Note · facultatif", note, { note = it })
        FilterChip(
            details,
            { details = !details },
            label = { Text("Précisions et suivi facultatifs") },
        )
        if (details) {
            Choose("Sensation perçue", kind, mapOf("" to "Non renseignée") + BodyLocation.kinds) {
                kind = it
            }
            Empty("Ta description personnelle ne confirme pas l’origine de la douleur.")
            Field(
                "Mouvement déclencheur · facultatif",
                trigger,
                { trigger = it },
                help = "500 caractères maximum",
            )
            Field(
                "Avis reçu ou professionnel consulté · facultatif",
                advice,
                { advice = it },
                help = "Tes notes, sans interprétation automatique. 2 000 caractères maximum.",
            )
            Field(
                "Date de réévaluation · facultatif",
                review,
                { review = it },
                "Ex. : 2026-09-20 15:00",
            )
            Empty(
                "Cette date sert à faire le point. Elle ne lève aucune restriction et ne programme pas de notification."
            )
        }
        old?.until?.let {
            Empty(
                "Fin de restriction déjà enregistrée : ${date(it)}. Elle est conservée lors de cette modification."
            )
        }
        Choose(
            "État",
            status,
            linkedMapOf(
                "active" to "Active",
                "recovering" to "En amélioration",
                "resolved" to "Résolue",
            ),
        ) {
            status = it
        }
        Text("Restrictions choisies", fontWeight = FontWeight.SemiBold)
        linkedMapOf(
                "zone" to "Éviter les exercices de cette zone",
                "no_run" to "Sans course",
                "no_impact" to "Sans impacts",
                "no_heavy" to "Sans effort lourd",
                "no_overhead" to "Sans bras au-dessus de la tête",
            )
            .forEach { (id, label) ->
                Row {
                    Checkbox(id in rules, { rules = if (it) rules + id else rules - id })
                    Text(label, Modifier.padding(top = 12.dp))
                }
            }
        Row {
            Checkbox(red, { red = it })
            Text(
                "Douleur thoracique, malaise, signe neurologique ou douleur brutale sévère",
                Modifier.padding(top = 12.dp),
            )
        }
        if (red)
            Text(
                "Interromps l’effort et demande une évaluation médicale. En urgence en France : 15 ou 112.",
                color = MaterialTheme.colorScheme.error,
            )
        if (error)
            Text(
                "Vérifie la zone, le côté, l'intensité (0 à 10), les dates et le contexte. Respecte les limites de longueur des précisions.",
                color = MaterialTheme.colorScheme.error,
            )
        WideButton("Enregistrer") {
            try {
                val level = intensity.takeIf { it.isNotBlank() }?.let { requireNotNull(it.toIntOrNull()) }
                require(
                    (level == null || level in 0..10) && context.isNotBlank() && zone.isNotBlank() && side.isNotBlank()
                )
                val edited =
                    Pain(
                        entryId,
                        zone,
                        side,
                        level,
                        ObservationFormValues.measuredAt(old?.at, originalDate, at, civilTime::parseMeasuredAt),
                        context,
                        rules,
                        status,
                        note.takeIf { it.isNotBlank() },
                        red,
                        until = old?.until,
                        bodyView = bodyView,
                        perceivedKind = kind.takeIf { it.isNotBlank() },
                        trigger = trigger.takeIf { it.isNotBlank() },
                        medicalAdvice = advice.takeIf { it.isNotBlank() },
                        reviewAt = review.takeIf { it.isNotBlank() }?.let { ObservationFormValues.measuredAt(old?.reviewAt, originalReview, it, civilTime::parseMeasuredAt) },
                    )
                require(BodyLocation.valid(edited))
                save(edited)
            } catch (_: Exception) {
                error = true
            }
        }
    }
}

@Composable
fun EquipmentForm(old: Equipment, dismiss: () -> Unit, save: (Equipment) -> Unit) =
    JournalFormHost("equipment", "Ce matériel", old, old, old, { it.id }, dismiss, save) { source, close, submit ->
        source?.let { EquipmentFormEditor(it, close, submit) }
    }

@Composable
internal fun EquipmentFormWithReceipt(initial: Equipment, canonicalSource: Equipment?, current: Equipment?,
    dismiss: () -> Unit, save: JournalFormSave<Equipment>,
) = JournalFormHost("equipment", "Ce matériel", initial, canonicalSource, current, { it.id }, dismiss, {}, save) { source, close, submit ->
    source?.let { EquipmentFormEditor(it, close, submit) }
}

@Composable
private fun EquipmentFormEditor(old: Equipment, dismiss: () -> Unit, save: (Equipment) -> Unit) {
    var chargeMode by rememberSaveable {
        mutableStateOf(if (old.hasRange || old.values.isEmpty()) "range" else "list")
    }
    val useRange = old.canUseRange && chargeMode == "range"
    var values by rememberSaveable {
        mutableStateOf(old.values.joinToString(" ; ", transform = ObservationFormValues::editableValue))
    }
    var minimum by rememberSaveable {
        mutableStateOf((old.minKg ?: old.values.minOrNull())?.let(ObservationFormValues::editableValue) ?: "")
    }
    var maximum by rememberSaveable {
        mutableStateOf((old.maxKg ?: old.values.maxOrNull())?.let(ObservationFormValues::editableValue) ?: "")
    }
    var bands by rememberSaveable { mutableStateOf(old.bands.joinToString(" ; ")) }
    var confirmed by rememberSaveable { mutableStateOf(old.confirmed) }
    var error by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val initialMode = if (old.hasRange || old.values.isEmpty()) "range" else "list"
    fun dirtyNow() = chargeMode != initialMode || values != old.values.joinToString(" ; ", transform = ObservationFormValues::editableValue) ||
        minimum != ((old.minKg ?: old.values.minOrNull())?.let(ObservationFormValues::editableValue) ?: "") ||
        maximum != ((old.maxKg ?: old.values.maxOrNull())?.let(ObservationFormValues::editableValue) ?: "") ||
        bands != old.bands.joinToString(" ; ") || confirmed != old.confirmed
    fun chargesChangedNow() = chargeMode != initialMode || values != old.values.joinToString(" ; ", transform = ObservationFormValues::editableValue) ||
        minimum != ((old.minKg ?: old.values.minOrNull())?.let(ObservationFormValues::editableValue) ?: "") ||
        maximum != ((old.maxKg ?: old.values.maxOrNull())?.let(ObservationFormValues::editableValue) ?: "")
    fun bandsChangedNow() = bands != old.bands.joinToString(" ; ")
    val close = { if (dirtyNow()) discard = true else dismiss() }
    FormDialog(old.name, close, actions = {
        if (error) Text("Vérifie les charges : minimum positif ou nul, maximum au moins égal au minimum ; les autres charges respectent la tare connue.",
            color = MaterialTheme.colorScheme.error)
        Text("Enregistrer conserve les valeurs saisies et leur état de vérification.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton("Enregistrer") {
            try {
                val useRange = old.canUseRange && chargeMode == "range"
                val chargesChanged = chargesChangedNow()
                val bandsChanged = bandsChangedNow()
                val v =
                    values
                        .takeIf { !useRange && it.isNotBlank() }
                        ?.split(';')
                        ?.map {
                            requireNotNull(decimal(it)).also { n ->
                                require(n >= 0 && n >= (old.tare ?: 0.0))
                            }
                        } ?: emptyList()
                require(
                    !confirmed ||
                        old.kind == LoadKind.BODYWEIGHT ||
                        old.kind == LoadKind.BAND ||
                        useRange ||
                        v.isNotEmpty()
                )
                save(
                    old.copy(
                            values = if (chargesChanged) v.distinct().sorted() else old.values,
                            bands = if (bandsChanged) bands.split(';').map { it.trim() }.filter { it.isNotBlank() } else old.bands,
                            confirmed = confirmed,
                            minKg =
                                if (!chargesChanged) old.minKg else if (useRange)
                                    minimum
                                        .takeIf { it.isNotBlank() }
                                        ?.let { requireNotNull(decimal(it)) }
                                else null,
                            maxKg =
                                if (!chargesChanged) old.maxKg else if (useRange)
                                    maximum
                                        .takeIf { it.isNotBlank() }
                                        ?.let { requireNotNull(decimal(it)) }
                                else null,
                        )
                        .also {
                            require(it.valid() && (!confirmed || !useRange || it.hasRange))
                        }
                )
            } catch (_: Exception) {
                error = true
            }
        }
    }) {
        SignatureSurface(SignatureTone.WARM) {
            Overline("TON MATÉRIEL")
            Text(old.name, style = MaterialTheme.typography.headlineSmall)
            Text(if (confirmed) "Vérification sur place confirmée" else "À vérifier sur place",
                style = MaterialTheme.typography.titleMedium)
            Text(when {
                old.kind == LoadKind.BODYWEIGHT -> "Charge au poids du corps."
                old.kind == LoadKind.BAND -> if (bands.isBlank()) "Niveaux non renseignés" else "Niveaux saisis : $bands"
                useRange -> "Plage saisie : ${minimum.ifBlank { "?" }} → ${maximum.ifBlank { "?" }} kg"
                else -> if (values.isBlank()) "Charges non renseignées" else "Charges saisies : $values kg"
            }, style = MaterialTheme.typography.bodyLarge)
        }
        SectionHeader("Charges et conventions")
        if (old.canUseRange) {
            Choose("Saisie des charges", chargeMode, linkedMapOf("range" to "Minimum et maximum", "list" to "Liste de charges précises")) {
                chargeMode = it
            }
            Empty(when (old.kind) {
                LoadKind.PAIR -> "Haltères : indique les kilos d’un seul haltère, par main."
                LoadKind.BAR_TOTAL -> "Charge totale, barre comprise (${old.tare?.let(ObservationFormValues::editableValue) ?: "?"} kg de barre)."
                LoadKind.BODYWEIGHT_PLUS -> "Indique seulement le lest ajouté au poids du corps."
                LoadKind.ADDED_UNKNOWN_TARE -> "Disques ajoutés uniquement ; la tare reste inconnue."
                else -> "Choisis une plage ou une liste selon ton matériel."
            })
        }
        if (useRange) {
            Field(
                if (old.kind == LoadKind.MACHINE) "Charge minimale affichée (kg)"
                else if (old.kind == LoadKind.ADDED_UNKNOWN_TARE) "Charge ajoutée minimale (kg)"
                else "Charge minimale (kg)",
                minimum,
                { minimum = it },
                "Ex. : 10",
                KeyboardType.Decimal,
            )
            Field(
                if (old.kind == LoadKind.MACHINE) "Charge maximale affichée (kg)"
                else if (old.kind == LoadKind.ADDED_UNKNOWN_TARE) "Charge ajoutée maximale (kg)"
                else "Charge maximale (kg)",
                maximum,
                { maximum = it },
                "Ex. : 70",
                KeyboardType.Decimal,
            )
            Empty(
                "Deux champs séparés : minimum 2 et maximum 50 autorisent une charge choisie entre 2 et 50 kg. Tu saisiras la charge réellement disponible lors de l’exercice ; aucun palier n’est inventé."
            )
            if (!old.hasRange && old.values.isNotEmpty())
                Empty(
                    "Les bornes reprennent ton ancienne liste. Vérifie-les : elles remplaceront cette liste uniquement après Enregistrer."
                )
        } else if (old.kind != LoadKind.BODYWEIGHT && old.kind != LoadKind.BAND) {
            Field(
                when (old.kind) {
                    LoadKind.PAIR -> "Masses disponibles par main, séparées par ;"
                    LoadKind.BAR_TOTAL -> "Totaux disponibles, barre comprise, séparés par ;"
                    LoadKind.ADDED_UNKNOWN_TARE -> "Masses ajoutées disponibles, séparées par ;"
                    else -> "Charges affichées disponibles, séparées par ;"
                },
                values,
                { values = it },
                "Exemple de format : 20 ; 22,5 ; 25",
            )
            Empty("Dans ce mode, « 2 ; 50 » signifie uniquement 2 kg et 50 kg. Pour une plage, choisis Minimum et maximum ci-dessus.")
        }
        if (old.kind == LoadKind.BAND)
            Field("Niveaux identifiés, séparés par ;", bands, { bands = it })
        SectionHeader("Vérification sur place")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(confirmed, { confirmed = it })
            Text("J’ai vérifié ce matériel et ces valeurs sur place", Modifier.weight(1f))
        }
        if (old.kind == LoadKind.ADDED_UNKNOWN_TARE)
            Empty(
                "La masse de la barre reste inconnue : seuls les disques ajoutés sont enregistrés."
            )
    }
    if (discard) Confirm("Abandonner les modifications ?", "Ta saisie et ta vérification n’ont pas été enregistrées.",
        "Abandonner", { discard = false }, dismiss)
}

@Composable
fun SettingsForm(old: Settings, dismiss: () -> Unit, save: (Settings) -> Unit) {
    var theme by rememberSaveable { mutableStateOf(old.theme) }
    var interfaceLevel by rememberSaveable { mutableStateOf(old.interfaceLevel) }
    var pace by rememberSaveable {
        mutableStateOf(old.easyPace?.let(PaceInput::minutesText) ?: "")
    }
    var keep by rememberSaveable { mutableStateOf(old.keepScreen) }
    var availability by rememberJsonDraft(old.availability)
    var error by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val dirty = theme != old.theme || interfaceLevel != old.interfaceLevel ||
        pace != (old.easyPace?.let(PaceInput::minutesText) ?: "") || keep != old.keepScreen || availability != old.availability
    val close = { if (dirty) discard = true else dismiss() }
    FormDialog("Préférences", close, actions = {
        if (error) Text("Vérifie l’allure en minutes par km, par exemple 6,5. Laisse vide si elle est inconnue.",
            color = MaterialTheme.colorScheme.error)
        Text("Tes choix prennent effet après Enregistrer.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton("Enregistrer") {
            try {
                val p = PaceInput.parseMinutes(pace)
                save(
                    old.copy(
                        theme = theme,
                        interfaceLevel = interfaceLevel,
                        easyPace = p,
                        keepScreen = keep,
                        availability = availability,
                    )
                )
            } catch (_: Exception) {
                error = true
            }
        }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("À TA MESURE")
            Text("Ta façon de pratiquer.", style = MaterialTheme.typography.headlineSmall)
            Text("${mapOf("simple" to "Simple", "advanced" to "Avancé", "expert" to "Expert")[interfaceLevel] ?: interfaceLevel} · ${mapOf("system" to "Système", "light" to "Clair", "dark" to "Sombre")[theme] ?: theme}",
                style = MaterialTheme.typography.titleMedium)
            val availableCount = sports.keys.filter { it != "other" }.count { (availability[it] ?: "active") == "active" }
            Text("$availableCount activité(s) disponible(s)", style = MaterialTheme.typography.bodyLarge)
        }
        SectionHeader("Lecture et apparence")
        Choose("Niveau de détail", interfaceLevel,
            linkedMapOf("simple" to "Simple", "advanced" to "Avancé", "expert" to "Expert")) { interfaceLevel = it }
        Empty("Le niveau change les détails affichés. L’analyse, la sécurité et ton historique restent complets.")
        Choose("Apparence", theme, linkedMapOf("system" to "Système", "light" to "Clair", "dark" to "Sombre")) { theme = it }
        SectionHeader("Pendant ta séance")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(keep, { keep = it })
            Text("Garder l’écran allumé pendant une séance", Modifier.weight(1f))
        }
        PaceField("Allure facile actuelle (min/km)", pace, { pace = it })
        Empty("Renseigne une allure récemment observée à laquelle tu peux parler. Elle sert de point de départ à la course facile ; elle n’est pas un objectif à forcer.")
        SectionHeader("Activités disponibles")
        Text("Adapte les propositions à ce que tu peux pratiquer aujourd’hui.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        sports.filterKeys { it != "other" }.forEach { (id, label) ->
            Choose(label, availability[id] ?: "active", linkedMapOf("active" to "Disponible", "paused" to "En pause", "unavailable" to "Indisponible")) {
                availability = availability + (id to it)
            }
        }
    }
    if (discard) Confirm("Abandonner les préférences ?", "Les choix de ce brouillon n’ont pas été enregistrés.",
        "Abandonner", { discard = false }, dismiss)
}
