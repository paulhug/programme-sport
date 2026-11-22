package com.programmesport

import com.programmesport.chemin.AmbitionGuard
import com.programmesport.chemin.c6.AmbitionAdoption
import java.math.BigDecimal
import java.time.ZoneId

/** Validation of an explicitly requested absolute target. It never changes a goal or infers a delta. */
object GoalTargetChange {
    private val bodyUnits=mapOf("weight" to "kg","fat" to "kg","fat_pct" to "%","body_fat" to "%",
        "muscle" to "kg","muscle_pct" to "%","water" to "kg","water_pct" to "%","waist" to "cm")

    fun validate(pack: Pack, goal: Goal, target: Double, now: Long,
        zone: ZoneId = ZoneId.systemDefault()): List<String> {
        require(target.isFinite() && target>0) { "La cible absolue doit être un nombre positif ; aucune perte ou hausse n'est déduite automatiquement." }
        require(!AmbitionAdoption.isAmbition(goal) && goal.ambitionConfiguration==null && goal.heldPath==null) {
            "Cette ambition compose plusieurs exigences : relis sa phrase et son programme pour modifier la bonne cible."
        }
        val spec=goal.exerciseTarget
        if(spec!=null) {
            require(spec.valid() && pack.exercises.any { it.id==spec.exercise }) {
                "La convention d'exercice n'est plus reconnue : relis cet objectif dans son formulaire."
            }
            require(goal.unit==spec.measure.unit && spec.acceptsTarget(target)) {
                "Cette cible ne respecte pas l'unité et la convention de l'exercice : vérifie le formulaire."
            }
            val unit=when {
                spec.measure!=GoalMeasure.LOAD -> spec.measure.unit + if(spec.perSide) " par côté" else ""
                spec.load.kind==LoadKind.PAIR -> "kg par main"
                spec.load.kind==LoadKind.BAR_TOTAL -> "kg au total, barre comprise"
                spec.load.kind==LoadKind.MACHINE -> "kg affichés sur la machine"
                spec.load.kind==LoadKind.BODYWEIGHT_PLUS -> "kg de lest ajouté"
                else -> "kg"
            }
            return buildList {
                add("Cible demandée : ${value(target)} $unit.")
                if(spec.measure==GoalMeasure.LOAD) add("Pour ${spec.reps} répétitions, dans la même convention de charge.")
                spec.windowSeconds?.let { add("Fenêtre déclarée conservée : $it s.") }
                if(spec.load.kind==LoadKind.EQUIPMENT_UNKNOWN) add("La charge reste à préciser avant de comparer les résultats.")
                add("Le matériel, les repères enregistrés et les conditions de mesure sont conservés.")
            }
        }
        val running=RunningGoals.protocol(pack,goal)
        if(running!=null) {
            require(RunningGoals.validTarget(running,target)) { "La cible est hors des valeurs acceptées pour cette épreuve de course." }
            val label=when(RunningGoals.unit(running)) {
                "s" -> RunningGoals.durationLabel(target)
                "m" -> "${value(target)} m"
                else -> "${value(target)} navettes entièrement réussies"
            }
            return listOf("Cible demandée : $label.","Épreuve conservée : ${running.name}. Distance, protocole et conditions de mesure restent ceux de cet objectif.")
        }
        if(goal.metric in bodyUnits) return body(goal,target,now,zone)
        throw IllegalArgumentException("Cet objectif ne précise pas une mesure et une unité suffisamment reconnues : relis son formulaire ou son programme avant de changer sa cible.")
    }

    private fun body(goal: Goal,target: Double,now: Long,zone: ZoneId): List<String> {
        val expected=bodyUnits.getValue(goal.metric)
        require(goal.unit==expected) { "L'unité de cet objectif corporel est à relire : $expected est attendu, sans conversion automatique." }
        require(expected!="%" || target<=100) { "Un taux doit rester exprimé entre 0 et 100 % ; relis la cible demandée." }
        val metric=if(goal.metric=="body_fat") "fat_pct" else goal.metric
        fun examine(v: Double)=MeasurementIntake.examine(
            MeasurementCandidate(metric,v,expected,now,"Cible ou départ explicitement déclaré"),now=now)
        val targetDoubts=examine(target).doubts
        val baseline=goal.baseline
        require(baseline?.let { it.isFinite() && it>0 } != false) { "Le point de départ de cet objectif corporel est à vérifier avant de modifier la cible." }
        // Existing intake bounds are review signals, not a newly invented medical prohibition.
        // An already declared exceptional weight may progress inward, with its declared calendar checked below.
        val exceptionalWeight=goal.metric=="weight" && baseline!=null &&
            MeasurementDoubt.OUT_OF_RANGE in examine(baseline).doubts &&
            (if(MeasurementIntake.looksIncomplete(metric,baseline)) target>=baseline else target<=baseline) &&
            goal.baselineAt!=null && goal.deadline!=null
        require(MeasurementDoubt.OUT_OF_RANGE !in targetDoubts || exceptionalWeight) {
            "Cette cible corporelle demande une relecture du programme avec son point de départ et son échéance ; elle n'est pas appliquée comme une valeur positive quelconque."
        }
        require(targetDoubts.none { it in setOf(MeasurementDoubt.UNKNOWN_METRIC,MeasurementDoubt.UNIT_MISMATCH) }) {
            "Cette mesure corporelle est à préciser dans le programme."
        }
        val facts=mutableListOf("Cible absolue demandée : ${value(target)} $expected.")
        baseline?.let { facts += "Point de départ déclaré conservé : ${value(it)} $expected." }
        if(goal.metric=="weight" && goal.deadline!=null) {
            val start=requireNotNull(goal.baselineAt?.takeIf { baseline!=null }) {
                "Précise le poids de départ et sa date pour vérifier cette cible avec l'échéance déclarée."
            }
            require(start<=now && GoalDates.days(goal.deadline!!,now,zone)>=0) {
                "La date du point de départ ou l'échéance est à relire avant d'ajuster le programme."
            }
            val days=GoalDates.days(goal.deadline!!,start,zone)
            require(days>0) { "Le point de départ et l'échéance doivent laisser un intervalle positif pour relire le rythme demandé." }
            val loss=baseline!!-target
            require(!AmbitionGuard.excessiveWeightLoss(loss,days/7.0)) {
                "La perte demandée dépasse le rythme prudent déjà retenu par l'application (0,5 à 1 kg par semaine au plus). Relis la cible ou l'échéance du programme."
            }
            facts += "Échéance conservée : ${GoalDates.display(goal.deadline!!,zone)} ; point de départ du ${GoalDates.display(start,zone)}."
            if(loss>0) facts += "Rythme moyen depuis ce départ déclaré : ${value(loss/(days/7.0))} kg par semaine ; le poids actuel n'est pas deviné."
        } else if(goal.metric=="weight") {
            facts += "Sans échéance déclarée, aucun rythme de perte ou date d'atteinte n'est calculé."
        }
        if(exceptionalWeight && MeasurementDoubt.OUT_OF_RANGE in targetDoubts)
            facts += "Cette cible reste hors des repères usuels de saisie ; elle suit le départ exceptionnel déjà déclaré vers ces repères. Relis le programme avant de modifier l'entraînement."
        if(metric!="weight") facts += "Cette cible de composition ou de tour de taille reste un objectif déclaré ; aucune dose alimentaire ou hydrique n'est déduite."
        return facts
    }

    private fun value(v: Double)=BigDecimal.valueOf(v).stripTrailingZeros().toPlainString().replace('.',',')
}
