@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.Activity
import com.programmesport.Exercise
import com.programmesport.GlossaryTerm
import com.programmesport.Pack
import com.programmesport.Step
import com.programmesport.anatomy.LegendItem
import com.programmesport.experience.pedagogy.EssentialGuides
import com.programmesport.experience.pedagogy.ExerciseFacts
import com.programmesport.experience.pedagogy.ExerciseFactsBuilder
import com.programmesport.experience.pedagogy.ExerciseSheetScene
import com.programmesport.experience.pedagogy.ExerciseSheets
import com.programmesport.experience.pedagogy.GlossaryLinks
import com.programmesport.experience.pedagogy.LearningPaths
import com.programmesport.experience.pedagogy.LearningStage
import com.programmesport.experience.pedagogy.LearningStageScene
import com.programmesport.experience.pedagogy.MuscleLine
import com.programmesport.experience.pedagogy.SessionDose
import com.programmesport.experience.pedagogy.SessionGuideScene

/*
 * Famille 12 — pédagogie (PEDAGOGY-2027 §8 à §10). La fiche d'un exercice se lit en entier sans quitter ce que l'on
 * fait : ce qu'il demande (résistance, matériel, muscles), la dose de la séance d'où l'on vient, l'étape où l'on en
 * est, la fiche elle-même, et les mots du lexique qui s'ouvrent sur place. Aucune décision du moteur n'est changée.
 */

/** Textes d'une fiche où chercher les mots du lexique. */
internal fun sheetTexts(s: ExerciseSheetScene): List<String> =
    listOfNotNull(s.purposeFr, s.breathingFr, s.countingFr, s.tempoFr, s.feelFr, s.stopFr, s.easierFr, s.harderFr, s.coachedFr) +
        s.setup + s.execution + s.keyPoints + s.errors.flatMap { listOfNotNull(it.errorFr, it.fixFr) }

/**
 * Carte des muscles d'un exercice (R22) : face et dos, rendues par l'atlas anatomique 2027 — le même rendu que le
 * focus de séance d'Aujourd'hui. L'hôte la prépare ([draw] : Canvas natif sur Android, hors fil principal) ; la fiche la
 * place sous le mouvement et dit ce que veut dire chaque couleur ([legend], rôles du rendu). Les noms restent dans la
 * liste écrite : la figure n'est jamais seule à porter un rôle.
 */
internal class ExerciseAnatomyFigure(val legend: List<LegendItem>, val draw: @Composable (Modifier) -> Unit)

/**
 * La fiche complète d'un exercice ; [step] : l'étape de la séance d'où l'on vient (sa dose), si elle concerne cet exercice ;
 * [anatomy] : sa carte des muscles quand l'hôte l'a préparée (null : liste écrite seule, comme avant).
 */
@Composable
internal fun ExercisePedagogy2027(e: Exercise, pack: Pack, hasFullGuide: Boolean, step: Step? = null,
                                  activities: List<Activity> = emptyList(), now: Long = System.currentTimeMillis(),
                                  anatomy: ExerciseAnatomyFigure? = null) {
    // CV-GUIDES-6 : avec un guide complet, la provenance de la fiche est la note du guide (l'explorateur ne la répète pas).
    val sheet = remember(e.id, hasFullGuide) {
        ExerciseSheets.of(e, runCatching { EssentialGuides.of(e.id) }.getOrNull(), hasFullGuide,
            guideNoteFr = if (hasFullGuide) runCatching { com.programmesport.visual.guide.Guides.of(e.id)?.provenance?.noteFr }.getOrNull() else null)
    }
    val facts = remember(e.id, step) { ExerciseFactsBuilder.of(e, pack, step) }
    val practice = remember(e.id, activities) { LearningPaths.practice(e.id, activities) }
    var chosen by rememberSaveable(e.id) { mutableStateOf<String?>(null) }
    val learning = LearningPaths.scene(sheet, practice, e.level == "Technique avancée", now, chosen?.let { LearningStage.valueOf(it) })
    val terms = remember(e.id) { GlossaryLinks.find(sheetTexts(sheet), pack.glossary, GlossaryLinks.linkedTo(e.id, pack.glossary)) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        facts.dose?.let { SessionDose2027(it) }
        ExerciseFacts2027(facts, anatomy)
        LearningStage2027(learning) { chosen = it.name }
        ExerciseSheet2027(sheet)
        GlossaryTerms2027(terms, "Les mots de cette fiche", "exercise-glossary")
    }
}

@Composable
private fun Block2027(overline: String, title: String, tag: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Overline(overline)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
private fun Fact(label: String, text: String, tag: String? = null) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.let { if (tag != null) it.testTag(tag) else it },
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** La dose de la séance d'où l'on vient, avec les mots de la prescription ; un manque reste dit. */
@Composable
internal fun SessionDose2027(d: SessionDose) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().testTag("exercise-dose")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("DANS VOTRE SÉANCE")
            Text(d.doseFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            d.loadFr?.let { Fact("Charge", it, "exercise-dose-load") }
            d.paceFr?.let { Fact("Allure", it, "exercise-dose-pace") }
            d.restFr?.let { Fact("Repos", it) }
            d.tempoFr?.let { Fact("Tempo", it) }
            d.rirFr?.let { Fact("Marge", it) }
            d.missingFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("exercise-dose-missing")) }
        }
    }
}

