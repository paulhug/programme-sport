package com.programmesport.experience.pedagogy

import com.programmesport.Exercise
import com.programmesport.LoadKind
import com.programmesport.Pack
import com.programmesport.Step
import com.programmesport.anatomy.AnatomyCatalogV2
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.ExerciseAnatomyCatalogV2
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.training.Prescriptions

/**
 * Ce que l'on sait d'un exercice avant même de le lire : sa résistance (poids du corps ou charge), son matériel, ses
 * autres noms, les muscles qui travaillent et, ouverte depuis une séance, la dose de cette séance. Tout est tiré du
 * catalogue, du mapping anatomique et de la prescription ; rien n'est déduit au-delà (contrat PEDAGOGY-2027 §8).
 */
enum class Resistance(val labelFr: String, val explainFr: String) {
    BODYWEIGHT("Poids du corps",
        "Votre corps fait la charge : aucune masse à choisir. On progresse par l'amplitude, le levier, le tempo ou le nombre de répétitions."),
    LOADED("Avec charge",
        "Une masse s'ajoute (barre, haltères, kettlebell, disques) : c'est celle de votre séance quand elle la prescrit, jamais celle d'une fiche."),
    MACHINE("Machine à charge réglable",
        "La charge se règle sur la machine : celle de votre séance quand elle la prescrit. Les chiffres d'une machine ne se comparent pas à ceux d'une autre."),
    ENDURANCE("Effort d'endurance",
        "Pas de charge : l'intensité se règle par l'allure, la cadence ou la résistance de l'appareil."),
}

/** Un muscle, avec son nom courant quand il diffère (« Moyen fessier » · « fessier sur le côté de la hanche »). */
data class MuscleLine(val nameFr: String, val commonFr: String?)

data class MuscleRoles(
    /** Le schéma de mouvement : « Charnière de hanche », « Poussée horizontale »… */
    val patternFr: String,
    val primary: List<MuscleLine>,
    val secondary: List<MuscleLine>,
    val stabilizers: List<MuscleLine>,
)

/** La dose de la séance d'où l'on vient, dite avec les mots de la prescription ; un manque reste dit, jamais comblé. */
data class SessionDose(
    val doseFr: String,
    /** La charge prescrite, ou null quand elle n'apprend rien (course, marche… au poids du corps : CL-11). */
    val loadFr: String?,
    val paceFr: String?,
    val restFr: String?,
    val tempoFr: String?,
    val rirFr: String?,
    val missingFr: List<String>,
)

data class ExerciseFacts(
    val resistance: Resistance,
    val equipmentFr: List<String>,
    /** Autres noms propres à cet exercice ; un nom partagé par plusieurs exercices (famille) n'en est pas un. */
    val alsoCalledFr: List<String>,
    val muscles: MuscleRoles?,
    /** Niveau technique du catalogue : « Progressif », « Technique avancée ». */
    val levelFr: String,
    val unilateral: Boolean,
    val dose: SessionDose?,
)

object ExerciseFactsBuilder {
    private val ENDURANCE_TYPES = setOf("cardio", "run", "walk")
    /**
     * Engins de conditionnement sans masse à choisir : l'intensité vient de la cadence ou de l'amplitude, pas du
     * poids du corps (cordes ondulatoires, cataloguées « strength »).
     */
    private val CONDITIONING = setOf("battle_rope", "jump_rope", "skierg", "rower", "bike", "airbike")
    private val LOADED = setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.ADDED_UNKNOWN_TARE, LoadKind.BODYWEIGHT_PLUS)

    private val taxonomy by lazy { AnatomyTaxonomy(AnatomyCatalogV2.structures) }
    private val anatomy by lazy { ExerciseAnatomyCatalogV2.entries.associateBy { it.exerciseId } }

    fun resistance(e: Exercise, pack: Pack): Resistance {
        if (e.type in ENDURANCE_TYPES || e.equipment.any { it in CONDITIONING }) return Resistance.ENDURANCE
        val kinds = e.equipment.mapNotNull { id -> pack.equipment.firstOrNull { it.id == id }?.kind }
        return when {
            kinds.any { it in LOADED } -> Resistance.LOADED
            LoadKind.MACHINE in kinds -> Resistance.MACHINE
            else -> Resistance.BODYWEIGHT
        }
    }

    fun muscles(exerciseId: String): MuscleRoles? {
        val a = anatomy[exerciseId] ?: return null
        fun lines(role: MuscleRole) = a.withRole(role).map { id -> taxonomy[id].let { MuscleLine(it.labelFr, it.commonFr) } }
        return MuscleRoles(a.pattern.labelFr, lines(MuscleRole.PRIMARY), lines(MuscleRole.SECONDARY), lines(MuscleRole.STABILIZER))
    }

    fun dose(step: Step, e: Exercise): SessionDose {
        val p = Prescriptions.of(step, e)
        // Le libellé « Tempo » est déjà celui de la ligne : « 3-1-1 : retour 3 s · pause 1 s · effort 1 s ».
        return SessionDose(p.doseFr, p.loadLineFr, p.paceFr, p.restFr, p.tempo?.textFr?.removePrefix("Tempo "), p.rirFr, p.issues.map { it.messageFr })
    }

    fun of(e: Exercise, pack: Pack, step: Step? = null): ExerciseFacts {
        val shared = pack.exercises.flatMap { x -> x.aliases.map { it.lowercase() }.distinct() }.groupingBy { it }.eachCount()
        val names = setOf(e.fr.lowercase(), e.en.lowercase())
        val alsoCalled = e.aliases.filter { shared[it.lowercase()] == 1 && it.lowercase() !in names }.distinctBy { it.lowercase() }
        val equipment = e.equipment.mapNotNull { id -> pack.equipment.firstOrNull { it.id == id }?.name?.substringBefore(" · ")?.trim() }
        return ExerciseFacts(resistance(e, pack), equipment, alsoCalled, muscles(e.id), e.level, e.unilateral,
            step?.takeIf { it.exercise == e.id }?.let { dose(it, e) })
    }
}
