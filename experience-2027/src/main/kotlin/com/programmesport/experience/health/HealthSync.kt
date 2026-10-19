package com.programmesport.experience.health

import com.programmesport.HealthAutoStatus
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * La synchronisation Santé, lisible (recette Galaxy 0.46, WC-G46-SYNC-01) : où l'on en est dans
 * **lecture → aperçu → votre confirmation → journal**, ce qui se passera ensuite, et trois façons
 * **différentes** d'arrêter — mettre en pause, déconnecter, effacer — chacune avec ce qu'elle change
 * et ce qu'elle garde. Aucune politique nouvelle : le moteur dit ce que la plateforme fait déjà
 * (aperçu chiffré local, confirmation demandée à chaque aperçu, synchronisation à l'ouverture conservée
 * seulement pour une sélection autorisée, absence jamais lue comme zéro ni comme suppression, rien
 * envoyé à un serveur).
 *
 * Réconcilié le 18 octobre 2026 (CONVERGENCE-EXPERIENCE-20261018, CV-SANTE-4, 6 et 7) à partir de la
 * version Work (`15a15423`), sans fusion : de Work, la lecture aboutie distincte d'une confirmation
 * ([SyncFacts.confirmedAt], étape « non indiqué »), les repères de lecture et tout le rattrapage (plan,
 * curseur, confirmation exacte d'une période) ; de Claude, l'état [SyncStage.STALE] (L-CL-15) et l'aperçu
 * lu (L-CL-19) ; nouveaux, la garantie dite vraie, le canal nommé et les mots du rattrapage ([catchUp]).
 */
enum class SyncAvailability { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

/** Une catégorie de Health Connect : voulue pour les lectures automatiques, et autorisée ou non. */
data class SyncCategory(val titleFr: String, val wanted: Boolean, val granted: Boolean)

/** Faits fournis par l'hôte (accès Health Connect, lectures automatiques, aperçu manuel). */
data class SyncFacts(
    val availability: SyncAvailability,
    val categories: List<SyncCategory>,
    val autoEnabled: Boolean,
    val autoStatus: HealthAutoStatus,
    val backgroundWanted: Boolean,
    val backgroundAvailable: Boolean,
    val backgroundGranted: Boolean,
    val lastAttempt: Long?,
    val lastSuccess: Long?,
    /** Éléments lus, en attente de votre confirmation (aperçu automatique). */
    val pending: Int,
    /** Un aperçu de lecture manuelle est prêt dans l'écran Health Connect. */
    val manualReview: Boolean,
    val readingNow: Boolean,
    val nextWindow: Long?,
    val error: String?,
    val now: Long,
    val zone: ZoneId,
    /**
     * Instant d’une confirmation réellement enregistrée par l’hôte. Null : ce fait n’a pas été
     * fourni. Ce n’est ni une confirmation, ni la preuve que le journal est vide.
     */
    val confirmedAt: Long? = null,
    /**
     * Canaux dont la synchronisation à l'ouverture est autorisée : elle conserve sans nouvel aperçu ce que la
     * sélection autorisée couvre (PROJECT-LAWS : le périmètre explicitement autorisé). Adaptateur Work : réglage
     * `auto_choice` présent → [BackfillChannel.SAMSUNG_DIRECT] ; `hc_auto_choice` présent → [BackfillChannel.HEALTH_CONNECT].
     */
    val openingSync: Set<BackfillChannel> = emptySet(),
    /**
     * Samsung Health direct a des données conservées dans le journal (CV-SANTE-6). Adaptateur Work : au moins une
     * observation reçue par ce canal. Avec [openingSync], il retire de l'accueil la carte « Health Connect non connecté ».
     */
    val samsungDirectActive: Boolean = false,
)

/**
 * [STALE] (L-CL-15, `edaed814`, reporté par CV-SANTE-6) : lectures automatiques actives, mais aucune lecture réussie
 * depuis plus de [HealthSync.STALE_AFTER_MS], ou une tentative sans aucune réussite. Bêta 0.46 : « À jour · dernière
 * lecture complète lundi 5 octobre » un 14 octobre — un état vieux de neuf jours ne se dit plus « à jour ».
 */
enum class SyncStage { UNAVAILABLE, NOT_CONNECTED, PERMISSION_LOST, READING, AWAITING_YOU, INTERRUPTED, PAUSED, UP_TO_DATE, STALE }
enum class SyncStepState { DONE, CURRENT, WAITING, BLOCKED, UNSTATED }

/** Mot lu par l’accessibilité. « fait » n’existe que pour [SyncStepState.DONE]. */
fun SyncStepState.wordFr(): String = when (this) {
    SyncStepState.DONE -> "fait"
    SyncStepState.CURRENT -> "à vous"
    SyncStepState.WAITING -> "en attente"
    SyncStepState.BLOCKED -> "bloqué"
    SyncStepState.UNSTATED -> "non indiqué"
}
enum class SyncAction { OPEN_HEALTH_CONNECT, REVIEW, READ_NOW, GRANT, SET_UP, RESUME }
enum class StopKind { PAUSE, DISCONNECT, ERASE }

data class SyncStep(val key: String, val titleFr: String, val factFr: String, val state: SyncStepState)

/** Ce qu'un arrêt change ou garde, ligne par ligne (« Lectures à venir » → « arrêtées »). */
data class Consequence(val whatFr: String, val effectFr: String, val kept: Boolean)

data class StopChoice(
    val kind: StopKind,
    val titleFr: String,
    /** Libellé court du sélecteur (« Pause », « Déconnecter », « Effacer »). */
    val shortFr: String,
    val summaryFr: String,
    val consequences: List<Consequence>,
    /** Texte du bouton ; `null` : l'action se fait ailleurs (dit dans [whereFr]). */
    val actionFr: String?,
    val whereFr: String?,
    val available: Boolean,
)

/** Teinte de l'état d'un coup d'œil ; toujours accompagnée de mots. */
enum class SyncTone { OK, BUSY, ACTION, PROBLEM, OFF }

data class GlanceFact(val key: String, val labelFr: String, val valueFr: String, val alert: Boolean = false)

/**
 * L'état de la synchronisation d'un coup d'œil : un titre court et toujours les mêmes faits, dans le même ordre —
 * dernière lecture réussie, dernière tentative, ce qui vous attend, lectures automatiques (puis l'autorisation retirée,
 * la dernière confirmation et l'erreur, s'il y en a). Les dates viennent des faits fournis : une absence reste
 * « aucune », et une lecture n'est jamais présentée comme une confirmation. Il ne parle pas du rattrapage (CV-SANTE-7).
 */
data class SyncGlance(
    val tone: SyncTone,
    val titleFr: String,
    val facts: List<GlanceFact>,
    /** Faux : la carte ne s'affiche pas sur l'accueil (Health Connect non connecté, Samsung Health direct actif). */
    val onHome: Boolean = true,
    /** L'action que la carte propose elle-même (« Relire maintenant » quand rien n'aboutit) ; null : un toucher ouvre la page. */
    val primary: SyncAction? = null,
    val primaryFr: String? = null,
)

data class SyncScene(
    val stage: SyncStage,
    val headlineFr: String,
    val detailFr: String?,
    val steps: List<SyncStep>,
    val facts: List<Pair<String, String>>,
    val primary: SyncAction?,
    val primaryFr: String?,
    val neverFr: List<String>,
    val stops: List<StopChoice>,
    val glance: SyncGlance,
)

object HealthSync {
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)

    /**
     * La garantie, dite vraie (CV-SANTE-4) : deux canaux conservent seuls à l'ouverture ce que vous avez autorisé
     * (PROJECT-LAWS). Avant : « Aucun import n’est confirmé à votre place : chaque lecture passe par un aperçu. »
     */
    const val GUARANTEE_FR = "Rien n’entre dans votre journal sans votre accord : un aperçu à confirmer, ou la synchronisation à l’ouverture " +
        "autorisée pour une sélection précise. Une lecture incomplète attend toujours votre vérification."
    const val CONFIRM_FR = "demandée à chaque aperçu"
    const val CONFIRM_OPENING_FR = "demandée à chaque aperçu, sauf pour la synchronisation à l’ouverture que vous avez autorisée"

    /** Sous-texte d'un bouton de rattrapage (CV-SANTE-4) : sa lecture est conservée comme celle de l'ouverture. */
    const val CATCH_UP_NOTE_FR = "Entre dans votre journal sans nouvel aperçu, comme la synchronisation que vous avez autorisée."

    /**
     * Un nom de catégorie dans une phrase : « Pas quotidiens » → « pas quotidiens », mais « VFC / HRV RMSSD » reste tel
     * quel (bêta 0.46 : « Vfc / hrv rmssd »). Seule une majuscule d'attaque suivie d'une minuscule est abaissée.
     */
    fun inSentence(title: String): String =
        if (title.length > 1 && title[0].isUpperCase() && title[1].isLowerCase()) title.replaceFirstChar { it.lowercase(Locale.FRANCE) } else title

    /** Au-delà, une lecture automatique réussie est trop ancienne pour dire « à jour » (une fenêtre par jour + marge). */
    const val STALE_AFTER_MS = 36L * 3_600_000

    private fun daysBetween(at: Long, now: Long, zone: ZoneId) =
        ChronoUnit.DAYS.between(Instant.ofEpochMilli(at).atZone(zone).toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate())

    /** « il y a 12 min », « aujourd’hui à 08:12 », « hier à 23:04 », « il y a 9 jours (lundi 5 octobre) ». */
    fun agoFr(at: Long, now: Long, zone: ZoneId): String {
        val days = daysBetween(at, now, zone)
        val minutes = (now - at) / 60_000
        return when {
            days == 0L && minutes in 0..0 -> "à l’instant"
            days == 0L && minutes in 1..59 -> "il y a $minutes min"
            days == 0L || days == 1L || days < 0L -> whenFr(at, now, zone)
            else -> "il y a $days jours (${DAY.format(Instant.ofEpochMilli(at).atZone(zone))})"
        }
    }

    /** « 9 jours », « hier à 00:30 » : depuis quand rien n'a abouti. */
    private fun sinceFr(at: Long, now: Long, zone: ZoneId): String {
        val days = daysBetween(at, now, zone)
        return if (days >= 2) "$days jours" else whenFr(at, now, zone)
    }

    /** « aujourd'hui à 15:02 », « hier à 23:04 », « lundi 5 octobre à 09:12 ». */
    fun whenFr(at: Long, now: Long, zone: ZoneId): String {
        val t = Instant.ofEpochMilli(at).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val d = t.toLocalDate()
        val day = when (d) {
            today -> "aujourd’hui"
            today.minusDays(1) -> "hier"
            today.plusDays(1) -> "demain"
            else -> DAY.format(t)
        }
        return "$day à ${TIME.format(t)}"
    }

    fun scene(f: SyncFacts): SyncScene {
        val granted = f.categories.filter { it.granted }
        val lost = f.categories.filter { it.wanted && !it.granted }
        val waiting = f.pending > 0 || f.manualReview
        val lastOk = f.lastSuccess?.let { whenFr(it, f.now, f.zone) }
        // Rien n'aboutit : plus de 36 h depuis la dernière réussite, ou des tentatives sans aucune réussite. Des réglages
        // tout juste enregistrés, sans tentative ni réussite, ne sont pas encore un problème (Work : « Réglages enregistrés »).
        val stale = f.autoEnabled && f.autoStatus != HealthAutoStatus.PERMISSION_REQUIRED &&
            (if (f.lastSuccess == null) f.lastAttempt != null else f.now - f.lastSuccess > STALE_AFTER_MS)
        val stage = when {
            f.availability == SyncAvailability.UNAVAILABLE -> SyncStage.UNAVAILABLE
            f.availability == SyncAvailability.UPDATE_REQUIRED -> SyncStage.UNAVAILABLE
            granted.isEmpty() && f.lastSuccess == null && !waiting -> SyncStage.NOT_CONNECTED
            f.readingNow || f.autoStatus == HealthAutoStatus.READING -> SyncStage.READING
            waiting || f.autoStatus == HealthAutoStatus.NEEDS_REVIEW || f.autoStatus == HealthAutoStatus.PREVIEW_READY -> SyncStage.AWAITING_YOU
            // Bêta 0.46 : une seule catégorie retirée (VFC) masquait 9 jours sans lecture réussie. Tant que des données restent
            // autorisées, l'ancienneté de la lecture est le vrai problème, avec ou sans catégorie retirée, avant une
            // interruption : la catégorie retirée et l'échec restent dits (faits, coup d'œil).
            granted.isNotEmpty() && stale -> SyncStage.STALE
            granted.isEmpty() || (f.autoEnabled && (f.autoStatus == HealthAutoStatus.PERMISSION_REQUIRED || lost.isNotEmpty())) -> SyncStage.PERMISSION_LOST
            f.autoEnabled && f.autoStatus in setOf(HealthAutoStatus.RETRY, HealthAutoStatus.INTERRUPTED, HealthAutoStatus.UNAVAILABLE) -> SyncStage.INTERRUPTED
            !f.autoEnabled -> SyncStage.PAUSED
            else -> SyncStage.UP_TO_DATE
        }
        // Une tentative plus récente que la dernière réussite (à la minute près) : elle n'a pas abouti.
        val attemptFailed = f.lastAttempt != null && (f.lastSuccess == null || f.lastAttempt - f.lastSuccess > 60_000)
        val count = if (f.pending > 0) f.pending else 0
        fun items(n: Int) = if (n > 1) "$n éléments" else "$n élément"
        val staleFr = f.lastSuccess?.let { "Aucune lecture réussie depuis ${sinceFr(it, f.now, f.zone)}" }
        val headline = when (stage) {
            SyncStage.UNAVAILABLE -> if (f.availability == SyncAvailability.UPDATE_REQUIRED) "Health Connect demande une mise à jour avant toute lecture."
                else "Health Connect n’est pas disponible sur ce téléphone."
            // CV-SANTE-6 : ces faits ne portent que sur Health Connect ; Samsung Health direct peut lire, lui.
            SyncStage.NOT_CONNECTED -> "Rien n’est lu depuis Health Connect : aucune donnée n’y est autorisée."
            SyncStage.PERMISSION_LOST -> if (granted.isEmpty()) "Autorisations Health Connect retirées : plus rien n’en est lu."
                else "${lost.joinToString(", ") { inSentence(it.titleFr) }.replaceFirstChar { it.uppercase() }} : autorisation retirée, plus lu."
            SyncStage.STALE -> staleFr?.let { "$it." } ?: "Aucune lecture n’a encore abouti."
            SyncStage.READING -> "Lecture en cours…"
            SyncStage.AWAITING_YOU -> if (count > 0) "${items(count)} attendent votre confirmation." else "Un aperçu attend votre confirmation."
            SyncStage.INTERRUPTED -> "Dernière lecture interrompue" + (f.nextWindow?.let { " ; nouvel essai prévu ${whenFr(it, f.now, f.zone)}" } ?: "") + "."
            SyncStage.PAUSED -> "Lectures automatiques en pause : rien n’est relu sans vous."
            SyncStage.UP_TO_DATE -> when {
                f.lastAttempt == null ->
                    "Réglages enregistrés. Aucune lecture n’a abouti depuis." +
                        (lastOk?.let { " Dernière lecture aboutie antérieure : $it. Ce n’est pas une confirmation." } ?: "")
                else ->
                    "Lecture aboutie" + (lastOk?.let { " · $it" } ?: "") +
                        ". Aucun nouvel élément n’a été confirmé dans le journal par cette lecture."
            }
        }
        val detail = when (stage) {
            // Le lecteur automatique ne relit rien tant qu'un aperçu attend (connectors/HealthAutoReader : NEEDS_REVIEW) :
            // bêta 0.46, 49 éléments en attente depuis des jours, et Progrès « aucun repère cardio récent ».
            SyncStage.AWAITING_YOU -> if (f.autoEnabled) "Rien n’entre dans votre journal avant votre vérification, et les lectures automatiques attendent aussi : rien de nouveau n’est lu d’ici là."
                else "Rien n’entre dans votre journal avant que vous ayez vérifié l’aperçu."
            SyncStage.PAUSED -> if (granted.isNotEmpty()) "Les autorisations restent accordées ; vous pouvez lire à la main quand vous voulez." else null
            SyncStage.UP_TO_DATE -> buildString {
                f.nextWindow?.let {
                    append("Prochaine lecture souhaitée ${whenFr(it, f.now, f.zone)} ; Android peut la retarder pour la batterie. ")
                }
                append("Cette date est celle de la lecture automatique Health Connect. Elle ne date ni Samsung Health direct, ni une confirmation d’archive.")
            }
            SyncStage.INTERRUPTED -> f.error ?: "Le journal reste cohérent ; rien n’a été perdu."
            SyncStage.PERMISSION_LOST -> "Les données déjà importées restent dans votre journal."
            // Les dates sont dans les faits (`glance`), juste dessous : la phrase dit seulement ce qui se passe.
            SyncStage.STALE -> listOfNotNull(
                if (attemptFailed) "Les lectures automatiques sont activées, mais n’aboutissent pas."
                else "Les lectures automatiques sont activées, mais aucune n’a été tentée depuis : Android peut les retarder en arrière-plan.",
                f.error,
            ).joinToString(" ")
            else -> f.error
        }
        val readFact = when {
            stage == SyncStage.READING -> "en cours"
            // Une lecture a produit l'aperçu : elle a abouti ; ce qui manque, c'est votre confirmation (L-CL-19).
            waiting -> (f.lastSuccess ?: f.lastAttempt)?.let { "aperçu lu ${whenFr(it, f.now, f.zone)}" } ?: "aperçu lu"
            lastOk != null -> "aboutie $lastOk, sans confirmer l’import"
            f.lastAttempt != null -> "tentée ${whenFr(f.lastAttempt, f.now, f.zone)}, pas encore aboutie"
            else -> "jamais"
        }
        val readState = when (stage) {
            SyncStage.READING -> SyncStepState.CURRENT
            SyncStage.UNAVAILABLE, SyncStage.NOT_CONNECTED, SyncStage.PERMISSION_LOST, SyncStage.STALE -> SyncStepState.BLOCKED
            else -> if (f.lastSuccess != null || waiting) SyncStepState.DONE else SyncStepState.WAITING
        }
        val steps = listOf(
            SyncStep("read", "Lecture", readFact, readState),
            SyncStep("preview", "Aperçu", when {
                count > 0 -> "${items(count)} prêts, chiffrés sur ce téléphone"
                f.manualReview -> "prêt, chiffré sur ce téléphone"
                stage == SyncStage.READING -> "en préparation"
                else -> "rien en attente"
            }, if (waiting) SyncStepState.DONE else SyncStepState.WAITING),
            // CV-SANTE-4 : « toujours demandée, jamais automatique » était faux dès qu'une synchronisation à l'ouverture
            // est autorisée ; l'exception n'est dite que si elle existe.
            SyncStep("confirm", "Votre confirmation", if (f.openingSync.isEmpty()) CONFIRM_FR else CONFIRM_OPENING_FR,
                if (waiting) SyncStepState.CURRENT else SyncStepState.WAITING),
            SyncStep("journal", "Journal", journalFact(f, waiting, lastOk), journalState(f, waiting)),
        )
        val facts = buildList {
            add("Données autorisées" to if (granted.isEmpty()) "aucune" else granted.joinToString(", ") { inSentence(it.titleFr) })
            if (lost.isNotEmpty()) add("Voulues mais non autorisées" to lost.joinToString(", ") { inSentence(it.titleFr) })
            if (f.autoEnabled) add("En arrière-plan" to when {
                !f.backgroundWanted -> "non demandé (seulement application ouverte)"
                !f.backgroundAvailable -> "indisponible sur ce téléphone"
                !f.backgroundGranted -> "autorisation Android manquante"
                else -> "autorisé"
            })
        }
        val (primary, primaryFr) = when (stage) {
            SyncStage.UNAVAILABLE -> SyncAction.OPEN_HEALTH_CONNECT to if (f.availability == SyncAvailability.UPDATE_REQUIRED) "Mettre à jour Health Connect" else null
            SyncStage.NOT_CONNECTED -> SyncAction.SET_UP to "Choisir les données à lire"
            SyncStage.PERMISSION_LOST -> SyncAction.GRANT to "Revoir les autorisations"
            SyncStage.READING -> null to null
            SyncStage.AWAITING_YOU -> SyncAction.REVIEW to "Vérifier l’aperçu"
            SyncStage.INTERRUPTED -> SyncAction.READ_NOW to "Relire maintenant"
            SyncStage.PAUSED -> SyncAction.RESUME to "Reprendre les lectures automatiques"
            SyncStage.UP_TO_DATE -> SyncAction.READ_NOW to "Lire maintenant"
            SyncStage.STALE -> SyncAction.READ_NOW to "Relire maintenant"
        }
        val never = listOf(
            GUARANTEE_FR,
            "Une mesure absente n’est jamais un zéro, et une absence ne vaut pas suppression.",
            "Une correction faite à la source arrive comme une révision datée ; vos propres choix (exclure une mesure, préférer une source) la suivent.",
            "Rien n’est envoyé à un serveur, à une IA ni à un annonceur.",
        )
        val connected = granted.isNotEmpty()
        val stops = listOf(
            StopChoice(StopKind.PAUSE, "Mettre en pause", "Pause", "Arrête les lectures automatiques ; tout le reste est gardé.", listOf(
                Consequence("Lectures automatiques", "arrêtées, reprise quand vous voulez", false),
                Consequence("Autorisations Health Connect", "inchangées", true),
                Consequence("Aperçu en attente", "gardé", true),
                Consequence("Journal déjà confirmé", "gardé", true),
                Consequence("Health Connect et l’application source", "inchangés", true),
            ), "Mettre en pause", null, f.autoEnabled),
            StopChoice(StopKind.DISCONNECT, "Déconnecter Health Connect", "Déconnecter", "Retire l’accès de Programme Sport ; votre journal reste.", listOf(
                Consequence("Lectures", "impossibles jusqu’à une nouvelle autorisation", false),
                Consequence("Autorisations Health Connect", "retirées pour Programme Sport", false),
                Consequence("Lectures automatiques", "désactivées", false),
                Consequence("Aperçu en attente", "abandonné : il n’était pas encore dans votre journal", false),
                Consequence("Journal déjà confirmé", "gardé, consultable et effaçable", true),
                Consequence("Health Connect et l’application source", "inchangés", true),
            ), "Déconnecter", null, connected),
            StopChoice(StopKind.ERASE, "Effacer", "Effacer", "Efface le journal local entier — pas seulement la santé.", listOf(
                Consequence("Journal local (séances, objectifs, santé importée) et ses révisions", "effacé", false),
                Consequence("Autorisations Health Connect", "inchangées", true),
                Consequence("Health Connect et l’application source", "inchangés : leurs données restent chez elles", true),
            ), null, "Réglages → « Effacer toutes les données locales », avec confirmation. Pour retirer une seule copie importée : depuis l’aperçu, ligne par ligne.", true),
        )
        val glance = SyncGlance(
            tone = when (stage) {
                SyncStage.UP_TO_DATE -> SyncTone.OK
                SyncStage.READING -> SyncTone.BUSY
                SyncStage.AWAITING_YOU -> SyncTone.ACTION
                SyncStage.STALE, SyncStage.INTERRUPTED, SyncStage.PERMISSION_LOST -> SyncTone.PROBLEM
                SyncStage.PAUSED, SyncStage.NOT_CONNECTED, SyncStage.UNAVAILABLE -> SyncTone.OFF
            },
            titleFr = when (stage) {
                SyncStage.UP_TO_DATE -> if (f.lastAttempt == null) "Réglages enregistrés" else "Lecture aboutie"
                SyncStage.READING -> "Lecture en cours"
                SyncStage.AWAITING_YOU -> if (count > 0) "${items(count)} à vérifier" else "Un aperçu à vérifier"
                SyncStage.STALE -> staleFr ?: "Aucune lecture réussie"
                SyncStage.INTERRUPTED -> "Dernière lecture interrompue"
                SyncStage.PERMISSION_LOST -> "Autorisation retirée"
                SyncStage.PAUSED -> "Lectures automatiques en pause"
                SyncStage.NOT_CONNECTED -> "Health Connect non connecté"
                SyncStage.UNAVAILABLE -> "Health Connect indisponible"
            },
            facts = buildList {
                add(GlanceFact("success", "Dernière lecture réussie", f.lastSuccess?.let { agoFr(it, f.now, f.zone) } ?: "aucune",
                    alert = stage == SyncStage.STALE || (f.autoEnabled && f.lastSuccess != null && f.now - f.lastSuccess > STALE_AFTER_MS)))
                add(GlanceFact("attempt", "Dernière tentative", when {
                    stage == SyncStage.READING -> "en cours"
                    waiting && f.lastAttempt != null -> "${agoFr(f.lastAttempt, f.now, f.zone)} · attend votre vérification"
                    f.lastAttempt == null -> "aucune"
                    !attemptFailed -> "${agoFr(f.lastAttempt, f.now, f.zone)} · réussie"
                    f.error != null -> "${agoFr(f.lastAttempt, f.now, f.zone)} · échouée"
                    stage == SyncStage.INTERRUPTED -> "${agoFr(f.lastAttempt, f.now, f.zone)} · interrompue"
                    else -> "${agoFr(f.lastAttempt, f.now, f.zone)} · non aboutie"
                }, alert = attemptFailed && stage != SyncStage.READING && !waiting))
                add(GlanceFact("pending", "En attente de vous", when {
                    count > 0 -> "${items(count)} à vérifier"
                    f.manualReview -> "un aperçu à vérifier"
                    else -> "rien"
                }))
                add(GlanceFact("auto", "Lectures automatiques", when {
                    !f.autoEnabled -> "en pause"
                    waiting -> "suspendues jusqu’à votre vérification"
                    f.nextWindow != null -> "activées · prochaine ${whenFr(f.nextWindow, f.now, f.zone)}"
                    else -> "activées"
                }))
                if (lost.isNotEmpty() && granted.isNotEmpty()) add(GlanceFact("lost", "Autorisation retirée",
                    lost.joinToString(", ") { inSentence(it.titleFr) } + " : plus lu", alert = true))
                f.confirmedAt?.let { add(GlanceFact("confirmed", "Dernière confirmation", whenFr(it, f.now, f.zone))) }
                f.error?.let { add(GlanceFact("error", "Erreur", it, alert = true)) }
            },
            // CV-SANTE-6 : « Health Connect non connecté » ne coiffe pas l'accueil quand Samsung Health direct est actif.
            onHome = !(stage == SyncStage.NOT_CONNECTED && (f.samsungDirectActive || BackfillChannel.SAMSUNG_DIRECT in f.openingSync)),
            primary = SyncAction.READ_NOW.takeIf { stage == SyncStage.STALE },
            primaryFr = "Relire maintenant".takeIf { stage == SyncStage.STALE },
        )
        return SyncScene(stage, headline, detail, steps, facts, primary.takeIf { primaryFr != null }, primaryFr, never, stops, glance)
    }

    // ---------------------------------------------------------------- Synchronisation à l'ouverture (CV-SANTE-4)

    /** Nom d'un canal à l'écran. */
    fun channelFr(channel: BackfillChannel): String = when (channel) {
        BackfillChannel.SAMSUNG_DIRECT -> "Samsung Health direct"
        BackfillChannel.HEALTH_CONNECT -> "Health Connect"
    }

    /** L'application qui renvoie (ou non) une période, dans une phrase (« Samsung Health n’a pas renvoyé… »). */
    private fun sourceFr(channel: BackfillChannel): String = when (channel) {
        BackfillChannel.SAMSUNG_DIRECT -> "Samsung Health"
        BackfillChannel.HEALTH_CONNECT -> "Health Connect"
    }

    /**
     * La case de la synchronisation à l'ouverture, sous le choix des familles d'un écran d'import : jusqu'où, à quel
     * rythme, sans aperçu. [from] : date de départ choisie.
     */
    fun openingSyncConsentFr(from: LocalDate): String =
        "Après cette confirmation, lire à chaque ouverture de cet écran (au plus toutes les 15 min) ces familles, du ${backfillDay(from)} " +
            "jusqu’à aujourd’hui, et les conserver sans nouvel aperçu. Une lecture incomplète attendra votre vérification."

    /** Le bouton d'un canal dans « Données et sources » : il dit quand ce canal lit seul à l'ouverture. */
    fun channelEntryFr(channel: BackfillChannel, openingSync: Boolean): String = when (channel) {
        BackfillChannel.SAMSUNG_DIRECT -> if (openingSync) "Samsung Health direct · synchronisation à l’ouverture activée" else "Samsung Health direct"
        BackfillChannel.HEALTH_CONNECT -> if (openingSync) "Health Connect · imports et synchronisation à l’ouverture" else "Health Connect · archive multi-sources"
    }

    /**
     * L'onglet « Mes données » d'un canal. Avec la synchronisation à l'ouverture, l'écran lit pendant que l'onglet est
     * ouvert : « Cette vue ne relance aucun import » serait faux. [lastRead] : fin de la dernière lecture ; null si inconnue.
     */
    fun myDataFr(openingSync: Boolean, lastRead: Long?, now: Long, zone: ZoneId): String =
        if (!openingSync) "Lecture locale de vos données conservées. Cette vue ne relance aucun import."
        else "Vos données conservées. À l’ouverture, la synchronisation que vous avez autorisée lit les derniers jours" +
            (lastRead?.let { " (dernière lecture : ${whenFr(it, now, zone)})" } ?: "") + "."

    // ---------------------------------------------------------------- Rattrapage, les mots (CV-SANTE-1, CV-SANTE-7)

    /**
     * Le bloc du rattrapage d'un canal, sous l'état de lecture : un titre, trois faits (« Lu et conservé », « Reste à
     * relire », « Non lisible » s'il y a lieu), une action selon le plan, au plus une note. Jamais « curseur » ni
     * « tranche » : on dit « période ». Aujourd'hui n'est jamais dit lu au-delà de l'heure de lecture. L'ordre des
     * lectures, le compteur d'échecs et l'arrêt du rattrapage sont des règles de Work (CV-SANTE-1) : ce bloc les dit.
     */
    fun catchUp(f: CatchUpFacts): CatchUpScene {
        val plan = f.plan
        val readUntil = f.readAt?.atZone(f.zone)?.takeIf { it.toLocalDate() == f.today }?.let { TIME.format(it) }
        val read = readSpanFr(plan.treatedFrom, plan.treatedUntilInclusive, f.today, readUntil)
        val remaining = if (plan.remainingFrom != null && plan.remainingUntilInclusive != null) spanFr(plan.remainingFrom, plan.remainingUntilInclusive) else null
        val facts = listOfNotNull(
            GlanceFact("read", "Lu et conservé", read ?: "aucune période pour l’instant"),
            GlanceFact("remaining", "Reste à relire", remaining ?: "rien"),
            unreadableFr(plan, sourceFr(f.channel))?.let { GlanceFact("unreadable", "Non lisible", it) },
        )
        val request = plan.request
        val edge = plan.cursor.confirmedFrom
        // Deux échecs de suite sur la période qui touche le déjà-lu : le rattrapage s'arrête là ; la lecture récente continue.
        val stopped = f.failures >= 2 && plan.kind == BackfillKind.RETRY && request != null && edge != null && request.untilExclusive == edge
        val (primary, primaryFr) = when {
            stopped -> CatchUpAction.RETRY_PERIOD to "Réessayer cette période"
            request == null -> null to null
            plan.kind == BackfillKind.FRESHNESS -> CatchUpAction.READ_RECENT to "Lire les derniers jours"
            plan.kind == BackfillKind.OLDER -> CatchUpAction.READ_OLDER to "Rattraper ${spanFr(request)}"
            plan.kind == BackfillKind.RETRY -> CatchUpAction.RESUME to "Reprendre ${spanFr(request)}"
            else -> null to null
        }
        val pending = request?.takeIf { f.pendingPartial }?.let {
            "${spanFr(it).replaceFirstChar { c -> c.uppercase() }} : lu en partie, en attente de votre vérification ci-dessus. " +
                "Confirmer conserve ce qui a été lu ; la période sera relue en entier ensuite. Annuler la relit à la prochaine ouverture."
        }
        val note = when {
            pending != null -> pending
            stopped -> "Le rattrapage s’est arrêté au ${backfillDay(edge!!)} : ${sourceFr(f.channel)} n’a pas renvoyé la période " +
                "${spanFr(request!!, knownYear = edge.year)} (${if (f.failures == 2) "deux" else f.failures} essais). Vos données récentes continuent d’être lues."
            f.newSelectionFr != null -> "Nouvelle sélection (${f.newSelectionFr}) : rien n’est encore relu pour elle."
            f.lastResult != null -> resultFr(f.lastResult, sourceFr(f.channel), plan)
            else -> null
        }
        val done = "Historique choisi rattrapé. Les derniers jours sont relus à chaque ouverture.".takeIf { plan.kind == BackfillKind.DONE }
        return CatchUpScene(
            titleFr = "Rattrapage de l’historique · ${channelFr(f.channel)}",
            facts = facts,
            primary = primary, primaryFr = primaryFr,
            secondary = CatchUpAction.STOP_HERE.takeIf { stopped },
            secondaryFr = edge?.takeIf { stopped }?.let { "Arrêter le rattrapage au ${if (it.year == f.today.year) it.format(DAY_MONTH) else backfillDay(it)}" },
            primaryNoteFr = CATCH_UP_NOTE_FR.takeIf { primary != null },
            noteFr = listOfNotNull(note, done).joinToString(" ").ifEmpty { null },
            readAllFr = readAllFr(plan, stopped || f.pendingPartial),
            historyFr = historyFr(plan, f.historyPermission),
            historyActionFr = HISTORY_ACTION_FR.takeIf { plan.unreadableBefore != null && f.historyPermission == HistoryPermission2027.AVAILABLE },
        )
    }

    const val HISTORY_ACTION_FR = "Autoriser l’historique ancien"

    /** Les périodes de [BACKFILL_WINDOW_DAYS] jours qui restent ; au-delà de trois, la lecture d'un coup est proposée. */
    fun remainingPeriods(plan: BackfillPlan): Int {
        val from = plan.remainingFrom ?: return 0
        val through = plan.remainingUntilInclusive ?: return 0
        if (from.isAfter(through)) return 0
        val days = java.time.temporal.ChronoUnit.DAYS.between(from, through) + 1
        return ((days + BACKFILL_WINDOW_DAYS - 1) / BACKFILL_WINDOW_DAYS).toInt()
    }

    private fun readAllFr(plan: BackfillPlan, blocked: Boolean): String? {
        if (blocked || remainingPeriods(plan) <= 3) return null
        return "Lire toute la période restante (${spanFr(plan.remainingFrom!!, plan.remainingUntilInclusive!!)})"
    }

    /** CV-SANTE-9 : la limite de Health Connect, et le moyen de la lever quand il existe. */
    private fun historyFr(plan: BackfillPlan, permission: HistoryPermission2027?): String? {
        val floor = plan.unreadableBefore ?: return null
        return when (permission) {
            HistoryPermission2027.AVAILABLE -> "Non lisible : avant le ${backfillDay(floor)}. Health Connect ne donne l’historique ancien qu’avec une autorisation distincte."
            HistoryPermission2027.UNSUPPORTED -> "Cette version de Health Connect ne permet pas de lire avant le ${backfillDay(floor)}."
            null -> null
        }
    }

    /** Une ligne d'un fait du bloc, telle qu'elle se lit : « Lu et conservé : du 21 août au 17 octobre 2026, et aujourd’hui jusqu’à 09:12. » */
    fun lineFr(fact: GlanceFact): String = "${fact.labelFr} : ${fact.valueFr}."

    /**
     * La ligne de « Mes données » quand une période reste à relire ; null sinon. Le détail est dans « Sources et imports ».
     */
    fun myDataCatchUpFr(plan: BackfillPlan): String? {
        val from = plan.remainingFrom ?: return null
        val through = plan.remainingUntilInclusive ?: return null
        return "Rattrapage en cours : ${spanFr(from, through)} reste à relire › Sources et imports"
    }

    /**
     * Les périodes qu'un canal n'a pas encore relues, pour l'historique (CV-SANTE-5) : ce qui reste à relire, et ce qui
     * précède l'autorisation d'historique de Health Connect. Une limite de la source n'est pas une période en attente.
     */
    fun unreadSpans(channel: BackfillChannel, plan: BackfillPlan): List<UnreadSpan> = listOfNotNull(
        plan.unreadableBefore?.let { floor -> plan.cursor.horizon?.takeIf { it.isBefore(floor) }?.let { UnreadSpan(channel, it, floor.minusDays(1), UnreadKind.NOT_AUTHORIZED) } },
        if (plan.remainingFrom != null && plan.remainingUntilInclusive != null && !plan.remainingFrom.isAfter(plan.remainingUntilInclusive))
            UnreadSpan(channel, plan.remainingFrom, plan.remainingUntilInclusive, UnreadKind.PENDING) else null,
    )

    /**
     * « du 21 août au 17 octobre 2026, et aujourd’hui jusqu’à 09:12 » ; null : rien n'est encore lu. [readUntil] : heure de
     * la dernière lecture d'aujourd'hui (« 09:12 ») ; inconnue, aujourd'hui n'est dit lu qu'« en partie ».
     */
    private fun readSpanFr(from: LocalDate?, through: LocalDate?, today: LocalDate, readUntil: String?): String? {
        if (from == null || through == null) return null
        if (through.isBefore(today)) return spanFr(from, through)
        val time = readUntil?.let { "aujourd’hui jusqu’à $it" }
        val yesterday = today.minusDays(1)
        return when {
            from.isAfter(yesterday) -> time ?: "aujourd’hui, en partie"
            time != null -> "${spanFr(from, yesterday)}, et $time"
            else -> "${spanFr(from, yesterday)}, et aujourd’hui en partie"
        }
    }

    /** « Du 21 août au 17 septembre 2026 : 3 nouveaux, 0 mise à jour, 412 déjà connus. Reste à relire : du 24 juillet au 20 août. » */
    private fun resultFr(r: CatchUpResult, source: String, plan: BackfillPlan): String {
        val span = spanFr(r.from, r.through).replaceFirstChar { it.uppercase() }
        // « Peut être vide » ne se dit qu'après une lecture vide, et pour cette période seulement.
        if (r.added == 0 && r.updated == 0 && r.known == 0) return "$span : lu, aucune mesure dans $source pour cette période."
        fun n(v: Int, one: String, many: String) = "$v ${if (v > 1) many else one}"
        val rest = if (plan.remainingFrom != null && plan.remainingUntilInclusive != null)
            " Reste à relire : ${spanFr(plan.remainingFrom, plan.remainingUntilInclusive, knownYear = r.through.year)}." else ""
        return "$span : ${n(r.added, "nouveau", "nouveaux")}, ${n(r.updated, "mise à jour", "mises à jour")}, ${n(r.known, "déjà connu", "déjà connus")}.$rest"
    }

    /** Ce qui ne se lit pas, et pourquoi, en une valeur de fait ; null : tout ce qui est choisi est lisible. */
    private fun unreadableFr(plan: BackfillPlan, source: String?): String? = listOfNotNull(
        plan.providerLimitBefore?.let { "avant le ${backfillDay(it)}, limite de ${source ?: "la source"}" },
        plan.unreadableBefore?.let { "avant le ${backfillDay(it)}, sans l’autorisation d’historique Health Connect" },
        "une partie de la période choisie, limite enregistrée".takeIf { plan.otherRefusal },
    ).ifEmpty { null }?.joinToString(" ; ")

    /**
     * Trois instants distincts. [finishedAt] est la fin des pages, [startedAt] le début de cette
     * lecture, [anchor] le réglage `auto_last` ou `hc_auto_last`. Une valeur ancienne est l’heure
     * d’une lecture. Seul le préfixe [CONFIRMED_ANCHOR_PREFIX] date le geste de confirmation.
     * Aucun n’est une validation médicale.
     */
    fun closureMoments(
        startedAt: String,
        finishedAt: String?,
        anchor: String?,
        now: Long,
        zone: ZoneId,
    ): List<String> {
        fun phrase(iso: String) = whenFr(Instant.parse(iso).toEpochMilli(), now, zone)
        val end = finishedAt ?: startedAt
        val stored = automaticAnchor(anchor)
        return buildList {
            add("Fin des pages de la dernière lecture confirmée : ${phrase(end)}. Ce n’est pas l’heure du geste de confirmation.")
            if (finishedAt != null && finishedAt != startedAt)
                add("Cette lecture a commencé ${phrase(startedAt)}.")
            add(
                when {
                    stored.instant == null -> "Aucune confirmation automatique datée n’est enregistrée pour ce canal."
                    stored.confirmation -> "Dernière confirmation automatique enregistrée ${phrase(stored.instant.toString())}."
                    else -> "Repère automatique ancien ${phrase(stored.instant.toString())} : heure de lecture, pas de confirmation."
                }
            )
        }
    }

    /**
     * Autorisation retirée, seulement quand [SyncFacts] le démontre.
     * Un premier accès jamais accordé, une erreur seule, ou une source inconnue ne deviennent pas cette cause.
     * Le nom est celui de Health Connect : les catégories retirées sont les siennes, pas celles de Samsung direct.
     */
    fun permissionReads(f: SyncFacts): List<SourceRead> {
        if (f.availability != SyncAvailability.AVAILABLE) return emptyList()
        val anyGranted = f.categories.any { it.granted }
        val lost = f.categories.any { it.wanted && !it.granted }
        val waiting = f.pending > 0 || f.manualReview
        if (!anyGranted && f.lastSuccess == null && !waiting && f.autoStatus != HealthAutoStatus.PERMISSION_REQUIRED) return emptyList()
        val demonstrated = f.autoStatus == HealthAutoStatus.PERMISSION_REQUIRED || lost || (!anyGranted && f.lastSuccess != null)
        if (!demonstrated) return emptyList()
        return listOf(SourceRead("Health Connect", SourceReadKind.PERMISSION))
    }

    private fun journalFact(f: SyncFacts, waiting: Boolean, lastOk: String?): String {
        val recorded = f.confirmedAt?.let { whenFr(it, f.now, f.zone) }
        return when {
            waiting && recorded != null ->
                "Confirmation enregistrée $recorded. Rien de nouveau n’y entre avant votre confirmation."
            waiting ->
                "Rien de nouveau n’entre avant votre confirmation. Aucune confirmation antérieure n’est indiquée ici."
            recorded != null && lastOk != null ->
                "Confirmation enregistrée $recorded. Cette lecture n’en ajoute pas."
            recorded != null ->
                "Confirmation enregistrée $recorded."
            lastOk != null ->
                "Cette lecture n’a confirmé aucun import. Aucune confirmation n’est indiquée ici."
            else ->
                "Aucune confirmation n’est indiquée ici. L’état du journal n’est pas connu."
        }
    }

    /** « fait » seulement si [SyncFacts.confirmedAt] est fourni et qu’aucun aperçu n’attend. */
    private fun journalState(f: SyncFacts, waiting: Boolean): SyncStepState = when {
        waiting -> SyncStepState.WAITING
        f.confirmedAt != null -> SyncStepState.DONE
        else -> SyncStepState.UNSTATED
    }

    /** Valeur écrite au moment du geste. Les anciennes chaînes ISO restent lisibles telles quelles. */
    fun confirmedAnchor(at: Instant = Instant.now()): String = CONFIRMED_ANCHOR_PREFIX + at.toString()

    fun automaticAnchor(raw: String?): AutomaticAnchor {
        if (raw.isNullOrBlank()) return AutomaticAnchor(null, false)
        val marked = raw.startsWith(CONFIRMED_ANCHOR_PREFIX)
        val iso = if (marked) raw.removePrefix(CONFIRMED_ANCHOR_PREFIX) else raw
        val instant = runCatching { Instant.parse(iso) }.getOrNull()
        return AutomaticAnchor(instant, marked && instant != null)
    }

    // ---------------------------------------------------------------- Rattrapage, les règles (Work, `15a15423`)

    /**
     * Début inclusif de la fenêtre récente. Les trois derniers jours restent le plancher.
     * Le repère de lecture et la dernière mesure archivée reculent ce début, sans dépasser
     * 28 jours : une seule ouverture ne charge pas plusieurs mois. Un trou du 5 au 15 octobre
     * est demandé ici. Les jours plus anciens passent par [planBackfill], une période à la fois.
     * Cette date ne remplace aucune mesure affichée.
     */
    fun catchUpFrom(today: LocalDate, anchor: Instant?, archiveLastDay: LocalDate?, zone: ZoneId): LocalDate {
        val recent = today.minusDays(2)
        val earliest = listOfNotNull(recent, anchor?.atZone(zone)?.toLocalDate(), archiveLastDay).min()
        return maxOf(earliest, today.minusDays(27))
    }

    /** Fin exclusive de cet instantané : le lendemain local, comme la lecture manuelle. */
    fun catchUpUntil(today: LocalDate): LocalDate = today.plusDays(1)

    /**
     * Le filtre de changements ne doit pas commencer après l’instantané : sinon les mesures du
     * trou seraient refusées alors que la source les a renvoyées.
     */
    fun automaticChangesFrom(storedFrom: LocalDate, storedChangesFrom: LocalDate?, snapshotFrom: LocalDate): LocalDate =
        minOf(storedChangesFrom ?: storedFrom, snapshotFrom)

    /** Un aperçu déjà en attente, ou le délai de quinze minutes, ne lance pas une nouvelle lecture. */
    fun automaticCatchUpAllowed(pending: Boolean, quiet: Boolean): Boolean = !pending && !quiet

    /** Une lecture partielle reste en attente. Elle n’est pas confirmée pour avancer la date affichée. */
    fun automaticConfirmationAllowed(partial: Boolean): Boolean = !partial

    /**
     * La source a été lue jusqu’à aujourd’hui, et cette lecture couvrait le jour qui suit sa
     * dernière mesure archivée. Un succès sur les seuls trois derniers jours ne suffit pas à
     * dire que le trou est vide. Une mesure datée d’aujourd’hui n’est pas une absence.
     */
    fun sourceWasReadEmpty(
        requestedFrom: LocalDate,
        requestedUntilExclusive: LocalDate,
        sourceLastDay: LocalDate?,
        today: LocalDate,
        windowFullyRead: Boolean,
    ): Boolean {
        if (!windowFullyRead) return false
        if (requestedUntilExclusive.isBefore(today.plusDays(1))) return false
        if (sourceLastDay != null && !sourceLastDay.isBefore(today)) return false
        if (sourceLastDay != null && requestedFrom.isAfter(sourceLastDay.plusDays(1))) return false
        return true
    }

    /** Quinze minutes après le dernier repère, ancien ou nouveau. Une chaîne illisible ne bloque pas l’écran. */
    fun automaticQuietPeriodActive(raw: String?, now: Instant = Instant.now()): Boolean {
        val instant = automaticAnchor(raw).instant ?: return false
        return Duration.between(instant, now) < Duration.ofMinutes(15)
    }

    /** Réglage distinct par canal. Il ne remplace ni `auto_last` ni `hc_auto_last`. */
    fun backfillSetting(channel: BackfillChannel): String = when (channel) {
        BackfillChannel.SAMSUNG_DIRECT -> "auto_backfill"
        BackfillChannel.HEALTH_CONNECT -> "hc_auto_backfill"
    }

    /**
     * Premier jour local dont le début n’est pas antérieur à maintenant moins 30 jours.
     * Health Connect refuse une lecture plus ancienne sans l’autorisation d’historique :
     * la comparaison du connecteur porte sur l’instant, pas sur une date civile approximative.
     */
    fun historyPermissionFloor(now: Instant, zone: ZoneId): LocalDate {
        val cutoff = now.minus(Duration.ofDays(30))
        val local = cutoff.atZone(zone).toLocalDate()
        return if (local.atStartOfDay(zone).toInstant().isBefore(cutoff)) local.plusDays(1) else local
    }

    fun encodeBackfill(cursor: BackfillCursor): String = listOf(
        "1",
        cursor.horizon?.toString().orEmpty(),
        if (cursor.historyAuthorized) "1" else "0",
        cursor.confirmedFrom?.toString().orEmpty(),
        cursor.confirmedUntilExclusive?.toString().orEmpty(),
        cursor.pendingFrom?.toString().orEmpty(),
        cursor.pendingUntilExclusive?.toString().orEmpty(),
        cursor.refusal.orEmpty(),
    ).joinToString("|")

    /** Une chaîne vide ou illisible donne un curseur vide. Elle ne fabrique aucune période lue. */
    fun decodeBackfill(raw: String?): BackfillCursor {
        val empty = BackfillCursor()
        if (raw.isNullOrBlank()) return empty
        val parts = raw.split('|')
        if (parts.size != 8 || parts[0] != "1" || (parts[2] != "0" && parts[2] != "1")) return empty
        fun day(value: String): LocalDate? = if (value.isEmpty()) null else runCatching { LocalDate.parse(value) }.getOrNull()
        val horizon = if (parts[1].isEmpty()) null else day(parts[1]) ?: return empty
        fun range(fromRaw: String, untilRaw: String, maxDays: Int?): Pair<LocalDate?, LocalDate?>? {
            if (fromRaw.isEmpty() && untilRaw.isEmpty()) return null to null
            val from = day(fromRaw) ?: return null
            val until = day(untilRaw) ?: return null
            if (!from.isBefore(until)) return null
            if (maxDays != null && ChronoUnit.DAYS.between(from, until) > maxDays) return null
            return from to until
        }
        val confirmed = range(parts[3], parts[4], null) ?: return empty
        val pending = range(parts[5], parts[6], BACKFILL_WINDOW_DAYS) ?: return empty
        return BackfillCursor(
            horizon = horizon,
            historyAuthorized = parts[2] == "1",
            confirmedFrom = confirmed.first,
            confirmedUntilExclusive = confirmed.second,
            pendingFrom = pending.first,
            pendingUntilExclusive = pending.second,
            refusal = parts[7].ifEmpty { null },
        )
    }

    /** Pose la période en cours sans toucher la période confirmée. Une période de plus de 28 jours est refusée. */
    fun markBackfillPending(cursor: BackfillCursor, from: LocalDate, untilExclusive: LocalDate): BackfillCursor {
        if (!from.isBefore(untilExclusive) || ChronoUnit.DAYS.between(from, untilExclusive) > BACKFILL_WINDOW_DAYS) return cursor
        return cursor.copy(pendingFrom = from, pendingUntilExclusive = untilExclusive)
    }

    /**
     * Avance le curseur seulement si la période confirmée est exactement celle en attente,
     * et si elle touche la période déjà confirmée. Un trou n’est pas comblé. Un second appel
     * sur une période déjà confirmée ne change rien.
     */
    fun confirmBackfillPending(cursor: BackfillCursor, from: LocalDate, untilExclusive: LocalDate): BackfillCursor {
        if (!from.isBefore(untilExclusive) || ChronoUnit.DAYS.between(from, untilExclusive) > BACKFILL_WINDOW_DAYS) return cursor
        if (cursor.pendingFrom != from || cursor.pendingUntilExclusive != untilExclusive) return cursor
        val start = cursor.confirmedFrom
        val end = cursor.confirmedUntilExclusive
        val merged = when {
            start == null || end == null -> from to untilExclusive
            !from.isAfter(end) && !untilExclusive.isBefore(start) -> minOf(start, from) to maxOf(end, untilExclusive)
            else -> return cursor
        }
        return cursor.copy(
            confirmedFrom = merged.first,
            confirmedUntilExclusive = merged.second,
            pendingFrom = null,
            pendingUntilExclusive = null,
        )
    }

    /** Limite réelle signalée par l’hôte. N’avance pas le curseur et ne s’applique pas à une erreur réseau générique. */
    fun noteProviderLimit(cursor: BackfillCursor): BackfillCursor = cursor.copy(refusal = REFUSAL_PROVIDER_LIMIT)

    fun clearBackfillRefusal(cursor: BackfillCursor): BackfillCursor = cursor.copy(refusal = null)

    /**
     * Prochaine période autorisée, au plus [BACKFILL_WINDOW_DAYS] jours.
     * La fenêtre récente reste celle de [catchUpFrom]. Les jours plus anciens ne sont demandés
     * qu’après confirmation de la période qui les précède. [permissionFloor] null : pas de plancher
     * (Samsung, ou Health Connect avec l’historique ancien accordé).
     */
    fun planBackfill(
        today: LocalDate,
        anchor: Instant?,
        archiveLastDay: LocalDate?,
        zone: ZoneId,
        cursor: BackfillCursor,
        requestedHorizon: LocalDate,
        historyAuthorized: Boolean,
        permissionFloor: LocalDate?,
    ): BackfillPlan {
        val freshUntil = catchUpUntil(today)
        var freshFrom = catchUpFrom(today, anchor, archiveLastDay, zone)
        if (ChronoUnit.DAYS.between(freshFrom, freshUntil) > BACKFILL_WINDOW_DAYS) {
            freshFrom = freshUntil.minusDays(BACKFILL_WINDOW_DAYS.toLong())
        }
        var refusal = cursor.refusal
        if (historyAuthorized && refusal == REFUSAL_HISTORY_PERMISSION) refusal = null
        if (permissionFloor != null && requestedHorizon.isBefore(permissionFloor) && refusal != REFUSAL_PROVIDER_LIMIT) {
            refusal = REFUSAL_HISTORY_PERMISSION
        }
        var pendingFrom = cursor.pendingFrom
        var pendingUntil = cursor.pendingUntilExclusive
        val pendingReadable = pendingFrom != null && pendingUntil != null && pendingFrom.isBefore(pendingUntil) &&
            !pendingFrom.isBefore(requestedHorizon) &&
            (permissionFloor == null || !pendingFrom.isBefore(permissionFloor)) &&
            (refusal != REFUSAL_PROVIDER_LIMIT || pendingUntil.isAfter(freshFrom))
        if (!pendingReadable) {
            pendingFrom = null
            pendingUntil = null
        }
        // Un ancien intervalle disjoint ne prouve pas le trou jusqu’à aujourd’hui.
        // Le curseur ne représente qu’un intervalle continu : reprendre récemment,
        // puis relire les périodes du trou. Les mesures du journal sont conservées.
        val disjoint = cursor.confirmedUntilExclusive?.isBefore(freshFrom) == true
        val working = cursor.copy(
            confirmedFrom = if (disjoint) null else cursor.confirmedFrom,
            confirmedUntilExclusive = if (disjoint) null else cursor.confirmedUntilExclusive,
            horizon = requestedHorizon,
            historyAuthorized = historyAuthorized,
            refusal = refusal,
            pendingFrom = pendingFrom,
            pendingUntilExclusive = pendingUntil,
        )
        val readableStart = if (permissionFloor != null && permissionFloor.isAfter(requestedHorizon)) permissionFloor else requestedHorizon
        if (pendingFrom != null && pendingUntil != null) {
            return backfillPlan(working, BackfillWindow(pendingFrom, pendingUntil), BackfillKind.RETRY, today, freshFrom, freshUntil, readableStart, permissionFloor, requestedHorizon)
        }
        val confirmedFrom = working.confirmedFrom
        val confirmedUntil = working.confirmedUntilExclusive
        val freshnessCovered = confirmedFrom != null && confirmedUntil != null &&
            !confirmedFrom.isAfter(freshFrom) && !confirmedUntil.isBefore(freshUntil)
        if (!freshnessCovered) {
            val window = clipBackfill(freshFrom, freshUntil, permissionFloor)
            val kind = if (window == null) BackfillKind.BLOCKED else BackfillKind.FRESHNESS
            return backfillPlan(working, window, kind, today, freshFrom, freshUntil, readableStart, permissionFloor, requestedHorizon)
        }
        val edge = checkNotNull(confirmedFrom)
        if (refusal == REFUSAL_PROVIDER_LIMIT || !readableStart.isBefore(edge)) {
            val kind = if (requestedHorizon.isBefore(readableStart) || refusal == REFUSAL_PROVIDER_LIMIT) BackfillKind.BLOCKED else BackfillKind.DONE
            return backfillPlan(working, null, kind, today, freshFrom, freshUntil, readableStart, permissionFloor, requestedHorizon)
        }
        var start = edge.minusDays(BACKFILL_WINDOW_DAYS.toLong())
        if (start.isBefore(readableStart)) start = readableStart
        if (!start.isBefore(edge)) {
            return backfillPlan(working, null, BackfillKind.DONE, today, freshFrom, freshUntil, readableStart, permissionFloor, requestedHorizon)
        }
        return backfillPlan(working, BackfillWindow(start, edge), BackfillKind.OLDER, today, freshFrom, freshUntil, readableStart, permissionFloor, requestedHorizon)
    }

    private fun clipBackfill(from: LocalDate, until: LocalDate, floor: LocalDate?): BackfillWindow? {
        var start = from
        if (floor != null && start.isBefore(floor)) start = floor
        if (!start.isBefore(until)) return null
        if (ChronoUnit.DAYS.between(start, until) > BACKFILL_WINDOW_DAYS) start = until.minusDays(BACKFILL_WINDOW_DAYS.toLong())
        return BackfillWindow(start, until)
    }

    private fun backfillPlan(
        cursor: BackfillCursor,
        request: BackfillWindow?,
        kind: BackfillKind,
        today: LocalDate,
        freshFrom: LocalDate,
        freshUntil: LocalDate,
        readableStart: LocalDate,
        permissionFloor: LocalDate?,
        requestedHorizon: LocalDate,
    ): BackfillPlan {
        val confirmedFrom = cursor.confirmedFrom
        val confirmedUntil = cursor.confirmedUntilExclusive
        val treatedFrom = confirmedFrom
        val treatedUntilInclusive = confirmedUntil?.minusDays(1)
        val providerBlocksOlder = cursor.refusal == REFUSAL_PROVIDER_LIMIT
        val olderUnread = !providerBlocksOlder && confirmedFrom != null && readableStart.isBefore(confirmedFrom)
        val remaining = when {
            confirmedFrom == null && providerBlocksOlder && !freshFrom.isAfter(today) -> freshFrom to today
            confirmedFrom == null && !readableStart.isAfter(today) -> readableStart to today
            olderUnread -> readableStart to checkNotNull(confirmedFrom).minusDays(1)
            confirmedUntil != null && confirmedUntil.isBefore(freshUntil) -> confirmedUntil to freshUntil.minusDays(1)
            else -> null
        }
        val draft = BackfillPlan(
            cursor, request, kind, treatedFrom, treatedUntilInclusive, remaining?.first, remaining?.second, null, "",
            unreadableBefore = permissionFloor?.takeIf { requestedHorizon.isBefore(it) },
            providerLimitBefore = (confirmedFrom ?: freshFrom).takeIf { providerBlocksOlder },
            otherRefusal = cursor.refusal != null && cursor.refusal != REFUSAL_HISTORY_PERMISSION && cursor.refusal != REFUSAL_PROVIDER_LIMIT,
        )
        val refusalFr = unreadableFr(draft, null)
        return draft.copy(refusalFr = refusalFr, phraseFr = backfillPhrase(draft, today, refusalFr))
    }

    /**
     * Le texte d'état que les écrans d'import affichent aujourd'hui (`health-backfill-status`), avec les mots du bloc
     * [catchUp] : la prochaine lecture, ce qui est lu et conservé, ce qui reste, ce qui ne se lit pas. Sans heure de
     * lecture, aujourd'hui n'est dit lu qu'« en partie ».
     */
    private fun backfillPhrase(plan: BackfillPlan, today: LocalDate, refusalFr: String?): String {
        val request = plan.request
        val next = when (plan.kind) {
            BackfillKind.FRESHNESS -> "À lire maintenant : les derniers jours, ${spanFr(request!!)}."
            BackfillKind.OLDER -> "À lire maintenant : ${spanFr(request!!)}."
            BackfillKind.RETRY -> "À reprendre : ${spanFr(request!!)}, pas encore conservé."
            BackfillKind.BLOCKED -> "Aucune nouvelle lecture n’est lancée."
            BackfillKind.DONE -> "Historique choisi rattrapé. Les derniers jours sont relus à chaque ouverture."
        }
        val read = readSpanFr(plan.treatedFrom, plan.treatedUntilInclusive, today, null) ?: "aucune période pour l’instant"
        val remaining = if (plan.remainingFrom != null && plan.remainingUntilInclusive != null)
            "Reste à relire : ${spanFr(plan.remainingFrom, plan.remainingUntilInclusive)}." else null
        return listOfNotNull(next, "Lu et conservé : $read.", remaining, refusalFr?.let { "Non lisible : $it." }).joinToString(" ")
    }

    /**
     * « du 21 août au 17 septembre 2026 », « du 5 au 24 octobre 2026 », « du 1 janvier 2024 au 18 octobre 2026 »,
     * « le 18 octobre 2026 » ; l'année déjà dite dans la phrase ([knownYear]) n'est pas répétée.
     */
    internal fun spanFr(from: LocalDate, through: LocalDate, knownYear: Int? = null): String {
        val end = if (through.year == knownYear) through.format(DAY_MONTH) else backfillDay(through)
        if (from == through) return "le $end"
        val start = when {
            from.year != through.year -> backfillDay(from)
            from.month == through.month -> from.dayOfMonth.toString()
            else -> from.format(DAY_MONTH)
        }
        return "du $start au $end"
    }

    private fun spanFr(window: BackfillWindow, knownYear: Int? = null) = spanFr(window.from, window.untilExclusive.minusDays(1), knownYear)

    private fun backfillDay(day: LocalDate) = day.format(BACKFILL_DAY)

    const val BACKFILL_WINDOW_DAYS = 28
    const val REFUSAL_HISTORY_PERMISSION = "HISTORY_PERMISSION"
    const val REFUSAL_PROVIDER_LIMIT = "PROVIDER_LIMIT"
    private val BACKFILL_DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)
    private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)
    private const val CONFIRMED_ANCHOR_PREFIX = "confirmed:"
}

