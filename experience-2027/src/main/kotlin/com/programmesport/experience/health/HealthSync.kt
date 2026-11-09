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
    val backfillTreatedFr: String? = null,
    val backfillRemainingFr: String? = null,
    val backfillRefusalFr: String? = null,
    val openingSync: Set<BackfillChannel> = emptySet(),
    /**
     * Samsung Health direct a des données conservées dans le journal (CV-SANTE-6). Adaptateur Work : au moins une
     * observation reçue par ce canal. Avec [openingSync], il retire de l'accueil la carte « Health Connect non connecté ».
     */
    val samsungDirectActive: Boolean = false,
    /** D-57: committed measurement dates and complete per-family outcomes, supplied off Main. */
    val result: SyncResultFacts? = null,
)

data class SyncFamilyResult(val key: String, val titleFr: String, val latestAt: Long?,
    val authorized: Boolean?, val complete: Boolean, val reasonFr: String? = null, val wanted: Boolean = true,
    val unsupported: Boolean = false,
    /** Presence of committed records; null means unknown, never an empty family. */
    val hasData: Boolean? = null)
data class SyncResultFacts(val sourceFr: String, val latestAt: Long?, val synchronizedAt: Long?,
    val families: List<SyncFamilyResult>, val pending: Int = 0, val problemFr: String? = null,
    val automatic: Boolean = false, val journalKnown: Boolean = true, val reviewSource: String? = null,
    val manualConfirmed: Boolean = false,
    /** Optional concise status of the explicitly selected durable import. */
    val summaryFr:String? = null,
    /** Set from the owning job's enum; a global success also requires CURRENT. */
    val summaryIsSuccess:Boolean = false)
