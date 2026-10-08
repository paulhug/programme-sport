package com.programmesport.experience.today

/**
 * Mouvement d'Aujourd'hui : des transitions qui accompagnent un geste ou une conséquence vraie,
 * aucune animation permanente. En mouvement réduit, chaque élément est **immédiatement** dans son
 * état final, avec la même hiérarchie et les mêmes informations (rien n'est réservé à
 * l'animation).
 */
object TodayMotion {
    enum class Element { HEADER, EPIGRAPH, HERO, TIMELINE, FOCUS, ACTIONS, RHYTHM, SIGNALS, CONTEXT }

    /** Apparition d'un élément : décalage depuis l'ouverture, durée, translation verticale de départ (dp). */
    data class Entrance(val element: Element, val delayMs: Int, val durationMs: Int, val riseDp: Float)

    /** Ressort d'une transition manipulée (balayage de page, ouverture de l'objet principal). */
    data class Spring(val dampingRatio: Float, val stiffness: Float)

    /** Ouverture : la page se compose de haut en bas en moins d'une demi-seconde, puis plus rien ne bouge. */
    fun entrance(reduced: Boolean): List<Entrance> {
        val order = listOf(
            Element.HEADER to 0, Element.EPIGRAPH to 60, Element.HERO to 120, Element.TIMELINE to 220, Element.FOCUS to 260,
            Element.ACTIONS to 300, Element.RHYTHM to 340, Element.SIGNALS to 380, Element.CONTEXT to 420,
        )
        return order.map { (e, d) -> if (reduced) Entrance(e, 0, 0, 0f) else Entrance(e, d, if (e == Element.HERO) 420 else 320, if (e == Element.HERO) 24f else 12f) }
    }

    /** Barres du rythme : chacune pousse depuis sa base, en cascade de gauche à droite (aujourd'hui en dernier). */
    fun rhythmBarDelayMs(index: Int, reduced: Boolean): Int = if (reduced) 0 else 340 + index * 22

    /** Balayage entre jours : suit le doigt, puis se pose sans rebond visible. */
    fun pageSpring(reduced: Boolean): Spring? = if (reduced) null else Spring(dampingRatio = 0.92f, stiffness = 420f)

    /** Objet principal → séance : l'objet s'agrandit jusqu'au plein écran, son titre reste à sa place. */
    fun heroOpenMs(reduced: Boolean): Int = if (reduced) 0 else 380

    /** Pression : l'objet principal s'enfonce légèrement (1,5 %) tant que le doigt est posé. */
    fun pressScale(reduced: Boolean): Float = if (reduced) 1f else 0.985f

    /** Fiche de citation : monte depuis la phrase touchée. */
    fun sheetMs(reduced: Boolean): Int = if (reduced) 0 else 300

    /** Durée minimale d'un toucher long reconnu (ms), alignée sur le système. */
    const val LONG_PRESS_MS = 400
}
