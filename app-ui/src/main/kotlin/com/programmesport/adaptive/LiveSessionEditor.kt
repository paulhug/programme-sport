package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.util.UUID
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

@Composable
fun LiveSessionEditor(vm: AppModel, session: Session, dismiss: () -> Unit) {
    val original = remember(session.id) { session }
    val baseActions = rememberSaveable(session.id) { session.actions.sorted().joinToString("|") }
    val snapshot by vm.state.collectAsState()
    val busy by vm.busy.collectAsState()
    var mode by rememberSaveable { mutableStateOf(PlanEditKind.REPLACE.name) }
    val targets =
        original.plan.steps.filter {
            it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) &&
                it.id !in original.done + original.skipped
        }
    var targetId by rememberSaveable {
        mutableStateOf(
            targets.find { it.id == original.current }?.id ?: targets.firstOrNull()?.id.orEmpty()
        )
    }
    var selected by rememberSaveable {
        mutableStateOf(targets.find { it.id == targetId }?.exercise.orEmpty())
    }
    var search by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("") }
    var seconds by rememberSaveable { mutableStateOf("") }
    var distance by rememberSaveable { mutableStateOf("") }
    var rest by rememberSaveable { mutableStateOf("") }
    var rir by rememberSaveable { mutableStateOf("") }
    var tempo by rememberSaveable { mutableStateOf("") }
    var pace by rememberSaveable { mutableStateOf("") }
    var paceHigh by rememberSaveable { mutableStateOf("") }
    var loadId by rememberSaveable { mutableStateOf("") }
    var kg by rememberSaveable { mutableStateOf("") }
    var band by rememberSaveable { mutableStateOf("") }
    var includeWarmup by rememberSaveable(selected, targetId) { mutableStateOf(false) }
    var warmKg by rememberSaveable(selected, targetId, loadId) { mutableStateOf("") }
    var block by rememberSaveable { mutableStateOf(Block.MAIN.name) }
    var order by rememberSaveable { mutableStateOf(original.plan.steps.map { it.id }) }
    var error by remember { mutableStateOf<String?>(null) }
    var review by remember { mutableStateOf<LiveEditReview?>(null) }
    var suggestionJson by rememberSaveable { mutableStateOf("") }
    var explanation by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var missing by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var generation by remember { mutableIntStateOf(0) }
    var pendingProposal by rememberSaveable {
        mutableStateOf(sets.isBlank() && selected.isNotBlank())
    }
    val trace =
        remember(suggestionJson) {
            suggestionJson
                .takeIf { it.isNotBlank() }
                ?.let { Codec.json.decodeFromString<SuggestionTrace>(it) }
        }
    val kind = PlanEditKind.valueOf(mode)
    val target = targets.find { it.id == targetId }
    fun name(id: String) = vm.pack.exercises.find { it.id == id }?.fr ?: id
    fun manualChange() {
        generation++
        pendingProposal = false
    }
    fun clearProposal() {
        generation++
        pendingProposal = true
        suggestionJson = ""
        explanation = emptyList()
        missing = emptyList()
        sets = ""
        reps = ""
        seconds = ""
        distance = ""
        rest = ""
        rir = ""
        tempo = ""
        pace = ""
        paceHigh = ""
        loadId = ""
        kg = ""
        band = ""
        error = null
    }
    fun requestProposal() {
        if (busy || selected.isBlank()) return
        pendingProposal = false
        val request = ++generation
        val key = "$mode|$targetId|$selected|$block"
        vm.suggestLiveEdit(
            original,
            PlanEditKind.valueOf(mode),
            selected,
            targetId,
            Block.valueOf(block),
            { if (request == generation) error = it },
        ) { result ->
            if (request == generation && key == "$mode|$targetId|$selected|$block") {
                suggestionJson = result.trace?.let { Codec.json.encodeToString(it) }.orEmpty()
                explanation = result.explanation
                missing = result.missing
                result.values?.let { v ->
                    sets = v.sets.toString()
                    reps = v.reps?.toString().orEmpty()
                    seconds = v.seconds?.toString().orEmpty()
                    distance = v.distanceM?.toString().orEmpty()
                    rest = v.rest.toString()
                    rir = v.rir?.toString().orEmpty()
                    tempo = v.tempo.orEmpty()
                    pace = v.paceLow?.let(PaceInput::minutesText).orEmpty()
                    paceHigh = v.paceHigh?.let(PaceInput::minutesText).orEmpty()
                    loadId =
                        v.load
                            ?.let { if (it.kind == LoadKind.BODYWEIGHT) "body" else it.equipment }
                            .orEmpty()
                    kg = v.load?.kg?.toString().orEmpty()
                    band = v.load?.band.orEmpty()
                }
            }
        }
    }
    LaunchedEffect(busy, mode, selected, targetId, block, pendingProposal) {
        if (
            pendingProposal &&
                !busy &&
                selected.isNotBlank() &&
                mode in setOf(PlanEditKind.ADD.name, PlanEditKind.REPLACE.name)
        )
            requestProposal()
    }
    FormDialog("Adapter la séance en cours", dismiss) {
        val checked = review
        if (checked != null) {
            Text("Vérifier l’adaptation", style = MaterialTheme.typography.titleLarge)
            checked.summary.forEach { Text(it) }
            if (kind == PlanEditKind.REORDER)
                order.forEachIndexed { index, id ->
                    Text(
                        "${index + 1}. ${name(original.plan.steps.first { it.id == id }.exercise)}"
                    )
                }
            Empty(
                "Les saisies non validées de l’exercice courant seront à ressaisir si vous changez d’étape. L’adaptation est enregistrée et peut être annulée avant une autre action de séance."
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            WideButton("Appliquer à la suite de la séance", !busy) {
                vm.applyLiveEdit(checked, { error = it }, dismiss)
            }
            Secondary("Revenir aux choix") {
                review = null
                error = null
            }
        } else {
            Empty(
                "${original.actual.size} résultat(s) conservé(s). Modifier le travail à venir ne valide aucune série. Les changements sont inscrits dans le journal."
            )
            Choose(
                "Modification",
                mode,
                linkedMapOf(
                    PlanEditKind.REPLACE.name to "Modifier ou remplacer un exercice",
                    PlanEditKind.ADD.name to "Ajouter un exercice",
                    PlanEditKind.REMOVE.name to "Retirer la suite d’un exercice",
                    PlanEditKind.REORDER.name to "Changer l’ordre",
                ),
            ) {
                mode = it
                clearProposal()
                selected =
                    if (it == PlanEditKind.REPLACE.name)
                        targets.find { t -> t.id == targetId }?.exercise.orEmpty()
                    else ""
            }
            if (kind in setOf(PlanEditKind.REPLACE, PlanEditKind.REMOVE)) {
                Choose(
                    "Étape à adapter",
                    targetId,
                    targets.associate { it.id to "${name(it.exercise)} · ${blockLabel(it.block)}" },
                ) {
                    targetId = it
                    clearProposal()
                    if (mode == PlanEditKind.REPLACE.name) {
                        selected = targets.find { t -> t.id == it }?.exercise.orEmpty()
                    }
                }
                target?.let {
                    Text(
                        "${original.actual.count { r -> r.step == it.id }} série(s) déjà enregistrée(s) ; ${it.sets - original.actual.count { r -> r.step == it.id }} prévue(s) restante(s)."
                    )
                } ?: Empty("Aucune étape de travail à adapter.")
            }
            if (kind == PlanEditKind.REORDER) {
                val fixed = original.done + original.skipped + original.actual.map { it.step }
                Empty(
                    "Monter ou descendre les étapes à venir. Les étapes déjà réalisées restent à leur place ; les prérequis seront contrôlés."
                )
                order.forEachIndexed { index, id ->
                    val step = original.plan.steps.first { it.id == id }
                    Panel("${index + 1}. ${name(step.exercise)}") {
                        Text(blockLabel(step.block))
                        if (id in fixed) Empty("Réalisé ou retiré : position conservée")
                        else
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    {
                                        order =
                                            order.toMutableList().apply {
                                                set(index, order[index - 1])
                                                set(index - 1, id)
                                            }
                                    },
                                    enabled = index > 0 && order[index - 1] !in fixed,
                                    modifier = Modifier.testTag("move-up-$id"),
                                ) {
                                    Text("Monter")
                                }
                                OutlinedButton(
                                    {
                                        order =
                                            order.toMutableList().apply {
                                                set(index, order[index + 1])
                                                set(index + 1, id)
                                            }
                                    },
                                    enabled = index < order.lastIndex && order[index + 1] !in fixed,
                                    modifier = Modifier.testTag("move-down-$id"),
                                ) {
                                    Text("Descendre")
                                }
                            }
                    }
                }
            }
            if (kind in setOf(PlanEditKind.ADD, PlanEditKind.REPLACE)) {
                Field("Chercher un mouvement", search, { search = it })
                Choose(
                    "Nouveau mouvement",
                    selected,
                    vm.pack.exercises
                        .filter {
                            it.id == selected ||
                                search.isBlank() ||
                                (listOf(it.fr, it.en) + it.aliases).any { alias ->
                                    searchText(alias).contains(searchText(search))
                                }
                        }
                        .associate { it.id to it.fr },
                ) {
                    selected = it
                    clearProposal()
                }
                val e = vm.pack.exercises.find { it.id == selected }
                if (e != null) {
                    Text(e.technique.setup)
                    Empty(e.technique.safety)
                    Empty(
                        "Vérifiez la préparation spécifique de ce mouvement. La charge d’un autre exercice n’est pas transférée automatiquement."
                    )
                    if (kind == PlanEditKind.ADD)
                        Choose(
                            "Bloc",
                            block,
                            mapOf(
                                Block.MAIN.name to "Travail principal",
                                Block.CORE.name to "Tronc",
                                Block.MOBILITY.name to "Mobilité",
                            ),
                        ) {
                            block = it
                            clearProposal()
                        }
                    Panel("Proposition de valeurs") {
                        if (explanation.isEmpty())
                            Empty(
                                "Choisissez un mouvement puis demandez une proposition à partir de la séance et de vos repères."
                            )
                        explanation.forEach { Text(it) }
                        missing.forEach { Empty("À renseigner : $it") }
                        if (trace != null)
                            Empty(
                                "Les champs ci-dessous reprennent cette proposition. Vous pouvez les modifier ; rien n’est appliqué avant votre validation."
                            )
                        WideButton("Proposer des valeurs", !busy) { requestProposal() }
                        Empty(
                            "Une nouvelle demande remplace les champs par la nouvelle proposition lorsqu’une dose peut être établie."
                        )
                    }
                    Field(
                        "Séries à effectuer",
                        sets,
                        {
                            manualChange()
                            sets = it
                        },
                        keyboardType = KeyboardType.Number,
                    )
                    Field(
                        "Répétitions" + if (e.unilateral) " par côté" else "",
                        reps,
                        {
                            manualChange()
                            reps = it
                        },
                        keyboardType = KeyboardType.Number,
                    )
                    Field(
                        "Ou durée en secondes" + if (e.unilateral) " par côté" else "",
                        seconds,
                        {
                            manualChange()
                            seconds = it
                        },
                        keyboardType = KeyboardType.Number,
                    )
                    Field(
                        "Ou distance en mètres",
                        distance,
                        {
                            manualChange()
                            distance = it
                        },
                        keyboardType = KeyboardType.Number,
                    )
                    Field(
                        "Repos en secondes",
                        rest,
                        {
                            manualChange()
                            rest = it
                        },
                        keyboardType = KeyboardType.Number,
                    )
                    if (reps.isNotBlank() || tempo.isNotBlank())
                        TempoFields(e.id, tempo) {
                            manualChange()
                            tempo = it
                        }
                    RirTargetField(rir) {
                        manualChange()
                        rir = it
                    }
                    if (e.type == "run") {
                        Field(
                            "Allure en minutes/km",
                            pace,
                            {
                                manualChange()
                                pace = it
                            },
                            keyboardType = KeyboardType.Decimal,
                        )
                        Field(
                            "Limite lente en minutes/km · facultative",
                            paceHigh,
                            {
                                manualChange()
                                paceHigh = it
                            },
                            "Vide = même allure ; par exemple 6,5",
                            KeyboardType.Decimal,
                        )
                    }
                    val loaded =
                        e.equipment.any { id ->
                            vm.pack.equipment.any { it.id == id && it.kind != LoadKind.BODYWEIGHT }
                        }
                    val equipment =
                        snapshot.input(vm.pack).equipment.filter {
                            it.confirmed && it.id in e.equipment && it.kind != LoadKind.BODYWEIGHT
                        }
                    Choose(
                        "Matériel et convention de charge",
                        loadId,
                        (if (!loaded) mapOf("body" to "Poids du corps") else emptyMap()) +
                            equipment.associate { it.id to it.name },
                    ) {
                        manualChange()
                        loadId = it
                        kg = ""
                        band = ""
                    }
                    val inventory = equipment.find { it.id == loadId }
                    if (inventory?.kind == LoadKind.BAND)
                        Choose("Élastique confirmé", band, inventory.bands.associateWith { it }) {
                            manualChange()
                            band = it
                        }
                    else if (inventory != null)
                        EquipmentLoadField("Charge disponible", kg, inventory) {
                            manualChange()
                            kg = it
                        }
                    val canPrepare =
                        SpecificWarmup.eligible(
                            vm.pack,
                            selected,
                            reps.toIntOrNull(),
                            rir.toIntOrNull(),
                        ) && seconds.isBlank() && distance.isBlank()
                    Panel("Préparer ce mouvement") {
                        if (canPrepare || includeWarmup) {
                            FilterChip(
                                includeWarmup,
                                { includeWarmup = !includeWarmup },
                                label = { Text("Ajouter un échauffement spécifique") },
                                modifier = Modifier.testTag("live-specific-warmup"),
                            )
                            Empty(
                                "Proposition du protocole de repères : 1 série de 4 répétitions faciles, tempo 2 / 1 / 2, avant cet exercice. Cet échauffement reste séparé du travail et ne valide rien automatiquement."
                            )
                            if (includeWarmup && inventory != null)
                                EquipmentLoadField(
                                    "Charge d’échauffement choisie",
                                    warmKg,
                                    inventory,
                                    decimal(kg),
                                ) {
                                    warmKg = it
                                }
                            if (includeWarmup)
                                Empty(
                                    "En l’ajoutant, vous confirmez pouvoir réaliser facilement ces 4 répétitions à la difficulté choisie. Sinon, choisissez une variante plus accessible."
                                )
                        } else
                            Empty(
                                "Le protocole court proposé ici concerne 22 mouvements contrôlés, à dose facile : 4 à 10 répétitions et RIR cible au moins 4. Les efforts lourds, explosifs ou complexes nécessitent une préparation dédiée ; ce protocole ne suffit pas à les préparer."
                            )
                    }
                    if (loaded && equipment.isEmpty())
                        Empty(
                            "Confirmez d’abord le matériel et ses charges dans Exercices → Matériel."
                        )
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            WideButton("Vérifier l’adaptation", !busy) {
                try {
                    require(original.actions.sorted().joinToString("|") == baseActions) {
                        "La séance a changé ; fermez puis rouvrez l’adaptation."
                    }
                    var step =
                        if (kind in setOf(PlanEditKind.ADD, PlanEditKind.REPLACE)) {
                            val e =
                                requireNotNull(vm.pack.exercises.find { it.id == selected }) {
                                    "Choisissez un mouvement"
                                }
                            val n = sets.toIntOrNull()
                            val r = reps.takeIf { it.isNotBlank() }?.toInt()
                            val t = seconds.takeIf { it.isNotBlank() }?.toInt()
                            val d = distance.takeIf { it.isNotBlank() }?.let(::decimal)
                            require(
                                n != null &&
                                    n in 1..20 &&
                                    listOfNotNull(r, t, d).size == 1 &&
                                    listOfNotNull(r?.toDouble(), t?.toDouble(), d).all {
                                        it.isFinite() && it > 0
                                    }
                            ) {
                                "Saisissez les séries et une seule dose positive : répétitions, durée ou distance."
                            }
                            require(distance.isBlank() || d != null)
                            val pause = rest.toIntOrNull()
                            require(pause != null && pause in 0..86400) {
                                "Renseignez le repos en secondes"
                            }
                            val margin =
                                rir.takeIf { it.isNotBlank() }
                                    ?.let { value ->
                                        requireNotNull(value.toIntOrNull()) {
                                            "RIR cible : saisissez un seul entier de 0 à 10, par exemple 3."
                                        }
                                    }
                            require(margin == null || margin in 0..10) {
                                "RIR cible : un entier de 0 à 10, ou vide si inconnu."
                            }
                            require(TempoInput.valid(tempo)) {
                                "Complétez les durées du tempo ou saisissez une consigne de rythme."
                            }
                            val inv =
                                snapshot.input(vm.pack).equipment.find {
                                    it.id == loadId && it.confirmed && it.id in e.equipment
                                }
                            val load =
                                if (loadId == "body") Load(LoadKind.BODYWEIGHT)
                                else {
                                    requireNotNull(inv) { "Choisissez le matériel confirmé" }
                                    Load(
                                            inv.kind,
                                            if (inv.kind == LoadKind.BAND) null
                                            else requireNotNull(decimal(kg)),
                                            inv.id,
                                            inv.tare,
                                            band.takeIf { it.isNotBlank() },
                                        )
                                        .also { require(inv.allows(it)) }
                                }
                            val perKm =
                                if (e.type == "run")
                                    requireNotNull(PaceInput.parseMinutes(pace)) {
                                        "Renseignez l’allure en minutes/km"
                                    }
                                else null
                            val slowPace =
                                if (e.type == "run") {
                                    if (paceHigh.isBlank()) perKm
                                    else
                                        requireNotNull(PaceInput.parseMinutes(paceHigh)) {
                                            "Vérifiez la limite lente en minutes/km"
                                        }
                                } else null
                            require(perKm == null || slowPace != null && slowPace >= perKm) {
                                "La limite lente doit être au moins égale à l’allure en minutes/km."
                            }
                            Step(
                                UUID.randomUUID().toString(),
                                e.id,
                                if (kind == PlanEditKind.REPLACE) requireNotNull(target).block
                                else Block.valueOf(block),
                                n,
                                r,
                                t,
                                d,
                                load,
                                pause,
                                tempo.takeIf { it.isNotBlank() },
                                margin,
                                e.unilateral,
                                perKm,
                                slowPace,
                                e.technique.execution,
                                "Adaptation choisie en séance ; seul le réalisé sera compté.",
                                hard =
                                    LiveSessionEditing.demanding(
                                        e,
                                        margin,
                                        perKm,
                                        snapshot.settings.easyPace,
                                    ),
                                dependsOn =
                                    if (kind == PlanEditKind.REPLACE)
                                        SpecificWarmup.remainingPrerequisites(
                                            original,
                                            requireNotNull(target),
                                        )
                                    else emptySet(),
                                suggestion = trace?.takeIf { it.exercise == e.id },
                            )
                        } else null
                    val preparation =
                        if (includeWarmup && step != null) {
                            val main = requireNotNull(step)
                            val load =
                                if (main.load.kind == LoadKind.BODYWEIGHT) main.load
                                else
                                    main.load.copy(
                                        kg =
                                            requireNotNull(decimal(warmKg)) {
                                                "Renseignez la charge d’échauffement choisie."
                                            }
                                    )
                            SpecificWarmup.create(
                                    vm.pack,
                                    main,
                                    load,
                                    UUID.randomUUID().toString(),
                                    snapshot.input(vm.pack).equipment,
                                )
                                .also {
                                    step = main.copy(dependsOn = main.dependsOn + it.id)
                                }
                        } else null
                    val edit =
                        PlanEdit(
                            kind,
                            if (kind in setOf(PlanEditKind.REPLACE, PlanEditKind.REMOVE))
                                requireNotNull(target).id
                            else null,
                            step,
                            if (kind == PlanEditKind.REORDER) order else emptyList(),
                            preparation = preparation,
                        )
                    vm.reviewLiveEdit(original, edit, { error = it }) {
                        review = it
                        error = null
                    }
                } catch (e: Exception) {
                    error = e.message ?: "Vérifiez les champs de l’adaptation"
                }
            }
        }
    }
}
