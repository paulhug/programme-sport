package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.HumanDuration
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Step
import com.programmesport.TempoInput
import com.programmesport.number
import com.programmesport.pace

/**
 * Une prescription dite en entier, jamais résumée au point de perdre sa précision.
 *
 * Règles produit (vérifiées par les tests) : la charge d'un exercice chargé est toujours écrite en
 * kilogrammes avec sa convention (« barre comprise », « par main »…) ; le poids du corps est écrit
 * comme tel ; une course prescrite porte une allure numérique ; un manque est **dit** dans
 * [issues], jamais comblé par une valeur inventée.
 */
data class Prescription(
    /** « 4 séries × 8 répétitions », « 1 × 20 min », « 3 × 30 s par côté ». */
    val doseFr: String,
    /** Ce qu'une seule série demande : « 8 répétitions », « 30 s par côté », « 400 m ». */
    val perSetFr: String,
    /** « 60 kg au total, barre comprise », « Poids du corps », « 2 × 12 kg (12 kg par main) ». */
    val loadFr: String,
    /** « 5:30 à 5:50 /km » : chiffres, jamais « allure facile » seule. */
    val paceFr: String?,
    /** « 1 min 30 entre les séries » ; `null` sans repos prescrit. */
    val restFr: String?,
    val tempo: TempoView?,
    /** « Garder 2 répétitions en réserve ». */
    val rirFr: String?,
    val issues: List<PrescriptionIssue>,
    /** Estimation de durée de l'étape (travail + repos), pour situer la séance ; jamais un fait. */
    val estimatedSeconds: Int,
    /** Le rythme prévu de l'étape (séries, travail estimé, repos prescrit), pour la partition de la séance. */
    val rhythm: StepRhythm? = null,
    /**
     * Faux pour une marche, une course, un cardio, une mobilité ou une récupération au poids du corps : « Poids du
     * corps » y serait vrai mais n'apprendrait rien, la dose (durée, distance, allure) dit tout (CL-11).
     */
    val loadShown: Boolean = true,
) {
    /** La charge à afficher, ou null quand elle n'apprend rien ([loadShown]). [loadFr] reste la valeur exacte. */
    val loadLineFr: String? get() = loadFr.takeIf { loadShown }

    /** Une ligne complète, pour TalkBack et les listes : rien de la prescription n'y manque. */
    val lineFr: String get() = listOfNotNull(doseFr, loadLineFr, paceFr, tempo?.shortFr, rirFr, restFr?.let { "repos $it" })
        .joinToString(" · ")
}

/**
 * Rythme d'une étape : `sets` séries d'environ `workSeconds` (estimation : tempo prescrit, sinon 3,5 s par
 * répétition ; durée ou distance prescrites telles quelles), séparées par `restSeconds` **prescrits**, après
 * `setupSeconds` d'installation estimée.
 */
data class StepRhythm(val sets: Int, val workSeconds: Double, val restSeconds: Int, val setupSeconds: Int, val workIsEstimated: Boolean)

data class TempoView(val raw: String, val phases: List<TempoPhase>, val shortFr: String, val textFr: String) {
    /** Durée d'une répétition selon le tempo, si toutes les phases sont chiffrées. */
    val secondsPerRep: Double? get() = phases.takeIf { it.isNotEmpty() && it.all { p -> p.seconds != null } }?.sumOf { it.seconds!! }
}
data class TempoPhase(val labelFr: String, val seconds: Double?, val explosive: Boolean = false)

enum class PrescriptionIssue(val messageFr: String) {
    LOAD_MISSING("Charge non prescrite : elle sera choisie et notée à la série, sans valeur inventée."),
    PACE_MISSING("Allure non prescrite : renseignez votre allure facile pour obtenir une plage chiffrée."),
    DOSE_MISSING("Quantité non prescrite (répétitions, durée ou distance)."),
    INSTRUCTION_MISSING("Consigne d'exécution absente : ouvrez la fiche de l'exercice."),
}

