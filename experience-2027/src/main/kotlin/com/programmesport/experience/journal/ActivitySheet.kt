package com.programmesport.experience.journal

import com.programmesport.experience.outdoor.OutdoorScenes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * La fiche canonique d'une activité, en lecture (décisions CV-JOURNAL-5 et CV-JOURNAL-7, convergence du 18 octobre 2026 ;
 * OUTDOOR-JOURNAL-EXPERIENCE §1.4, §4 et §6). Une seule fiche pour toute ouverture « voir » : reçu « Ajoutée au journal
 * sportif · Voir l'activité », Aujourd'hui, Progrès, Coach, recherche, journal. Avant elle, le reçu ouvrait le formulaire
 * de correction (`ActivityForm`, seul bouton plein « Enregistrer ») et Progrès une autre fiche, sans la trace.
 *
 * Pour une sortie Outdoor, dans l'ordre : « Sortie et sources » ; sport et date locale ; état ([JournalStatus]) ; puces de
 * provenance (une par champ venu d'ailleurs, jamais `source.name`) ; « Distance mesurée » ; durées ([ActivityDurations],
 * CW-CODEX-001) ; ligne de trace ; « Corriger les informations » et « Retirer du journal sportif ». Rien n'est écrit depuis
 * la fiche : le retrait passe par sa confirmation, la correction ouvre le formulaire.
 *
 * ## Adaptateur Work / Codex (CW-OUTDOOR-006, CW-CODEX-001)
 *
 * [ActivitySheetInput2027] depuis `Activity` (#99 et suivants), champ à champ :
 *  - `sportId` = `activity.sport` (nom par [SportNames], jamais l'identifiant) ;
 *  - `startUtcMillis` = `activity.at` ; `zone` = `ActivityCivilTime.zone(activity)` ; `zoneContextFr` =
 *    `ActivityCivilTime.context(activity).ifBlank { null }` (CV-JOURNAL-3, déjà reçu par Codex : rien n'est recalculé ici) ;
 *  - `outdoor` = `activity.sources.any { it.recordId?.startsWith("outdoor:") == true }` ;
 *  - `distanceM` = `activity.distanceM` ; `distanceDeclared` = `activity.fieldSources["distanceM"]?.origin == Origin.MANUAL` ;
 *  - `elapsedS` = `activity.duration` ; `activeS` = `activity.activeDuration` ; `durationCase` = le cas du verdict
 *    `ActiveDuration.verdict(activity)` exposé en énumération (CW-CODEX-001), `UNDOCUMENTED` si
 *    `activeDuration == null && effortContinuity == PAR_DEFAULT` ;
 *  - `provenance` : une [FieldProvenance2027] par entrée de `activity.fieldSources` dont le champ est connu de [SheetField2027]
 *    (`"sport"`, `"distanceM"`, `"duration"`, `"activeDuration"`, `"rpe"`, `"carriedKg"` ; `zone`, `at`, `effortContinuity`
 *    restent au diagnostic). [SourceKind2027] se lit de `Source.origin` et `Source.recordId`, jamais de `Source.name` :
 *    `recordId` « outdoor:… » → `GPS_TRACE` ; `Origin.MANUAL` → `MANUAL` ; `Origin.ASSISTANT` → `ASSISTANT` ; un import
 *    Health Connect → `HEALTH_CONNECT` avec `appFr` = nom de l'application en clair (`sourceAppFr`, « Samsung Santé ») ;
 *    sinon `UNKNOWN`. Le type d'une sortie Outdoor sans correction manuelle est `USER_CHOICE` (« Type · votre choix ») ;
 *  - `status` = [JournalStatusInput2027] (voir [JournalStatus]) ;
 *  - `trace` : `hasTrace(id)` → `true` [TraceState2027.PRESENT], `false` [TraceState2027.ABSENT], exception
 *    [TraceState2027.UNREADABLE], en attente [TraceState2027.CHECKING] ;
 *  - `corrected` = `activity.corrected` ; `removable` = l'hôte sait retirer cette activité du journal.
 *
 * Gestes ([SheetIntent2027]) : `OpenTrace` → carte de la trace (CW-OUTDOOR-009, retour à la fiche) ; `RestoreTrace` →
 * restauration d'un fichier .psoutdoor (CV-JOURNAL-10) ; `Correct` → `ActivityForm` ; `Remove` → retrait du journal,
 * **émis seulement après la confirmation** [ActivitySheetScene2027.removeConfirm].
 */

enum class SheetField2027 { SPORT, DISTANCE, TOTAL_DURATION, ACTIVE_DURATION, EFFORT, CARRIED_LOAD }

enum class SourceKind2027 { GPS_TRACE, HEALTH_CONNECT, WATCH, MANUAL, ASSISTANT, USER_CHOICE, UNKNOWN }

data class FieldProvenance2027(val field: SheetField2027, val source: SourceKind2027, val appFr: String? = null)

enum class TraceState2027 { PRESENT, ABSENT, UNREADABLE, CHECKING }

data class ActivitySheetInput2027(
    val sportId: String?,
    val startUtcMillis: Long,
    val zone: ZoneId,
    val zoneContextFr: String? = null,
    val outdoor: Boolean,
    val distanceM: Double?,
    val distanceDeclared: Boolean = false,
    val elapsedS: Long?,
    val activeS: Long?,
    val durationCase: ActivityDurations.Case,
    val provenance: List<FieldProvenance2027> = emptyList(),
    val status: JournalStatusInput2027 = JournalStatusInput2027(outdoor),
    val trace: TraceState2027 = TraceState2027.CHECKING,
    val corrected: Boolean = false,
    val removable: Boolean = true,
)

sealed interface SheetIntent2027 {
    data object OpenTrace : SheetIntent2027
    data object RestoreTrace : SheetIntent2027
    data object Correct : SheetIntent2027
    data object Remove : SheetIntent2027
}

/** La ligne de trace : un libellé, sa phrase, et l'action quand il y en a une. */
data class TraceLine2027(val labelFr: String, val noteFr: String?, val actionFr: String?, val intent: SheetIntent2027?)

data class SheetConfirm2027(val titleFr: String, val bodyFr: String, val confirmFr: String, val cancelFr: String)

data class ActivitySheetScene2027(
    val titleFr: String,
    val sportFr: String,
    /** « sam. 18 oct., 07:42 », suivi de « · heure de Paris » seulement hors du fuseau courant. */
    val dateFr: String,
    val correctedFr: String?,
    val status: JournalStatus2027,
    /** « Distance · trace GPS », « Type · votre choix » ; vide : rien n'est venu d'ailleurs. */
    val provenanceFr: List<String>,
    val distanceLabelFr: String,
    val distanceFr: String,
    val durations: ActivityDurations.Lines,
    /** Null hors Outdoor. */
    val trace: TraceLine2027?,
    val correctFr: String,
    /** Null : l'hôte ne propose pas de retrait depuis cette fiche. */
    val removeFr: String?,
    val removeNoteFr: String?,
    val removeConfirm: SheetConfirm2027?,
    /** Le reçu, après le retrait confirmé et réussi. */
    val removedReceiptFr: String?,
)

object ActivitySheet {
    const val OUTDOOR_TITLE_FR = "Sortie et sources"
    /** Titre actuel de Work pour une séance, inchangé. */
    const val SESSION_TITLE_FR = "Séance et sources"
    const val CORRECTED_FR = "Corrigée après enregistrement"
    const val CORRECT_FR = "Corriger les informations"
    const val REMOVE_FR = "Retirer du journal sportif"

    const val TRACE_PRESENT_FR = "Consulter la trace GPS"
    const val TRACE_ABSENT_FR = "Trace GPS absente de cet appareil"
    const val TRACE_ABSENT_NOTE_FR = "Supprimée, ou pas encore restaurée depuis son fichier de sauvegarde. L'activité reste dans votre journal."
    const val TRACE_RESTORE_FR = "Restaurer une trace"
    const val TRACE_UNREADABLE_FR = "Trace illisible sur cet appareil : rien n'a été modifié."
    /** Libellé de Work pendant la lecture, inchangé. */
    const val TRACE_CHECKING_FR = "Vérification de la trace GPS…"

    private val DATE = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.FRANCE)

    /** « sam. 18 oct., 07:42 » : jour et heure locaux, jamais un instant ISO. */
    fun dateFr(utcMillis: Long, zone: ZoneId): String = DATE.format(Instant.ofEpochMilli(utcMillis).atZone(zone))

    fun fieldFr(f: SheetField2027): String = when (f) {
        SheetField2027.SPORT -> "Type"
        SheetField2027.DISTANCE -> "Distance"
        SheetField2027.TOTAL_DURATION -> "Durée totale"
        SheetField2027.ACTIVE_DURATION -> "Durée active"
        SheetField2027.EFFORT -> "Effort déclaré"
        SheetField2027.CARRIED_LOAD -> "Charge portée"
    }

    /** Le nom d'une source en clair, en tête de ligne (CW-CODEX-001). */
    fun sourceFr(kind: SourceKind2027, appFr: String? = null): String = when (kind) {
        SourceKind2027.GPS_TRACE -> "Trace GPS"
        SourceKind2027.HEALTH_CONNECT -> appFr?.trim()?.takeIf { it.isNotEmpty() }?.let { "$it via Health Connect" } ?: "Health Connect"
        SourceKind2027.WATCH -> "Montre"
        SourceKind2027.MANUAL -> "Saisie manuelle"
        SourceKind2027.ASSISTANT -> "Déclaré via l'Assistant"
        SourceKind2027.USER_CHOICE -> "Votre choix"
        SourceKind2027.UNKNOWN -> "Source non précisée"
    }

    /** Une puce : « Distance · trace GPS », « Fréquence cardiaque · Samsung Santé », « Type · votre choix » (§4). */
    fun chipFr(p: FieldProvenance2027): String {
        val source = when (p.source) {
            SourceKind2027.HEALTH_CONNECT -> p.appFr?.trim()?.takeIf { it.isNotEmpty() } ?: "Health Connect"
            SourceKind2027.GPS_TRACE -> "trace GPS"
            SourceKind2027.ASSISTANT -> "déclaré via l'Assistant"
            else -> sourceFr(p.source).replaceFirstChar { it.lowercase(Locale.FRANCE) }
        }
        return "${fieldFr(p.field)} · $source"
    }

    fun scene(input: ActivitySheetInput2027): ActivitySheetScene2027 {
        val outdoor = input.outdoor
        val status = JournalStatus.of(input.status)
        val chips = input.provenance.distinctBy { it.field }.sortedBy { it.field.ordinal }.map(::chipFr)
        val measured = outdoor && !input.distanceDeclared
        val traceKept = input.trace == TraceState2027.PRESENT
        val trace = if (!outdoor) null else when (input.trace) {
            TraceState2027.PRESENT -> TraceLine2027(TRACE_PRESENT_FR, null, TRACE_PRESENT_FR, SheetIntent2027.OpenTrace)
            TraceState2027.ABSENT -> TraceLine2027(TRACE_ABSENT_FR, TRACE_ABSENT_NOTE_FR, TRACE_RESTORE_FR, SheetIntent2027.RestoreTrace)
            TraceState2027.UNREADABLE -> TraceLine2027(TRACE_UNREADABLE_FR, null, null, null)
            TraceState2027.CHECKING -> TraceLine2027(TRACE_CHECKING_FR, null, null, null)
        }
        val removable = outdoor && input.removable
        return ActivitySheetScene2027(
            titleFr = if (outdoor) OUTDOOR_TITLE_FR else SESSION_TITLE_FR,
            sportFr = SportNames.fr(input.sportId),
            dateFr = dateFr(input.startUtcMillis, input.zone) + (input.zoneContextFr?.trim()?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""),
            correctedFr = CORRECTED_FR.takeIf { input.corrected },
            status = status,
            provenanceFr = chips,
            distanceLabelFr = if (measured) "Distance mesurée" else "Distance",
            distanceFr = input.distanceM?.takeIf { it.isFinite() && it > 0 }?.let(OutdoorScenes::km) ?: if (measured) "Non mesurée" else "Non renseignée",
            durations = ActivityDurations.lines(input.elapsedS, input.activeS, input.durationCase),
            trace = trace,
            correctFr = CORRECT_FR,
            removeFr = REMOVE_FR.takeIf { removable },
            // Le sous-texte décidé ne vaut que si la trace est bien là ; sinon, la phrase conditionnée de Work (`Forms.kt`).
            removeNoteFr = if (!removable) null else if (traceKept) "La trace GPS reste sur l'appareil." else "Le retrait ne supprime aucune trace GPS.",
            removeConfirm = if (!removable) null else SheetConfirm2027(
                titleFr = "Retirer cette sortie du journal sportif ?",
                bodyFr = if (traceKept) "Elle ne comptera plus dans Progrès ni pour le Coach. La trace GPS reste sur l'appareil, mais cette sortie ne pourra plus être ajoutée de nouveau au journal."
                else "Elle ne comptera plus dans Progrès ni pour le Coach, et ne pourra plus être ajoutée de nouveau au journal. Le retrait ne supprime aucune trace GPS.",
                confirmFr = "Retirer", cancelFr = "Annuler",
            ),
            removedReceiptFr = if (!removable) null else if (traceKept) "Sortie retirée du journal sportif. La trace GPS est conservée." else "Sortie retirée du journal sportif.",
        )
    }
}
