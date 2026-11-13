package com.programmesport

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Lectures directes du journal pour les questions les plus fréquentes, en lecture seule.
 *
 *  · « Qu'est-ce que je fais cette semaine ? », « Qu'est-ce que j'ai prévu ? » → [week]
 *  · « Ma dernière séance ? » → [last]
 *  · « Mon record sur 10 km ? », « Mon record au développé couché ? » → [record]
 *  · « Mon sommeil cette semaine ? », « Ma FC de repos ? » → [health], seulement si l'accès
 *    Santé de l'Assistant est activé
 *  · « Mes sorties ? » → [outings]
 *
 * Chaque lecture part de l'instantané du tour ([AssistantWorld], déjà filtré par
 * [AssistantModelPrivacy]) et n'en sort rien d'autre que des valeurs datées, bornées, en
 * français. Aucune ne propose d'écriture : l'intention reconnue est vidée, et la seule carte
 * possible ouvre une fiche. Rien ne quitte l'appareil : le modèle qui lit ces faits est local.
 *
 * L'ancien outil de bibliothèque ([JournalLookup]) n'est pas réactivé pour autant : ces
 * lectures sont choisies par le moteur, pas par le modèle.
 */
internal object AssistantJournalReads {

    private const val DAY = 86_400_000L
    private const val INSTRUCTION = "Consigne — lecture seule du journal : réponds avec ces valeurs, en trois phrases au plus. " +
        "Dis-le si une donnée manque. Rien n'est à enregistrer ni à modifier."