enum class SyncResultState { CURRENT, REVIEW, LATE, STOPPED }
data class SyncResult(val state: SyncResultState, val tone: SyncTone, val titleFr: String,
    val dataFr: String, val synchronizationFr: String, val action: SyncAction?, val actionFr: String?,
    val families: List<Pair<SyncFamilyResult, String>>,
    val cardLines: List<String> = listOf(titleFr, dataFr, synchronizationFr))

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
    SyncStepState.CURRENT -> "à toi"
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
    val result: SyncResult? = null,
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
    private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)

    /** Measurement time is independent of the successful read/confirmation time. */
    fun dataDateFr(at: Long, now: Long, zone: ZoneId): String {
        val date = Instant.ofEpochMilli(at).atZone(zone)
        val day = date.toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (day) {
            today -> "aujourd'hui, ${date.hour} h ${date.minute.toString().padStart(2, '0')}"
            today.minusDays(1) -> "hier, ${date.hour} h ${date.minute.toString().padStart(2, '0')}"
            else -> "le ${DAY_MONTH.format(date)}"
        }
    }

    private fun cardDateFr(at: Long, now: Long, zone: ZoneId): String {
        val date = Instant.ofEpochMilli(at).atZone(zone)
        val year = Instant.ofEpochMilli(now).atZone(zone).year
        val pattern = if (date.year == year) "d MMM H 'h' mm" else "d MMM yyyy H 'h' mm"
        return DateTimeFormatter.ofPattern(pattern, Locale.FRANCE).format(date)
    }

    private fun untilFr(at: Long, now: Long, zone: ZoneId): String {
        val date = dataDateFr(at, now, zone)
        return if (date.startsWith("le ")) "jusqu'au ${date.removePrefix("le ")}" else "jusqu'à $date"
    }

    fun result(f: SyncFacts): SyncResult {
        val raw = f.result ?: SyncResultFacts("Health Connect", null, f.lastSuccess,
            f.categories.map { SyncFamilyResult(it.titleFr, it.titleFr, null, it.granted, false) },
            pending = f.pending, problemFr = f.error, automatic = f.autoEnabled, journalKnown = false)
        // A covered period ends at the exclusive midnight after today: never present that bound
        // as a measurement date in the future ("Mesures · 10 nov. 0 h 00" on the 9th).
        val r = raw.copy(latestAt = raw.latestAt?.coerceAtMost(f.now),
            families = raw.families.map { it.copy(latestAt = it.latestAt?.coerceAtMost(f.now)) })
        val problems = r.families.filter { it.wanted && (!it.unsupported || it.authorized == false) &&
            (it.reasonFr != null || it.authorized == false || !it.complete) }
        val waiting = r.pending > 0 || f.pending > 0 || f.manualReview ||
            f.autoStatus in setOf(HealthAutoStatus.PREVIEW_READY, HealthAutoStatus.NEEDS_REVIEW)
        val running = f.readingNow || f.autoStatus == HealthAutoStatus.READING
        val confirmedManualRead = r.manualConfirmed && r.synchronizedAt != null &&
            r.families.any { it.wanted && !it.unsupported && it.complete && it.authorized != false }
        val stopped = !f.autoEnabled && !r.automatic && f.openingSync.isEmpty() && !running && !confirmedManualRead
        val attemptIncomplete = f.autoEnabled && !running && !waiting && f.lastAttempt != null &&
            (f.lastSuccess == null || f.lastAttempt - f.lastSuccess > 60_000)
        val bad = r.problemFr != null || problems.any { it.reasonFr != null } ||
            (!stopped && problems.isNotEmpty()) || attemptIncomplete ||
            f.autoStatus in setOf(HealthAutoStatus.RETRY, HealthAutoStatus.INTERRUPTED, HealthAutoStatus.UNAVAILABLE, HealthAutoStatus.PERMISSION_REQUIRED) ||
            (r.synchronizedAt != null && f.now - r.synchronizedAt > STALE_AFTER_MS)
        val state = when {
            bad -> SyncResultState.LATE
            waiting -> SyncResultState.REVIEW
            stopped -> SyncResultState.STOPPED
            f.readingNow || f.autoStatus == HealthAutoStatus.READING || r.synchronizedAt == null -> SyncResultState.LATE
            else -> SyncResultState.CURRENT
        }
        val familyReason = problems.filterNot { it.authorized == false }.map { family ->
            (family.reasonFr ?: if (family.authorized == false) "non autorisé" else "à synchroniser")
                .let { "${family.titleFr} : $it" }
        }.distinct().joinToString(" ; ").takeIf { it.isNotEmpty() }
        val globalReason = when {
            f.autoStatus == HealthAutoStatus.PERMISSION_REQUIRED -> "Autorisations Health Connect à vérifier"
            f.autoStatus == HealthAutoStatus.UNAVAILABLE -> "Health Connect ne répond pas"
            f.autoStatus in setOf(HealthAutoStatus.RETRY, HealthAutoStatus.INTERRUPTED) -> "Synchronisation Health Connect interrompue, réessaie"
            attemptIncomplete -> "La dernière tentative Health Connect n'a pas abouti"
            r.synchronizedAt != null && f.now - r.synchronizedAt > STALE_AFTER_MS -> "Dernière synchronisation ancienne, réessaie"
            else -> null
        }
        val permissionReason = "Autorisations manquantes".takeIf { problems.any { it.authorized == false } }
        val reason = listOfNotNull(r.problemFr, globalReason, permissionReason, familyReason).distinct().joinToString(" ; ").takeIf { it.isNotEmpty() }
        val title = when (state) {
            SyncResultState.CURRENT -> "À jour · Tout est synchronisé"
            SyncResultState.REVIEW -> maxOf(r.pending, f.pending).let { count ->
                if (count == 0) "Des données à valider" else "$count nouveauté${if (count > 1) "s" else ""} à valider"
            }
            SyncResultState.STOPPED -> "Synchronisation arrêtée"
            SyncResultState.LATE -> if (f.readingNow || f.autoStatus == HealthAutoStatus.READING) "Synchronisation en cours"
                else if (problems.isNotEmpty() && r.synchronizedAt != null) "Synchronisé, sauf : ${problems.joinToString(", ") { it.titleFr }}"
                else "Pas à jour"
        }
        val synchronized = r.synchronizedAt?.let { "Synchronisé ${agoFr(it, f.now, f.zone)}" } ?: "Aucune synchronisation terminée"
        val (action, actionFr) = when (state) {
            SyncResultState.CURRENT -> null to null
            SyncResultState.REVIEW -> SyncAction.REVIEW to "Valider"
            SyncResultState.STOPPED -> SyncAction.RESUME to "Reprendre"
            SyncResultState.LATE -> if (problems.any { it.authorized == false }) SyncAction.GRANT to "Tout autoriser"
                else if (waiting) SyncAction.REVIEW to "Valider"
                else SyncAction.READ_NOW to "Réessayer"
        }
        val cardTitle = when {
            state == SyncResultState.CURRENT -> "À jour"
            state == SyncResultState.REVIEW -> maxOf(r.pending, f.pending).let { count ->
                if (count > 0) "$count à valider" else "À valider"
            }
            state == SyncResultState.STOPPED -> "En pause"
            problems.any { it.authorized == false } || f.autoStatus == HealthAutoStatus.PERMISSION_REQUIRED -> "Accès à autoriser"
            running -> "Lecture en cours"
            problems.isNotEmpty() || attemptIncomplete -> "Lecture incomplète"
            f.autoStatus == HealthAutoStatus.UNAVAILABLE -> "Source indisponible"
            f.autoStatus in setOf(HealthAutoStatus.RETRY, HealthAutoStatus.INTERRUPTED) -> "Lecture interrompue"
            r.problemFr != null || f.error != null -> "Lecture à vérifier"
            r.synchronizedAt == null -> "À synchroniser"
            else -> "Pas à jour"
        }
        val summary=r.summaryFr?.takeUnless {r.summaryIsSuccess && state!=SyncResultState.CURRENT}
        val cardLines = summary?.let {listOf(it)} ?: listOf(cardTitle,
            r.latestAt?.let { "Mesures · ${cardDateFr(it, f.now, f.zone)}" }
                ?: if (r.journalKnown) "Pas encore de données" else "Données indisponibles",
            r.synchronizedAt?.let { "Synchronisé · ${cardDateFr(it, f.now, f.zone)}" } ?: "Date de synchronisation inconnue")
        return SyncResult(state, when (state) {
            SyncResultState.CURRENT -> SyncTone.OK
            SyncResultState.REVIEW -> SyncTone.ACTION
            SyncResultState.LATE -> if (running) SyncTone.BUSY else SyncTone.PROBLEM
            SyncResultState.STOPPED -> SyncTone.OFF
        }, title, r.latestAt?.let { "Données ${untilFr(it, f.now, f.zone)}" }
            ?: if (r.journalKnown) "Aucune donnée importée" else "Date des données indisponible",
            listOfNotNull(r.sourceFr, synchronized, reason).joinToString(" · "), action, actionFr,
            r.families.map { family -> family to when {
                !family.wanted -> "désactivée dans les réglages avancés" + (family.latestAt?.let { " · ${untilFr(it, f.now, f.zone)}" } ?: "")
                family.authorized == false -> "non autorisé" + (family.latestAt?.let { " · ${untilFr(it, f.now, f.zone)}" } ?: "")
                family.unsupported -> (family.reasonFr ?: "non disponible sur ce téléphone") + (family.latestAt?.let { " · ${untilFr(it, f.now, f.zone)}" } ?: "")
                family.reasonFr != null || !family.complete -> "⚠ ${family.reasonFr ?: "à synchroniser"}" +
                    (family.latestAt?.let { " · ${untilFr(it, f.now, f.zone)}" } ?: "")
                else -> family.latestAt?.let { "✓ " + untilFr(it, f.now, f.zone) } ?: "Pas de donnée pour l'instant"
            } }, cardLines)
    }

    /**
     * La garantie, dite vraie (CV-SANTE-4) : deux canaux conservent seuls à l'ouverture ce que vous avez autorisé
     * (PROJECT-LAWS). Avant : « Aucun import n’est confirmé à votre place : chaque lecture passe par un aperçu. »
     */
    const val GUARANTEE_FR = "Rien n’entre dans ton journal sans ton accord : un aperçu à confirmer, ou la synchronisation à l’ouverture " +
        "autorisée pour une sélection précise. Une lecture incomplète attend toujours ta vérification."
    const val CONFIRM_FR = "demandée à chaque aperçu"
    const val CONFIRM_OPENING_FR = "demandée à chaque aperçu, sauf pour la synchronisation à l’ouverture que tu as autorisée"

    /** Sous-texte d'un bouton de rattrapage (CV-SANTE-4) : sa lecture est conservée comme celle de l'ouverture. */
    const val CATCH_UP_NOTE_FR = "Entre dans ton journal sans nouvel aperçu, comme la synchronisation que tu as autorisée."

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
            SyncStage.AWAITING_YOU -> if (count > 0) "${items(count)} attendent ta confirmation." else "Un aperçu attend ta confirmation."
            SyncStage.INTERRUPTED -> "Dernière lecture interrompue" + (f.nextWindow?.let { " ; nouvel essai prévu ${whenFr(it, f.now, f.zone)}" } ?: "") + "."
            SyncStage.PAUSED -> "Lectures automatiques en pause : rien n’est relu sans toi."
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
            SyncStage.AWAITING_YOU -> if (f.autoEnabled) "Rien n’entre dans ton journal avant ta vérification, et les lectures automatiques attendent aussi : rien de nouveau n’est lu d’ici là."
                else "Rien n’entre dans ton journal avant que tu aies vérifié l’aperçu."
            SyncStage.PAUSED -> if (granted.isNotEmpty()) "Les autorisations restent accordées ; tu peux lire à la main quand tu veux." else null
            SyncStage.UP_TO_DATE -> buildString {
                f.nextWindow?.let {
                    append("Prochaine lecture souhaitée ${whenFr(it, f.now, f.zone)} ; Android peut la retarder pour la batterie. ")
                }
                append("Cette date est celle de la lecture automatique Health Connect. Elle ne date ni Samsung Health, ni une confirmation d’archive.")
            }
            SyncStage.INTERRUPTED -> f.error ?: "Le journal reste cohérent ; rien n’a été perdu."
            SyncStage.PERMISSION_LOST -> "Les données déjà importées restent dans ton journal."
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
            SyncStep("confirm", "Ta confirmation", if (f.openingSync.isEmpty()) CONFIRM_FR else CONFIRM_OPENING_FR,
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
            "Une correction faite à la source arrive comme une révision datée ; tes propres choix (exclure une mesure, préférer une source) la suivent.",
            "Rien n’est envoyé à un serveur, à une IA ni à un annonceur.",
        )
        val connected = granted.isNotEmpty()
        val stops = listOf(
            StopChoice(StopKind.PAUSE, "Mettre en pause", "Pause", "Arrête les lectures automatiques ; tout le reste est gardé.", listOf(
                Consequence("Lectures automatiques", "arrêtées, reprise quand tu veux", false),
                Consequence("Autorisations Health Connect", "inchangées", true),
                Consequence("Aperçu en attente", "gardé", true),
                Consequence("Journal déjà confirmé", "gardé", true),
                Consequence("Health Connect et l’application source", "inchangés", true),
            ), "Mettre en pause", null, f.autoEnabled),
            StopChoice(StopKind.DISCONNECT, "Déconnecter Health Connect", "Déconnecter", "Retire l’accès de Programme Sport ; ton journal reste.", listOf(
                Consequence("Lectures", "impossibles jusqu’à une nouvelle autorisation", false),
                Consequence("Autorisations Health Connect", "retirées pour Programme Sport", false),
                Consequence("Lectures automatiques", "désactivées", false),
                Consequence("Aperçu en attente", "abandonné : il n’était pas encore dans ton journal", false),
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
                    waiting && f.lastAttempt != null -> "${agoFr(f.lastAttempt, f.now, f.zone)} · attend ta vérification"
                    f.lastAttempt == null -> "aucune"
                    !attemptFailed -> "${agoFr(f.lastAttempt, f.now, f.zone)} · réussie"
                    f.error != null -> "${agoFr(f.lastAttempt, f.now, f.zone)} · échouée"
                    stage == SyncStage.INTERRUPTED -> "${agoFr(f.lastAttempt, f.now, f.zone)} · interrompue"
                    else -> "${agoFr(f.lastAttempt, f.now, f.zone)} · non aboutie"
                }, alert = attemptFailed && stage != SyncStage.READING && !waiting))
                add(GlanceFact("pending", "En attente de toi", when {
                    count > 0 -> "${items(count)} à vérifier"
                    f.manualReview -> "un aperçu à vérifier"
                    else -> "rien"
                }))
                add(GlanceFact("auto", "Lectures automatiques", when {
                    !f.autoEnabled -> "en pause"
                    waiting -> "suspendues jusqu’à ta vérification"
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
            result = result(f),
        )
        return SyncScene(stage, headline, detail, steps, facts, primary.takeIf { primaryFr != null }, primaryFr, never, stops, glance)
    }

    // ---------------------------------------------------------------- Synchronisation à l'ouverture (CV-SANTE-4)

    /** Nom d'un canal à l'écran. */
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
                "Confirmation enregistrée $recorded. Rien de nouveau n’y entre avant ta confirmation."
            waiting ->
                "Rien de nouveau n’entre avant ta confirmation. Aucune confirmation antérieure n’est indiquée ici."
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

    /**
     * Trois instants distincts. [finishedAt] est la fin des pages, [startedAt] le début de cette
     * lecture, [anchor] le réglage `auto_last` ou `hc_auto_last`. Une valeur ancienne est l’heure
     * d’une lecture. Seul le préfixe [CONFIRMED_ANCHOR_PREFIX] date le geste de confirmation.
     * Aucun n’est une validation médicale.
     */
    fun channelFr(channel: BackfillChannel): String = when (channel) {
        BackfillChannel.SAMSUNG_DIRECT -> "Samsung Health"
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
            "jusqu’à aujourd’hui, et les conserver sans nouvel aperçu. Une lecture incomplète attendra ta vérification."

    /** Le bouton d'un canal dans « Données et sources » : il dit quand ce canal lit seul à l'ouverture. */
    fun channelEntryFr(channel: BackfillChannel, openingSync: Boolean): String = when (channel) {
        BackfillChannel.SAMSUNG_DIRECT -> if (openingSync) "Samsung Health · synchronisation à l’ouverture activée" else "Samsung Health"
        BackfillChannel.HEALTH_CONNECT -> if (openingSync) "Health Connect · imports et synchronisation à l’ouverture" else "Health Connect · archive multi-sources"
    }

    /**
     * L'onglet « Mes données » d'un canal. Avec la synchronisation à l'ouverture, l'écran lit pendant que l'onglet est
     * ouvert : « Cette vue ne relance aucun import » serait faux. [lastRead] : fin de la dernière lecture ; null si inconnue.
     */
    fun myDataFr(openingSync: Boolean, lastRead: Long?, now: Long, zone: ZoneId): String =
        if (!openingSync) "Lecture locale de tes données conservées. Cette vue ne relance aucun import."
        else "Tes données conservées. À l’ouverture, la synchronisation que tu as autorisée lit les derniers jours" +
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
        val read = if (plan.cursor.coverage.isNotEmpty()) plan.cursor.coverage.joinToString(" ; ") {
            readSpanFr(it.from, it.untilExclusive.minusDays(1), f.today, readUntil).orEmpty()
        } else readSpanFr(plan.treatedFrom, plan.treatedUntilInclusive, f.today, readUntil)
        val remaining = if (plan.missing.isNotEmpty()) plan.missing.joinToString(" ; ") { spanFr(it.from, it.untilExclusive.minusDays(1)) }
        else if (plan.remainingFrom != null && plan.remainingUntilInclusive != null) spanFr(plan.remainingFrom, plan.remainingUntilInclusive) else null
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
            "${spanFr(it).replaceFirstChar { c -> c.uppercase() }} : lu en partie, en attente de ta vérification ci-dessus. " +
                "Confirmer conserve ce qui a été lu ; la période sera relue en entier ensuite. Annuler la relit à la prochaine ouverture."
        }
        val note = when {
            pending != null -> pending
            stopped -> "Le rattrapage s’est arrêté au ${backfillDay(edge!!)} : ${sourceFr(f.channel)} n’a pas renvoyé la période " +
                "${spanFr(request!!, knownYear = edge.year)} (${if (f.failures == 2) "deux" else f.failures} essais). Tes données récentes continuent d’être lues."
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

    /** CV-SANTE-5 : chaque trou v2 séparément ; ni les îlots confirmés ni une limite fournisseur ne deviennent attente. */
    fun unreadSpans(channel: BackfillChannel, plan: BackfillPlan, sourceKey: String? = null): List<UnreadSpan> {
        val floor=plan.unreadableBefore
        val locked=listOfNotNull(floor?.let { edge -> plan.cursor.horizon?.takeIf { it < edge }?.let {
            UnreadSpan(channel,it,edge.minusDays(1),UnreadKind.NOT_AUTHORIZED,sourceKey)
        } })
        if (plan.providerLimitBefore != null || plan.cursor.refusal == "PROVIDER_LIMIT") return locked
        val gaps=plan.missing.ifEmpty { listOfNotNull(plan.remainingFrom?.let { first ->
            plan.remainingUntilInclusive?.takeIf { it >= first }?.let { BackfillRange(first,it.plusDays(1)) }
        }) }
        val pending=gaps.mapNotNull { gap ->
            val first=maxOf(gap.from,floor ?: gap.from)
            val stopped=plan.cursor.failures.any { it.code == "PROVIDER_LIMIT" && it.from < gap.untilExclusive && it.untilExclusive > first }
            if (first < gap.untilExclusive && !stopped) UnreadSpan(channel,first,gap.untilExclusive.minusDays(1),UnreadKind.PENDING,sourceKey) else null
        }
        return locked + pending
    }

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

    /** Valeur écrite au moment du geste. Les anciennes chaînes ISO restent lisibles telles quelles. */
    fun confirmedAnchor(at: Instant = Instant.now()): String = CONFIRMED_ANCHOR_PREFIX + at.toString()

    fun automaticAnchor(raw: String?): AutomaticAnchor {
        if (raw.isNullOrBlank()) return AutomaticAnchor(null, false)
        val marked = raw.startsWith(CONFIRMED_ANCHOR_PREFIX)
        val iso = if (marked) raw.removePrefix(CONFIRMED_ANCHOR_PREFIX) else raw
        val instant = runCatching { Instant.parse(iso) }.getOrNull()
        return AutomaticAnchor(instant, marked && instant != null)
    }

    /**
     * Début inclusif de la fenêtre récente. Les trois derniers jours restent le plancher.
     * Le repère de lecture et la dernière mesure archivée reculent ce début, sans dépasser
     * 28 jours : une seule ouverture ne charge pas plusieurs mois. Un trou du 5 au 15 octobre
     * est demandé ici. Les jours plus anciens passent par [planBackfill], une tranche à la fois.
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

    fun encodeBackfill(cursor: BackfillCursor): String = BackfillLedger.encode(cursor)
    fun decodeBackfill(raw: String?): BackfillCursor = BackfillLedger.decode(raw)
    fun markBackfillPending(cursor: BackfillCursor, from: LocalDate, untilExclusive: LocalDate): BackfillCursor = BackfillLedger.mark(cursor, from, untilExclusive)
    fun confirmBackfillPending(cursor: BackfillCursor, from: LocalDate, untilExclusive: LocalDate): BackfillCursor = BackfillLedger.confirm(cursor, from, untilExclusive)
    fun noteProviderLimit(cursor: BackfillCursor): BackfillCursor = cursor.copy(refusal = REFUSAL_PROVIDER_LIMIT)
    fun clearBackfillRefusal(cursor: BackfillCursor): BackfillCursor = BackfillLedger.retry(cursor)
    fun planBackfill(today: LocalDate, anchor: Instant?, archiveLastDay: LocalDate?, zone: ZoneId,
        cursor: BackfillCursor, requestedHorizon: LocalDate, historyAuthorized: Boolean, permissionFloor: LocalDate?,
        phase: BackfillPhase = BackfillPhase.RECENT): BackfillPlan =
        BackfillLedger.plan(today, zone, cursor, requestedHorizon, historyAuthorized, permissionFloor, phase)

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
        val refusalFr = backfillRefusalFr(cursor.refusal, permissionFloor, requestedHorizon, confirmedFrom ?: freshFrom)
        val phrase = backfillPhrase(kind, request, treatedFrom, treatedUntilInclusive, remaining?.first, remaining?.second, refusalFr)
        return BackfillPlan(
            cursor, request, kind, treatedFrom, treatedUntilInclusive,
            remaining?.first, remaining?.second, refusalFr, phrase,
            unreadableBefore = permissionFloor?.takeIf { edge -> requestedHorizon.isBefore(edge) },
            otherRefusal = refusalFr != null && permissionFloor == null,
        )
    }

    private fun backfillRefusalFr(code: String?, floor: LocalDate?, horizon: LocalDate, edge: LocalDate): String? {
        val history = if (floor != null && horizon.isBefore(floor))
            "Avant le ${backfillDay(floor)}, l’historique ancien n’est pas autorisé. Ces jours ne sont pas lus."
        else null
        val provider = if (code == REFUSAL_PROVIDER_LIMIT)
            "Une limite du fournisseur empêche de lire avant le ${backfillDay(edge)}. Aucune lecture n’est simulée."
        else null
        val other = if (code != null && code != REFUSAL_HISTORY_PERMISSION && code != REFUSAL_PROVIDER_LIMIT)
            "Une limite enregistrée empêche de présenter la période demandée comme lue. Aucune lecture n’est simulée."
        else null
        return listOfNotNull(provider, history, other).ifEmpty { null }?.joinToString(" ")
    }

    private fun backfillPhrase(
        kind: BackfillKind,
        request: BackfillWindow?,
        treatedFrom: LocalDate?,
        treatedUntilInclusive: LocalDate?,
        remainingFrom: LocalDate?,
        remainingUntilInclusive: LocalDate?,
        refusalFr: String?,
    ): String {
        val next = when (kind) {
            BackfillKind.FRESHNESS -> "Prochaine lecture : période récente ${backfillSpan(request!!)}."
            BackfillKind.OLDER -> "Prochaine période à compléter : ${backfillSpan(request!!)}."
            BackfillKind.RETRY -> "Reprise de la période à confirmer : ${backfillSpan(request!!)}."
            BackfillKind.BLOCKED -> "Aucune nouvelle lecture n’est lancée."
            BackfillKind.DONE -> "La sélection autorisée est couverte."
        }
        val treated = if (treatedFrom != null && treatedUntilInclusive != null)
            "Période déjà lue du ${backfillDay(treatedFrom)} au ${backfillDay(treatedUntilInclusive)}."
        else "Aucune période n’est encore confirmée comme lue."
        val remaining = if (remainingFrom != null && remainingUntilInclusive != null)
            "Reste à lire du ${backfillDay(remainingFrom)} au ${backfillDay(remainingUntilInclusive)}."
        else "Rien d’autorisé ne reste à lire dans cette sélection."
        return listOfNotNull(
            next, treated, remaining, refusalFr,
            "Une période confirmée peut être vide : aucune mesure n’est alors ajoutée.",
        ).joinToString(" ")
    }

    private fun backfillSpan(window: BackfillWindow) =
        "du ${backfillDay(window.from)} au ${backfillDay(window.untilExclusive.minusDays(1))}"

    private fun backfillDay(day: LocalDate) = day.format(BACKFILL_DAY)

    const val BACKFILL_WINDOW_DAYS = 28
    const val REFUSAL_HISTORY_PERMISSION = "HISTORY_PERMISSION"
    const val REFUSAL_PROVIDER_LIMIT = "PROVIDER_LIMIT"
    private val BACKFILL_DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)
    private const val CONFIRMED_ANCHOR_PREFIX = "confirmed:"
}

enum class BackfillChannel { SAMSUNG_DIRECT, HEALTH_CONNECT }

enum class BackfillKind { FRESHNESS, OLDER, RETRY, BLOCKED, DONE }

data class BackfillWindow(val from: LocalDate, val untilExclusive: LocalDate) {
    init {
        require(from.isBefore(untilExclusive))
        require(ChronoUnit.DAYS.between(from, untilExclusive) <= BackfillLedger.WINDOW_DAYS)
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
    val coverage: List<BackfillRange> = emptyList(),
    val recentFrom: LocalDate? = null,
    val recentUntil: Instant? = null,
    val failures: List<BackfillFailure> = emptyList(),
    val recentAttemptAt: Instant? = null,
)

data class BackfillPlan(
    val cursor: BackfillCursor,
    val request: BackfillWindow?,
    val kind: BackfillKind,
    val treatedFrom: LocalDate?,
    val treatedUntilInclusive: LocalDate?,
    val remainingFrom: LocalDate?,
    val remainingUntilInclusive: LocalDate?,
    val refusalFr: String?,
    val phraseFr: String,
    val missing: List<BackfillRange> = emptyList(),
    val unreadableBefore: LocalDate? = null,
    val providerLimitBefore: LocalDate? = null,
    val otherRefusal: Boolean = false,
)

data class AutomaticAnchor(val instant: Instant?, val confirmation: Boolean)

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
