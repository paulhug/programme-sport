package com.programmesport.experience.health

import com.programmesport.healtharchive.HealthImportStatus
import java.time.Instant

/*
 * P1-2 (bêta 0.46, B28 à B30) — « Données et sources », dit à partir des faits que l'hôte possède déjà : la scène de
 * synchronisation Health Connect ([SyncScene]), les bilans locaux des deux canaux d'archive (Samsung direct, Health
 * Connect) et le nombre d'activités venues d'un fichier. Rien n'est lu ici, rien n'est demandé à une source.
 *
 * Quatre règles, chacune vérifiée par `HealthSources2027Test` :
 *  - une tentative récente ne cache jamais une lecture réussie plus ancienne : les deux sont dites ;
 *  - une autorisation n'est pas une lecture : le nombre de catégories autorisées est une ligne à part ;
 *  - une archive importée n'est pas une source synchronisée : les fichiers ont leur propre rangée, sans « à jour » ;
 *  - Samsung direct, Health Connect, TCX et GPX restent nommés séparément.
 */

/** Un essai d'import d'archive, réduit à ce que la page affiche. */
data class ArchiveAttempt(
    val startedAt: Instant?,
    val finishedAt: Instant?,
    val status: HealthImportStatus,
    val partial: Boolean,
    val records: Int,
) {
    /** La fin des pages lues, ou le départ quand la fin n'est pas consignée. */
    val at: Instant? get() = finishedAt ?: startedAt
}

/** Ce qui attend dans un canal : mêmes cas, même ordre que la carte d'archive existante. */
enum class ArchivePending { PROBLEM, PARTIAL, REVIEW, INTERRUPTED }

data class ArchiveChannelFacts(
    val latest: ArchiveAttempt?,
    val lastConfirmed: ArchiveAttempt?,
    val pending: ArchivePending?,
    val pendingCount: Int,
)

/** L'état des bilans locaux : tant qu'ils ne sont pas lus, aucune absence n'en est déduite. */
enum class ArchiveRead { LOADING, FAILED, READY }

data class SourcesFacts(
    val sync: SyncFacts,
    val scene: SyncScene,
    val archive: ArchiveRead,
    val samsung: ArchiveChannelFacts?,
    val healthConnect: ArchiveChannelFacts?,
    /** La lecture directe Samsung est compilée dans cette version. */
    val samsungInBuild: Boolean,
    /** Activités du journal venues d'un fichier TCX (domaine « fichier utilisateur »). */
    val fileActivities: Int,
)

enum class SourceKey { SAMSUNG_DIRECT, HEALTH_CONNECT, FILES }

/** L'action principale de la page : une seule, selon l'état. */
enum class HubAction { SYNC, OPEN_SAMSUNG, OPEN_HEALTH_CONNECT_ARCHIVE }

data class SourceLine(val textFr: String, val alert: Boolean = false)

data class SourceRow(
    val key: SourceKey,
    val titleFr: String,
    /** « Données confirmées », « Confirmation attendue », « Absent de cette version »… */
    val stateFr: String,
    val tone: SyncTone,
    val lines: List<SourceLine>,
    val spokenFr: String,
)

data class SourcesHub(
    val tone: SyncTone,
    val headlineFr: String,
    /** « Samsung direct · hier à 23:04 » ; null : aucune lecture réussie connue sur cet appareil. */
    val lastSuccessFr: String?,
    /** Une tentative plus récente que la dernière réussite, avec son issue ; null : rien de plus récent. */
    val lastAttemptFr: String?,
    val attemptAlert: Boolean,
    val action: HubAction?,
    val actionFr: String?,
    /** Quand [action] vaut [HubAction.SYNC] : l'action de la scène Health Connect à exécuter. */
    val syncAction: SyncAction?,
    val sources: List<SourceRow>,
    /** Une lecture locale inachevée ne prouve jamais l'absence de lecture réussie. */
    val archiveRead: ArchiveRead = ArchiveRead.READY,
)