enum class BackfillChannel { SAMSUNG_DIRECT, HEALTH_CONNECT }

enum class BackfillKind { FRESHNESS, OLDER, RETRY, BLOCKED, DONE }

data class BackfillWindow(val from: LocalDate, val untilExclusive: LocalDate) {
    init {
        require(from.isBefore(untilExclusive))
        require(ChronoUnit.DAYS.between(from, untilExclusive) <= HealthSync.BACKFILL_WINDOW_DAYS)
    }
}

data class BackfillCursor(
    val horizon: LocalDate? = null,
    val historyAuthorized: Boolean = false,
    val confirmedFrom: LocalDate? = null,
    val confirmedUntilExclusive: LocalDate? = null,
    val pendingFrom: LocalDate? = null,
    val pendingUntilExclusive: LocalDate? = null,
    val refusal: String? = null,
)

data class BackfillPlan(
    val cursor: BackfillCursor,
    val request: BackfillWindow?,
    val kind: BackfillKind,
    val treatedFrom: LocalDate?,
    val treatedUntilInclusive: LocalDate?,
    val remainingFrom: LocalDate?,
    val remainingUntilInclusive: LocalDate?,
    /** Ce qui ne se lit pas, en une valeur (« avant le 18 septembre 2026, sans l’autorisation d’historique Health Connect »). */
    val refusalFr: String?,
    val phraseFr: String,
    /** Non lisible sans l'autorisation d'historique de Health Connect : les jours avant cette date. */
    val unreadableBefore: LocalDate? = null,
    /** Non lisible : la source ne renvoie rien avant cette date (limite signalée par l'hôte). */
    val providerLimitBefore: LocalDate? = null,
    /** Une autre limite enregistrée empêche de dire la période choisie lue. */
    val otherRefusal: Boolean = false,
)

