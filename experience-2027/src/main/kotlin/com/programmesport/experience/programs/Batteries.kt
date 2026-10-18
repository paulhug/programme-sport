package com.programmesport.experience.programs

import com.programmesport.BenchmarkMode
import com.programmesport.HumanDuration
import com.programmesport.TestProtocol
import com.programmesport.TestResult
import com.programmesport.experience.training.MarkerVerdicts
import com.programmesport.experience.training.Prescriptions
import com.programmesport.number
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Batteries de tests (Sport 54) : la page d'une batterie, sa carte dans Programmes, la ligne d'Aujourd'hui.
 * Décisions : docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md. Pur : aucune écriture, aucune horloge.
 *
 * Vérité : une épreuve non faite reste « pas faite » (ni échec, ni zéro) ; aucune note globale ; une épreuve se compare
 * à sa cible et à la fois précédente du même test, jamais à un autre test ; « Préparer l'épreuve » ouvre le test guidé
 * existant, qui commence par sa préparation : aucun test maximal ne démarre sans elle.
 */

/** Les gestes. Codex les traduit en écritures du journal ou en navigation (CW-PROGRAMS-003). */
sealed interface BatteryIntent {
    /** « Créer la batterie » : `Repository.saveAssessmentBattery` (statut `PLANNED`). */
    data class Create(val battery: Battery2027) : BatteryIntent
    /**
     * « Préparer l'épreuve » : ouvre Tests physiques sur ce protocole, dans le contexte de la batterie (retour « Retour à
     * la batterie ») ; après « Enregistrer », `Repository.recordBatteryResult(batteryId, itemId, result)`, puis
     * `setAssessmentBatteryStatus(COMPLETED)` si c'était la dernière épreuve à faire.
     */
    data class Prepare(val batteryId: String, val itemId: String, val protocolId: String) : BatteryIntent
    /** `setAssessmentBatteryStatus(PARTIAL)` : réversible, reçu avec « Annuler ». */
    data class Interrupt(val batteryId: String) : BatteryIntent
    /** `setAssessmentBatteryStatus(IN_PROGRESS)` depuis `PARTIAL`. */
    data class Resume(val batteryId: String) : BatteryIntent
    /** `setAssessmentBatteryStatus(ABANDONED)` : sans retour, confirmé avant. */
    data class Stop(val batteryId: String) : BatteryIntent
    /** Progrès, page du test (`ProgressUniverse.testDetail`, ligne `test:<protocolId>`). */
    data class OpenProgress(val protocolId: String) : BatteryIntent
    /** Prise de repères sur place (`FirstPullupAssessment`, CV-TESTS-1), retour à la batterie. */
    data class FirstMarkers(val protocolId: String) : BatteryIntent
    data class Open(val place: BatteryPlace) : BatteryIntent
    /** Une épreuve dont le protocole n'existe plus dans le catalogue, et sans résultat : `saveAssessmentBattery` sans elle. */
    data class RemoveTrial(val batteryId: String, val itemId: String) : BatteryIntent
    /** « Annuler » d'un reçu : l'hôte rétablit l'état d'avant par une écriture (jamais un effacement silencieux). */
    data class Undo(val of: BatteryIntent) : BatteryIntent
}

/** Les lieux existants qu'un blocage propose d'ouvrir. */
enum class BatteryPlace { CURRENT_SESSION, SETTINGS, EASY_PACE, EQUIPMENT, RUN_SESSIONS }

/** Causes de blocage reconnues dans les phrases du moteur, en attendant des causes typées (CW-ENGINES-002). */
enum class BatteryBlock {
    LIVE, SPORT_PAUSED, RUN_REFERENCE, EASY_PACE, EASY_MARKER, PAIN, RESTRICTION, RED_FLAG, EQUIPMENT, SPACING,
    RECOVERY, FATIGUE, DEADLINE, MAX_CHAIN, NOT_GUIDED, CHECK_FAILED, UNKNOWN,
}

