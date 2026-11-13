package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.HumanDuration
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Step
import com.programmesport.StepPaceOrigin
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
    val paceSourceFr: String? = null,
) {
    /** Sans preuve liée à la fenêtre, aucune origine n'est déduite du nombre. */
    val paceProvenanceFr: String? get() = paceFr?.let { paceSourceFr ?: "La source de cette allure n’est pas conservée dans la prescription." }

    /** Une ligne complète, pour TalkBack et les listes : rien de la prescription n'y manque. */
    val lineFr: String get() = listOfNotNull(doseFr, loadFr, paceFr, paceProvenanceFr, tempo?.shortFr, rirFr, restFr?.let { "repos $it" })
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
    PACE_MISSING("Allure non prescrite : indique ton allure facile pour obtenir une plage chiffrée."),
    DOSE_MISSING("Quantité non prescrite (répétitions, durée ou distance)."),
    INSTRUCTION_MISSING("Consigne d'exécution absente : ouvre la fiche de l'exercice."),
}

object Prescriptions {
    private val LOADED = setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE,
        LoadKind.ADDED_UNKNOWN_TARE, LoadKind.BODYWEIGHT_PLUS, LoadKind.EQUIPMENT_UNKNOWN)

    fun of(step: Step, exercise: Exercise?): Prescription {
        val issues = ArrayList<PrescriptionIssue>(2)
        val side = if (step.perSide) " par côté" else ""
        val perSet = listOfNotNull(
            step.reps?.let { "$it répétition${if (it > 1) "s" else ""}" },
            step.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
            step.distanceM?.let { distanceFr(it) },
        ).joinToString(" · ").ifEmpty { issues += PrescriptionIssue.DOSE_MISSING; "quantité non prescrite" } + side
        val dose = OnDemandWords.continuousDoseFr(step, exercise?.type) ?: if (step.sets == 1) perSet.replaceFirstChar { it.uppercase() }
            else "${step.sets} séries × $perSet"
        val load = loadFr(step.load)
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
        return Prescription(dose, perSet, load, paceText, rest, tempo, rir, issues, estimate(step, tempo), rhythm(step, tempo), paceSource(step))
    }

    private fun paceSource(step: Step): String? {
        val presentation = step.presentation?.takeIf { it.exercise == step.exercise && it.block == step.block } ?: return null
        val proof = presentation.pace?.takeIf { it.low == step.paceLow && it.high == (step.paceHigh ?: step.paceLow) } ?: return null
        val date = proof.at?.let { java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.FRANCE)
            .withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(it)) }
        return when (proof.origin) {
            StepPaceOrigin.DECLARED_EASY_PACE -> "Source : allure facile déclarée."
            StepPaceOrigin.DEFAULT_PRUDENT_PACE -> "Repère prudent du moteur, sans test mesuré."
            StepPaceOrigin.LEGER_TEST -> "Source : test Luc Léger" + (date?.let { " du $it" } ?: "") + "."
            StepPaceOrigin.COOPER_ESTIMATE -> proof.at?.let {
                OnDemandWords.cooperPaceTestFr(it, java.time.ZoneId.systemDefault())
            } ?: "Allures estimées depuis ton test de Cooper (approximation). Un 10 km chronométré les rendra plus justes."
        }
    }

    fun rhythm(step: Step, tempo: TempoView?): StepRhythm {
        val r = com.programmesport.PlanDurationPresentation.timing(step)
        return StepRhythm(r.sets, r.workSeconds, r.restSeconds, r.setupSeconds, r.workIsEstimated)
    }

    /** Complément L-CL-26 : le matériel est un nom du catalogue ; aucune charge n'est inventée. */
    fun loadParts(load: Load, equipmentFr: String?): Pair<String, String?> =
        if (load.kg == null && load.kind !in setOf(LoadKind.BODYWEIGHT,LoadKind.BAND,LoadKind.EQUIPMENT_UNKNOWN))
            "À choisir" to listOfNotNull("sur place",loadParts(load).second,"note la charge utilisée").joinToString(" · ")
        else loadParts(load)

    fun loadFr(load: Load, equipmentFr: String?): String {
        if(load.kind == LoadKind.EQUIPMENT_UNKNOWN || load.kg != null || load.kind in setOf(LoadKind.BODYWEIGHT,LoadKind.BAND)) return loadFr(load)
        val equipment=equipmentFr?.trim()?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        // La charge manque, sa convention ne manque pas : barre totale, par main ou tare inconnue restent dites.
        val convention=loadParts(load).second
        val body=if(load.kind==LoadKind.BODYWEIGHT_PLUS) "Poids du corps + lest à choisir sur place" else "Charge à choisir sur place"
        return body+equipment+(convention?.let { " · $it" } ?: "")
    }

    fun loadFr(load: Load): String = when (load.kind) {
        LoadKind.EQUIPMENT_UNKNOWN -> "Charge inconnue · à saisir après réalisation"
        LoadKind.BODYWEIGHT -> "Poids du corps"
        LoadKind.BAND -> "Élastique ${load.band ?: "non précisé"}"
        LoadKind.BAR_TOTAL -> load.kg?.let { "${kg(it)} au total, barre comprise" } ?: "Charge totale à choisir, barre comprise"
        LoadKind.PAIR -> load.kg?.let { "2 × ${kg(it)} (${kg(it)} par main)" } ?: "Deux charges à choisir"
        LoadKind.OBJECT -> load.kg?.let { kg(it) } ?: "Charge à choisir"
        LoadKind.MACHINE -> load.kg?.let { "${kg(it)} affichés sur la machine" } ?: "Charge de machine à choisir"
        LoadKind.ADDED_UNKNOWN_TARE -> load.kg?.let { "${kg(it)} ajoutés (tare inconnue)" } ?: "Charge ajoutée à choisir"
        LoadKind.BODYWEIGHT_PLUS -> load.kg?.let { "Poids du corps + ${kg(it)}" } ?: "Poids du corps + lest à choisir"
    }

    /**
     * La charge en deux temps, pour un affichage en grand : le chiffre, puis sa convention.
     * « 57,5 kg » + « au total, barre comprise » ; le poids du corps n'a pas de chiffre.
     */
    fun loadParts(load: Load): Pair<String, String?> = when (load.kind) {
        LoadKind.EQUIPMENT_UNKNOWN -> "Inconnue" to "équipement à identifier"
        LoadKind.BODYWEIGHT -> "Poids du corps" to null
        LoadKind.BAND -> "Élastique" to (load.band ?: "non précisé")
        LoadKind.BAR_TOTAL -> (load.kg?.let(::kg) ?: "À choisir") to "au total, barre comprise"
        LoadKind.PAIR -> (load.kg?.let { "2 × ${kg(it)}" } ?: "À choisir") to (load.kg?.let { "${kg(it)} par main" } ?: "par main, un seul haltère")
        LoadKind.OBJECT -> (load.kg?.let(::kg) ?: "À choisir") to null
        LoadKind.MACHINE -> (load.kg?.let(::kg) ?: "À choisir") to "affichés sur la machine"
        LoadKind.ADDED_UNKNOWN_TARE -> (load.kg?.let(::kg) ?: "À choisir") to "ajoutés, tare inconnue"
        LoadKind.BODYWEIGHT_PLUS -> (load.kg?.let { "+ ${kg(it)}" } ?: "À choisir") to "en plus du poids du corps"
    }

    fun kg(v: Double) = "${number(v)} kg"
    fun paceFr(secondsPerKm: Int) = pace(secondsPerKm).replace("/km", " /km")
    fun distanceFr(m: Double) = if (m >= 1000 && m % 100 == 0.0) "${number(m / 1000)} km" else "${number(m)} m"

    /** « 3/1/X » → retour 3 s, pause 1 s, effort explosif. Convention de l'application (TempoInput). */
    fun tempo(raw: String?): TempoView? {
        if (raw.isNullOrBlank()) return null
        val parts = TempoInput.parts(raw)
        if (parts == null || !TempoInput.valid(raw)) return TempoView(raw, emptyList(), "tempo $raw", "Tempo $raw")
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
        com.programmesport.PlanDurationPresentation.stepSeconds(step)
}

/**
 * Durée estimée d'une séance : **une seule formule** pour l'aperçu, la partition, l'accueil
 * Entraînement et Aujourd'hui (somme des étapes : séries au tempo prescrit, sinon ≈ 3,5 s par
 * répétition ; repos prescrits ; installation estimée). Une estimation, dite comme telle.
 */
object PlanDurations {
    fun approxFr(minutes: Int): String = "≈ " + HumanDuration.minutes(minutes.toLong())
    fun seconds(plan: com.programmesport.Plan): Int = com.programmesport.PlanDurationPresentation.seconds(plan)
    fun minutes(plan: com.programmesport.Plan): Int = com.programmesport.PlanDurationPresentation.minutes(plan)
}
