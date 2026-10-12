package com.programmesport.experience.assistant

import com.programmesport.HumanDuration
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reprise de l'Assistant (défaut 0.46 P46-04) : où ouvrir le fil quand on y revient, et comment le
 * dire. Work fournit la mécanique (position sauvegardée, ancre bornée, fenêtre technique de 6 h,
 * `AssistantViewportPolicy`) ; cette règle fixe l'expérience.
 *
 * - **Moins de 30 min** : on reprend exactement là où on lisait (on a juste regardé ailleurs).
 * - **Même journée, moins de 6 h** : si l'on était en bas du fil, on y revient ; si l'on lisait plus
 *   haut, on retrouve cette lecture.
 * - **Nouvelle journée** (date changée et plus de 2 h d'écart) **ou plus de 6 h** : le fil s'ouvre en
 *   bas, prêt à écrire, avec un repère de jour (« Jeudi 14 janvier ») et, si l'on lisait plus haut,
 *   une puce « Revenir à ma lecture ». Rien n'est effacé : même fil, même historique.
 *
 * [Plan.contextNoteFr] est la phrase de contexte temporel à transmettre au modèle : les échanges
 * précédents sont datés, une ancienne réponse n'est jamais présentée comme actuelle.
 */
object AssistantResume {
    enum class Kind { RESTORE_READING, BOTTOM, BOTTOM_NEW_DAY }

    data class Plan(
        val kind: Kind,
        /** Repère affiché au-dessus du prochain message (nouvelle journée seulement). */
        val dayMarkerFr: String? = null,
        /** Proposer « Revenir à ma lecture » (position sauvegardée conservée). */
        val offerReturnToReading: Boolean = false,
        /** Annonce discrète pour TalkBack et le bandeau de reprise. */
        val gapFr: String? = null,
        val contextNoteFr: String? = null,
    )

    val SHORT: Duration = Duration.ofMinutes(30)
    val SAME_DAY_WINDOW: Duration = Duration.ofHours(6)
    val NEW_DAY_MIN_GAP: Duration = Duration.ofHours(2)

    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)

    fun plan(lastSeen: Instant?, now: ZonedDateTime, wasAtBottom: Boolean, hadReadingPosition: Boolean): Plan {
        if (lastSeen == null || lastSeen.isAfter(now.toInstant())) return Plan(Kind.BOTTOM)
        val gap = Duration.between(lastSeen, now.toInstant())
        val then = lastSeen.atZone(now.zone)
        val newDay = then.toLocalDate() != now.toLocalDate() && gap > NEW_DAY_MIN_GAP
        return when {
            gap <= SHORT && hadReadingPosition -> Plan(Kind.RESTORE_READING)
            !newDay && gap <= SAME_DAY_WINDOW -> if (wasAtBottom || !hadReadingPosition) Plan(Kind.BOTTOM) else Plan(Kind.RESTORE_READING)
            else -> Plan(
                Kind.BOTTOM_NEW_DAY,
                dayMarkerFr = DAY.format(now).replaceFirstChar { it.uppercase(Locale.FRENCH) },
                offerReturnToReading = hadReadingPosition && !wasAtBottom,
                gapFr = "Dernier échange ${ago(gap, then, now)}",
                contextNoteFr = "La conversation reprend ${ago(gap, then, now)} (dernier échange : ${DAY.format(then)} à ${TIME.format(then)}). " +
                    "Nous sommes le ${DAY.format(now)}. Les messages précédents décrivent le passé ; ne les présentez pas comme actuels.",
            )
        }
    }

    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)

    private fun ago(gap: Duration, then: ZonedDateTime, now: ZonedDateTime): String {
        val days = java.time.temporal.ChronoUnit.DAYS.between(then.toLocalDate(), now.toLocalDate())
        return when {
            days == 1L -> "hier"
            days in 2..13 -> "il y a $days jours"
            days >= 14 -> "le ${DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH).format(then)}"
            else -> "il y a ${HumanDuration.seconds(gap.seconds)}"
        }
    }
}