    fun read(text: String, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan? {
        val flat = AssistantSignals.flatten(text).trimEnd('?', '.', '!', ' ')
        if (!questionShaped(text, flat) || excluded(text, flat)) return null
        val detail = AssistantBrevity.detailRequested(text)
        val quiet = proposal.copy(intents = emptyList())
        return when {
            // « Mon sommeil a-t-il changé ces derniers mois ? » est une question d'historique, cherchée ailleurs.
            has(flat, HEALTH_WORD) && has(flat, PERSONAL) && !has(flat, ADVICE) && !AssistantSignals.asksHistory(text) -> health(flat, world, quiet)
            has(flat, RECORD) -> record(text, flat, world, quiet, detail)
            has(flat, OUTINGS) -> outings(flat, world, quiet, detail)
            has(flat, LAST) -> last(flat, world, quiet)
            has(flat, PLANNED) || (has(flat, WEEK) && has(flat, WEEK_TOPIC)) -> week(world, quiet, detail)
            else -> null
        }
    }

    // ------------------------------------------------------------------------------------------
    // Reconnaissance
    // ------------------------------------------------------------------------------------------

    private fun has(flat: String, regex: Regex) = regex.containsMatchIn(flat)

    private val ASKING = Regex("^(?:quel|quelle|quels|quelles|c est quoi|c etait quoi|montre|affiche|liste|dis moi|rappelle moi|" +
        "donne moi|qu est ce|qu est ce qu|j ai fait quoi|j ai quoi|combien|ou en est|comment|est ce que|ai je|as tu)\\b")

    /** Une question, une demande d'affichage, ou un message très court (« mes sorties »). */
    private fun questionShaped(text: String, flat: String) =
        text.trim().endsWith("?") || has(flat, ASKING) || flat.split(' ').size <= 4

    /** Ce qui appartient à un autre chemin : douleur, plan, adaptation, justification. */
    private fun excluded(text: String, flat: String) =
        PainPhrases.parse(text).mentions.isNotEmpty() || AssistantHealthRequests.safetyQuestion(text) ||
            (AssistantSignals.asksForPlan(text) && has(flat, CREATE)) || AssistantSignals.asksToAdapt(text) ||
            has(flat, Regex("\\b(?:enregistre|ajoute|cree|supprime|modifie|efface|note que)\\b"))

    /** Demander un plan, pas lire celui qui existe : « prépare-moi un programme pour la semaine ». */
    private val CREATE = Regex("\\b(?:prepare|prepares|preparer|fais moi|fais un|cree|creer|construis|construire|propose|proposes|proposer|" +
        "genere|elabore|veux un|voudrais un|besoin d un|comment|pour (?:mon|ma|le|la|un|une) )")
    private val PERSONAL = Regex("\\b(?:mon|ma|mes|j ai|ai je|je dors|combien)\\b")
    private val ADVICE = Regex("\\b(?:pourquoi|comment (?:ameliorer|mieux|faire)|conseil|conseilles|ameliorer|normal)\\b")
    private val HEALTH_WORD = Regex("\\b(?:sommeil|dormi|dors|nuits?|fc|frequence cardiaque|pouls|vfc|hrv|variabilite cardiaque|" +
        "nombre de pas|mes pas|combien de pas|poids|pese)\\b")
    private val RECORD = Regex("\\b(?:record|records|mon meilleur|ma meilleure|mes meilleurs|mes meilleures|meilleur temps|meilleur chrono|plus longue|plus long)\\b")
    private val OUTINGS = Regex("\\b(?:mes sorties|mes dernieres sorties|sorties outdoor|sortie outdoor|mes traces|mes parcours|mes randos|mes randonnees|sorties gps)\\b")
    private val LAST = Regex("\\b(?:derniere seance|dernier entrainement|derniere sortie|derniere activite|dernier footing|derniere course|" +
        "derniere seance de \\w+|j ai fait quoi (?:hier|en dernier|la derniere fois)|qu est ce que j ai fait (?:hier|en dernier)|ma seance d hier)\\b")
    private val PLANNED = Regex("\\b(?:qu est ce que j ai (?:de )?prevu|j ai quoi de prevu|qu ai je de prevu|mon planning|mes seances prevues|" +
        "mes prochaines seances|ce qui est prevu|qu est ce qui est prevu|mon programme de la semaine|ma semaine)\\b")
    private val WEEK = Regex("\\b(?:cette semaine|la semaine|les 7 prochains jours|les prochains jours|semaine prochaine)\\b")
    private val WEEK_TOPIC = Regex("\\b(?:fais|faire|prevu|prevues?|programme|planning|planifie|seances?|entrainements?|quoi|menu)\\b")

    // ------------------------------------------------------------------------------------------
    // Cette semaine
    // ------------------------------------------------------------------------------------------

    private fun week(world: AssistantWorld, proposal: AssistantProposal, detail: Boolean): AssistantTurnPlan {
        val zone = world.zone
        val today = Instant.ofEpochMilli(world.now).atZone(zone).toLocalDate()
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val until = today.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val rows = mutableListOf<Pair<Long, String>>()
        var privateCalculation: String? = null
        world.activities.filter { it.state in setOf(ActivityState.PLANNED, ActivityState.PROPOSED) && it.at in from until until }
            .forEach { rows += it.at to "${day(it.at, zone)} ${activityLabel(it)}" }
        if (world.engagements.isNotEmpty()) runCatching {
            privateCalculation = AssistantCalculationPrivacy.fact(world)
            val plan = SportPlanner.plan(world.pack, world.input, world.engagements, world.now, 7,
                weeklyAvailability=WeeklyBudgets.availability(world.input.settings),plannedActivities=world.activities)
            plan.occurrences.filter { !it.cancelled }.forEach { o ->
                val effective = o.movedTo ?: o
                rows += effective.startAt to "${day(effective.startAt, zone)} ${o.label.take(60)} ${clock(effective.startAt, zone)}"
            }
            plan.proposals.forEach { p ->
                p.proposal.plan?.let { s -> rows += p.slot.startAt to "${day(p.slot.startAt, zone)} ${clock(p.slot.startAt, zone)} ${s.plan.name.take(60)}, ${s.estimatedMinutes} min (proposée)" }
            }
        }
        val planned = rows.sortedBy { it.first }.map { it.second }
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant().toEpochMilli()
        val done = world.activities.filter { it.state in DONE && it.at in monday..world.now }
        val doneKm = done.mapNotNull { it.distanceM }.sum()
        val doneLine = "Fait depuis lundi : ${done.size} séance${if (done.size > 1) "s" else ""}" +
            (if (doneKm > 0) ", ${km(doneKm)} km" else "") + "."
        val facts = mutableListOf<String>()
        val fallback: String
        if (planned.isNotEmpty()) {
            val shown = AssistantBrevity.items(planned, detail, "séances")
            facts += "Planning des 7 prochains jours — ${planned.size} élément(s) : ${planned.joinToString(" ; ")}."
            fallback = "Prévu sur 7 jours : " + listed(shown) + " $doneLine"
        } else {
            facts += "Planning des 7 prochains jours — aucune séance planifiée dans le journal."
            privateCalculation = AssistantCalculationPrivacy.fact(world)
            val suggestion = runCatching { Coach.build(world.pack, world.input, world.tests, world.now).sessions.firstOrNull() }.getOrNull()
            fallback = "Rien n'est planifié dans le journal pour les 7 prochains jours." +
                (suggestion?.let { " Aujourd'hui, je te propose : ${it.plan.name}, environ ${PlanDurationPresentation.minutes(it.plan)} min." }.orEmpty()) +
                " $doneLine"
            suggestion?.let { facts += "Séance conseillée aujourd'hui : ${it.plan.name}, environ ${PlanDurationPresentation.minutes(it.plan)} min." }
        }
        privateCalculation?.let { facts += it }
        facts += "Réalisé — $doneLine"
        facts += INSTRUCTION
        return AssistantTurnPlan(AssistantTopic.TODAY_ADVICE, proposal, facts, emptyList(), fallback)
    }

    // ------------------------------------------------------------------------------------------
    // Dernière séance
    // ------------------------------------------------------------------------------------------

    private fun last(flat: String, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan {
        val sport = sportIn(flat)
        val done = world.activities.filter { it.state in DONE && it.at <= world.now && (sport == null || it.sport in sport) }
        val latest = done.maxByOrNull { it.at }
            ?: return AssistantTurnPlan(AssistantTopic.HISTORY, proposal,
                listOf("Journal — aucune séance réalisée${sport?.let { " de ${ContextLabels.sport(it.first())}" }.orEmpty()} n'est enregistrée.", INSTRUCTION),
                emptyList(), "Je ne trouve aucune séance réalisée${sport?.let { " de ${ContextLabels.sport(it.first())}" }.orEmpty()} dans ton journal.")
        val ago = ago(latest.at, world)
        val line = "${activityLabel(latest)}, ${day(latest.at, world.zone)} ($ago)"
        val note = latest.notes?.takeIf { it.isNotBlank() }?.take(80)
        val facts = listOfNotNull(
            "Dernière séance réalisée — $line" + (latest.rpe?.let { ", effort ressenti ${number(it)}/10" }.orEmpty()) + ".",
            note?.let { "Note de la séance — « $it »." },
            INSTRUCTION,
        )
        val fallback = "Ta dernière séance : $line." + (note?.let { " Note : « $it »." }.orEmpty())
        return AssistantTurnPlan(AssistantTopic.HISTORY, proposal, facts,
            listOf(AssistantAction(AssistantActions.OPEN_ACTIVITY, "Voir la séance", latest.id)), fallback)
    }

    // ------------------------------------------------------------------------------------------
    // Records
    // ------------------------------------------------------------------------------------------

    private fun record(text: String, flat: String, world: AssistantWorld, proposal: AssistantProposal, detail: Boolean): AssistantTurnPlan {
        // A record lookup must not reintroduce personal timings through its dated context.
        val recordWorld = world.copy(tests = world.tests.filterNot { PersonalBenchmarkRecords.excludes(it.protocol) })
        // Les résumés datés du journal, comme pour toute question d'historique : le modèle peut y citer le contexte.
        val facts = JournalLookup.anticipate(text).map { (theme, period) ->
            "Recherche — " + (runCatching { JournalLookup.library(recordWorld)[JournalLookup.key(theme, period)] }.getOrNull().orEmpty())
                .replace("\n- ", " ; ").replace("\n", " ")
        }.toMutableList()
        val lines = mutableListOf<String>()
        // 1. Les tests standardisés : la seule source d'un vrai record chronométré.
        val protocols = world.pack.tests.associateBy { it.id }
        val best = recordWorld.tests.groupBy { it.protocol }.mapValues { (_, results) ->
            if (results.first().lowerIsBetter) results.minBy { it.value } else results.maxBy { it.value }
        }
        val wanted = best.filterKeys { id -> protocolNamed(flat, id, protocols[id]) }
        val distanceAsked = Regex("\\b(\\d+(?:[.,]\\d+)?) ?km\\b|\\bsemi\\b|\\bmarathon\\b").containsMatchIn(flat)
        (wanted.ifEmpty { if (distanceAsked || exerciseNamed(flat, world) != null) emptyMap() else best }).values
            .sortedByDescending { it.at }.forEach { r ->
                val name = protocols[r.protocol]?.name ?: r.protocol
                val unit = protocols[r.protocol]?.unit ?: ""
                lines += "$name : ${ContextLabels.amount(r.value, unit)}, le ${date(r.at, world.zone)}"
            }
        // 2. Une charge au mouvement nommé, dans les séries enregistrées.
        exerciseNamed(flat, world)?.let { exercise ->
            val sets = world.activities.filter { it.state in DONE }.flatMap { it.sets }.filter { it.exercise == exercise.id && it.load.kg != null }
            val top = sets.maxWithOrNull(compareBy({ it.load.kg }, { it.reps ?: 0 }))
            lines += if (top == null) "${exercise.fr} : aucune série chargée dans le journal"
            else "${exercise.fr} : ${number(top.load.kg!!)} kg × ${top.reps ?: "?"}, le ${date(top.at, world.zone)} (meilleure charge enregistrée, pas un maximum testé)"
        }
        // 3. Sans test pour la distance demandée : la plus longue sortie, dite comme telle.
        if (lines.isEmpty() || has(flat, Regex("\\bplus longu?e?\\b"))) {
            val sport = sportIn(flat) ?: setOf("run")
            world.activities.filter { it.state in DONE && it.sport in sport && it.distanceM != null }.maxByOrNull { it.distanceM!! }?.let {
                lines += "Plus longue ${ContextLabels.sport(it.sport)} : ${km(it.distanceM!!)} km, le ${date(it.at, world.zone)} (distance, pas un chrono testé)"
            }
        }
        if (lines.isEmpty()) {
            facts += "Records — aucun test chronométré ni aucune performance correspondante dans le journal."
            facts += INSTRUCTION
            return AssistantTurnPlan(AssistantTopic.HISTORY, proposal, facts, emptyList(),
                "Je ne trouve pas de record correspondant dans ton journal : aucun test chronométré enregistré pour ça.")
        }
        facts += "Records du journal — ${lines.joinToString(" ; ")}."
        if (wanted.isEmpty() && distanceAsked) facts += "Non disponible — aucun test chronométré enregistré pour la distance demandée."
        facts += INSTRUCTION
        val shown = AssistantBrevity.items(lines, detail, "records")
        val fallback = (if (wanted.isEmpty() && distanceAsked) "Aucun test chronométré pour cette distance dans ton journal. " else "") +
            (if (lines.size == 1) "Ton record : ${lines.single()}." else "Tes records : " + listed(shown))
        return AssistantTurnPlan(AssistantTopic.HISTORY, proposal, facts, emptyList(), fallback)
    }

    private fun protocolNamed(flat: String, id: String, protocol: TestProtocol?): Boolean {
        val km = Regex("\\b(\\d+(?:[.,]\\d+)?) ?km\\b").find(flat)?.groupValues?.get(1)?.replace(',', '.')
        if (km != null && Regex("(?:^|_)${km.removeSuffix(".0")}k(?:_|$)").containsMatchIn(id)) return true
        if (Regex("\\bsemi\\b").containsMatchIn(flat) && ("half" in id || "21k" in id)) return true
        if (Regex("\\bmarathon\\b").containsMatchIn(flat) && !Regex("\\bsemi\\b").containsMatchIn(flat) && ("marathon" in id || "42k" in id)) return true
        val name = protocol?.name?.let { AssistantSignals.flatten(it) } ?: return false
        val words = name.split(Regex("[^a-z0-9]+")).filter { it.length >= 5 }
        return words.isNotEmpty() && words.all { flat.contains(it) }
    }

    /**
     * Le mouvement nommé dans la question : nom complet, alias, ou ses deux premiers mots
     * (« développé couché » pour « Développé couché à la barre »). Le nom le plus long gagne.
     */
    private fun exerciseNamed(flat: String, world: AssistantWorld): Exercise? = world.pack.exercises.mapNotNull { ex ->
        val keys = (listOf(ex.fr, ex.en) + ex.aliases).map { AssistantSignals.flatten(it) }.flatMap { name ->
            val words = name.split(' ')
            listOf(name) + if (words.size > 2) listOf(words.take(2).joinToString(" ")) else emptyList()
        }
        keys.filter { it.length >= 5 && Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(flat) }.maxOfOrNull { it.length }?.let { ex to it }
    }.maxByOrNull { it.second }?.first

    // ------------------------------------------------------------------------------------------
    // Santé (sommeil, fréquence cardiaque, VFC, pas, poids)
    // ------------------------------------------------------------------------------------------

    private fun health(flat: String, world: AssistantWorld, proposal: AssistantProposal): AssistantTurnPlan {
        if (!world.settings.assistantHealthAccess) return AssistantTurnPlan(AssistantTopic.ANALYSIS, proposal,
            listOf("Capacité santé — désactivée dans Paramètres : aucune mesure Santé n'est lue ni transmise.", INSTRUCTION), emptyList(),
            "L'accès de l'Assistant à tes données Santé est désactivé dans Paramètres → Assistant / IA : je ne lis ni ton sommeil ni ta fréquence cardiaque.")
        val (label, metrics) = when {
            has(flat, Regex("\\b(?:sommeil|dormi|dors|nuits?)\\b")) -> "sommeil" to setOf("sleep")
            has(flat, Regex("\\b(?:vfc|hrv|variabilite cardiaque)\\b")) -> "variabilité cardiaque" to setOf("hrv")
            has(flat, Regex("\\b(?:pas)\\b")) -> "pas" to setOf("steps")
            has(flat, Regex("\\b(?:poids|pese)\\b")) -> "poids" to setOf("weight")
            else -> "fréquence cardiaque au repos" to setOf("rhr", "resting_heart_rate")
        }
        val days = if (has(flat, Regex("\\bce mois|30 (?:derniers )?jours|dernier mois\\b"))) 30 else 7
        val rows = world.observations.filter { it.metric in metrics && it.at in (world.now - days * DAY)..world.now }.sortedBy { it.at }
        if (rows.isEmpty()) return AssistantTurnPlan(AssistantTopic.ANALYSIS, proposal,
            listOf("Mesures — aucune valeur de $label dans le journal sur les $days derniers jours.", INSTRUCTION), emptyList(),
            "Je n'ai aucune mesure de $label sur les $days derniers jours dans ton journal. Les archives Santé restent consultables dans Santé.")
        val unit = rows.last().unit
        val mean = rows.map { it.value }.average()
        val low = rows.minOf { it.value }
        val high = rows.maxOf { it.value }
        val latest = rows.last()
        fun v(x: Double) = "${number(Math.round(x * 10) / 10.0)} $unit"
        val summary = "${label.replaceFirstChar { it.uppercase() }} sur $days jours : moyenne ${v(mean)} (${rows.size} mesures, de ${v(low)} à ${v(high)})."
        val lastLine = "Dernière mesure : ${v(latest.value)}, le ${date(latest.at, world.zone)}."
        return AssistantTurnPlan(AssistantTopic.ANALYSIS, proposal,
            listOf("Mesures du journal — $summary $lastLine", "Limite — résumé de mesures, sans interprétation médicale.", INSTRUCTION),
            emptyList(), "$summary $lastLine")
    }

    // ------------------------------------------------------------------------------------------
    // Sorties
    // ------------------------------------------------------------------------------------------

    private fun outings(flat: String, world: AssistantWorld, proposal: AssistantProposal, detail: Boolean): AssistantTurnPlan {
        val since = world.now - 30 * DAY
        val sport = sportIn(flat)
        val all = world.activities.filter { it.state in DONE && it.at in since..world.now && (sport == null || it.sport in sport) }
        val gps = all.filter(::recordedOutdoor)
        val rows = gps.ifEmpty { all.filter { it.sport in OUTDOOR_SPORTS } }.sortedByDescending { it.at }
        val facts = mutableListOf<String>()
        if (gps.isEmpty()) facts += "Outdoor — aucune sortie enregistrée avec le GPS de l'application sur 30 jours" +
            (if (rows.isNotEmpty()) " ; séances extérieures du journal affichées à la place." else ".")
        if (gps.isEmpty() && !world.settings.assistantHealthAccess)
            facts += "Limite — les sorties mesurées (GPS, montres) ne sont pas transmises à l'Assistant tant que l'accès Santé est désactivé."
        if (rows.isEmpty()) {
            facts += INSTRUCTION
            val hidden = if (!world.settings.assistantHealthAccess) " Les sorties mesurées ne me sont pas transmises tant que l'accès Santé est désactivé dans Paramètres." else ""
            return AssistantTurnPlan(AssistantTopic.HISTORY, proposal, facts, emptyList(), "Je ne trouve aucune sortie sur les 30 derniers jours.$hidden")
        }
        val total = rows.mapNotNull { it.distanceM }.sum()
        val lines = rows.map { "${day(it.at, world.zone)} ${activityLabel(it)}" }
        facts += "Sorties sur 30 jours — ${rows.size}, ${km(total)} km au total : ${lines.joinToString(" ; ")}."
        facts += INSTRUCTION
        val shown = AssistantBrevity.items(lines, detail, "sorties")
        val fallback = "${rows.size} sortie${if (rows.size > 1) "s" else ""} sur 30 jours (${km(total)} km) : " + listed(shown)
        return AssistantTurnPlan(AssistantTopic.HISTORY, proposal, facts,
            listOf(AssistantAction(AssistantActions.OPEN_ACTIVITY, "Voir la dernière sortie", rows.first().id)), fallback)
    }

    /** Une sortie enregistrée par Outdoor : observation brute `outdoor:` ou source « Outdoor GPS ». */
    fun recordedOutdoor(activity: Activity) = activity.rawObservationIds.any { it.startsWith("outdoor:") } ||
        activity.sources.any { it.name.startsWith(OutdoorJournal.SOURCE) }

    // ------------------------------------------------------------------------------------------
    // Outils
    // ------------------------------------------------------------------------------------------

    /** « a ; b ; c. » puis, si [AssistantBrevity.items] a retiré des lignes, sa phrase « … et N autres ». */
    private fun listed(shown: List<String>): String {
        val more = shown.lastOrNull()?.takeIf { it.startsWith("…") }
        return shown.filterNot { it === more }.joinToString(" ; ") + "." + (more?.let { " $it" }.orEmpty())
    }

    private val DONE = setOf(ActivityState.COMPLETED, ActivityState.PARTIAL)
    private val OUTDOOR_SPORTS = setOf("run", "bike", "walk", "hike", "trail")

    private fun sportIn(flat: String): Set<String>? = when {
        has(flat, Regex("\\b(?:course|courir|couru|footing|running|run|trail)\\b")) -> setOf("run")
        has(flat, Regex("\\b(?:velo|vtt|cyclisme|bike)\\b")) -> setOf("bike")
        has(flat, Regex("\\b(?:natation|nage|nager|piscine)\\b")) -> setOf("swim")
        has(flat, Regex("\\b(?:marche|rando|randonnee|randos|randonnees)\\b")) -> setOf("walk", "hike")
        has(flat, Regex("\\b(?:muscu|musculation|renfo|renforcement|force|salle)\\b")) -> setOf("strength")
        else -> null
    }

    private fun activityLabel(a: Activity): String = buildString {
        append(ContextLabels.sport(a.sport))
        a.distanceM?.takeIf { it > 0 }?.let { append(", ${km(it)} km") }
        a.duration?.takeIf { it > 0 }?.let { append(if (a.distanceM != null) " en " else ", "); append(HumanDuration.seconds(it)) }
        if (a.state == ActivityState.PARTIAL) append(" (partielle)")
        if (a.state in setOf(ActivityState.PLANNED, ActivityState.PROPOSED)) a.notes?.takeIf { it.isNotBlank() }?.let { append(" · ${it.take(60)}") }
    }

    private fun ago(at: Long, world: AssistantWorld): String {
        val zone = world.zone
        val days = java.time.temporal.ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(at).atZone(zone).toLocalDate(), Instant.ofEpochMilli(world.now).atZone(zone).toLocalDate())
        return when (days) { 0L -> "aujourd'hui"; 1L -> "hier"; else -> "il y a $days jours" }
    }

    private fun day(at: Long, zone: ZoneId): String {
        val d = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        // Le jour en entier : « dim. 20/09 » se lirait comme une fin de phrase.
        return d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRANCE) + " " + "%02d/%02d".format(d.dayOfMonth, d.monthValue)
    }

    private fun date(at: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let { "%02d/%02d/%d".format(it.dayOfMonth, it.monthValue, it.year) }

    private fun clock(at: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(at).atZone(zone).toLocalTime().let { "%02d:%02d".format(it.hour, it.minute) }

    private fun km(distanceM: Double) =
        java.math.BigDecimal.valueOf(Math.round(distanceM / 100) / 10.0).stripTrailingZeros().toPlainString().replace('.', ',')
}
