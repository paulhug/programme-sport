package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.aquatic.AquaticFamily2027
import com.programmesport.experience.aquatic.AquaticJourney2027
import com.programmesport.experience.aquatic.AquaticSkillState2027
import kotlinx.serialization.decodeFromString

/*
 * N7 — Mon parcours aquatique, Experience 2027. Pensé pour le bord du bassin, téléphone au sec : AVANT la piscine on
 * choisit ce que l'on travaille et on garde un objectif ; APRÈS, on relie la séance réelle puis on écrit son constat ; la
 * PROGRESSION montre ce qui a été rapporté, compétence par compétence, sans niveau ni médaille. Les écritures restent
 * celles de Codex (`saveAquaticLesson`, formulaire d'activité canonique) ; aucune maîtrise n'est déduite d'une mesure.
 */

private enum class AquaticMode { PREPARE, AFTER, PROGRESS }

@Composable
private fun evidenceColor(e: AquaticEvidence?): Color = when (e) {
    null -> MaterialTheme.colorScheme.outline
    AquaticEvidence.DECLARED -> MaterialTheme.colorScheme.onSurfaceVariant
    AquaticEvidence.PRACTICED -> MaterialTheme.colorScheme.secondary
    AquaticEvidence.TEACHER_OBSERVED -> MaterialTheme.colorScheme.tertiary
    AquaticEvidence.TEACHER_VALIDATED -> MaterialTheme.colorScheme.primary
}

private fun evidenceIcon(e: AquaticEvidence?): ImageVector = when (e) {
    null -> OutdoorIcons2027.Wave
    AquaticEvidence.DECLARED -> OutdoorIcons2027.Note
    AquaticEvidence.PRACTICED -> OutdoorIcons2027.Wave
    AquaticEvidence.TEACHER_OBSERVED, AquaticEvidence.TEACHER_VALIDATED -> OutdoorIcons2027.Teacher
}