data class BatteryBlocker(val kind: BatteryBlock, val textFr: String, val actionFr: String? = null, val action: BatteryIntent? = null)

/**
 * Les phrases de `AssessmentBatteryEngine.Stage.blockers` (elles viennent de `BenchmarkPlanning.errors`,
 * `Engine.stepSafetyErrors` et du contrôle des efforts maximaux) deviennent une cause et des mots courts. Chaque
 * reconnaissance est couverte par un test ; une phrase inconnue garde les mots du moteur, une erreur technique jamais.
 */
object BatteryBlocks {
    fun read(engine: String, protocol: TestProtocol, zone: ZoneId): BatteryBlocker {
        val t = engine.replace('’', '\'').trim()
        fun inParens(prefix: String) = t.substringAfter(prefix, "").substringBefore(')').trim().takeIf { it.isNotEmpty() }
        return when {
            t.startsWith("Terminez la séance ou le test en cours") -> BatteryBlocker(BatteryBlock.LIVE,
                "Une séance ou un test est en cours : terminez-le d'abord.", "Reprendre la séance", BatteryIntent.Open(BatteryPlace.CURRENT_SESSION))
            t.startsWith("La discipline est indisponible dans vos réglages") -> BatteryBlocker(BatteryBlock.SPORT_PAUSED,
                "Cette discipline est en pause dans vos réglages.", "Ouvrir les réglages", BatteryIntent.Open(BatteryPlace.SETTINGS))
            t.startsWith("Une course continue facile de moins de 28 jours") -> {
                val m = Regex("au moins (\\d+) mètres").find(t)?.groupValues?.get(1)?.toDoubleOrNull()
                BatteryBlocker(BatteryBlock.RUN_REFERENCE, "Il faut d'abord une course facile de moins de 4 semaines" +
                    (m?.let { ", d'au moins ${Prescriptions.distanceFr(it)}" } ?: "") + ", avec sa durée, sa distance et votre effort notés.",
                    "Voir les séances de course", BatteryIntent.Open(BatteryPlace.RUN_SESSIONS))
            }
            t.startsWith("Renseignez une allure facile") -> BatteryBlocker(BatteryBlock.EASY_PACE,
                "Indiquez votre allure facile actuelle : l'échauffement couru en dépend.", "Renseigner mon allure", BatteryIntent.Open(BatteryPlace.EASY_PACE))
            t.startsWith("Un repère facile complet de moins de 7 jours") ->
                if (protocol.id in FIRST_MARKERS) BatteryBlocker(BatteryBlock.EASY_MARKER,
                    "Il faut d'abord un repère facile de moins de 7 jours : deux séries faciles, sans aller à l'échec.",
                    "Faire ma première prise de repères", BatteryIntent.FirstMarkers(protocol.id))
                else BatteryBlocker(BatteryBlock.EASY_MARKER, "Il faut d'abord un repère facile de moins de 7 jours sur ce mouvement. " +
                    "Une séance facile qui contient cet exercice, avec deux séries complètes et une technique confirmée, en tient lieu.")
            t.startsWith("Douleur active") -> BatteryBlocker(BatteryBlock.PAIN,
                "Douleur déclarée" + (inParens("(")?.let { " ($it)" } ?: "") + " : cette épreuve attend qu'elle soit levée.")
            t.startsWith("Restriction active") -> BatteryBlocker(BatteryBlock.RESTRICTION,
                "Restriction en cours" + (t.substringAfter(":", "").trim().takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: "") + " : cette épreuve attend.")
            t.startsWith("Effort interrompu : signal d'alerte") -> BatteryBlocker(BatteryBlock.RED_FLAG,
                "Signal d'alerte déclaré : aucune épreuve d'effort n'est proposée. Consultez un professionnel de santé.")
            t.startsWith("Matériel à confirmer") -> BatteryBlocker(BatteryBlock.EQUIPMENT,
                "Le matériel de cette épreuve n'est pas confirmé.", "Voir le matériel", BatteryIntent.Open(BatteryPlace.EQUIPMENT))
            t.startsWith("Le prochain test de cette famille sera réexaminé") -> {
                val day = Regex("(\\d{4}-\\d{2}-\\d{2})").find(t)?.groupValues?.get(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                BatteryBlocker(BatteryBlock.SPACING, "Un test de la même famille a été fait récemment : " +
                    (day?.let { "celui-ci est possible à partir du ${MarkerVerdicts.dayFr(it)}." } ?: "celui-ci attend.") + " Rien à rattraper.")
            }
            t.startsWith("Un test récent sollicite les mêmes qualités") -> BatteryBlocker(BatteryBlock.RECOVERY,
                "Un test récent sollicite les mêmes muscles : laissez-les récupérer.")
            t.startsWith("Espacement ou fatigue") -> BatteryBlocker(BatteryBlock.FATIGUE,
                "Récupération en cours" + (t.substringAfter(":", "").trim().takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: "") + " : cette épreuve attend.")
            t.startsWith("Échéance proche") -> BatteryBlocker(BatteryBlock.DEADLINE, "Échéance proche : gardez de la fraîcheur pour votre objectif.")
            t.startsWith("Effort maximal (") -> {
                val before = t.substringAfter(") après ", "").substringBefore(" : ").trim().takeIf { it.isNotEmpty() }
                BatteryBlocker(BatteryBlock.MAX_CHAIN, "Deux efforts maximaux : prévoyez au moins 4 h de repos" +
                    (before?.let { " après « $it »" } ?: "") + ", ou faites cette épreuve un autre jour.")
            }
            t.startsWith("Ce protocole n'a pas encore de guidage") || t.startsWith("Fiche absente") || t.startsWith("Fiche technique absente") ->
                BatteryBlocker(BatteryBlock.NOT_GUIDED, "Cette épreuve n'a pas encore de déroulé guidé.")
            t.contains("vérification impossible") -> BatteryBlocker(BatteryBlock.CHECK_FAILED, "Cette épreuve n'a pas pu être vérifiée. Réessayez plus tard.")
            else -> BatteryBlocker(BatteryBlock.UNKNOWN, "Le moteur indique : « ${t.trimEnd('.')} »")
        }
    }

    /** Les tests qui ont une première prise de repères guidée (`FirstAssessment`) : tractions seulement. */
    val FIRST_MARKERS = setOf("pullup_max")
}

/** L'état d'une batterie, en mots : six, jamais confondus. */
enum class BatteryState { TO_DO, IN_PROGRESS, RESUMED, INTERRUPTED, DONE, STOPPED }

enum class TrialState { DONE, NEXT, TO_DO, BLOCKED, RESULT_DELETED, NOT_IN_CATALOG, NOT_DONE }

/** Une épreuve dans la liste « Les épreuves » ; [restFr] dit le repos qui la précède. */
data class TrialRow(
    val itemId: String,
    val position: Int,
    val nameFr: String,
    val stateFr: String,
    val state: TrialState,
    val restFr: String?,
    val noteFr: String? = null,
    val action: BatteryAction? = null,
)

/** La prochaine épreuve, en entier : repos, préparation, blocages, puis « Préparer l'épreuve ». */
data class NextTrial(
    val itemId: String,
    val protocolId: String,
    val positionFr: String,
    val nameFr: String,
    val measuresFr: String,
    val restFr: String?,
    /** « Repos jusqu'à 10:45 », « Possible à partir du mer. 21 oct. à 10:30 », « Repos prévu terminé ». */
    val restStatusFr: String?,
    val preparationFr: List<String>,
    val blockers: List<BatteryBlocker>,
    val startFr: String,
    val canStart: Boolean,
    val startNoteFr: String,
)

/** Le bilan d'une épreuve : sa valeur, quand, dans quelles conditions, face à la cible et à la fois précédente. */
data class TrialReview(
    val itemId: String,
    val position: Int,
    val nameFr: String,
    val valueFr: String?,
    val whenFr: String?,
    val conditionsFr: String?,
    val targetFr: String?,
    val targetMet: Boolean?,
    val previousFr: String?,
    val correctedFr: String?,
    val notedFr: String?,
    val missingFr: String?,
    /** « Voir dans Progrès » : seulement pour une épreuve faite d'un test connu. */
    val progressProtocolId: String?,
)

data class BatteryConfirm(val titleFr: String, val bodyFr: String, val confirmFr: String, val cancelFr: String)

/** Une action de page ; [confirm] non nul = sans retour, confirmée avant. */
data class BatteryAction(val labelFr: String, val intent: BatteryIntent, val confirm: BatteryConfirm? = null)

data class BatteryScene(
    val batteryId: String,
    val overlineFr: String,
    val titleFr: String,
    val state: BatteryState,
    val stateFr: String,
    val noticeFr: String?,
    val next: NextTrial?,
    val trials: List<TrialRow>,
    val reviews: List<TrialReview>,
    val noScoreFr: String?,
    val primary: BatteryAction?,
    val secondary: List<BatteryAction>,
)

/** La carte d'une batterie dans Programmes. */
data class BatteryCard(val batteryId: String, val titleFr: String, val stateFr: String, val detailFr: String?, val state: BatteryState)

data class BatteriesSection(val titleFr: String, val introFr: String, val composeFr: String, val cards: List<BatteryCard>)

object Batteries {
    const val OVERLINE_FR = "Batterie de tests"
    const val SECTION_FR = "Batteries de tests"
    const val INTRO_FR = "Plusieurs tests dans un ordre choisi, avec un repos avant chacun. Chaque test garde son propre résultat."
    const val COMPOSE_FR = "Composer une batterie"
    const val START_FR = "Préparer l'épreuve"
    const val START_NOTE_FR = "Le test guidé commence par cette préparation : elle ne se saute pas."
    const val NO_SCORE_FR = "Chaque épreuve a son propre bilan : pas de note globale."
    const val NOT_DONE_FR = "Pas faite : ni échec, ni zéro."
    const val DELETED_FR = "Résultat supprimé : épreuve à refaire."
    const val FIRST_FR = "Premier résultat de ce test."
    private val MAX = setOf(BenchmarkMode.MAX_REPS, BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRANCE)