object HealthSources2027 {
    const val SAMSUNG_FR = "Samsung Health direct"
    const val HEALTH_CONNECT_FR = "Health Connect"
    const val FILES_FR = "Fichiers TCX et GPX"
    const val RULES_FR = "Une autorisation accordée ne prouve pas une lecture. Un fichier importé n’est pas une source " +
        "synchronisée : il n’est jamais relu ensuite."

    private fun short(key: SourceKey) = when (key) {
        SourceKey.SAMSUNG_DIRECT -> "Samsung direct"
        SourceKey.HEALTH_CONNECT -> "Health Connect"
        SourceKey.FILES -> "Fichier"
    }

    private data class Moment(val key: SourceKey, val at: Long, val whatFr: String, val alert: Boolean)

    fun of(f: SourcesFacts): SourcesHub {
        val now = f.sync.now
        val zone = f.sync.zone
        fun ago(at: Long) = HealthSync.agoFr(at, now, zone)
        val ready = f.archive == ArchiveRead.READY
        val samsung = f.samsung.takeIf { ready && f.samsungInBuild }
        val hc = f.healthConnect.takeIf { ready }

        // Réussites et tentatives de tous les canaux, comparées sur la même échelle.
        val successes = buildList {
            samsung?.lastConfirmed?.at?.let { add(Moment(SourceKey.SAMSUNG_DIRECT, it.toEpochMilli(), "lecture confirmée", false)) }
            hc?.lastConfirmed?.at?.let { add(Moment(SourceKey.HEALTH_CONNECT, it.toEpochMilli(), "lecture confirmée", false)) }
            f.sync.lastSuccess?.let { add(Moment(SourceKey.HEALTH_CONNECT, it, "lecture automatique", false)) }
        }
        val attempts = buildList {
            samsung?.latest?.takeIf { it != samsung.lastConfirmed }?.let { a ->
                a.startedAt?.let { add(Moment(SourceKey.SAMSUNG_DIRECT, it.toEpochMilli(), outcomeFr(a), alertOf(a))) }
            }
            hc?.latest?.takeIf { it != hc.lastConfirmed }?.let { a ->
                a.startedAt?.let { add(Moment(SourceKey.HEALTH_CONNECT, it.toEpochMilli(), outcomeFr(a), alertOf(a))) }
            }
            val auto = f.sync.lastAttempt
            if (auto != null && (f.sync.lastSuccess == null || auto > f.sync.lastSuccess))
                add(Moment(SourceKey.HEALTH_CONNECT, auto, if (f.sync.error != null) "lecture automatique échouée" else "lecture automatique sans réussite",
                    f.sync.error != null))
        }
        val best = successes.maxByOrNull { it.at }
        val newer = attempts.filter { best == null || it.at > best.at }.maxByOrNull { it.at }

        val rows = listOf(samsungRow(f, ::ago), healthConnectRow(f, ::ago), filesRow(f))

        // L'action principale : ce qui attend la personne d'abord, puis la synchronisation en usage, puis une première lecture.
        val waiting = listOfNotNull(
            samsung?.pending?.let { SourceKey.SAMSUNG_DIRECT to it },
            hc?.pending?.let { SourceKey.HEALTH_CONNECT to it },
        ).firstOrNull()
        val stage = f.scene.stage
        // Une pause sans aucune catégorie choisie n'est pas une synchronisation arrêtée : rien n'a jamais été configuré.
        val neverConfigured = stage == SyncStage.PAUSED && f.sync.categories.none { it.wanted } && f.sync.lastSuccess == null
        val hcInUse = stage != SyncStage.NOT_CONNECTED && stage != SyncStage.UNAVAILABLE && !neverConfigured
        data class Head(val tone: SyncTone, val fr: String, val action: HubAction?, val actionFr: String?, val sync: SyncAction?)
        val head = when {
            waiting != null -> {
                val (key, kind) = waiting
                val name = short(key)
                val open = if (key == SourceKey.SAMSUNG_DIRECT) HubAction.OPEN_SAMSUNG else HubAction.OPEN_HEALTH_CONNECT_ARCHIVE
                when (kind) {
                    ArchivePending.REVIEW -> Head(SyncTone.ACTION, "Un import $name attend votre confirmation.", open, "Examiner l’import $name", null)
                    ArchivePending.PROBLEM -> Head(SyncTone.PROBLEM, "Un import $name est à examiner.", open, "Examiner l’import $name", null)
                    ArchivePending.PARTIAL -> Head(SyncTone.PROBLEM, "Un import $name est partiel : une action est nécessaire.", open, "Examiner l’import $name", null)
                    ArchivePending.INTERRUPTED -> Head(SyncTone.ACTION, "Un import $name est interrompu.", open, "Reprendre l’import $name", null)
                }
            }
            hcInUse -> Head(f.scene.glance.tone, f.scene.headlineFr, f.scene.primary?.let { HubAction.SYNC }, f.scene.primaryFr, f.scene.primary)
            best != null -> Head(SyncTone.OFF, "Vos sources se lisent à la demande : aucune lecture automatique n’est configurée.",
                if (f.samsungInBuild) HubAction.OPEN_SAMSUNG else f.scene.primary?.let { HubAction.SYNC },
                if (f.samsungInBuild) "Ouvrir $SAMSUNG_FR" else f.scene.primaryFr, f.scene.primary.takeUnless { f.samsungInBuild })
            !ready -> Head(if (f.archive == ArchiveRead.FAILED) SyncTone.PROBLEM else SyncTone.BUSY,
                if (f.archive == ArchiveRead.FAILED) "L’état local des archives n’a pas pu être relu." else "Lecture de l’état local…",
                f.scene.primary?.let { HubAction.SYNC }, f.scene.primaryFr, f.scene.primary)
            else -> Head(SyncTone.OFF, "Aucune source n’a encore été lue sur cet appareil.",
                if (f.samsungInBuild) HubAction.OPEN_SAMSUNG else f.scene.primary?.let { HubAction.SYNC },
                if (f.samsungInBuild) "Ouvrir $SAMSUNG_FR" else f.scene.primaryFr, f.scene.primary.takeUnless { f.samsungInBuild })
        }
        return SourcesHub(
            tone = head.tone,
            headlineFr = head.fr,
            lastSuccessFr = best?.let { "${short(it.key)} · ${ago(it.at)} · ${it.whatFr}" },
            lastAttemptFr = newer?.let { "${short(it.key)} · ${ago(it.at)} · ${it.whatFr}" },
            attemptAlert = newer?.alert == true,
            action = head.action?.takeIf { head.actionFr != null },
            actionFr = head.actionFr.takeIf { head.action != null },
            syncAction = head.sync,
            sources = rows,
            archiveRead = f.archive,
        )
    }