/** Ce que veut dire chaque nature de bilan, lu avant d'enregistrer. */
private fun evidenceMeaningFr(e: AquaticEvidence) = when (e) {
    AquaticEvidence.DECLARED -> "Votre ressenti, sans séance associée obligatoire. C'est une déclaration, pas une observation."
    AquaticEvidence.PRACTICED -> "Vous avez réellement travaillé ce point pendant la séance associée."
    AquaticEvidence.TEACHER_OBSERVED -> "Un enseignant a observé ce point ; vous rapportez son avis, l'application ne l'authentifie pas."
    AquaticEvidence.TEACHER_VALIDATED -> "Un enseignant vous a dit ce point acquis, dans des conditions précises ; vous rapportez sa validation."
}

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
    var mode by rememberSaveable { mutableStateOf(AquaticMode.PREPARE) }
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
    var timelineShown by rememberSaveable { mutableStateOf(8) }
    var activityForm by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val lesson = lessons.firstOrNull { it.id == selected }
    val skill = lesson?.skill ?: AquaticSkill.valueOf(skillName)
    val guide = AquaticLearning.guides.getValue(skill)
    val states = remember(lessons, state.activities) { AquaticJourney2027.skills(lessons, state.activities) }
    fun save(value: AquaticLesson, done: () -> Unit = {}) {
        val revision = if (value.id == selected) selectedRevision else null
        vm.run({ error = it }) {
            val saved = vm.repo.saveAquaticLesson(value, revision)
            selectedRevision = saved.id; error = null; done()
        }
    }
    fun open(item: AquaticLesson) {
        selected = item.id; selectedRevision = rows.firstOrNull { it.entity == item.id }?.id; activityId = item.activityId ?: ""
        note = ""; editingObservation = null; error = null; mode = AquaticMode.AFTER
    }
    FormDialog("Mon parcours aquatique", dismiss, maxHeightFraction = .96f) {
        Text("Vous savez vous déplacer seul dans l’eau et souhaitez gagner en aisance. Chaque compétence reste à explorer : l’autonomie ne vaut pas maîtrise technique.",
            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("aq-intro"))
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(OutdoorIcons2027.Wave, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Au bassin", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(AquaticLearning.SAFETY, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
        ChoiceTiles(AquaticMode.entries, mode, { when (it) {
            AquaticMode.PREPARE -> "Avant la piscine"
            AquaticMode.AFTER -> "Après la piscine"
            AquaticMode.PROGRESS -> "Ma progression"
        } }, { "aq-mode-${it.name}" }, { when (it) {
            AquaticMode.PREPARE -> OutdoorIcons2027.Calendar
            AquaticMode.AFTER -> OutdoorIcons2027.Note
            AquaticMode.PROGRESS -> OutdoorIcons2027.Trace
        } }) { target ->
            if (target == AquaticMode.PREPARE && mode != AquaticMode.PREPARE) {
                selected = null; selectedRevision = null; activityId = ""; goal = ""; note = ""; editingObservation = null
            }
            mode = target
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("aq-error")) }

        when (mode) {
            AquaticMode.PREPARE -> {
                AquaticSection("Ce que vous travaillez")
                QuietNote("Repère proposé : ${AquaticLearning.guides.getValue(AquaticLearning.suggested(lessons)).title}. Ce point n’a pas encore de validation d’enseignant rapportée. Vous pouvez choisir un autre objectif adapté avec lui ; aucun palier ni volume n’est augmenté automatiquement.")
                SkillMap(states, skill) { chosen -> skillName = chosen.name; goal = ""; teacherPlanned = false }
                GuideCard(guide, AquaticLearning.practiced(lessons, state.activities, skill))
                Field("Mon objectif personnel", goal, { goal = it.take(1000) }, hint = guide.objective, singleLine = false, maxLines = 4)
                if (guide.teacherRequired) {
                    FilterChip(teacherPlanned, { teacherPlanned = !teacherPlanned }, label = { Text("Je prépare cet objectif avec un enseignant") },
                        leadingIcon = { Icon(OutdoorIcons2027.Teacher, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("aq-teacher-planned"))
                    QuietNote("Cette préparation reste un sujet de cours. L’enseignant vérifie vos acquis et décide de la tâche sur place.")
                }
                WideButton("Conserver cette préparation", !busy && (!guide.teacherRequired || teacherPlanned)) {
                    val v = AquaticLesson(java.util.UUID.randomUUID().toString(), skill, System.currentTimeMillis(),
                        goal.ifBlank { guide.objective }, teacherPlanned)
                    save(v) { selected = v.id; activityId = ""; mode = AquaticMode.AFTER }
                }
                QuietNote("Une préparation ne crée aucune séance. Vous la retrouvez après la piscine pour en faire le bilan.")
            }

            AquaticMode.AFTER -> if (lesson == null) {
                AquaticSection("Quelle préparation ?")
                Text("Choisissez la préparation dont vous faites le bilan, ou préparez d’abord un objectif.", style = MaterialTheme.typography.bodyMedium)
                LessonList(lessons, lessonSearch, { lessonSearch = it.take(200); lessonPage = 0 }, lessonPage, { lessonPage = it }, ::open)
                Secondary("Préparer un objectif") { mode = AquaticMode.PREPARE }
            } else {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("PRÉPARATION DU ${date(lesson.preparedAt).uppercase()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        Text(guide.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text("Objectif conservé : ${lesson.goal}", style = MaterialTheme.typography.bodyMedium)
                        if (lesson.teacherPlanned) Text("Préparée avec un enseignant.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("À observer : ${guide.indicator}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton({ selected = null; selectedRevision = null; activityId = ""; note = ""; editingObservation = null }, Modifier.heightIn(min = 48.dp)) {
                            Text("Changer de préparation")
                        }
                    }
                }
                AquaticStep(1, "La séance réelle")
                val swims = state.activities.filter { it.sport == "swim" && ActivityFacts.isObserved(it) }.sortedByDescending { it.at }
                val choices = linkedMapOf("" to "Pas encore de séance associée")
                (swims.take(100) + swims.filter { it.id == activityId }).distinctBy { it.id }.forEach { a -> choices[a.id] = "${date(a.at)} · ${a.duration?.let { "$it s" } ?: "durée absente"} · ${a.sources.joinToString { it.name }} · ${a.id.takeLast(6)}" }
                val current = activityId
                Choose("Séance réellement effectuée", current, choices) { activityId = it }
                if (swims.size > 100) QuietNote("Les 100 séances récentes et la séance déjà associée sont proposées. Les autres restent accessibles dans le journal.")
                swims.firstOrNull { it.id == current }?.let { a ->
                    MeasureCard("Séance associée : ${a.distanceM?.let { number(it) + " m" } ?: "distance non renseignée"}. " +
                        "Origine distance : ${(a.fieldSources["distanceM"]?.name ?: a.sources.joinToString { it.name })}. Aucune longueur déduite de la durée.")
                }
                QuietNote("Si une mesure de montre existe déjà, associez cette séance. Les données Samsung Health / Health Connect gardent leur provenance. Distance, durée et fréquence cardiaque ne prouvent pas une compétence. Les longueurs ne sont affichables que si la source les fournit réellement.")
                Secondary("Renseigner une séance après la piscine") { activityForm = true }

                AquaticStep(2, "Votre observation")
                Choose("Nature de mon observation", evidence, linkedMapOf(
                    "DECLARED" to "Compétence que je déclare",
                    "PRACTICED" to "Travail réellement pratiqué",
                    "TEACHER_OBSERVED" to "Observation faite par un enseignant",
                    "TEACHER_VALIDATED" to "Validation donnée par un enseignant")) { evidence = it }
                val chosen = AquaticEvidence.valueOf(evidence)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(evidenceIcon(chosen), null, Modifier.size(20.dp), tint = evidenceColor(chosen))
                    Text(evidenceMeaningFr(chosen), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (chosen != AquaticEvidence.DECLARED && current.isBlank()) QuietNote("Cette nature de bilan s’appuie sur une séance réelle : associez-la à l’étape 1.")
                if (evidence.startsWith("TEACHER")) {
                    Field("Enseignant ayant observé", teacher, { teacher = it.take(120) })
                    QuietNote("Vous rapportez son avis ; l’application n’authentifie pas une certification. Précisez les conditions et limites de sa validation.")
                }
                Field("Date de l’observation", observedAt, { observedAt = it })
                Field("Constat, confort, aides et difficultés", note, { note = it.take(2000) }, singleLine = false, maxLines = 6)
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
                if (lesson.observations.isNotEmpty()) {
                    AquaticStep(3, "Bilans de cette préparation")
                    lesson.observations.withIndex().toList().asReversed().forEach { (index, o) ->
                        EntryCard(date(o.at), AquaticJourney2027.evidenceFr(o.evidence).let { if (o.teacher != null) "$it · ${o.teacher}" else it }, o.evidence, o.note,
                            "aq-observation-$index") {
                            Secondary("Corriger cette observation du ${date(o.at)}") {
                                editingObservation = index; note = o.note; teacher = o.teacher ?: ""
                                evidence = o.evidence.name; observedAt = inputDate(o.at)
                            }
                        }
                    }
                }
            }

            AquaticMode.PROGRESS -> {
                AquaticSection("Ce que vous avez rapporté")
                Text(AquaticJourney2027.summaryFr(states), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("aq-summary"))
                QuietNote("Chaque compétence montre la nature des bilans que vous avez écrits : aucun niveau n’est attribué, aucune médaille, aucune validation n’est déduite d’une distance ou d’une durée.")
                SkillMap(states, null, null)
                val entries = remember(lessons, state.activities) { AquaticJourney2027.timeline(lessons, state.activities) }
                AquaticSection("Au fil des séances")
                if (entries.isEmpty()) QuietNote("Vos bilans apparaîtront ici, du plus récent au plus ancien.")
                entries.take(timelineShown).forEach { e ->
                    EntryCard("${date(e.at)} · ${e.titleFr}", AquaticJourney2027.evidenceFr(e.evidence).let { if (e.teacher != null) "$it · ${e.teacher}" else it },
                        e.evidence, e.note, "aq-entry-${e.lessonId}-${e.at}", if (e.sessionPresent) null else "La séance associée n’est plus au journal : ce bilan reste lisible, il n’établit plus une pratique.")
                }
                if (entries.size > timelineShown) Secondary("Voir les bilans plus anciens") { timelineShown += 8 }
                AquaticSection("Mes préparations et bilans")
                LessonList(lessons, lessonSearch, { lessonSearch = it.take(200); lessonPage = 0 }, lessonPage, { lessonPage = it }, ::open)
                Disclosure("Mesures de vos appareils", "aq-device", detailFr = "Durées, distances, cardio : des mesures, pas une maîtrise", icon = OutdoorIcons2027.Watch) {
                    AquaticImportedMeasures()
                }
            }
        }
    }
    if (activityForm) ActivityForm(null, state.activities, { activityForm = false }, initialSport = "swim") { activity ->
        vm.run({ error = it }) { vm.repo.saveActivity(activity); activityForm = false }
    }
}

@Composable
private fun AquaticSection(title: String) {
    Text(title, Modifier.padding(top = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun AquaticStep(n: Int, title: String) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary), contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondary, fontWeight = FontWeight.SemiBold)
        }
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** La carte des compétences : groupées par famille, chacune avec la nature de ses bilans ; [selected] null = lecture seule. */
@Composable
private fun SkillMap(states: List<AquaticSkillState2027>, selected: AquaticSkill?, onSelect: ((AquaticSkill) -> Unit)?) {
    AquaticFamily2027.entries.forEach { family ->
        val items = states.filter { it.family == family }
        if (items.isEmpty()) return@forEach
        Text(AquaticJourney2027.familyFr(family), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { s ->
                val on = s.skill == selected
                val shape = RoundedCornerShape(18.dp)
                var m = Modifier.fillMaxWidth().clip(shape)
                    .background(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                    .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant, shape)
                if (onSelect != null) m = m.selectable(on, role = Role.RadioButton) { onSelect(s.skill) }
                Row(m.heightIn(min = 56.dp).testTag("aq-skill-${s.skill.name}").padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Sans bilan : un anneau vide, jamais l'icône d'une preuve.
                    if (s.strongest == null) Box(Modifier.size(36.dp).border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    else Box(Modifier.size(36.dp).clip(CircleShape).background(evidenceColor(s.strongest).copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                        Icon(evidenceIcon(s.strongest), null, Modifier.size(20.dp), tint = evidenceColor(s.strongest))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(AquaticJourney2027.stateFr(s), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (s.orphaned > 0) Text("${s.orphaned} bilan(s) dont la séance n’est plus au journal", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val badges = listOfNotNull("Repère proposé".takeIf { s.suggested }, "Avec un enseignant".takeIf { s.teacherRequired })
                        if (badges.isNotEmpty()) Text(badges.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideCard(guide: AquaticLearning.Guide, sessions: Int) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(guide.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(guide.objective, style = MaterialTheme.typography.bodyLarge)
            Text("Pendant la séance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text(guide.instruction, style = MaterialTheme.typography.bodyMedium)
            Text("À observer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text(guide.indicator, style = MaterialTheme.typography.bodyMedium)
            QuietNote("Séances associées à cet objectif : $sessions. Ce nombre ne valide aucune compétence.")
        }
    }
}

/** Une mesure d'appareil : à part, couleur neutre, jamais mêlée à un constat. */
@Composable
private fun MeasureCard(text: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(OutdoorIcons2027.Watch, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text("Mesuré", style = MaterialTheme.typography.labelLarge)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EntryCard(title: String, evidenceFr: String, evidence: AquaticEvidence, noteFr: String, tag: String, warningFr: String? = null,
    actions: @Composable ColumnScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().testTag(tag), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(top = 2.dp).size(32.dp).clip(CircleShape).background(evidenceColor(evidence).copy(alpha = .16f)), contentAlignment = Alignment.Center) {
            Icon(evidenceIcon(evidence), null, Modifier.size(18.dp), tint = evidenceColor(evidence))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(evidenceFr, style = MaterialTheme.typography.labelMedium, color = evidenceColor(evidence))
            Text(noteFr, style = MaterialTheme.typography.bodyMedium)
            warningFr?.let { QuietNote(it) }
            actions()
        }
    }
}

@Composable
private fun LessonList(
    lessons: List<AquaticLesson>,
    search: String,
    onSearch: (String) -> Unit,
    page: Int,
    onPage: (Int) -> Unit,
    onOpen: (AquaticLesson) -> Unit,
) {
    Field("Rechercher une préparation", search, onSearch)
    val filtered = lessons.filter { ContentSearch.matches(search, listOf(it.goal, AquaticLearning.guides.getValue(it.skill).title)) }
        .sortedByDescending { it.preparedAt }
    val shown = page.coerceIn(0, ((filtered.size - 1) / 10).coerceAtLeast(0))
    QuietNote(if (filtered.isEmpty()) "Aucune préparation pour l’instant." else "${filtered.size} préparation(s) · page ${shown + 1}")
    filtered.drop(shown * 10).take(10).forEach { item ->
        Secondary("${AquaticLearning.guides.getValue(item.skill).title} · ${date(item.preparedAt)} · ${item.observations.size} observation(s)") { onOpen(item) }
    }
    if (shown > 0) Secondary("Préparations précédentes") { onPage(shown - 1) }
    if ((shown + 1) * 10 < filtered.size) Secondary("Préparations suivantes") { onPage(shown + 1) }
}
