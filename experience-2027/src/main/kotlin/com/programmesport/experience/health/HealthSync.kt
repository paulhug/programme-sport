package com.programmesport.experience.health

import com.programmesport.HealthAutoStatus
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * La synchronisation Santé, lisible (recette Galaxy 0.46, WC-G46-SYNC-01) : où l'on en est dans
 * **lecture → aperçu → votre confirmation → journal**, ce qui se passera ensuite, et trois façons
 * **différentes** d'arrêter — mettre en pause, déconnecter, effacer — chacune avec ce qu'elle change
 * et ce qu'elle garde. Aucune politique nouvelle : le moteur dit ce que la plateforme fait déjà
 * (aperçu chiffré local, confirmation toujours demandée, absence jamais lue comme zéro ni comme
 * suppression, rien envoyé à un serveur).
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
)

/**
 * [STALE] : lectures automatiques actives, aucune erreur dite, mais aucune lecture complète depuis plus de
 * [HealthSync.STALE_AFTER_MS] (ou jamais). Bêta 0.46 : « À jour · dernière lecture complète lundi 5 octobre » un
 * 14 octobre — un état vieux de neuf jours ne se dit plus « à jour ».
 */
enum class SyncStage { UNAVAILABLE, NOT_CONNECTED, PERMISSION_LOST, READING, AWAITING_YOU, INTERRUPTED, PAUSED, UP_TO_DATE, STALE }
enum class SyncStepState { DONE, CURRENT, WAITING, BLOCKED }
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
 * dernière lecture réussie, dernière tentative, ce qui vous attend, lectures automatiques (et l'erreur, si elle existe).
 */
data class SyncGlance(val tone: SyncTone, val titleFr: String, val facts: List<GlanceFact>)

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
        val stage = when {
            f.availability == SyncAvailability.UNAVAILABLE -> SyncStage.UNAVAILABLE
            f.availability == SyncAvailability.UPDATE_REQUIRED -> SyncStage.UNAVAILABLE
            granted.isEmpty() && f.lastSuccess == null && !waiting -> SyncStage.NOT_CONNECTED
            f.readingNow || f.autoStatus == HealthAutoStatus.READING -> SyncStage.READING
            waiting || f.autoStatus == HealthAutoStatus.NEEDS_REVIEW || f.autoStatus == HealthAutoStatus.PREVIEW_READY -> SyncStage.AWAITING_YOU
            // Bêta 0.46 : une seule catégorie retirée (VFC) masquait 9 jours sans lecture réussie. Tant que des données restent
            // autorisées, l'ancienneté de la lecture est le vrai problème ; la catégorie retirée reste dite (faits, glance).
            granted.isNotEmpty() && f.autoEnabled && f.autoStatus != HealthAutoStatus.PERMISSION_REQUIRED &&
                (f.lastSuccess == null || f.now - f.lastSuccess > STALE_AFTER_MS) -> SyncStage.STALE
            granted.isEmpty() || (f.autoEnabled && (f.autoStatus == HealthAutoStatus.PERMISSION_REQUIRED || lost.isNotEmpty())) -> SyncStage.PERMISSION_LOST
            f.autoEnabled && f.autoStatus in setOf(HealthAutoStatus.RETRY, HealthAutoStatus.INTERRUPTED, HealthAutoStatus.UNAVAILABLE) -> SyncStage.INTERRUPTED
            !f.autoEnabled -> SyncStage.PAUSED
            f.lastSuccess == null || f.now - f.lastSuccess > STALE_AFTER_MS -> SyncStage.STALE
            else -> SyncStage.UP_TO_DATE
        }
        // Une tentative plus récente que la dernière réussite (à la minute près) : elle n'a pas abouti.
        val attemptFailed = f.lastAttempt != null && (f.lastSuccess == null || f.lastAttempt - f.lastSuccess > 60_000)
        val count = if (f.pending > 0) f.pending else 0
        fun items(n: Int) = if (n > 1) "$n éléments" else "$n élément"
        val headline = when (stage) {
            SyncStage.UNAVAILABLE -> if (f.availability == SyncAvailability.UPDATE_REQUIRED) "Health Connect demande une mise à jour avant toute lecture."
                else "Health Connect n’est pas disponible sur ce téléphone."
            SyncStage.NOT_CONNECTED -> "Rien n’est lu : aucune donnée de santé n’est autorisée."
            SyncStage.PERMISSION_LOST -> if (granted.isEmpty()) "Autorisations retirées : plus aucune donnée n’est lue."
                else "${lost.joinToString(", ") { inSentence(it.titleFr) }.replaceFirstChar { it.uppercase() }} : autorisation retirée, plus lu."
            SyncStage.READING -> "Lecture en cours…"
            SyncStage.AWAITING_YOU -> if (count > 0) "${items(count)} attendent votre confirmation." else "Un aperçu attend votre confirmation."
            SyncStage.INTERRUPTED -> "Dernière lecture interrompue" + (f.nextWindow?.let { " ; nouvel essai prévu ${whenFr(it, f.now, f.zone)}" } ?: "") + "."
            SyncStage.PAUSED -> "Lectures automatiques en pause : rien n’est relu sans vous."
            SyncStage.UP_TO_DATE -> "À jour" + (lastOk?.let { " · dernière lecture complète $it" } ?: "") + "."
            SyncStage.STALE -> f.lastSuccess?.let { "Aucune lecture réussie depuis ${sinceFr(it, f.now, f.zone)}." } ?: "Aucune lecture n’a encore abouti."
        }
        val detail = when (stage) {
            // Le lecteur automatique ne relit rien tant qu'un aperçu attend (connectors/HealthAutoReader : NEEDS_REVIEW) :
            // bêta 0.46, 49 éléments en attente depuis des jours, et Progrès « aucun repère cardio récent ».
            SyncStage.AWAITING_YOU -> if (f.autoEnabled) "Rien n’entre dans votre journal avant votre vérification, et les lectures automatiques attendent aussi : rien de nouveau n’est lu d’ici là."
                else "Rien n’entre dans votre journal avant que vous ayez vérifié l’aperçu."
            SyncStage.PAUSED -> if (granted.isNotEmpty()) "Les autorisations restent accordées ; vous pouvez lire à la main quand vous voulez." else null
            SyncStage.UP_TO_DATE -> f.nextWindow?.let { "Prochaine lecture souhaitée ${whenFr(it, f.now, f.zone)} ; Android peut la retarder pour la batterie." }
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
            // Une lecture a produit l'aperçu : elle a abouti ; ce qui manque, c'est votre confirmation.
            waiting -> (f.lastSuccess ?: f.lastAttempt)?.let { "aperçu lu ${whenFr(it, f.now, f.zone)}" } ?: "aperçu lu"
            lastOk != null -> "dernière complète $lastOk"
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
            }, if (waiting) SyncStepState.DONE else if (stage == SyncStage.READING) SyncStepState.WAITING else SyncStepState.WAITING),
            SyncStep("confirm", "Votre confirmation", "toujours demandée, jamais automatique", if (waiting) SyncStepState.CURRENT else SyncStepState.WAITING),
            SyncStep("journal", "Journal", "ce que vous avez confirmé ; révisions et corrections gardées",
                if (f.lastSuccess != null && !waiting && stage != SyncStage.READING) SyncStepState.DONE else SyncStepState.WAITING),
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
            "Aucun import n’est confirmé à votre place : chaque lecture passe par un aperçu.",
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
                SyncStage.UP_TO_DATE -> "Synchronisation à jour"
                SyncStage.READING -> "Lecture en cours"
                SyncStage.AWAITING_YOU -> if (count > 0) "${items(count)} à vérifier" else "Un aperçu à vérifier"
                SyncStage.STALE -> f.lastSuccess?.let { "Pas de lecture réussie depuis ${sinceFr(it, f.now, f.zone)}" } ?: "Aucune lecture réussie"
                SyncStage.INTERRUPTED -> "Dernière lecture interrompue"
                SyncStage.PERMISSION_LOST -> "Autorisation retirée"
                SyncStage.PAUSED -> "Lectures automatiques en pause"
                SyncStage.NOT_CONNECTED -> "Santé non connectée"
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
                f.error?.let { add(GlanceFact("error", "Erreur", it, alert = true)) }
            },
        )
        return SyncScene(stage, headline, detail, steps, facts, primary.takeIf { primaryFr != null }, primaryFr, never, stops, glance)
    }
}