    fun outcomeFr(a: ArchiveAttempt): String = when (a.status) {
        HealthImportStatus.CANCELLED -> "annulé"
        HealthImportStatus.READING, HealthImportStatus.PAUSED -> "en cours ou interrompu"
        HealthImportStatus.REVIEW -> "lu, confirmation attendue"
        HealthImportStatus.CONFIRMED -> if (a.partial) "confirmé, partiel" else "confirmé"
    }

    private fun alertOf(a: ArchiveAttempt) = a.status == HealthImportStatus.CANCELLED || a.partial

    private fun pendingFr(p: ArchivePending) = when (p) {
        ArchivePending.PROBLEM -> "Import à examiner"
        ArchivePending.PARTIAL -> "Import partiel · action nécessaire"
        ArchivePending.REVIEW -> "Confirmation attendue"
        ArchivePending.INTERRUPTED -> "Import interrompu"
    }

    private fun pendingTone(p: ArchivePending) = if (p == ArchivePending.PROBLEM || p == ArchivePending.PARTIAL) SyncTone.PROBLEM else SyncTone.ACTION

    /** Les lignes d'un canal d'archive : la réussite d'abord, puis l'essai plus récent s'il y en a un. */
    private fun archiveLines(c: ArchiveChannelFacts, prefix: String, ago: (Long) -> String): List<SourceLine> = buildList {
        c.lastConfirmed?.at?.let {
            add(SourceLine("${prefix}Dernière lecture confirmée : ${ago(it.toEpochMilli())}${if (c.lastConfirmed.partial) " · couverture partielle" else ""}"))
        }
        c.latest?.takeIf { it != c.lastConfirmed }?.let { a ->
            val kept = if (c.lastConfirmed != null) " ; la lecture confirmée reste conservée" else ""
            add(SourceLine("${prefix}Dernier essai : ${a.startedAt?.let { ago(it.toEpochMilli()) } ?: "date non renseignée"} · ${outcomeFr(a)}$kept", alertOf(a)))
        }
        if (c.pendingCount > 1) add(SourceLine("${c.pendingCount} imports en attente"))
    }

