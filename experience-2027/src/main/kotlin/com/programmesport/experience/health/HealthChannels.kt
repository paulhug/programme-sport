package com.programmesport.experience.health

import com.programmesport.healtharchive.HealthImportRun
import com.programmesport.healtharchive.HealthImportStatus
import com.programmesport.healtharchive.PendingHealthImport
import com.programmesport.healtharchive.partial
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/*
 * L-CL-28 — CV-SANTE-4 à 11 sur la Santé v2 : ce qu'un canal (Samsung Health direct, Health Connect) a réellement lu,
 * conservé, laissé en attente ou échoué, et ce qui reste à relire, d'après le registre de rattrapage v2
 * ([BackfillLedger.ranges], [BackfillPlan.missing], échecs, période en attente) et les imports réels
 * ([HealthImportRun], [PendingHealthImport]). Aucune règle nouvelle : la scène dit, elle ne décide ni ne conserve.
 *
 * Vérités tenues ici :
 * - lecture lancée, lecture aboutie et données conservées sont trois faits distincts, datés séparément ;
 * - « conservé par la synchronisation à l'ouverture » n'est dit que pour un import de la sélection autorisée
 *   (`automatic` + `backfillSlice` dans sa requête) ; un import lancé à la main est dit « conservé après votre
 *   confirmation ». Ni « toujours automatique », ni « toujours manuelle » ;
 * - une période non relue n'est ni zéro, ni « aucune mesure », ni couverte, ni supprimée ; les plages confirmées
 *   disjointes restent disjointes ;
 * - « à jour » n'est dit que si rien ne reste à relire et que les derniers jours ont été relus récemment ;
 * - une lecture automatique ne demande aucun consentement : l'autorisation d'historique Health Connect n'est
 *   proposée que comme geste explicite.
 *
 * ## Adaptateur (app-ui, `HealthChannelFactsHost.kt`, sans effet de bord)
 *
 * [ChannelFacts] champ à champ : `plan` = `peekBackfillPlan(…)` (même calcul que `prepareBackfill(launch = false)`,
 * sans écrire le registre) ; `pending` = `HealthDataStore.pendingImports(source).firstOrNull()` (sans la mise en pause
 * de `loadPendingImport`) ; `runs` = `HealthDataStore.runs()` filtrés par `HealthImportIdentity.source` ; `anchor` =
 * `auto_last` / `hc_auto_last` ; `archiveLast` = `sourceBounds(source)?.second` ; `history` et `historyFloor` = la
 * permission `PERMISSION_READ_HEALTH_DATA_HISTORY` et `HealthSync.historyPermissionFloor` (Health Connect seulement).
 */

/** L'accès d'un canal tel que l'hôte l'a vérifié. [UNKNOWN] : la vérification a échoué (ce n'est pas un refus). */
enum class ChannelAccess { UNAVAILABLE, NEVER_GRANTED, GRANTED, REVOKED, UNKNOWN }

/** L'autorisation d'historique ancien (Health Connect) : accordée, demandable, absente de cette version, ou non vérifiable. */
enum class HistoryAccess2027 { GRANTED, REQUESTABLE, UNSUPPORTED, UNKNOWN }

/** Les gestes qu'un hôte sait réellement faire ; la scène ne propose que ceux de [ChannelFacts.supported]. */
enum class ChannelAction {
    SET_UP, GRANT, REVIEW, RESUME, RETRY_FAILED_TASKS, CANCEL_PENDING,
    READ_RECENT, READ_NEXT, READ_ALL_REMAINING, RETRY_PERIOD, STOP_AT, ALLOW_HISTORY,
}

