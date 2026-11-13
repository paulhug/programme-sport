package com.programmesport.experience.training

import com.programmesport.HumanDuration
import com.programmesport.Timer

/** Read-only display of a canonical timer reading. A prescription is never a clock observation. */
object SessionTimerPresentation {
    data class Work(val remainingMillis: Long?, val labelFr: String, val stateFr: String, val descriptionFr: String? = null)

    fun work(timer: Timer?, targetSeconds: Int, readingMillis: Long?, perSide: Boolean): Work {
        if (timer == null) return Work(null, "minuteur non démarré",
            "Durée prévue : ${HumanDuration.seconds(targetSeconds.toLong(), HumanDuration.Precision.SECONDS)}${if (perSide) " pour un côté" else ""}. Démarre le minuteur si tu souhaites chronométrer la série. Il ne remplit ni ne valide la série.",
            "Minuteur non démarré. La durée prévue n’est pas un temps restant mesuré.")
        val remaining = readingMillis?.takeIf { it >= 0 }
        return when {
            remaining == null -> Work(null, "temps restant inconnu",
                "Temps restant inconnu : l'origine du minuteur n'est plus disponible. Renseigne uniquement ce que tu as réellement effectué ; tu peux aussi remettre explicitement ce minuteur au départ.")
            timer.frozen != null -> Work(remaining, "minuteur suspendu",
                "Le temps restant connu est figé. Reprendre le minuteur ne renseigne pas la durée réellement effectuée.")
            remaining == 0L -> Work(remaining, "temps prévu écoulé",
                "Temps prévu écoulé. Indique ce que tu as fait, puis valide.")
            else -> Work(remaining, if (perSide) "temps restant · un côté" else "temps restant",
                "Le minuteur ne remplit ni ne valide la série.")
        }
    }

    /** Only readings of the source's existing timers, while the session is canonically PAUSED. */
    fun paused(readings: List<Long?>): String = when {
        readings.isEmpty() -> "Aucun minuteur n’est en cours. La séance attend ton signal pour reprendre."
        readings.any { it == null || it < 0 } -> "Un temps restant est inconnu ; la pause ne le reconstitue pas. Les autres temps connus sont conservés."
        else -> "Les temps restants connus sont figés pendant la pause."
    }
}