    private fun spoken(title: String, state: String, lines: List<SourceLine>) =
        (listOf("$title, $state") + lines.map { it.textFr }).joinToString(". ") + "."

    private fun unreadArchive(f: SourcesFacts): Pair<String, SourceLine>? = when (f.archive) {
        ArchiveRead.LOADING -> "Lecture de l’état local…" to SourceLine("Les derniers bilans locaux sont en cours de lecture.")
        ArchiveRead.FAILED -> "État local indisponible" to SourceLine("Aucune absence de données n’en est déduite : la source n’a pas été relue.", true)
        ArchiveRead.READY -> null
    }

    private fun samsungRow(f: SourcesFacts, ago: (Long) -> String): SourceRow {
        val title = SAMSUNG_FR
        if (!f.samsungInBuild) {
            val lines = listOf(SourceLine("Cette version de l’application ne contient pas la lecture directe Samsung."))
            return SourceRow(SourceKey.SAMSUNG_DIRECT, title, "Absent de cette version", SyncTone.OFF, lines, spoken(title, "absent de cette version", lines))
        }
        unreadArchive(f)?.let { (state, line) ->
            val tone = if (f.archive == ArchiveRead.FAILED) SyncTone.PROBLEM else SyncTone.BUSY
            return SourceRow(SourceKey.SAMSUNG_DIRECT, title, state, tone, listOf(line), spoken(title, state, listOf(line)))
        }
        val c = f.samsung ?: ArchiveChannelFacts(null, null, null, 0)
        val (state, tone) = when {
            c.pending != null -> pendingFr(c.pending) to pendingTone(c.pending)
            c.lastConfirmed != null -> (if (c.lastConfirmed.partial) "Données confirmées · couverture partielle" else "Données confirmées") to SyncTone.OK
            c.latest != null -> "Aucun import confirmé" to SyncTone.OFF
            else -> "Jamais lu sur cet appareil" to SyncTone.OFF
        }
        val lines = archiveLines(c, "", ago).ifEmpty { listOf(SourceLine("Autorisations et période se choisissent à l’ouverture.")) }
        return SourceRow(SourceKey.SAMSUNG_DIRECT, title, state, tone, lines, spoken(title, state, lines))
    }