data class AutomaticAnchor(val instant: Instant?, val confirmation: Boolean)

/** Comptes de l'import confirmé d'une période lue (nouveaux, mises à jour, déjà connus). */
data class CatchUpResult(val from: LocalDate, val through: LocalDate, val added: Int, val updated: Int, val known: Int)

/**
 * Ce que l'hôte sait du rattrapage d'un canal, à l'ouverture de son écran (CV-SANTE-1, CV-SANTE-7).
 *
 * Adaptateur Work (`HealthBackfillHost`), champ à champ : [plan] = `HealthSync.planBackfill(…)` de ce canal ; [today]
 * = le jour local de l'instantané ; [readAt] = fin des pages de la dernière lecture confirmée (`finishedAt`, jamais
 * l'heure du geste), seulement si elle date d'aujourd'hui ; [failures] = échecs de suite sur `plan.request` (compteur
 * à tenir dans le curseur, CV-SANTE-1) ; [lastResult] = comptes du dernier import confirmé d'une période, dans cette
 * ouverture ; [newSelectionFr] = les familles de la sélection enregistrée (« pas, sommeil, poids ») quand elle diffère
 * de celle que le curseur couvre.
 */
data class CatchUpFacts(
    val channel: BackfillChannel,
    val plan: BackfillPlan,
    val today: LocalDate,
    val zone: ZoneId,
    val readAt: Instant? = null,
    val failures: Int = 0,
    val lastResult: CatchUpResult? = null,
    val newSelectionFr: String? = null,
    /**
     * Health Connect seulement (CV-SANTE-9) : l'état de `FEATURE_READ_HEALTH_DATA_HISTORY` quand [BackfillPlan.unreadableBefore]
     * borne la lecture ; null : autre canal, ou rien d'illisible.
     */
    val historyPermission: HistoryPermission2027? = null,
    /** Un import lu en partie attend la vérification de la personne, sur la période en cours de rattrapage (CV-SANTE-10). */
    val pendingPartial: Boolean = false,
)

