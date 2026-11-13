package com.programmesport.experience.training

import com.programmesport.Exercise
import com.programmesport.Session
import com.programmesport.Stage
import com.programmesport.Timer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Une séance ouverte vue depuis le reste de l'application (recette Galaxy 0.46, WC-G46-TRAINING-01).
 *
 * La séance n'est plus un écran qui confisque Aujourd'hui : elle se réduit en une barre de reprise,
 * présente sur toutes les pages, et ne reprend le premier plan à l'ouverture de l'application que si
 * elle vient d'être utilisée. Rien ici n'écrit dans la séance ; rien n'invente une durée.
 */
data class LiveBadge(
    val sessionId: String,
    val titleFr: String,
    /** Le moment présent : « Développé couché · série 2 sur 4 », « Repos », « En pause »… */
    val nowFr: String,
    /** Séries enregistrées / prévues (0–1), le seul avancement que la séance prouve. */
    val progress: Float,
    val progressFr: String,
    /** « commencée à 18:42 », « commencée hier à 18:42 », « commencée le 3 octobre » : l'heure civile du départ, un fait. */
    val startedFr: String,
    val idle: LiveIdle,
    /** Minuteur de repos en cours, à lire par l'hôte avec son horloge (jamais recalculé ici). */
    val restTimer: Timer?,
    val accessibilityFr: String,
)

enum class LiveIdle {
    /** Utilisée il y a peu. */
    ACTIVE,
    /** Sans geste depuis un moment, le même jour : probablement une pause réelle. */
    QUIET,
    /** Restée ouverte (autre jour, ou plusieurs heures sans geste) : à reprendre ou à terminer. */
    LEFT_OPEN,
}

object LivePresence {
    const val QUIET_AFTER_MS = 20 * 60_000L
    const val LEFT_OPEN_AFTER_MS = 3 * 60 * 60_000L
    /** À l'ouverture de l'application, la séance revient au premier plan seulement si elle a servi dans cette fenêtre. */
    const val REOPEN_WITHIN_MS = 90 * 60_000L

    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
    private val DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)

    /** Dernier geste connu : départ, actions horodatées, séries enregistrées. Une horloge civile, pas une durée. */
    fun lastActivity(s: Session): Long =
        maxOf(s.started, s.timelineActions.maxOfOrNull { it.at } ?: Long.MIN_VALUE, s.actual.maxOfOrNull { it.at } ?: Long.MIN_VALUE)

    fun idle(s: Session, nowWall: Long, zone: ZoneId): LiveIdle {
        val last = lastActivity(s)
        val sameDay = Instant.ofEpochMilli(s.started).atZone(zone).toLocalDate() == Instant.ofEpochMilli(nowWall).atZone(zone).toLocalDate()
        return when {
            !sameDay || nowWall - last >= LEFT_OPEN_AFTER_MS -> LiveIdle.LEFT_OPEN
            nowWall - last >= QUIET_AFTER_MS -> LiveIdle.QUIET
            else -> LiveIdle.ACTIVE
        }
    }

    /**
     * Au lancement : une séance utilisée dans l'heure et demie reprend l'écran (on y était) ; une
     * séance restée ouverte laisse Aujourd'hui au premier plan et attend dans la barre de reprise.
     * Une horloge civile qui recule (date future) ne rouvre rien.
     */
    fun openOnLaunch(s: Session?, nowWall: Long): Boolean {
        if (s == null || s.finished != null || s.stage == Stage.COMPLETE || s.stage == Stage.ABORTED) return false
        val gap = nowWall - lastActivity(s)
        return gap in 0 until REOPEN_WITHIN_MS
    }

    fun startedFr(s: Session, nowWall: Long, zone: ZoneId): String {
        val start = Instant.ofEpochMilli(s.started).atZone(zone)
        val today = Instant.ofEpochMilli(nowWall).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(start.toLocalDate(), today)
        return when {
            days == 0L -> "commencée à ${TIME.format(start)}"
            days == 1L -> "commencée hier à ${TIME.format(start)}"
            else -> "commencée le ${DAY.format(start)}"
        }
    }

    fun badge(s: Session, exercises: Map<String, Exercise>, nowWall: Long, zone: ZoneId): LiveBadge {
        val name: (String) -> String = { id -> exercises[id]?.fr ?: Readable.exerciseFr(id) }
        val current = s.plan.steps.firstOrNull { it.id == s.current }
        val setsPlanned = s.plan.steps.filter { it.id !in s.retired }.sumOf { it.sets } + s.actual.count { it.step in s.retired }
        val setsDone = s.actual.size
        val idle = idle(s, nowWall, zone)
        val nowFr = when {
            s.stage == Stage.PAUSED -> "En pause"
            s.stage == Stage.REST -> s.actual.lastOrNull()?.let { "Repos après ${name(it.exercise)}" } ?: "Repos"
            // Une étape reportée attend : la séance n'est pas « entre deux étapes », elle est en
            // suspens — et c'est ce que l'écran de la séance dit aussi.
            current == null && s.pending.isNotEmpty() -> "Étapes remises à plus tard"
            s.stage == Stage.TRANSITION && current == null -> "Toutes les étapes sont faites"
            s.stage == Stage.TRANSITION -> current?.let { "Prochaine étape : ${name(it.exercise)}" } ?: "Entre deux étapes"
            current != null -> {
                val ordinal = s.actual.count { it.step == current.id } + 1
                "${name(current.exercise)} · série ${ordinal.coerceAtMost(current.sets)} sur ${current.sets}"
            }
            else -> "Toutes les étapes sont faites"
        }
        val progressFr = "$setsDone série${if (setsDone > 1) "s" else ""} sur $setsPlanned"
        val startedFr = startedFr(s, nowWall, zone)
        val title = Readable.planFr(s.plan.name)
        val lead = if (idle == LiveIdle.LEFT_OPEN) "Séance restée ouverte" else "Séance en cours"
        return LiveBadge(
            s.id, title, nowFr,
            if (setsPlanned == 0) 0f else (setsDone.toFloat() / setsPlanned).coerceIn(0f, 1f),
            progressFr, startedFr, idle,
            s.timer?.takeIf { s.stage == Stage.REST },
            "$lead : $title, $nowFr, $progressFr, $startedFr. Toucher pour revenir à la séance.",
        )
    }
}