object Prescriptions {
    private val LOADED = setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE,
        LoadKind.ADDED_UNKNOWN_TARE, LoadKind.BODYWEIGHT_PLUS)

    /** Types d'exercice où « Poids du corps » n'apprend rien : la dose dit tout (CL-11). Un lest, lui, se dit toujours. */
    private val DOSE_ONLY = setOf("run", "walk", "cardio", "mobility", "recovery")

    /** La charge mérite-t-elle une ligne ? Non seulement pour le poids du corps d'un exercice de [DOSE_ONLY]. */
    fun loadShown(exerciseType: String?, load: Load): Boolean = !(exerciseType in DOSE_ONLY && load.kind == LoadKind.BODYWEIGHT)

    /** [loadFr] quand la charge mérite une ligne ([loadShown]), sinon null. */
    fun loadLineFr(load: Load, exerciseType: String?): String? = loadFr(load).takeIf { loadShown(exerciseType, load) }

    /**
     * [equipmentFr] : le nom du matériel (`SessionWords.equipmentFr`) pour une charge que rien ne détermine encore :
     * « Charge à choisir sur place (Paire d’haltères) » ; sans nom, « Charge à choisir sur place ».
     */
    fun of(step: Step, exercise: Exercise?, equipmentFr: String? = null): Prescription {
        val issues = ArrayList<PrescriptionIssue>(2)
        val side = if (step.perSide) " par côté" else ""
        val perSet = listOfNotNull(
            step.reps?.let { "$it répétition${if (it > 1) "s" else ""}" },
            step.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
            step.distanceM?.let { distanceFr(it) },
        ).joinToString(" · ").ifEmpty { issues += PrescriptionIssue.DOSE_MISSING; "quantité non prescrite" } + side
        val dose = if (step.sets == 1) perSet.replaceFirstChar { it.uppercase() }
            else "${step.sets} séries × $perSet"
        val load = loadFr(step.load, equipmentFr)
        if (step.load.kind in LOADED && step.load.kg == null) issues += PrescriptionIssue.LOAD_MISSING
        val run = exercise?.type == "run"
        val paceText = step.paceLow?.let { low ->
            val high = step.paceHigh ?: low
            if (high == low) paceFr(low) else "${paceFr(low).removeSuffix(" /km")} à ${paceFr(high)}"
        }
        if (run && paceText == null) issues += PrescriptionIssue.PACE_MISSING
        if (step.instruction.isBlank()) issues += PrescriptionIssue.INSTRUCTION_MISSING
        val tempo = tempo(step.tempo)
        val rest = step.rest.takeIf { it > 0 }?.let {
            HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SPORT_REST) + if (step.sets > 1) " entre les séries" else " après l'étape"
        }
        val rir = step.rir?.let { if (it == 0) "Jusqu'à ne plus pouvoir faire une répétition propre (RIR 0)"
            else "Garder $it répétition${if (it > 1) "s" else ""} en réserve (RIR $it)" }
        return Prescription(dose, perSet, load, paceText, rest, tempo, rir, issues, estimate(step, tempo), rhythm(step, tempo),
            loadShown(exercise?.type, step.load))
    }

    fun rhythm(step: Step, tempo: TempoView?): StepRhythm {
        val sides = if (step.perSide) 2 else 1
        val estimated = step.seconds == null
        val work = when {
            step.seconds != null -> step.seconds!!.toDouble()
            step.distanceM != null -> step.distanceM!! / 1000.0 * (step.paceLow?.let { (it + (step.paceHigh ?: it)) / 2.0 } ?: 360.0)
            step.reps != null -> step.reps!! * (tempo?.secondsPerRep ?: 3.5)
            else -> 30.0
        } * sides
        return StepRhythm(step.sets.coerceAtLeast(1), work, step.rest.coerceAtLeast(0), if (step.block == Block.MAIN) 60 else 30, estimated)
    }

    fun loadFr(load: Load): String = when (load.kind) {
        LoadKind.BODYWEIGHT -> "Poids du corps"
        LoadKind.BAND -> "Élastique ${load.band ?: "non précisé"}"
        // Une charge que rien ne détermine : la même phrase partout (CV-SEANCE-8), avec le matériel quand il est connu.
        LoadKind.BAR_TOTAL -> load.kg?.let { "${kg(it)} au total, barre comprise" } ?: TO_CHOOSE_FR
        LoadKind.PAIR -> load.kg?.let { "2 × ${kg(it)} (${kg(it)} par main)" } ?: TO_CHOOSE_FR
        LoadKind.OBJECT -> load.kg?.let { kg(it) } ?: TO_CHOOSE_FR
        LoadKind.MACHINE -> load.kg?.let { "${kg(it)} affichés sur la machine" } ?: TO_CHOOSE_FR
        LoadKind.ADDED_UNKNOWN_TARE -> load.kg?.let { "${kg(it)} ajoutés (tare inconnue)" } ?: TO_CHOOSE_FR
        LoadKind.BODYWEIGHT_PLUS -> load.kg?.let { "Poids du corps + ${kg(it)}" } ?: TO_CHOOSE_FR
        // `LoadKind.EQUIPMENT_UNKNOWN` (moteur de la convergence #112) : charge à choisir sur le matériel nommé, jamais un kilo.
        else -> TO_CHOOSE_FR
    }

    /** « Charge à choisir sur place » : jamais « inconnue », jamais un kilo inventé ; la saisie reste exigée avant validation. */
    const val TO_CHOOSE_FR = "Charge à choisir sur place"
    /** En grand : « À choisir », puis « sur place · notez la charge utilisée ». */
    const val TO_CHOOSE_BIG_FR = "À choisir"
    const val TO_CHOOSE_NOTE_FR = "sur place · notez la charge utilisée"

    /**
     * Une charge que rien ne détermine encore (CV-SEANCE-8) : « Charge à choisir sur place (Paire d'haltères) », avec le
     * nom du matériel du catalogue, jamais son identifiant ni « inconnue ». Aucun kilo n'est inventé ; la saisie reste
     * exigée avant validation. Une charge connue garde [loadFr].
     */
    fun loadFr(load: Load, equipmentFr: String?): String =
        if (load.kg == null && load.kind !in NO_NUMBER) TO_CHOOSE_FR + (equipmentFr?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: "")
        else loadFr(load)

    /** En grand : « À choisir », puis « sur place · notez la charge utilisée ». */
    fun loadParts(load: Load, equipmentFr: String?): Pair<String, String?> =
        loadParts(load)

    private val NO_NUMBER = setOf(LoadKind.BODYWEIGHT, LoadKind.BAND)

    /**
     * La charge en deux temps, pour un affichage en grand : le chiffre, puis sa convention.
     * « 57,5 kg » + « au total, barre comprise » ; le poids du corps n'a pas de chiffre.
     */
    fun loadParts(load: Load): Pair<String, String?> {
        val kgValue = load.kg ?: return if (load.kind in NO_NUMBER) loadPartsNoNumber(load) else TO_CHOOSE_BIG_FR to TO_CHOOSE_NOTE_FR
        return when (load.kind) {
            LoadKind.BODYWEIGHT, LoadKind.BAND -> loadPartsNoNumber(load)
            LoadKind.BAR_TOTAL -> kg(kgValue) to "au total, barre comprise"
            LoadKind.PAIR -> "2 × ${kg(kgValue)}" to "${kg(kgValue)} par main"
            LoadKind.OBJECT -> kg(kgValue) to null
            LoadKind.MACHINE -> kg(kgValue) to "affichés sur la machine"
            LoadKind.ADDED_UNKNOWN_TARE -> kg(kgValue) to "ajoutés, tare inconnue"
            LoadKind.BODYWEIGHT_PLUS -> "+ ${kg(kgValue)}" to "en plus du poids du corps"
            // `EQUIPMENT_UNKNOWN` n'a jamais de kilo (invariant de `Load`) : par prudence, « À choisir ».
            else -> TO_CHOOSE_BIG_FR to TO_CHOOSE_NOTE_FR
        }
    }

    private fun loadPartsNoNumber(load: Load): Pair<String, String?> =
        if (load.kind == LoadKind.BAND) "Élastique" to (load.band ?: "non précisé") else "Poids du corps" to null

    fun kg(v: Double) = "${number(v)} kg"
    fun paceFr(secondsPerKm: Int) = pace(secondsPerKm).replace("/km", " /km")
    fun distanceFr(m: Double) = if (m >= 1000 && m % 100 == 0.0) "${number(m / 1000)} km" else "${number(m)} m"

    private val COMPACT_TEMPO = Regex("^\\d\\d(\\d|[xX])\\d?$")

    /** « 3/1/X » → retour 3 s, pause 1 s, effort explosif. Convention de l'application (TempoInput). */
    fun tempo(raw: String?): TempoView? {
        if (raw.isNullOrBlank()) return null
        // Forme compacte « 3111 » (un chiffre par phase, PEDAGOGY-2027 §4) : lue comme « 3/1/1/1 », pour l'affichage
        // seulement ; le tempo enregistré ne change pas (`raw` reste tel quel).
        val read = if (COMPACT_TEMPO.matches(raw.trim())) raw.trim().toList().joinToString("/") else raw
        val parts = TempoInput.parts(read)
        if (parts == null || !TempoInput.valid(read)) return TempoView(raw, emptyList(), "tempo $raw", "Tempo $raw")
        val labels = listOf("retour", "pause", "effort", "pause haute")
        val phases = parts.mapIndexed { i, p ->
            if (p.equals("X", true)) TempoPhase(labels[i], null, explosive = true)
            else TempoPhase(labels[i], p.replace(',', '.').toDoubleOrNull())
        }.filterIndexed { i, p -> i < 3 || (p.seconds ?: 0.0) > 0 }
        val text = phases.joinToString(" · ") { p ->
            if (p.explosive) "${p.labelFr} explosif" else "${p.labelFr} ${p.seconds?.let(::number) ?: "?"} s"
        }
        val short = "tempo " + parts.joinToString("-") { it.uppercase() }
        return TempoView(raw, phases, short, "Tempo ${parts.joinToString("-") { it.uppercase() }} : $text")
    }

    /** Durée estimée d'une étape (travail + repos + installation) : la même partout (aperçu, partition, accueils). */
    fun estimatedSeconds(step: Step): Int = estimate(step, tempo(step.tempo))

    private fun estimate(step: Step, tempo: TempoView?): Int =
        rhythm(step, tempo).let { r -> (r.workSeconds * r.sets + r.restSeconds * (r.sets - 1) + r.setupSeconds).toInt() }
}

/**
 * Durée estimée d'une séance : **une seule formule** pour l'aperçu, la partition, l'accueil
 * Entraînement et Aujourd'hui (somme des étapes : séries au tempo prescrit, sinon ≈ 3,5 s par
 * répétition ; repos prescrits ; installation estimée). Une estimation, dite comme telle.
 */
object PlanDurations {
    fun seconds(plan: com.programmesport.Plan): Int = plan.steps.sumOf { Prescriptions.estimatedSeconds(it) }
    fun minutes(plan: com.programmesport.Plan): Int = ((seconds(plan) + 30) / 60).coerceAtLeast(1)

    /** « ≈ 48 min », « ≈ 1 h 15 min » : la seule forme écrite de cette durée (aperçu, proposition, séance, bilan, accueil). */
    fun approxFr(minutes: Int): String = "≈ " + HumanDuration.minutes(minutes.coerceAtLeast(1).toLong())
    fun approxFr(plan: com.programmesport.Plan): String = approxFr(minutes(plan))
}