data class ChannelFacts(
    val channel: BackfillChannel,
    val access: ChannelAccess,
    /** Début de la sélection de synchronisation à l'ouverture (`auto_choice` / `hc_auto_choice`) ; null : aucune. */
    val openingSyncFrom: LocalDate?,
    /** Plan de rattrapage v2 de cette sélection ; null sans sélection (aucun registre à lire). */
    val plan: BackfillPlan?,
    /** Premier import en attente de ce canal, tel que stocké. */
    val pending: PendingHealthImport?,
    /** Une lecture de ce canal tourne maintenant dans cet écran. */
    val readingNow: Boolean,
    /** Imports de ce canal, tous statuts. */
    val runs: List<HealthImportRun>,
    /** Repère `auto_last` / `hc_auto_last` brut ; seul le préfixe `confirmed:` date une confirmation. */
    val anchor: String?,
    /** Dernière mesure conservée reçue par ce canal ; null : aucune. */
    val archiveLast: Instant?,
    val now: Instant,
    val zone: ZoneId,
    val history: HistoryAccess2027? = null,
    /** Premier jour lisible sans l'autorisation d'historique (Health Connect) ; null : pas de limite connue. */
    val historyFloor: LocalDate? = null,
    /** Code de la dernière erreur d'action de l'écran (`HEALTH_PERMISSION_REVOKED`…), s'il y en a une. */
    val lastErrorCode: String? = null,
    val supported: Set<ChannelAction> = ChannelAction.entries.toSet() - ChannelAction.READ_ALL_REMAINING,
)

enum class ChannelState {
    UNAVAILABLE, NOT_CONNECTED, NEVER_READ, READING, AWAITING_REVIEW, PARTIAL, INTERRUPTED, DAMAGED,
    PERMISSION_REVOKED, STALE, KEPT, UP_TO_DATE,
}

/** Une période, bornes incluses, telle qu'elle se lit ; [kind] dit ce qu'elle est (couverte, à relire…). */
data class CoverageSpan(val from: LocalDate, val through: LocalDate, val kind: SpanKind, val textFr: String)

enum class SpanKind {
    /** Lue entièrement et conservée : une absence de mesure y est documentée. */
    COVERED,
    /** Pas encore relue : ni zéro, ni absence. */
    UNREAD,
    /** Avant la limite d'historique de Health Connect, sans l'autorisation. */
    NOT_AUTHORIZED,
    /** Lue, en attente de conservation ou de vérification. */
    PENDING,
    /** Rattrapage en échec sur cette période. */
    FAILED,
}

data class ChannelChoice(val action: ChannelAction, val labelFr: String, val noteFr: String? = null)

data class ChannelScene(
    val channel: BackfillChannel,
    val channelFr: String,
    val state: ChannelState,
    val tone: SyncTone,
    val titleFr: String,
    /** Une phrase, avec sa provenance. */
    val bodyFr: String,
    /** Toujours dans le même ordre : lecture lancée, résultat, conservation, puis ce qui est conservé et l'accès. */
    val facts: List<GlanceFact>,
    val primary: ChannelChoice?,
    val secondary: List<ChannelChoice>,
    /** Détails dépliables : plages lues, à relire, en attente, en échec — disjointes, dans l'ordre chronologique. */
    val spans: List<CoverageSpan>,
    val spansSummaryFr: String?,
    val notesFr: List<String>,
    /** TalkBack : le titre, la phrase et l'action principale. */
    val accessibilityFr: String,
)