    fun stopConfirm() = BatteryConfirm("Arrêter cette batterie ?",
        "Elle ne pourra pas être reprise. Les épreuves faites restent dans Progrès ; les autres ne seront pas faites, ni échec, ni zéro.",
        "Arrêter la batterie", "Garder la batterie")

    /** L'état en mots, à partir du statut persisté, des épreuves faites et de la reprise notée au journal. */
    fun state(input: BatteryInput2027): BatteryState = when (input.report.battery.status) {
        Battery2027.Status.PLANNED -> if (done(input).isEmpty()) BatteryState.TO_DO else BatteryState.IN_PROGRESS
        Battery2027.Status.IN_PROGRESS -> if (input.resumedAt != null) BatteryState.RESUMED else BatteryState.IN_PROGRESS
        Battery2027.Status.PARTIAL -> BatteryState.INTERRUPTED
        Battery2027.Status.COMPLETED -> BatteryState.DONE
        Battery2027.Status.ABANDONED -> BatteryState.STOPPED
    }

    fun scene(input: BatteryInput2027): BatteryScene {
        val b = input.report.battery
        val items = b.items.sortedBy { it.order }
        val total = items.size
        val state = state(input)
        val reviews = input.report.reviews.associateBy { it.itemId }
        val stages = input.report.stages.associateBy { it.itemId }
        val protocols = input.protocols.associateBy { it.id }
        val done = done(input)
        val deleted = items.filter { reviews[it.id]?.resultDeleted == true && it.id !in done }
        val nextItem = items.firstOrNull { it.id !in done && protocols[it.protocolId] != null }
            ?.takeIf { state in setOf(BatteryState.TO_DO, BatteryState.IN_PROGRESS, BatteryState.RESUMED) }
        fun position(id: String) = items.indexOfFirst { it.id == id } + 1
        val lastAt = done.values.maxOfOrNull { it }

        val stateFr = when (state) {
            BatteryState.TO_DO -> "À faire · ${count(total, "épreuve")}"
            BatteryState.IN_PROGRESS -> nextItem?.let { "En cours · épreuve ${position(it.id)} sur $total" } ?: "En cours"
            BatteryState.RESUMED -> nextItem?.let { "Reprise · épreuve ${position(it.id)} sur $total" } ?: "Reprise"
            BatteryState.INTERRUPTED -> "Interrompue · ${doneFr(done.size, total)}"
            BatteryState.DONE -> (lastAt?.let { "Faite le ${dayFr(it, input.zone)}" } ?: "Faite") + " · ${count(total, "épreuve")}"
            BatteryState.STOPPED -> "Arrêtée · ${doneFr(done.size, total)}"
        }
        val notice = when {
            deleted.isNotEmpty() -> if (deleted.size == 1) "Un résultat a été supprimé : l'épreuve ${position(deleted.first().id)} est à refaire."
                else "Des résultats ont été supprimés : les épreuves ${deleted.joinToString(", ") { "${position(it.id)}" }} sont à refaire."
            state == BatteryState.INTERRUPTED -> "Les épreuves non faites restent à faire : ni échec, ni zéro."
            state == BatteryState.RESUMED -> input.resumedAt?.let { at ->
                "Reprise le ${dayFr(at, input.zone)} : " + if (done.size > 1) "les épreuves faites avant sont gardées." else "l'épreuve faite avant est gardée."
            }
            state == BatteryState.STOPPED -> "Une batterie arrêtée ne se reprend pas. Ses résultats restent dans Progrès."
            else -> null
        }

        val next = nextItem?.let { item ->
            val p = protocols.getValue(item.protocolId)
            val stage = stages[item.id]
            val blockers = stage?.blockers.orEmpty().map { BatteryBlocks.read(it, p, input.zone) }.distinctBy { it.textFr }
                .let { list -> if (input.live && list.none { it.kind == BatteryBlock.LIVE }) listOf(BatteryBlocks.read("Terminez la séance ou le test en cours.", p, input.zone)) + list else list }
            val previousAt = items.filter { it.order < item.order }.mapNotNull { done[it.id] }.maxOrNull()
            NextTrial(item.id, p.id, "Épreuve ${position(item.id)} sur $total", p.name, ProgramsHub.measures(p),
                restFr(item, items), restStatus(item, previousAt, input), preparation(p, input.easyPaceSecondsPerKm), blockers,
                START_FR, blockers.isEmpty(), START_NOTE_FR)
        }

        val rows = items.map { item ->
            val p = protocols[item.protocolId]
            val pos = position(item.id)
            val r = reviews[item.id]
            val restFr = restFr(item, items)
            when {
                p == null -> TrialRow(item.id, pos, "Épreuve $pos", "N'existe plus dans le catalogue", TrialState.NOT_IN_CATALOG, restFr,
                    action = if (item.id !in done && state !in setOf(BatteryState.DONE, BatteryState.STOPPED))
                        BatteryAction("Retirer de la batterie", BatteryIntent.RemoveTrial(b.id, item.id)) else null)
                item.id in done -> TrialRow(item.id, pos, p.name, "Faite · ${r?.result?.let { ProgramsHub.value(p, it.value) } ?: ""}".trimEnd(' ', '·'),
                    TrialState.DONE, restFr)
                r?.resultDeleted == true -> TrialRow(item.id, pos, p.name, "Résultat supprimé : à refaire", TrialState.RESULT_DELETED, restFr)
                item.id == nextItem?.id -> TrialRow(item.id, pos, p.name, "Prochaine", TrialState.NEXT, restFr)
                state == BatteryState.STOPPED -> TrialRow(item.id, pos, p.name, "Pas faite", TrialState.NOT_DONE, restFr)
                else -> {
                    val blocking = stages[item.id]?.blockers.orEmpty().map { BatteryBlocks.read(it, p, input.zone) }
                    if (blocking.isNotEmpty() && state != BatteryState.INTERRUPTED)
                        TrialRow(item.id, pos, p.name, "Bloquée pour l'instant", TrialState.BLOCKED, restFr, blocking.first().textFr)
                    else TrialRow(item.id, pos, p.name, "À faire", TrialState.TO_DO, restFr)
                }
            }
        }

        val hasBilan = done.isNotEmpty() || deleted.isNotEmpty()
        val reviewRows = if (!hasBilan) emptyList() else items.map { item -> review(item, position(item.id), reviews[item.id], protocols[item.protocolId], b, done, input) }

        val primary = if (state == BatteryState.INTERRUPTED) BatteryAction("Reprendre la batterie", BatteryIntent.Resume(b.id)) else null
        val secondary = buildList {
            if (state in setOf(BatteryState.IN_PROGRESS, BatteryState.RESUMED)) add(BatteryAction("Interrompre la batterie", BatteryIntent.Interrupt(b.id)))
            if (state !in setOf(BatteryState.DONE, BatteryState.STOPPED)) add(BatteryAction("Arrêter cette batterie", BatteryIntent.Stop(b.id), stopConfirm()))
        }
        return BatteryScene(b.id, OVERLINE_FR, b.name, state, stateFr, notice, next, rows, reviewRows,
            if (hasBilan) NO_SCORE_FR else null, primary, secondary)
    }