/** L'autorisation d'historique ancien de Health Connect : demandable, ou absente de cette version. */
enum class HistoryPermission2027 { AVAILABLE, UNSUPPORTED }

enum class CatchUpAction { READ_RECENT, READ_OLDER, RESUME, RETRY_PERIOD, STOP_HERE, READ_ALL_REMAINING, ALLOW_HISTORY }

data class CatchUpScene(
    /** « Rattrapage de l’historique · Samsung Health direct ». */
    val titleFr: String,
    /** « Lu et conservé », « Reste à relire », puis « Non lisible » s'il y a lieu ; [HealthSync.lineFr] en fait une ligne. */
    val facts: List<GlanceFact>,
    val primary: CatchUpAction?,
    val primaryFr: String?,
    /** Après deux échecs : « Arrêter le rattrapage au 21 août », qui change la date de départ ; la période n'est jamais dite lue. */
    val secondary: CatchUpAction?,
    val secondaryFr: String?,
    /** Sous-texte du bouton : la lecture entre dans le journal sans nouvel aperçu. */
    val primaryNoteFr: String?,
    /** Au plus une note : arrêt, nouvelle sélection, résultat de la dernière période, fin du rattrapage. */
    val noteFr: String?,
    /**
     * Plus de trois périodes restent (CV-SANTE-8) : « Lire toute la période restante (du 1 janvier 2024 au 20 septembre
     * 2026) », par le parcours « Lire toute la période » (pages enchaînées, aperçu, une seule confirmation).
     */
    val readAllFr: String? = null,
    /** Health Connect : la limite d'historique et, si la version le permet, « Autoriser l'historique ancien » (CV-SANTE-9). */
    val historyFr: String? = null,
    val historyActionFr: String? = null,
)
