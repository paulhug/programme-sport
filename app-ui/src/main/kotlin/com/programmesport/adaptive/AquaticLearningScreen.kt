package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.programmesport.*
import kotlinx.serialization.decodeFromString

@Composable
internal fun AquaticLearningScreen(vm: AppModel, state: Snapshot, dismiss: () -> Unit) {
    val window = LocalContext.current.healthActivity()?.window
    DisposableEffect(window) {
        val release = HealthWindowPrivacy.acquire(window)
        onDispose { release() }
    }
    val busy by vm.busy.collectAsState()
    val rows = state.entries.filter { it.kind == AquaticLearning.KIND && !it.deleted }
    val lessons = rows.map { Codec.json.decodeFromString<AquaticLesson>(it.payload) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRevision by rememberSaveable { mutableStateOf<String?>(null) }
    var skillName by rememberSaveable { mutableStateOf(AquaticSkill.ENTRY.name) }
    var goal by rememberSaveable { mutableStateOf("") }
    // A planned teacher is a plan, never an ongoing authorization to perform an advanced exercise alone.
    var teacherPlanned by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var editingObservation by rememberSaveable { mutableStateOf<Int?>(null) }
    var evidence by rememberSaveable { mutableStateOf(AquaticEvidence.DECLARED.name) }
    var teacher by rememberSaveable { mutableStateOf("") }
    var observedAt by rememberSaveable { mutableStateOf(inputDate(System.currentTimeMillis())) }
    var activityId by rememberSaveable { mutableStateOf("") }
    var lessonPage by rememberSaveable { mutableStateOf(0) }
    var lessonSearch by rememberSaveable { mutableStateOf("") }
    var activityForm by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val lesson = lessons.firstOrNull { it.id == selected }
    val skill = lesson?.skill ?: AquaticSkill.valueOf(skillName)
    val guide = AquaticLearning.guides.getValue(skill)
    fun save(value: AquaticLesson, done: () -> Unit = {}) {
        val revision = if (value.id == selected) selectedRevision else null
        vm.run({ error = it }) {
            val saved = vm.repo.saveAquaticLesson(value, revision)
            selectedRevision = saved.id; error = null; done()
        }
    }
    FormDialog("Mon parcours aquatique", dismiss) {
        Text("Vous savez vous déplacer seul dans l’eau et souhaitez gagner en aisance. Chaque compétence reste à explorer : l’autonomie ne vaut pas maîtrise technique.")
        Text(AquaticLearning.SAFETY)
        Text("Avant la piscine : choisissez un objectif. Après la sortie : consignez la séance puis votre observation. Aucun téléphone à manipuler dans l’eau.")
        Text("Repère proposé : ${AquaticLearning.guides.getValue(AquaticLearning.suggested(lessons)).title}. Ce point n’a pas encore de validation d’enseignant rapportée. Vous pouvez choisir un autre objectif adapté avec lui ; aucun palier ni volume n’est augmenté automatiquement.")
        if (lesson == null) {
            Choose("Objectif à préparer", skillName, AquaticLearning.guides.mapKeys { it.key.name }.mapValues { it.value.title }) {
                skillName = it; goal = ""; teacherPlanned = false
            }
        }
        Text(guide.title, style = MaterialTheme.typography.titleLarge)
        Text(guide.objective)
        Text(guide.instruction)
        Text("À observer : ${guide.indicator}")
        Text("Séances associées à cet objectif : ${AquaticLearning.practiced(lessons, state.activities, skill)}. Ce nombre ne valide aucune compétence.")
        if (lesson == null) {
            Field("Mon objectif personnel", goal, { goal = it.take(1000) })
            if (guide.teacherRequired) {
                FilterChip(teacherPlanned, { teacherPlanned = !teacherPlanned }, label = { Text("Je prépare cet objectif avec un enseignant") })
                Text("Cette préparation reste un sujet de cours. L’enseignant vérifie vos acquis et décide de la tâche sur place.")
            }
            WideButton("Conserver cette préparation", !busy && (!guide.teacherRequired || teacherPlanned)) {
                val v = AquaticLesson(java.util.UUID.randomUUID().toString(), skill, System.currentTimeMillis(),
                    goal.ifBlank { guide.objective }, teacherPlanned)
                save(v) { selected = v.id; activityId = "" }
            }
        } else {
            Text("Objectif conservé : ${lesson.goal}")
            val swims = state.activities.filter { it.sport == "swim" && ActivityFacts.isObserved(it) }.sortedByDescending { it.at }
            val choices = linkedMapOf("" to "Pas encore de séance associée")
            (swims.take(100) + swims.filter { it.id == activityId }).distinctBy { it.id }.forEach { a -> choices[a.id] = "${date(a.at)} · ${a.duration?.let { "$it s" } ?: "durée absente"} · ${a.sources.joinToString { it.name }} · ${a.id.takeLast(6)}" }
            val current = activityId
            Choose("Séance réellement effectuée", current, choices) { activityId = it }
            if (swims.size > 100) Text("Les 100 séances récentes et la séance déjà associée sont proposées. Les autres restent accessibles dans le journal.")
            swims.firstOrNull { it.id == current }?.let { a ->
                Text("Séance associée : ${a.distanceM?.let { number(it) + " m" } ?: "distance non renseignée"}. " +
                    "Origine distance : ${(a.fieldSources["distanceM"]?.name ?: a.sources.joinToString { it.name })}. Aucune longueur déduite de la durée.")
            }
            Text("Si une mesure de montre existe déjà, associez cette séance. Les données Samsung Health / Health Connect gardent leur provenance. Distance, durée et fréquence cardiaque ne prouvent pas une compétence. Les longueurs ne sont affichables que si la source les fournit réellement.")
            Secondary("Renseigner une séance après la piscine") { activityForm = true }
            Choose("Nature de mon observation", evidence, linkedMapOf(
                "DECLARED" to "Compétence que je déclare",
                "PRACTICED" to "Travail réellement pratiqué",
                "TEACHER_OBSERVED" to "Observation faite par un enseignant",
                "TEACHER_VALIDATED" to "Validation donnée par un enseignant")) { evidence = it }
            if (evidence.startsWith("TEACHER")) {
                Field("Enseignant ayant observé", teacher, { teacher = it.take(120) })
                Text("Vous rapportez son avis ; l’application n’authentifie pas une certification. Précisez les conditions et limites de sa validation.")
            }
            Field("Date de l’observation", observedAt, { observedAt = it })
            Field("Constat, confort, aides et difficultés", note, { note = it.take(2000) })
            WideButton("Enregistrer le bilan pédagogique", !busy && note.isNotBlank()) {
                try {
                    val at = parseDate(observedAt)
                    require(at <= System.currentTimeMillis() + 60_000) { "L’observation doit avoir eu lieu." }
                    val observation = AquaticObservation(skill, AquaticEvidence.valueOf(evidence), at, note,
                        teacher.trim().takeIf { evidence.startsWith("TEACHER") && it.isNotBlank() })
                    val observations = editingObservation?.let { index ->
                        lesson.observations.mapIndexed { i, old -> if (i == index) observation else old }
                    } ?: (lesson.observations + observation)
                    save(lesson.copy(activityId = current.takeIf { it.isNotBlank() }, observations = observations)) { note = ""; editingObservation = null }
                } catch (e: Exception) { error = e.message ?: "Vérifiez le bilan." }
            }
            lesson.observations.withIndex().toList().asReversed().forEach { (index, o) ->
                Text("${date(o.at)} · ${when (o.evidence) {
                    AquaticEvidence.DECLARED -> "Déclaration personnelle"
                    AquaticEvidence.PRACTICED -> "Pratique rapportée"
                    AquaticEvidence.TEACHER_OBSERVED -> "Observation de ${o.teacher}, rapportée par vous"
                    AquaticEvidence.TEACHER_VALIDATED -> "Validation de ${o.teacher}, rapportée par vous"
                }} : ${o.note}")
                Secondary("Corriger cette observation du ${date(o.at)}") {
                    editingObservation = index; note = o.note; teacher = o.teacher ?: ""
                    evidence = o.evidence.name; observedAt = inputDate(o.at)
                }
            }
            Secondary("Préparer un autre objectif") { selected = null; selectedRevision = null; activityId = ""; goal = ""; note = ""; editingObservation = null }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        AquaticImportedMeasures()
        Text("Mes préparations et bilans", style = MaterialTheme.typography.titleMedium)
        Field("Rechercher une préparation", lessonSearch, { lessonSearch = it.take(200); lessonPage = 0 })
        val filtered = lessons.filter { ContentSearch.matches(lessonSearch, listOf(it.goal, AquaticLearning.guides.getValue(it.skill).title)) }
            .sortedByDescending { it.preparedAt }
        val page = lessonPage.coerceIn(0, ((filtered.size - 1) / 10).coerceAtLeast(0))
        Text("${filtered.size} préparation(s) · page ${page + 1}")
        filtered.drop(page * 10).take(10).forEach { item ->
            Secondary("${AquaticLearning.guides.getValue(item.skill).title} · ${date(item.preparedAt)} · ${item.observations.size} observation(s)") {
                selected = item.id; selectedRevision = rows.firstOrNull { it.entity == item.id }?.id; activityId = item.activityId ?: ""; note = ""; editingObservation = null; error = null
            }
        }
        if (page > 0) Secondary("Préparations précédentes") { lessonPage = page - 1 }
        if ((page + 1) * 10 < filtered.size) Secondary("Préparations suivantes") { lessonPage = page + 1 }
    }
    if (activityForm) ActivityForm(null, state.activities, { activityForm = false }, initialSport = "swim") { activity ->
        vm.run({ error = it }) { vm.repo.saveActivity(activity); activityForm = false }
    }
}