    /** Programmes : en cours et interrompues d'abord, puis à faire, puis faites et arrêtées ; rien ne disparaît. */
    fun section(inputs: List<BatteryInput2027>): BatteriesSection {
        val rank = mapOf(BatteryState.RESUMED to 0, BatteryState.IN_PROGRESS to 0, BatteryState.INTERRUPTED to 1, BatteryState.TO_DO to 2,
            BatteryState.DONE to 3, BatteryState.STOPPED to 4)
        val cards = inputs.map(::card).zip(inputs).sortedWith(compareBy<Pair<BatteryCard, BatteryInput2027>> { rank.getValue(it.first.state) }
            .thenByDescending { it.second.report.battery.createdAt }).map { it.first }
        return BatteriesSection(SECTION_FR, INTRO_FR, COMPOSE_FR, cards)
    }

    fun card(input: BatteryInput2027): BatteryCard {
        val s = scene(input)
        val protocols = input.protocols.associateBy { it.id }
        val firstToDo = input.report.battery.items.sortedBy { it.order }.firstOrNull { it.id !in done(input) && protocols[it.protocolId] != null }
        val detail = when (s.state) {
            BatteryState.TO_DO -> firstToDo?.let { "Première : ${protocols.getValue(it.protocolId).name}" }
            BatteryState.IN_PROGRESS, BatteryState.RESUMED -> s.next?.let { "Prochaine : ${it.nameFr}" }
            BatteryState.INTERRUPTED -> firstToDo?.let { "Reprendre à l'épreuve ${s.trials.first { r -> r.itemId == it.id }.position} : ${protocols.getValue(it.protocolId).name}" }
            BatteryState.DONE, BatteryState.STOPPED -> null
        }
        return BatteryCard(s.batteryId, s.titleFr, s.stateFr, detail, s.state)
    }