private fun muscles(lines: List<MuscleLine>) = lines.joinToString(", ") { m -> m.commonFr?.let { "${m.nameFr} (${it.replaceFirstChar(Char::lowercase)})" } ?: m.nameFr }

/** Ce que demande l'exercice : résistance, matériel, autres noms, muscles par rôle (et leur carte, si [anatomy]). */
@Composable
internal fun ExerciseFacts2027(f: ExerciseFacts, anatomy: ExerciseAnatomyFigure? = null) {
    Block2027("CE QUE L'EXERCICE DEMANDE", f.resistance.labelFr, "exercise-facts") {
        Text(f.resistance.explainFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("exercise-resistance"))
        Fact("Matériel", f.equipmentFr.joinToString(" · ").ifEmpty { "Aucun matériel" }, "exercise-equipment")
        if (f.alsoCalledFr.isNotEmpty()) Fact("Aussi appelé", f.alsoCalledFr.joinToString(" · "))
        f.muscles?.let { m ->
            Column(Modifier.fillMaxWidth().testTag("exercise-muscles"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Fact("Mouvement", m.patternFr)
                anatomy?.let { MuscleMap2027(it) }
                Fact("Muscles principaux", muscles(m.primary), "exercise-muscles-primary")
                if (m.secondary.isNotEmpty()) Fact("Muscles secondaires", muscles(m.secondary), "exercise-muscles-secondary")
                if (m.stabilizers.isNotEmpty()) Fact("Stabilisateurs", muscles(m.stabilizers))
                Text("Description anatomique du geste, pas une règle : vos restrictions restent celles de vos séances.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Où l'on en est avec ce geste ; une autre étape peut être lue (lecture, pas verrou). */
/** La carte face / dos et ce que disent ses couleurs ; TalkBack lit la légende, les noms suivent dans la liste. */
@Composable
private fun MuscleMap2027(a: ExerciseAnatomyFigure) {
    Column(Modifier.fillMaxWidth().testTag("exercise-anatomy"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f))
            .semantics { contentDescription = "Carte des muscles, de face et de dos. Couleurs : " + a.legend.joinToString(", ") { it.labelFr.lowercase() } +
                ". Les noms sont dans la liste qui suit." }
            .testTag("exercise-anatomy-figure"), contentAlignment = Alignment.Center) {
            a.draw(Modifier.fillMaxSize().padding(10.dp))
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            a.legend.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(Color(item.color.value.toInt()))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                    Text(item.labelFr, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun LearningStage2027(l: LearningStageScene, choose: (LearningStage) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().testTag("learning-stage")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Overline("VOTRE ÉTAPE AVEC CE GESTE")
            Text(l.stage.labelFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }.testTag("learning-stage-label"))
            Text(l.stage.focusFr, style = MaterialTheme.typography.bodyMedium)
            l.focus.forEach { Fact(it.labelFr, it.textFr) }
            l.nextFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text(l.whyFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("learning-stage-why"))
            Text("Lire une autre étape", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LearningStage.entries.forEach { s ->
                    // « Perfectionnement » à 200 % sur 360 dp : le mot se réduit au lieu de se couper.
                    FilterChip(s == l.stage, { choose(s) }, label = { FitText(s.labelFr, MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("learning-stage-${s.name}"))
                }
            }
        }
    }
}

/**
 * Les mots du lexique présents ici : un toucher ouvre la définition sur place, sous les mots, sans quitter l'écran ni
 * interrompre une séance ; un second toucher la referme.
 */
@Composable
internal fun GlossaryTerms2027(terms: List<GlossaryTerm>, title: String, tag: String) {
    if (terms.isEmpty()) return
    var open by rememberSaveable(tag) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            terms.forEach { t ->
                val selected = open == t.id
                FilterChip(selected, { open = if (selected) null else t.id }, label = { FitText(t.term, MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("glossary-term-${t.id}").semantics {
                        contentDescription = "Définition de « ${t.term} »"
                        stateDescription = if (selected) "ouverte" else "fermée"
                    })
            }
        }
        terms.firstOrNull { it.id == open }?.let { t ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .6f), shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("glossary-definition")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Overline(t.category.uppercase())
                    Text(t.term, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(t.definition, style = MaterialTheme.typography.bodyMedium)
                    Text("Exemple : ${t.example}", style = MaterialTheme.typography.bodySmall)
                    TextButton({ open = null }, Modifier.heightIn(min = 48.dp)) { Text("Fermer la définition") }
                }
            }
        }
    }
}

/** Comprendre la séance : ce qu'elle développe, s'échauffer, enchaîner, récupérer, régler l'effort, revenir au calme. */
@Composable
internal fun SessionGuide2027(g: SessionGuideScene) {
    Column(Modifier.fillMaxWidth().testTag("session-guide"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        g.sections.forEach { s ->
            Column(Modifier.fillMaxWidth().testTag("session-guide-${s.key}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                s.lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        GlossaryTerms2027(g.terms, "Les mots de cette séance", "session-glossary")
    }
}
