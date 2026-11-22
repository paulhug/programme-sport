package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Ce que l'Assistant sait de vous, réduit à ce qui sert à la question posée.
 *
 * ## Le défaut que ce fichier corrige
 *
 * L'avantage décisif d'une IA locale sur un assistant externe est qu'elle a vos données sous la
 * main : plus besoin de réexpliquer vos objectifs, vos dernières séances, vos douleurs ou vos
 * allures à chaque message. Jusqu'à la 0.38 incluse, ce n'était **pas le cas** :
 *
 *  · le mode conversation envoyait `date`, `user` et les quatre derniers tours. Rien d'autre.
 *    « Qu'est-ce que tu me conseilles aujourd'hui ? » partait donc sans un seul objectif, sans
 *    une seule séance, sans une seule douleur ;
 *  · le mode extraction envoyait bien des objectifs et des « preuves », mais sous forme de
 *    charges utiles JSON brutes tronquées à mille caractères — du bruit dense, pas un profil.
 *
 * Autrement dit, l'application détenait tout le contexte et n'en transmettait presque rien.
 *
 * ## Ce que ce fichier ne fait pas
 *
 * Il n'envoie pas la base. « Accès permanent aux données » ne veut pas dire « tout le journal
 * dans chaque invite » : sur un modèle local, une invite énorme est exactement ce qui a
 * empêché l'Assistant de répondre pendant trois cycles (voir [AssistantPromptBudget]). Le
 * contexte est donc **choisi**, **compact** et **borné** — et ce qui n'entre pas est dit,
 * jamais tronqué en silence.
 *
 * Il ne calcule rien non plus. Les tranches rendent des faits déjà enregistrés ou des
 * agrégats simples et vérifiables. Les prescriptions, charges, allures et décisions restent au
 * moteur déterministe : le modèle lit le contexte et parle, il ne prescrit pas.
 */
data class ContextSlice(
    val id: String,
    val heading: String,
    val lines: List<String>,
    /** Plus c'est haut, plus la tranche est pertinente pour cette question-là. */
    val weight: Int,
) {
    val characters: Int get() = heading.length + lines.sumOf { it.length + 3 } + 1
}

/**
 * Les sources brutes du contexte. Un objet de transport : il ne décide de rien, ce qui permet
 * de construire le contexte hors Android et de le tester avec de vraies valeurs.
 */
data class AthleteSources(
    val goals: List<Goal> = emptyList(),
    val programs: List<GoalProgram> = emptyList(),
    val activities: List<Activity> = emptyList(),
    val observations: List<Observation> = emptyList(),
    val pain: List<Pain> = emptyList(),
    val tests: List<TestResult> = emptyList(),
    val settings: Settings = Settings(),
    /** Les protocoles du contenu : sans eux, un repère se lit « run_10k : 2480 ». */
    val protocols: List<TestProtocol> = emptyList(),
    /** Les exercices du contenu : sans eux, aucun domaine de force ne se lit (poussée, tirage, jambes). */
    val exercises: List<Exercise> = emptyList(),
    /** Ephemeral source proof, never a persisted consent or a replacement domain journal. */
    val activityProvenance: CanonicalActivityProvenance.Context? = null,
)

/** Les familles de contexte qu'une question peut réclamer. */
enum class ContextTopic { PAIN, ENDURANCE, STRENGTH, MEASUREMENTS, RECOVERY, PLANNING, GOALS }

object AthleteContext {

    /** En deçà, une tranche n'apporte plus rien et coûte encore sa place. */
    const val MINIMUM_USEFUL_CHARACTERS = 120