    /** Aujourd'hui : une ligne seulement pour une batterie en cours dont la prochaine épreuve est là ; rien sinon. */
    fun todayLineFr(inputs: List<BatteryInput2027>): String? = inputs.asSequence().map { it to scene(it) }
        .firstOrNull { (_, s) -> s.state in setOf(BatteryState.IN_PROGRESS, BatteryState.RESUMED) && s.next != null }
        ?.let { (_, s) -> "Batterie en cours : ${s.next!!.positionFr.replaceFirstChar { it.lowercase() }}, ${s.next.nameFr}" }

    // — mots —

    /** Les épreuves faites (identifiant → instant de la tentative) : un résultat présent, non supprimé. */
    private fun done(input: BatteryInput2027): Map<String, Long> = input.report.reviews
        .filter { !it.missing && it.result != null }.associate { it.itemId to (it.attemptedAt ?: it.result!!.at) }

    private fun count(n: Int, word: String) = "$n $word${if (n > 1) "s" else ""}"

    /** « aucune épreuve faite », « 1 épreuve sur 3 faite », « 2 épreuves sur 3 faites ». */
    private fun doneFr(n: Int, total: Int) = if (n == 0) "aucune épreuve faite" else "$n épreuve${if (n > 1) "s" else ""} sur $total faite${if (n > 1) "s" else ""}"