/**
 * Noms lisibles : aucun identifiant technique n'atteint l'écran. Un nom de plan déjà humain est rendu
 * tel quel ; un identifiant (« full_body_a », « bench-press ») devient une phrase lisible.
 */
object Readable {
    private val technical = Regex("^[a-z0-9]+([_-][a-z0-9]+)+$")

    fun planFr(name: String): String = if (technical.matches(name.trim())) humanize(name) else com.programmesport.SessionTitlePresentation.title(name.trim()).ifEmpty { "Séance" }

    fun exerciseFr(id: String): String = if (technical.matches(id.trim()) || id.trim().all { it.isLowerCase() || it.isDigit() }) humanize(id) else id

    private fun humanize(id: String): String =
        id.trim().split('_', '-').filter { it.isNotEmpty() }.joinToString(" ").replaceFirstChar { it.titlecase(Locale.FRENCH) }
}

/**
 * Durées de séance qu'on ne peut pas prouver (horloge monotone du runtime de Work, `SessionClockIssue`).
 * Le nom de l'anomalie est une donnée technique : l'écran dit ce qu'elle signifie, jamais son code, et
 * ne la remplace jamais par un temps estimé.
 */
object SessionClockWording {
    /** Raison lisible d'une durée inconnue, d'après le nom de l'anomalie (`LEGACY_NO_ORIGIN`…). */
    fun reasonFr(issue: String?): String = when (issue) {
        "LEGACY_NO_ORIGIN" -> "séance commencée avant que l'application mesure le temps"
        "UNKNOWN_ORIGIN" -> "le départ du chronomètre n'a pas été enregistré"
        "ORIGIN_CHANGED" -> "le téléphone a redémarré pendant la séance"
        "MONOTONIC_REGRESSION" -> "l'horloge du téléphone est revenue en arrière"
        "INVALID_CLOCK" -> "l'horloge enregistrée est illisible"
        null, "" -> "le temps n'a pas pu être mesuré"
        else -> "le temps n'a pas pu être mesuré"
    }

    /** Ligne courte de l'en-tête : un fait (l'heure de départ) plutôt qu'un temps inventé. */
    fun liveFr(startedFr: String): String = "Durée non mesurée · $startedFr"

    private val code = Regex("\\b[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)+\\b")

    /**
     * Filet de sécurité pour un texte fourni par un hôte : tout code d'anomalie (`LEGACY_NO_ORIGIN`)
     * est remplacé par sa signification. Le reste du texte est inchangé.
     */
    fun humanize(text: String): String = code.replace(text) { reasonFr(it.value) }
}