    private val painWords = setOf(
        "mal", "douleur", "douleurs", "blessure", "blesse", "blessee", "gene", "genant",
        "tendinite", "contracture", "raide", "raideur", "inflammation", "hanche", "epaule",
        "genou", "dos", "cheville", "poignet", "coude", "nuque", "cuisse", "mollet", "talon",
    )
    private val enduranceWords = setOf(
        "course", "courir", "cours", "allure", "km", "kilometre", "kilometres", "footing",
        "endurance", "seuil", "fractionne", "vma", "semi", "marathon", "trail", "tempo",
        "rythme", "chrono", "temps", "vitesse",
    )
    private val strengthWords = setOf(
        "force", "charge", "charges", "kg", "muscu", "musculation", "souleve", "soulever",
        "squat", "developpe", "traction", "tractions", "pompes", "serie", "series", "repetition",
        "repetitions", "rir", "rpe", "barre", "haltere", "halteres",
    )
    private val measurementWords = setOf(
        "poids", "peser", "pese", "masse", "graisse", "composition", "mesure", "mesures",
        "tour", "taille", "imc", "boditrax", "hydratation", "musculaire",
    )
    private val recoveryWords = setOf(
        "fatigue", "fatigue", "fatiguee", "epuise", "epuisee", "sommeil", "dormi", "dors",
        "recuperation", "recupere", "recuperer", "repos", "stress", "hrv", "vfc", "forme",
    )
    private val planningWords = setOf(
        "aujourd", "demain", "semaine", "conseille", "conseil", "conseils", "seance", "seances",
        "entrainer", "entrainement", "entraine", "planifier", "programme", "faire", "propose",
        "proposes", "quoi",
    )