    fun restFr(item: BatteryItem2027, items: List<BatteryItem2027>): String? {
        if (item.order == items.minOf { it.order }) return null
        val m = item.restMinutesBefore
        return when {
            m <= 0 -> "Pas de repos prévu avant"
            m % 1440 == 0 -> "Repos avant : ${m / 1440} jour${if (m / 1440 > 1) "s" else ""}"
            else -> "Repos avant : ${HumanDuration.minutes(m.toLong())}"
        }
    }

    /** Le repos réel se compte depuis la tentative précédente : une consigne déclarée ne prouve aucun repos. */
    private fun restStatus(item: BatteryItem2027, previousAt: Long?, input: BatteryInput2027): String? {
        if (previousAt == null || item.restMinutesBefore <= 0) return null
        val ends = previousAt + item.restMinutesBefore * 60_000L
        if (input.now >= ends) return "Repos prévu terminé"
        val endsAt = Instant.ofEpochMilli(ends).atZone(input.zone)
        val today = Instant.ofEpochMilli(input.now).atZone(input.zone).toLocalDate()
        return if (endsAt.toLocalDate() == today) "Repos jusqu'à ${TIME.format(endsAt)}"
        else "Possible à partir du ${SHORT_DAY.format(endsAt)} à ${TIME.format(endsAt)}"
    }

