package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.util.UUID

@Composable
fun ExerciseGoalForm(old:Goal?,pack:Pack,inventory:List<Equipment>,dismiss:()->Unit,save:(Goal)->Unit) =
    ExerciseGoalForm(old,null,pack,inventory,dismiss,save)

/**
 * [seed] pré-remplit un **nouvel** objectif depuis un protocole de référence (Programmes 2027,
 * « Viser un objectif ») : exercice, mesure et fenêtre identiques à ce que le test mesure, pour que
 * ses résultats alimentent l'objectif. Fermer sans rien changer ne demande pas de confirmation.
 */
@Composable
fun ExerciseGoalForm(old:Goal?,seed:ExerciseGoalSpec?,pack:Pack,inventory:List<Equipment>,dismiss:()->Unit,save:(Goal)->Unit) {
    val existing=old?.exerciseTarget ?: seed?.takeIf { s -> old==null && pack.exercises.any { it.id==s.exercise } }
    var query by rememberSaveable { mutableStateOf("") }
    var exerciseId by rememberSaveable { mutableStateOf(existing?.exercise ?: "pullup") }
    val exercise=pack.exercises.first { it.id==exerciseId }
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var measure by rememberSaveable { mutableStateOf(existing?.measure?.name ?: "REPS") }
    var loadKind by rememberSaveable { mutableStateOf(existing?.load?.kind?.name ?: "BODYWEIGHT") }
    var gear by rememberSaveable { mutableStateOf(existing?.load?.equipment ?: "") }
    var kg by rememberSaveable { mutableStateOf(existing?.load?.kg?.let(::number) ?: "") }
    var reps by rememberSaveable { mutableStateOf(existing?.reps?.toString() ?: "") }
    var window by rememberSaveable { mutableStateOf(existing?.windowSeconds?.toString() ?: "") }
    var target by rememberSaveable { mutableStateOf(old?.target?.let(::number) ?: "") }
    var priority by rememberSaveable { mutableStateOf(ProgrammingPriority.from(old?.priority ?: 1.0).weight.toString()) }
    var due by rememberSaveable { mutableStateOf(old?.deadline?.let(GoalDates::display) ?: "") }
    var status by rememberSaveable { mutableStateOf(old?.status?.name ?: "ACTIVE") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val selectedMeasure=GoalMeasure.valueOf(measure)
    val kind=LoadKind.valueOf(loadKind)
    val changed=query.isNotBlank() || listOf(exerciseId,name,measure,loadKind,gear,kg,reps,window,target,priority,due,status)!=listOf(
        existing?.exercise ?: "pullup",old?.name ?: "",existing?.measure?.name ?: "REPS",
        existing?.load?.kind?.name ?: "BODYWEIGHT",existing?.load?.equipment ?: "",
        existing?.load?.kg?.let(::number) ?: "",existing?.reps?.toString() ?: "",
        existing?.windowSeconds?.toString() ?: "",old?.target?.let(::number) ?: "",
        ProgrammingPriority.from(old?.priority ?: 1.0).weight.toString(),old?.deadline?.let(GoalDates::display) ?: "",
        old?.status?.name ?: "ACTIVE")
    val close:()->Unit={if(changed) discard=true else dismiss()}
    FormDialog(if(old==null) "Objectif par exercice" else "Modifier l’objectif par exercice",close,actions={
        error?.let { Text(it,color=MaterialTheme.colorScheme.error,modifier=Modifier.testTag("exercise-goal-error")) }
        Text("${goalLabel(GoalStatus.valueOf(status))} · ${ProgrammingPriority.from(priority.toDouble()).label}"+
            if(due.isBlank()) " · sans échéance" else " · échéance saisie : $due",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton("Enregistrer l’objectif") {
            try {
                val amount=if(target.isBlank()) null else requireNotNull(decimal(target)) {"Cible numérique attendue."}
                require(amount==null || amount>0) {"La cible doit être positive."}
                val material=inventory.find {it.id==gear}
                val load=if(kind==LoadKind.BODYWEIGHT) Load(kind) else {
                    require(material!=null && material.kind==kind) {"Choisis le matériel correspondant à la convention."}
                    Load(kind,requireNotNull(decimal(kg)) {"Charge numérique attendue."},material.id,material.tare)
                }
                val spec=ExerciseGoalSpec(exerciseId,selectedMeasure,load,
                    if(selectedMeasure==GoalMeasure.LOAD) requireNotNull(reps.toIntOrNull()) {"Nombre de répétitions requis."} else null,
                    if(window.isBlank()) null else requireNotNull(window.toIntOrNull()) {"Fenêtre entière en secondes attendue."},exercise.unilateral)
                require(spec.valid() && spec.acceptsTarget(amount)) {"Vérifie les conditions, la charge et la durée."}
                val now=System.currentTimeMillis()
                val quality=exercise.direct.sorted().firstOrNull() ?: exercise.transfers.maxByOrNull {it.value}?.key
                val base=old ?: Goal(UUID.randomUUID().toString(),exercise.fr,quality,"exercise_${exercise.id}_${measure.lowercase()}",null,selectedMeasure.unit,1.0,null,GoalStatus.ACTIVE,now,now)
                save(base.copy(name=name.trim().ifBlank {exercise.fr},quality=quality,metric="exercise_${exercise.id}_${measure.lowercase()}",target=amount,unit=selectedMeasure.unit,
                    priority=priority.toDouble(),deadline=GoalDates.parse(due), inheritProgramPriority=old?.inheritProgramPriority == true && priority.toDouble() == old.priority, inheritProgramDeadline=old?.inheritProgramDeadline == true && GoalDates.parse(due) == old.deadline,status=GoalStatus.valueOf(status),modified=now,exerciseTarget=spec,lowerIsBetter=false))
            } catch(e:Exception) {error=e.message ?: "Vérifie l’objectif."}
        }
    }) {
        SignatureSurface(SignatureTone.CALM,Modifier.testTag("exercise-goal-preview")) {
            Row(horizontalArrangement=Arrangement.spacedBy(16.dp), verticalAlignment=Alignment.CenterVertically) {
                ExerciseSketchPreview(exercise.id, Modifier.size(84.dp,104.dp))
                Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Overline("Mouvement choisi")
                    Text(exercise.fr, style=MaterialTheme.typography.titleLarge)
                    Text(exercise.en, style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if(exercise.unilateral) "Performance par côté" else "Performance du mouvement", style=MaterialTheme.typography.labelLarge)
                }
            }
            Text(if(target.isBlank()) "Cible libre · sans valeur imposée" else "Cible saisie · $target ${selectedMeasure.unit}",
                style=MaterialTheme.typography.titleMedium)
            Text("Le suivi compare tes séries réellement enregistrées. Cette cible ne devient pas une charge prescrite.",
                style=MaterialTheme.typography.bodySmall)
        }
        SectionHeader("Choisir le mouvement")
        Field("Rechercher un exercice",query,{query=it},"Ex. : traction, squat, portage")
        val matches=pack.exercises.filter { searchText(it.fr+" "+it.en+" "+it.aliases.joinToString()).contains(searchText(query)) }.take(30)
        Choose("Exercice",exerciseId,(listOf(exercise)+matches).distinctBy { it.id }.associate { it.id to it.fr }) {
            exerciseId=it
            val selected=pack.exercises.first { e -> e.id==it }
            val required=selected.equipment.mapNotNull { id -> inventory.find { it.id==id } }.firstOrNull { it.kind!=LoadKind.BODYWEIGHT }
            gear=required?.id ?: "";loadKind=required?.kind?.name ?: "BODYWEIGHT";kg=""
        }
        SignatureSurface(SignatureTone.WARM) {
            SectionHeader("Ta cible")
            Field("Nom de l’objectif",name,{name=it},exercise.fr)
            Choose("Performance suivie",measure,GoalMeasure.entries.associate {it.name to it.label}) {measure=it;window=""}
            Field("Cible · ${selectedMeasure.unit} · facultatif",target,{target=it},keyboardType=KeyboardType.Decimal)
        }
        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                SectionHeader("Conditions comparables")
                Choose("Convention de charge",loadKind,linkedMapOf("BODYWEIGHT" to "Poids du corps","BODYWEIGHT_PLUS" to "Poids du corps avec lest","BAR_TOTAL" to "Total barre comprise","PAIR" to "Par main","OBJECT" to "Par objet","MACHINE" to "Machine identifiée")) {loadKind=it;gear="";kg=""}
                if(kind!=LoadKind.BODYWEIGHT) {
                    val choices=inventory.filter {it.kind==kind}
                    Choose("Matériel de référence",gear,mapOf("" to "Choisir le matériel")+choices.associate {it.id to it.name}) {gear=it}
                    Field(if(selectedMeasure==GoalMeasure.LOAD) "Charge actuelle, point de départ · kg (la cible est au-dessus)" else "Charge fixe de l’objectif · kg",kg,{kg=it},keyboardType=KeyboardType.Decimal)
                    Empty("Une charge cible peut dépasser le matériel actuel ; elle ne devient jamais une prescription. La convention et le matériel restent distincts.")
                }
                if(selectedMeasure==GoalMeasure.LOAD) Field("Nombre de répétitions à cette charge",reps,{reps=it},keyboardType=KeyboardType.Number)
                if(selectedMeasure in setOf(GoalMeasure.REPS,GoalMeasure.DENSITY)) Field("Fenêtre chronométrée · secondes · facultatif",window,{window=it},"Ex. : 120 pour les pompes en 2 min",KeyboardType.Number)
                if(exercise.unilateral) Empty("Les quantités sont exprimées par côté ; elles ne sont pas doublées dans l’objectif.")
            }
        }
        SectionHeader("Place dans tes programmes")
        Choose("Priorité",priority,priorityChoices) {priority=it}
        Field("Échéance facultative",due,{due=it},"JJ/MM/AAAA")
        Choose("Statut",status,GoalStatus.entries.associate {it.name to goalLabel(it)}) {status=it}
        Empty("Le suivi utilise les séries réellement enregistrées avec les mêmes conditions. Un objectif ne mesure pas ton maximum.")
    }
    if(discard) Confirm("Abandonner les saisies ?","Les saisies de ce formulaire seront abandonnées. Les objectifs déjà enregistrés restent inchangés.",
        "Abandonner",{discard=false},dismiss)
}