object HealthChannels {
    private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)
    private val DAY_SHORT = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)

    const val UNREAD_FR = "Une période non relue n’est ni un zéro ni une absence : elle attend d’être lue."
    const val COVERED_FR = "Une période relue sans mesure est une absence documentée par une lecture complète."
    const val HISTORY_NOTE_FR = "Health Connect ne donne les jours de plus de 30 jours qu’avec l’autorisation d’historique. " +
        "Elle n’est jamais demandée par une lecture automatique."
    const val AUTO_KEPT_FR = "conservée par la synchronisation à l’ouverture, dans la sélection autorisée"
    const val MANUAL_KEPT_FR = "conservée après votre confirmation"

    fun channelFr(c: BackfillChannel) = when (c) {
        BackfillChannel.SAMSUNG_DIRECT -> "Samsung Health direct"
        BackfillChannel.HEALTH_CONNECT -> "Health Connect"
    }

    /** « 3 janvier 2024 » ; l'année tombe si elle est celle de [today]. */
    fun dayFr(d: LocalDate, today: LocalDate? = null): String = if (today != null && d.year == today.year) DAY_SHORT.format(d) else DAY.format(d)

    fun spanFr(from: LocalDate, through: LocalDate, today: LocalDate? = null): String = when {
        from == through -> "le ${dayFr(from, today)}"
        from.year == through.year && (today == null || through.year != today.year) -> "du ${DAY_SHORT.format(from)} au ${DAY.format(through)}"
        else -> "du ${dayFr(from, today)} au ${dayFr(through, today)}"
    }

    private fun Instant.ms() = toEpochMilli()
    private fun JsonObject.choice(): JsonObject = (this["hcChoice"] as? JsonObject) ?: this
    private fun JsonObject.flag(key: String) = (this[key] as? JsonPrimitive)?.booleanOrNull == true

    /** Import de la synchronisation à l'ouverture : sélection automatique et tranche du registre. */
    fun automatic(run: HealthImportRun): Boolean = run.request.choice().flag("automatic") && run.request.flag("backfillSlice")

    private fun finished(run: HealthImportRun): Instant? = (run.finishedAt ?: run.startedAt.takeIf { run.status == HealthImportStatus.CONFIRMED })
        ?.let { runCatching { Instant.parse(it) }.getOrNull() }

    private fun started(run: HealthImportRun): Instant? = runCatching { Instant.parse(run.startedAt) }.getOrNull()

    /** La lecture a abouti : pages complètes, en attente (REVIEW) ou conservées (CONFIRMED), sans tâche en échec. */
    private fun succeeded(run: HealthImportRun) = run.status in setOf(HealthImportStatus.REVIEW, HealthImportStatus.CONFIRMED) && !run.partial

    /** Les plages confirmées (disjointes), bornées à aujourd'hui, bornes incluses. */
    fun covered(plan: BackfillPlan, today: LocalDate): List<Pair<LocalDate, LocalDate>> = BackfillLedger.ranges(plan.cursor)
        .mapNotNull { r -> minOf(r.untilExclusive, today).takeIf { r.from < it }?.let { r.from to it.minusDays(1) } }

    /** Plages lues, à relire (coupées à la limite d'historique), en attente et en échec, dans l'ordre chronologique. */
    fun spans(f: ChannelFacts): List<CoverageSpan> {
        val plan = f.plan ?: return emptyList()
        val today = f.now.atZone(f.zone).toLocalDate()
        val floor = f.historyFloor?.takeIf { f.channel == BackfillChannel.HEALTH_CONNECT && f.history != HistoryAccess2027.GRANTED }
        val out = mutableListOf<CoverageSpan>()
        covered(plan, today).forEach { (a, b) -> out += CoverageSpan(a, b, SpanKind.COVERED, "Lu et conservé ${spanFr(a, b, today)}") }
        // Aujourd'hui n'est jamais dit couvert : il est relu à chaque ouverture, jusqu'à l'heure de lecture.
        val pendingRange = plan.cursor.pendingFrom?.let { a -> plan.cursor.pendingUntilExclusive?.let { a to it.minusDays(1) } }
        val failed = plan.cursor.failures
        plan.missing.forEach { gap ->
            val last = minOf(gap.untilExclusive.minusDays(1), today.minusDays(1))
            if (last < gap.from) return@forEach
            var start = gap.from
            if (floor != null && start < floor) {
                val end = minOf(last, floor.minusDays(1))
                out += CoverageSpan(start, end, SpanKind.NOT_AUTHORIZED, "Non lisible ${spanFr(start, end, today)} sans l’autorisation d’historique")
                start = floor
            }
            if (start > last) return@forEach
            val fail = failed.lastOrNull { it.from <= last && it.untilExclusive.minusDays(1) >= start }
            val inPending = pendingRange?.takeIf { (a, b) -> a <= last && b >= start }
            out += when {
                inPending != null -> CoverageSpan(start, last, SpanKind.PENDING, "Lu ${spanFr(start, last, today)}, en attente de conservation")
                fail != null -> CoverageSpan(start, last, SpanKind.FAILED, "Pas relu ${spanFr(start, last, today)} : ${causeFr(fail.code)} (${fail.attempts} essai${if (fail.attempts > 1) "s" else ""})")
                else -> CoverageSpan(start, last, SpanKind.UNREAD, "Reste à relire ${spanFr(start, last, today)}")
            }
        }
        return out.sortedBy { it.from }
    }

    fun causeFr(code: String): String = when (code) {
        "PERMISSION_REQUIRED" -> "autorisation absente"
        "HISTORY_PERMISSION" -> "autorisation d’historique absente"
        "PROVIDER_LIMIT" -> "limite de la source"
        "LOCAL_STORAGE_ERROR" -> "stockage local indisponible"
        else -> "lecture temporairement indisponible"
    }

    /** Le code d'erreur d'une action, en cause courte ; null : code inconnu. */
    fun errorFr(code: String?): String? = when (code) {
        null -> null
        "HEALTH_PERMISSION_REQUIRED", "HEALTH_PERMISSION_REVOKED", "SAMSUNG_PERMISSION_REQUIRED", "SAMSUNG_PERMISSION_REVOKED" -> "autorisation absente ou retirée"
        "HEALTH_HISTORY_PERMISSION_REQUIRED" -> "autorisation d’historique absente"
        "HEALTH_CHANGE_TOKEN_EXPIRED" -> "suivi des changements expiré"
        "HEALTH_CHANGE_CHECKPOINT_CONFLICT" -> "le suivi a changé pendant la lecture"
        "HEALTH_IMPORT_STORAGE_LIMIT", "LOCAL_STORAGE_ERROR" -> "stockage local indisponible"
        else -> "lecture ou stockage indisponible"
    }

    fun scene(f: ChannelFacts): ChannelScene {
        val name = channelFr(f.channel)
        val today = f.now.atZone(f.zone).toLocalDate()
        val now = f.now.ms()
        fun at(i: Instant) = HealthSync.whenFr(i.ms(), now, f.zone)
        fun ago(i: Instant) = HealthSync.agoFr(i.ms(), now, f.zone)
        val runs = f.runs.sortedByDescending { started(it) ?: Instant.EPOCH }
        val last = runs.firstOrNull { it.status != HealthImportStatus.CANCELLED } ?: runs.firstOrNull()
        val kept = runs.filter { it.status == HealthImportStatus.CONFIRMED }.maxByOrNull { finished(it) ?: Instant.EPOCH }
        val lastSuccess = runs.filter(::succeeded).mapNotNull(::finished).maxOrNull()
        val pendingRun = f.pending?.run
        val spans = spans(f)
        val unread = spans.filter { it.kind == SpanKind.UNREAD }
        val blocked = spans.filter { it.kind == SpanKind.FAILED }
        val recentUntil = f.plan?.cursor?.recentUntil
        val recentFresh = recentUntil != null && Duration.between(recentUntil, f.now) < Duration.ofMillis(HealthSync.STALE_AFTER_MS)
        val revoked = f.access == ChannelAccess.REVOKED || f.lastErrorCode in setOf("HEALTH_PERMISSION_REVOKED", "SAMSUNG_PERMISSION_REVOKED")
        val stale = f.archiveLast != null && (lastSuccess == null || Duration.between(lastSuccess, f.now) > Duration.ofMillis(HealthSync.STALE_AFTER_MS))

        val state = when {
            f.access == ChannelAccess.UNAVAILABLE -> ChannelState.UNAVAILABLE
            f.readingNow -> ChannelState.READING
            f.pending != null && (f.pending.problem != null || pendingRun == null) -> ChannelState.DAMAGED
            pendingRun?.status == HealthImportStatus.REVIEW && pendingRun.partial -> ChannelState.PARTIAL
            pendingRun?.status == HealthImportStatus.REVIEW -> ChannelState.AWAITING_REVIEW
            pendingRun != null -> ChannelState.INTERRUPTED
            revoked -> ChannelState.PERMISSION_REVOKED
            f.access != ChannelAccess.GRANTED && runs.isEmpty() && f.archiveLast == null && f.openingSyncFrom == null -> ChannelState.NOT_CONNECTED
            f.lastErrorCode != null -> ChannelState.INTERRUPTED
            stale -> ChannelState.STALE
            kept != null && unread.isEmpty() && blocked.isEmpty() && f.plan != null && recentFresh -> ChannelState.UP_TO_DATE
            kept != null || f.archiveLast != null -> ChannelState.KEPT
            f.access == ChannelAccess.GRANTED -> ChannelState.NEVER_READ
            else -> ChannelState.NOT_CONNECTED
        }
        val keptAuto = kept?.let(::automatic) == true
        val keptAt = kept?.let(::finished)

        val title = when (state) {
            ChannelState.UNAVAILABLE -> "$name indisponible sur ce téléphone"
            ChannelState.NOT_CONNECTED -> if (f.access == ChannelAccess.NEVER_GRANTED) "$name non connecté" else "Rien n’est encore lu par ce canal"
            ChannelState.NEVER_READ -> "Autorisé · rien n’est encore lu"
            ChannelState.READING -> "Lecture en cours"
            ChannelState.AWAITING_REVIEW -> "Lecture réussie · à vérifier"
            ChannelState.PARTIAL -> "Lecture partielle · à vérifier"
            ChannelState.INTERRUPTED -> "Lecture interrompue"
            ChannelState.DAMAGED -> "Import en attente illisible"
            ChannelState.PERMISSION_REVOKED -> "Autorisation retirée"
            ChannelState.STALE -> lastSuccess?.let { "Pas de lecture réussie ${sinceFr(it, f)}" } ?: "Aucune lecture réussie"
            ChannelState.KEPT, ChannelState.UP_TO_DATE -> when {
                keptAt == null -> "Données conservées"
                keptAuto -> "Conservé automatiquement ${ago(keptAt)}"
                else -> "Conservé après confirmation ${ago(keptAt)}"
            }
        }
        val pendingSpan = pendingRun?.request?.choice()?.let { c ->
            val a = (c["from"] as? JsonPrimitive)?.content?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val b = (c["until"] as? JsonPrimitive)?.content?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (a != null && b != null && a < b) spanFr(a, minOf(b.minusDays(1), today), today) else null
        }
        val body = when (state) {
            ChannelState.UNAVAILABLE -> "Rien n’est lu par ce canal. Les données déjà conservées restent consultables."
            ChannelState.NOT_CONNECTED -> "Aucune donnée n’est lue par $name tant que vous ne l’autorisez pas."
            ChannelState.NEVER_READ -> "L’accès est accordé, mais aucune lecture n’a encore abouti. Aucune période n’est couverte."
            ChannelState.READING -> "Les pages sont lues et chiffrées sur ce téléphone. Rien n’entre dans votre journal pendant la lecture."
            ChannelState.AWAITING_REVIEW -> "Toutes les pages${pendingSpan?.let { " ($it)" } ?: ""} sont lues. Rien n’entre dans votre journal avant votre vérification."
            ChannelState.PARTIAL -> "Une partie des tâches a échoué${pendingSpan?.let { " ($it)" } ?: ""}. Vous pouvez réessayer ces tâches, ou conserver ce qui a été lu ; la période ne sera pas dite couverte."
            ChannelState.INTERRUPTED -> if (pendingRun != null) "La lecture${pendingSpan?.let { " ($it)" } ?: ""} s’est arrêtée avant la fin. Les pages lues sont gardées chiffrées ; reprenez-la."
                else "Dernière action en échec : ${errorFr(f.lastErrorCode)}. Les données déjà conservées sont intactes."
            ChannelState.DAMAGED -> "Cet import ne peut être ni repris ni confirmé en sécurité. Annulez-le seul ; les données conservées restent intactes."
            ChannelState.PERMISSION_REVOKED -> "$name ne peut plus être lu. Les données déjà conservées restent dans votre journal."
            ChannelState.STALE -> "Vos données conservées${f.archiveLast?.let { " (dernière mesure : ${dayFr(it.atZone(f.zone).toLocalDate(), today)})" } ?: ""} restent consultables ; rien de plus récent n’a été lu."
            ChannelState.UP_TO_DATE -> "Toute la période choisie est relue ; les derniers jours le sont à chaque ouverture."
            ChannelState.KEPT -> when {
                unread.isNotEmpty() -> "${unread.size} période${if (unread.size > 1) "s restent" else " reste"} à relire."
                blocked.isNotEmpty() -> "Le rattrapage est arrêté sur ${blocked.size} période${if (blocked.size > 1) "s" else ""} ; vos données récentes continuent d’être lues."
                f.plan == null -> "Aucune synchronisation à l’ouverture : seuls les imports que vous lancez sont lus."
                else -> "Les derniers jours n’ont pas été relus récemment."
            }
        }

        val facts = buildList {
            add(GlanceFact("started", "Lecture lancée", last?.let { started(it) }?.let(::at) ?: "aucune"))
            add(GlanceFact("result", "Résultat", when {
                state == ChannelState.READING -> "en cours"
                last == null -> "aucune lecture"
                last.status == HealthImportStatus.CANCELLED -> "annulée"
                last.partial -> "partielle : ${last.records} enregistrements, tâches en échec"
                last.status in setOf(HealthImportStatus.READING, HealthImportStatus.PAUSED) -> "interrompue : ${last.records} enregistrements lus"
                else -> "réussie" + (finished(last)?.let { " ${at(it)}" } ?: "")
            }, alert = last != null && (last.partial || last.status == HealthImportStatus.PAUSED)))
            add(GlanceFact("kept", "Conservation", when {
                last == null -> "rien"
                last.status == HealthImportStatus.CONFIRMED && automatic(last) -> AUTO_KEPT_FR
                last.status == HealthImportStatus.CONFIRMED -> MANUAL_KEPT_FR
                last.status == HealthImportStatus.REVIEW -> "en attente de votre vérification"
                else -> "rien de conservé par cette lecture"
            }))
            if (kept != null && kept.id != last?.id) keptAt?.let { add(GlanceFact("last-kept", "Dernière conservation", "${at(it)}, ${if (keptAuto) AUTO_KEPT_FR else MANUAL_KEPT_FR}")) }
            add(GlanceFact("archive", "Mesures conservées", f.archiveLast?.let { "jusqu’au ${dayFr(it.atZone(f.zone).toLocalDate(), today)}" } ?: "aucune"))
            add(GlanceFact("access", "Autorisation", when (f.access) {
                ChannelAccess.GRANTED -> "accordée"
                ChannelAccess.REVOKED -> "retirée"
                ChannelAccess.NEVER_GRANTED -> "non accordée"
                ChannelAccess.UNAVAILABLE -> "canal indisponible"
                ChannelAccess.UNKNOWN -> "non vérifiable pour l’instant"
            }, alert = revoked))
            add(GlanceFact("opening", "Synchronisation à l’ouverture", f.openingSyncFrom?.let { "autorisée depuis le ${dayFr(it, today)}" } ?: "non autorisée"))
        }

        val can = f.supported
        val idle = !f.readingNow && f.pending == null
        val next = f.plan?.request?.takeIf { idle && state != ChannelState.PERMISSION_REVOKED }
        val nextSpan = next?.let { spanFr(it.from, minOf(it.untilExclusive.minusDays(1), today), today) }
        val readNext = next?.let {
            if (f.plan.kind == BackfillKind.FRESHNESS) ChannelChoice(ChannelAction.READ_RECENT, "Relire les derniers jours", "Entre dans votre journal sans nouvel aperçu, comme la synchronisation que vous avez autorisée.")
            else ChannelChoice(ChannelAction.READ_NEXT, "Lire la prochaine période ($nextSpan)", "Entre dans votre journal sans nouvel aperçu, comme la synchronisation que vous avez autorisée.")
        }
        val stopped = blocked.lastOrNull()
        val notAuthorized = spans.any { it.kind == SpanKind.NOT_AUTHORIZED }
        val all = buildList {
            when (state) {
                ChannelState.NOT_CONNECTED, ChannelState.NEVER_READ -> if (state == ChannelState.NOT_CONNECTED) add(ChannelChoice(ChannelAction.SET_UP, "Choisir les données à lire"))
                ChannelState.PERMISSION_REVOKED -> add(ChannelChoice(ChannelAction.GRANT, "Revoir les autorisations"))
                ChannelState.AWAITING_REVIEW -> add(ChannelChoice(ChannelAction.REVIEW, "Vérifier l’aperçu"))
                ChannelState.PARTIAL -> { add(ChannelChoice(ChannelAction.REVIEW, "Vérifier l’import partiel")); add(ChannelChoice(ChannelAction.RETRY_FAILED_TASKS, "Réessayer les tâches en échec")) }
                ChannelState.INTERRUPTED -> if (pendingRun != null) add(ChannelChoice(ChannelAction.RESUME, "Reprendre la lecture"))
                ChannelState.DAMAGED -> add(ChannelChoice(ChannelAction.CANCEL_PENDING, "Annuler cet import en attente"))
                else -> Unit
            }
            if (f.pending != null && state != ChannelState.DAMAGED) add(ChannelChoice(ChannelAction.CANCEL_PENDING, "Annuler cet import en attente"))
            if (stopped != null && idle) {
                add(ChannelChoice(ChannelAction.RETRY_PERIOD, "Réessayer ${spanFr(stopped.from, stopped.through, today)}"))
                add(ChannelChoice(ChannelAction.STOP_AT, "Arrêter le rattrapage au ${dayFr(stopped.through.plusDays(1), today)}"))
            }
            readNext?.let(::add)
            if (idle && unread.size > 1) add(ChannelChoice(ChannelAction.READ_ALL_REMAINING,
                "Lire les périodes restantes (${unread.size})", "Les pages sont lues à la suite, puis un seul aperçu à vérifier."))
            if (f.channel == BackfillChannel.HEALTH_CONNECT && notAuthorized && f.history == HistoryAccess2027.REQUESTABLE)
                add(ChannelChoice(ChannelAction.ALLOW_HISTORY, "Autoriser l’historique ancien", "Une demande Health Connect, seulement quand vous la lancez."))
        }.filter { it.action in can }.distinctBy { it.action }
        val primary = all.firstOrNull()
        val notes = buildList {
            if (unread.isNotEmpty() || spans.any { it.kind == SpanKind.FAILED }) add(UNREAD_FR)
            if (spans.any { it.kind == SpanKind.COVERED }) add(COVERED_FR)
            if (notAuthorized) add(if (f.history == HistoryAccess2027.UNSUPPORTED) "Cette version de Health Connect ne donne pas l’historique de plus de 30 jours." else HISTORY_NOTE_FR)
            recentUntil?.let { add("Derniers jours relus jusqu’au ${dayFr(it.atZone(f.zone).toLocalDate(), today)} à ${it.atZone(f.zone).toLocalTime().withSecond(0).withNano(0)}.") }
        }
        val counts = SpanKind.entries.associateWith { k -> spans.count { it.kind == k } }
        val summary = if (spans.isEmpty()) null else listOfNotNull(
            counts.getValue(SpanKind.COVERED).takeIf { it > 0 }?.let { "$it plage${if (it > 1) "s" else ""} lue${if (it > 1) "s" else ""}" },
            counts.getValue(SpanKind.UNREAD).takeIf { it > 0 }?.let { "$it à relire" },
            counts.getValue(SpanKind.PENDING).takeIf { it > 0 }?.let { "$it en attente" },
            counts.getValue(SpanKind.FAILED).takeIf { it > 0 }?.let { "$it en échec" },
            counts.getValue(SpanKind.NOT_AUTHORIZED).takeIf { it > 0 }?.let { "$it non lisible" },
        ).joinToString(" · ")
        val tone = when (state) {
            ChannelState.UP_TO_DATE, ChannelState.KEPT -> if (unread.isEmpty() && blocked.isEmpty()) SyncTone.OK else SyncTone.ACTION
            ChannelState.READING -> SyncTone.BUSY
            ChannelState.AWAITING_REVIEW, ChannelState.PARTIAL -> SyncTone.ACTION
            ChannelState.INTERRUPTED, ChannelState.DAMAGED, ChannelState.PERMISSION_REVOKED, ChannelState.STALE -> SyncTone.PROBLEM
            ChannelState.UNAVAILABLE, ChannelState.NOT_CONNECTED, ChannelState.NEVER_READ -> SyncTone.OFF
        }
        return ChannelScene(f.channel, name, state, tone, title, body, facts, primary, all.drop(1), spans, summary, notes,
            listOfNotNull("$name : $title", body, primary?.labelFr?.let { "Action : $it" }).joinToString(" ") { it.trimEnd('.') + "." })
    }

    private fun sinceFr(at: Instant, f: ChannelFacts): String {
        val days = ChronoUnit.DAYS.between(at.atZone(f.zone).toLocalDate(), f.now.atZone(f.zone).toLocalDate())
        return if (days >= 2) "depuis $days jours" else "depuis ${HealthSync.whenFr(at.toEpochMilli(), f.now.toEpochMilli(), f.zone)}"
    }

    /** Une ligne par canal, pour « Données et sources » : les dates de chaque canal restent les siennes. */
    fun overviewFr(scenes: List<ChannelScene>): List<String> = scenes.map { "${it.channelFr} · ${it.titleFr}" }
}