    /** La préparation dite depuis le pack et le mode du test ; les allures exactes sont celles du test guidé. */
    fun preparation(p: TestProtocol, easyPace: Int?): List<String> = buildList {
        add(p.warmup.trim())
        when (p.guided?.mode) {
            BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME -> add(
                if (easyPace != null) "L'échauffement couru suit votre allure facile (${Prescriptions.paceFr(easyPace)}) : le test guidé donne les allures exactes."
                else "Indiquez votre allure facile : l'échauffement couru en dépend.")
            BenchmarkMode.HOLD, BenchmarkMode.MAX_REPS, BenchmarkMode.FIXED_REPS -> add("Au poids du corps, sans charge ajoutée.")
            null -> {}
        }
        if (p.guided?.mode in MAX) add("Effort maximal : ne le commencez qu'après cette préparation.")
    }

    private fun review(item: BatteryItem2027, position: Int, r: BatteryReview2027?, p: TestProtocol?, b: Battery2027,
        done: Map<String, Long>, input: BatteryInput2027): TrialReview {
        val name = p?.name ?: "Épreuve $position"
        val result = r?.result?.takeIf { item.id in done }
        if (r == null || result == null || p == null) return TrialReview(item.id, position, name, null, null, null, null, null, null, null, null,
            if (r?.resultDeleted == true) DELETED_FR else NOT_DONE_FR, null)
        val target = item.target ?: b.personalTargets[item.protocolId]
        val lower = target?.lowerIsBetter ?: (p.guided?.mode == BenchmarkMode.RUN_TIME)
        val delta = r.targetDelta
        val targetFr = target?.let { t ->
            "Cible : ${ProgramsHub.value(p, t.value)}" + when {
                delta == null -> ""
                kotlin.math.abs(delta) < 1e-9 -> " · atteinte"
                delta > 0 -> if (lower) " · atteinte avec ${amount(p, delta)} d'avance" else " · dépassée de ${amount(p, delta)}"
                else -> if (lower) " · ${amount(p, -delta)} de plus" else " · il manque ${amount(p, -delta)}"
            }
        }
        val previousFr = r.previous?.let { prev -> previousFr(p, result, prev, input.zone) } ?: FIRST_FR
        return TrialReview(item.id, position, name, ProgramsHub.value(p, result.value),
            "Faite le ${dayFr(result.at, input.zone)} à ${TIME.format(Instant.ofEpochMilli(result.at).atZone(input.zone))}",
            result.conditions?.description?.trim()?.takeIf { it.isNotEmpty() }?.let { "Conditions notées : « $it »" },
            targetFr, delta?.let { it >= -1e-9 }, previousFr,
            r.corrections.lastOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { "Corrigé après coup : « $it »" },
            result.deviations.takeIf { it.isNotEmpty() }?.joinToString(" ") { it.trim() }?.let { "Noté pendant le test : $it" },
            null, p.id)
    }