    private fun normalise(text: String): Set<String> =
        MemoryQuery.tokens(
            java.text.Normalizer.normalize(text.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), ""),
            4000,
        ).toSet()

    /**
     * Les familles que cette question réclame.
     *
     * Une question qui n'en réclame aucune reçoit tout de même le socle : état actuel,
     * objectifs actifs, douleurs ouvertes. C'est la différence entre un assistant qui connaît
     * la personne et un assistant à qui il faut tout redire — et « Qu'est-ce que tu me
     * conseilles aujourd'hui ? » ne nomme aucune de ces familles.
     */
    fun topics(question: String): Set<ContextTopic> {
        val words = normalise(question)
        val found = buildSet {
            if (words.any { it in painWords }) add(ContextTopic.PAIN)
            if (words.any { it in enduranceWords }) add(ContextTopic.ENDURANCE)
            if (words.any { it in strengthWords }) add(ContextTopic.STRENGTH)
            if (words.any { it in measurementWords }) add(ContextTopic.MEASUREMENTS)
            if (words.any { it in recoveryWords }) add(ContextTopic.RECOVERY)
            if (words.any { it in planningWords }) add(ContextTopic.PLANNING)
        }
        return found.ifEmpty { setOf(ContextTopic.GOALS) }
    }

    /**
     * Construit les tranches, pondérées pour cette question. Rien n'est tronqué ici : le
     * découpage au budget est le travail de [render], qui sait ce qui reste de place.
     */
    fun build(
        question: String,
        sources: AthleteSources,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<ContextSlice> {
        val visible = AssistantModelPrivacy.sources(sources)
        val wanted = topics(question)
        val slices = mutableListOf<ContextSlice>()

        // --- Socle : toujours présent, quelle que soit la question -------------------------
        currentState(visible, now, zone)?.let { slices += it }
        activeGoals(visible, now, zone)?.let {
            slices += it.copy(weight = if (ContextTopic.GOALS in wanted || ContextTopic.PLANNING in wanted) 95 else 80)
        }
        openPain(visible, now)?.let {
            slices += it.copy(weight = if (ContextTopic.PAIN in wanted) 100 else 85)
        }

        // --- À la demande ------------------------------------------------------------------
        if (ContextTopic.ENDURANCE in wanted || ContextTopic.PLANNING in wanted)
            enduranceRecent(visible, now, zone)?.let { slices += it }
        if (ContextTopic.STRENGTH in wanted)
            strengthRecent(visible, now, zone)?.let { slices += it }
        val recoverySlice = ContextTopic.RECOVERY in wanted || ContextTopic.PLANNING in wanted
        if (ContextTopic.MEASUREMENTS in wanted || ContextTopic.RECOVERY in wanted)
            measurements(visible, now, zone, withoutRecovery = recoverySlice)?.let {
                slices += it.copy(weight = if (ContextTopic.MEASUREMENTS in wanted) 75 else 55)
            }
        if (ContextTopic.RECOVERY in wanted || ContextTopic.PLANNING in wanted)
            recovery(visible, now, zone)?.let { slices += it }
        if (ContextTopic.PLANNING in wanted)
            availability(visible)?.let { slices += it }
        if (ContextTopic.STRENGTH in wanted || ContextTopic.ENDURANCE in wanted)
            references(visible, now, zone)?.let { slices += it }
        if (ContextTopic.STRENGTH in wanted || ContextTopic.ENDURANCE in wanted || ContextTopic.PLANNING in wanted)
            capabilities(visible, now, zone)?.let { slices += it }

        return slices.sortedByDescending { it.weight }
    }

    /**
     * Le texte envoyé au modèle, borné par [characterBudget].
     *
     * Les tranches les moins pertinentes partent d'abord, entières : une tranche à moitié
     * remplie est plus trompeuse qu'absente — « vos trois dernières séances » qui n'en montre
     * qu'une invite le modèle à raisonner sur une semaine vide. Ce qui a été écarté est
     * **nommé** en fin de contexte, parce qu'un contexte silencieusement amputé est la
     * version discrète du faux succès que ce projet corrige partout ailleurs.
     */
    fun render(slices: List<ContextSlice>, characterBudget: Int): String {
        if (slices.isEmpty() || characterBudget < MINIMUM_USEFUL_CHARACTERS) return ""
        val ordered = slices.sortedByDescending { it.weight }
        val kept = mutableListOf<ContextSlice>()
        val dropped = mutableListOf<ContextSlice>()
        // Mesure exacte, pas estimation : une approximation d'un caractere par ligne a suffi
        // pour depasser le budget de soixante-cinq caracteres sur un profil etroit, ce qui est
        // precisement le defaut que tout ce fichier existe pour eviter.
        ordered.forEach { slice ->
            val candidate = kept + slice
            if (assemble(candidate, dropped).length <= characterBudget) kept += slice
            else dropped += slice
        }
        // Nommer ce qui manque coute des caracteres : si cette ligne fait deborder, ce sont les
        // tranches les moins pertinentes qui partent, jamais la ligne qui dit qu'elles sont
        // parties. Un contexte silencieusement ampute ferait raisonner le modele sur une
        // semaine vide et presenterait le resultat comme complet.
        while (kept.isNotEmpty() && assemble(kept, dropped).length > characterBudget) {
            dropped += kept.removeAt(kept.lastIndex)
        }
        if (kept.isEmpty()) return ""
        return assemble(kept, dropped)
    }

    private val RECOVERY_METRICS = setOf("sleep", "rhr", "resting_heart_rate", "hrv", "steps")

    private const val HEADER =
        "PROFIL SPORTIF — le journal local de la personne, que tu connais déjà."

    private fun assemble(kept: List<ContextSlice>, dropped: List<ContextSlice>): String =
        buildString {
            append(HEADER)
            kept.forEach { slice ->
                append("\n")
                append(slice.heading)
                slice.lines.forEach { append("\n - ").append(it) }
            }
            if (dropped.isNotEmpty()) {
                append("\nNon joint faute de place : ")
                append(dropped.sortedByDescending { it.weight }
                    .joinToString(", ") { it.heading.lowercase(java.util.Locale.FRANCE) })
                append(".")
            }
        }

    /** Raccourci : construire et rendre en une fois. */
    fun compose(
        question: String,
        sources: AthleteSources,
        characterBudget: Int,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = render(build(question, sources, now, zone), characterBudget)

    // ------------------------------------------------------------------------------------
    // Les tranches
    // ------------------------------------------------------------------------------------

    private fun days(from: Long, to: Long, zone: ZoneId): Long = ChronoUnit.DAYS.between(
        Instant.ofEpochMilli(from).atZone(zone).toLocalDate(),
        Instant.ofEpochMilli(to).atZone(zone).toLocalDate(),
    )

    private fun ago(at: Long, now: Long, zone: ZoneId): String = when (val d = days(at, now, zone)) {
        0L -> "aujourd'hui"
        1L -> "hier"
        in 2..30 -> "il y a $d j"
        else -> Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString()
    }

    private fun sliceOf(id: String, heading: String, weight: Int, lines: List<String>): ContextSlice? =
        lines.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            ?.let { ContextSlice(id, heading, it, weight) }

    private fun currentState(sources: AthleteSources, now: Long, zone: ZoneId): ContextSlice? {
        val last = sources.activities.maxByOrNull { it.at }
        val week = sources.activities.filter { days(it.at, now, zone) in 0..6 }
        val lines = buildList {
            if (last != null) add("dernière séance : ${ContextLabels.sport(last.sport)}, ${ago(last.at, now, zone)}" +
                (last.duration?.let { ", ${it / 60} min" } ?: "") +
                (last.distanceM?.let { ", ${number(it / 1000)} km" } ?: "") +
                (last.rpe?.let { ", effort ressenti ${number(it)}/10" } ?: ""))
            else add("aucune séance enregistrée à ce jour")
            // « 31,2 km » se lisait au banc comme UNE sortie de 31,2 km, même suivi de « en tout » :
            // le cumul est nommé cumul, en tête de ligne.
            add("cumul 7 jours : ${week.size} séance(s)" +
                week.mapNotNull { it.distanceM }.sum().takeIf { it > 0 }
                    ?.let { ", ${number(it / 1000)} km" }.orEmpty() +
                week.mapNotNull { it.rpe }.takeIf { it.isNotEmpty() }
                    ?.let { ", effort moyen ${number(Math.round(it.average() * 10) / 10.0)}/10" }.orEmpty())
        }
        return sliceOf("state", "État actuel", 100, lines)
    }

    private fun activeGoals(sources: AthleteSources, now: Long, zone: ZoneId): ContextSlice? {
        val active = sources.goals.filter { it.status == GoalStatus.ACTIVE }
            .sortedByDescending { it.priority }
            .take(4)
        val lines = active.map { goal ->
            val program = sources.programs.firstOrNull { it.id == goal.programId }?.title
            buildString {
                if(AssistantModelPrivacy.goalContainsHealth(goal))append("${AssistantModelPrivacy.BODY_GOAL_MARKER} ")
                append(goal.name.take(80))
                goal.target?.let { append(" · cible ${ContextLabels.amount(it, goal.unit)}") }
                goal.baseline?.let { append(" · repère ${ContextLabels.amount(it, goal.unit)}") }
                goal.deadline?.let {
                    val remaining = days(now, it, zone)
                    append(" · échéance dans $remaining j")
                }
                program?.let { append(" · programme « ${it.take(50)} »") }
            }
        }
        return sliceOf("goals", "Objectifs enregistrés (n'en parle que s'ils servent la question)", 80, lines)
    }

    private fun openPain(sources: AthleteSources, now: Long): ContextSlice? {
        val open = sources.pain
            .groupBy { it.zone to it.side }
            .mapNotNull { (_, history) -> history.maxByOrNull { it.at } }
            .filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
            .sortedByDescending { it.at }
            .take(5)
        val lines = open.map { pain ->
            buildString {
                append("${pain.zone} ${pain.side}")
                pain.intensity?.let { append(" · intensité $it/10") }
                if (pain.redFlag) append(" · signal d'alerte")
                pain.rules.takeIf { it.isNotEmpty() }?.let { append(" · restrictions : ${it.sorted().joinToString(", ")}") }
            }
        }
        return sliceOf("pain", "Douleurs ouvertes", 85, lines)
    }

    private fun enduranceRecent(sources: AthleteSources, now: Long, zone: ZoneId): ContextSlice? {
        val runs = sources.activities
            .filter { days(it.at, now, zone) in 0..60 }
            .filter { (it.distanceM ?: 0.0) > 0 && (it.duration ?: 0L) > 0 }
            .sortedByDescending { it.at }
            .take(5)
        val lines = runs.map { run ->
            val seconds = (run.duration ?: 0L)
            val km = (run.distanceM ?: 0.0) / 1000.0
            val perKm = if (km > 0) (seconds / km).toInt() else 0
            "${ago(run.at, now, zone)} · ${number(km)} km en ${seconds / 60} min" +
                (if (perKm > 0) " · ${pace(perKm)}" else "") +
                (run.rpe?.let { " · effort ${number(it)}/10" } ?: "")
        }
        return sliceOf("endurance", "Sorties récentes", 90, lines)
    }

    private fun strengthRecent(sources: AthleteSources, now: Long, zone: ZoneId): ContextSlice? {
        val sets = sources.activities
            .filter { days(it.at, now, zone) in 0..60 }
            .flatMap { activity -> activity.sets.map { activity to it } }
            .sortedByDescending { it.second.at }
        val byExercise = sets.groupBy { it.second.exercise }.entries.take(5)
        val lines = byExercise.map { (exercise, entries) ->
            val best = entries.maxByOrNull { it.second.load.kg ?: 0.0 }!!.second
            // Un seul chiffre d'effort, obtenu par la même relation que le moteur applique
            // ([EffortScale.effort]) : envoyer tantôt un RPE, tantôt un RIR ferait raisonner
            // le modèle sur deux échelles inverses sans le lui dire.
            val effort = EffortScale.effort(best.rpe, best.rir)
            "$exercise · ${best.load.label()}" +
                (best.reps?.let { " × $it" } ?: "") +
                (effort?.let {
                    " · effort ${number(it)}/10" +
                        if (EffortScale.isDerived(best.rpe, best.rir)) " (déduit du RIR)" else ""
                } ?: "") +
                " · ${ago(best.at, now, zone)}"
        }
        return sliceOf("strength", "Charges récentes", 90, lines)
    }

    /** [withoutRecovery] : sommeil, FC au repos, VFC et pas sont déjà dans la tranche de récupération. */
    private fun measurements(sources: AthleteSources, now: Long, zone: ZoneId, withoutRecovery: Boolean = false): ContextSlice? {
        val latest = sources.observations
            .filterNot { withoutRecovery && it.metric in RECOVERY_METRICS }
            .groupBy { it.metric }
            .mapNotNull { (_, values) -> values.maxByOrNull { it.at } }
            .sortedByDescending { it.at }
            .take(6)
        val lines = latest.map {
            "${ContextLabels.metric(it.metric)} : ${number(it.value)} ${it.unit} · ${ago(it.at, now, zone)} · source ${it.source.name.take(40)}"
        }
        return sliceOf("measurements", "Dernières mesures", 75, lines)
    }

    private fun recovery(sources: AthleteSources, now: Long, zone: ZoneId): ContextSlice? {
        // « rhr » est la clé que l'application et Health Connect écrivent réellement ; jusqu'à la
        // 0.41 seule « resting_heart_rate » était cherchée, et la fréquence cardiaque au repos
        // n'arrivait jamais dans cette tranche.
        val latest = sources.observations
            .filter { it.metric in RECOVERY_METRICS }
            .groupBy { it.metric }
            .mapNotNull { (_, values) -> values.maxByOrNull { it.at } }
            .sortedBy { it.metric }
        val lines = latest.map {
            "${ContextLabels.metric(it.metric)} : ${number(it.value)} ${it.unit} · ${ago(it.at, now, zone)}"
        }
        return sliceOf("recovery", "Récupération disponible", 70, lines)
    }

    private fun availability(sources: AthleteSources): ContextSlice? {
        val lines = sources.settings.availability.entries
            .sortedBy { it.key }
            .map { "${it.key} : ${it.value}" }
            .take(7)
        return sliceOf("availability", "Disponibilité déclarée", 60, lines)
    }

    /**
     * Ce qui a été démontré et ce qu'on peut en dire aujourd'hui, par domaine — seulement pour
     * les domaines interrompus : un domaine pratiqué la semaine dernière est déjà lisible dans
     * les séances récentes, et la place de la préface est comptée.
     */
    private fun capabilities(sources: AthleteSources, now: Long, zone: ZoneId): ContextSlice? {
        val lines = runCatching { CapabilityStates.build(sources, now, zone) }.getOrDefault(emptyList())
            .filter { it.interrupted || it.confidence == DataConfidence.LOW }
            .take(3)
            .map { "${it.domain.label} (${it.reference}) : meilleur ${it.best} ; dernière exposition ${CapabilityStates.ago(it.gapDays)} ; " +
                "aujourd'hui ${it.estimate}, confiance ${it.confidence.label}" }
        return sliceOf("capabilities", "Capacités historiques à ne pas prendre pour actuelles", 72, lines)
    }

    private fun references(sources: AthleteSources, now: Long, zone: ZoneId): ContextSlice? {
        val lines = sources.tests
            .groupBy { it.protocol }
            .mapNotNull { (_, results) -> results.maxByOrNull { it.at } }
            .sortedByDescending { it.at }
            .take(4)
            .map { result ->
                val protocol = sources.protocols.firstOrNull { it.id == result.protocol }
                "${protocol?.name ?: result.protocol} : ${ContextLabels.amount(result.value, protocol?.unit.orEmpty())} · ${ago(result.at, now, zone)}"
            }
        return sliceOf("references", "Repères mesurés", 65, lines)
    }
}