    private fun healthConnectRow(f: SourcesFacts, ago: (Long) -> String): SourceRow {
        val title = HEALTH_CONNECT_FR
        val s = f.sync
        when (s.availability) {
            SyncAvailability.UNAVAILABLE -> {
                val lines = listOf(SourceLine("Health Connect n’est pas installé ou pas utilisable sur cet appareil."))
                return SourceRow(SourceKey.HEALTH_CONNECT, title, "Absent de cet appareil", SyncTone.OFF, lines, spoken(title, "absent de cet appareil", lines))
            }
            SyncAvailability.UPDATE_REQUIRED -> {
                val lines = listOf(SourceLine("Une mise à jour de Health Connect est nécessaire avant toute lecture."))
                return SourceRow(SourceKey.HEALTH_CONNECT, title, "Mise à jour requise", SyncTone.ACTION, lines, spoken(title, "mise à jour requise", lines))
            }
            SyncAvailability.AVAILABLE -> Unit
        }
        val granted = s.categories.count { it.granted }
        val lines = buildList {
            add(SourceLine(when (granted) {
                0 -> "Aucune catégorie autorisée"
                1 -> "1 catégorie autorisée sur ${s.categories.size}"
                else -> "$granted catégories autorisées sur ${s.categories.size}"
            }))
            add(SourceLine(when {
                s.autoEnabled && s.lastSuccess != null -> "Lectures automatiques · dernière réussie : ${ago(s.lastSuccess)}"
                s.autoEnabled -> "Lectures automatiques actives · aucune réussie pour l’instant"
                s.categories.any { it.wanted } -> "Lectures automatiques en pause"
                else -> "Lectures automatiques non configurées"
            }))
            if (s.autoEnabled && s.lastAttempt != null && (s.lastSuccess == null || s.lastAttempt > s.lastSuccess))
                add(SourceLine("Dernière tentative automatique : ${ago(s.lastAttempt)}${if (s.error != null) " · échouée" else " · sans réussite"}", s.error != null))
            val archive = f.healthConnect.takeIf { f.archive == ArchiveRead.READY }
            if (archive != null) addAll(archiveLines(archive, "Archive · ", ago))
            else unreadArchive(f)?.let { add(it.second) }
        }
        val pending = f.healthConnect?.pending.takeIf { f.archive == ArchiveRead.READY }
        val (state, tone) = when {
            pending != null -> pendingFr(pending) to pendingTone(pending)
            else -> when (f.scene.stage) {
                SyncStage.PAUSED -> if (s.categories.none { it.wanted } && s.lastSuccess == null)
                    (if (f.healthConnect?.lastConfirmed != null) "Lu à la demande" else if (granted > 0) "Autorisé, jamais lu" else "Non connecté") to SyncTone.OFF
                    else "En pause" to SyncTone.OFF
                SyncStage.NOT_CONNECTED ->
                    (if (f.healthConnect?.lastConfirmed != null) "Lu à la demande" else if (granted > 0) "Autorisé, jamais lu" else "Non connecté") to SyncTone.OFF
                SyncStage.PERMISSION_LOST -> "Autorisation retirée" to SyncTone.PROBLEM
                SyncStage.READING -> "Lecture en cours" to SyncTone.BUSY
                SyncStage.AWAITING_YOU -> "Confirmation attendue" to SyncTone.ACTION
                SyncStage.INTERRUPTED -> "Lecture interrompue" to SyncTone.PROBLEM
                SyncStage.UP_TO_DATE -> "Lu récemment" to SyncTone.OK
                SyncStage.STALE -> "Aucune lecture récente" to SyncTone.PROBLEM
                SyncStage.UNAVAILABLE -> "Absent de cet appareil" to SyncTone.OFF
            }
        }
        return SourceRow(SourceKey.HEALTH_CONNECT, title, state, tone, lines, spoken(title, state, lines))
    }

    private fun filesRow(f: SourcesFacts): SourceRow {
        val title = FILES_FR
        val state = when (f.fileActivities) {
            0 -> "Aucune activité importée"
            1 -> "1 activité importée"
            else -> "${f.fileActivities} activités importées"
        }
        // Les deux imports sont des rangées de la carte (TCX : une activité réalisée ; GPX : un parcours) ; l'écoute les nomme aussi.
        val heard = listOf(SourceLine("TCX : une activité réalisée, ajoutée à votre journal"), SourceLine("GPX : un parcours à suivre, ouvert dans Outdoor"))
        return SourceRow(SourceKey.FILES, title, state, SyncTone.OFF, emptyList(), spoken(title, state, heard))
    }
}