    private fun previousFr(p: TestProtocol, now: TestResult, prev: TestResult, zone: ZoneId): String {
        val lower = p.guided?.mode == BenchmarkMode.RUN_TIME
        val diff = now.value - prev.value
        val compare = when {
            kotlin.math.abs(diff) < 1e-9 -> "identique"
            lower -> if (diff < 0) "${amount(p, -diff)} plus rapide" else "${amount(p, diff)} plus lent"
            else -> if (diff > 0) "${amount(p, diff)} de plus" else "${amount(p, -diff)} de moins"
        }
        val prevDay = Instant.ofEpochMilli(prev.at).atZone(zone).toLocalDate()
        val nowDay = Instant.ofEpochMilli(now.at).atZone(zone).toLocalDate()
        val dayFr = MarkerVerdicts.dayFr(prevDay) + if (prevDay.year != nowDay.year) " ${prevDay.year}" else ""
        return "La fois précédente ($dayFr) : ${ProgramsHub.value(p, prev.value)} · $compare" +
            if (prev.version != now.version) " · autre version du test, comparaison indicative" else ""
    }

    /** Un écart dans l'unité du test : durée, mètres, navettes ou répétitions. */
    fun amount(p: TestProtocol, v: Double): String = when (p.guided?.mode) {
        BenchmarkMode.RUN_TIME, BenchmarkMode.HOLD -> HumanDuration.seconds(v, HumanDuration.Precision.SECONDS)
        BenchmarkMode.RUN_DISTANCE -> "${number(v)} m"
        BenchmarkMode.SHUTTLE -> "${number(v)} navette${if (v > 1) "s" else ""}"
        BenchmarkMode.MAX_REPS, BenchmarkMode.FIXED_REPS -> "${number(v)} répétition${if (v > 1) "s" else ""}"
        null -> "${number(v)} ${p.unit}".trim()
    }

    private fun dayFr(at: Long, zone: ZoneId) = MarkerVerdicts.dayFr(Instant.ofEpochMilli(at).atZone(zone).toLocalDate())

    /** Un test maximal (le moteur bloque deux maximaux à moins de 4 h d'écart). */
    fun isMaximal(p: TestProtocol): Boolean = p.guided?.mode in MAX
}
