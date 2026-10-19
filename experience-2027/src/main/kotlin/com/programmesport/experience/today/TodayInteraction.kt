package com.programmesport.experience.today

/**
 * Gestes d'Aujourd'hui, en réducteur pur (même principe que l'explorateur d'exercice) : l'écran
 * transmet un [TodayEvent], reçoit le nouvel [TodayUi] et des [TodayEffect] à exécuter
 * (navigation, vibration, annonce TalkBack). Tout ce qui se fait au geste se fait aussi au toucher
 * simple ou depuis un bouton visible : aucune action n'est cachée derrière un geste.
 *
 * | Élément | Toucher | Toucher long | Balayage | Glisser |
 * | --- | --- | --- | --- | --- |
 * | Phrase du jour | fiche (original, source, favori, partage) | favori | traverse les jours avec la page | — |
 * | Objet principal | ouvre la séance (la reprend si elle est ouverte) | réglages d'aujourd'hui | jour précédent / « Ensuite » | — |
 * | Structure de séance | segment → exercice et prescription exacte | — | — | parcourt les segments |
 * | Rythme | jour → détail | — | — | parcourt les jours (vibration à chaque jour, pas à chaque pixel) |
 * | Signal | ouvre la mesure dans Santé | — | — | — |
 * | Geste du jour | fiche de l'exercice | — | — | — |
 * | Objectif du cap | sa trajectoire | — | — | — |
 */
data class TodayUi(
    val page: Int,
    /** Fiche ouverte (identifiant d'entrée éditoriale). */
    val sheet: String? = null,
    val quickActions: Boolean = false,
    val why: Boolean = false,
    val rhythmFocus: Int? = null,
    val segmentFocus: Int? = null,
) {
    companion object { fun initial(scene: TodayScene) = TodayUi(scene.todayPage) }
}

sealed interface TodayEvent {
    /** La page s'est posée (fin de balayage, ou bouton « jour précédent / suivant »). */
    data class SettlePage(val page: Int) : TodayEvent
    data object TapEpigraph : TodayEvent
    data object LongPressEpigraph : TodayEvent
    data object TapWeekTitle : TodayEvent
    data object DismissSheet : TodayEvent
    data object TapHero : TodayEvent
    data object LongPressHero : TodayEvent
    data object DismissQuickActions : TodayEvent
    /**
     * « Réglages d'aujourd'hui » : la feuille de l'appui long sur la séance, ouverte aussi par un bouton visible.
     * « Changer ma séance » n'ouvre pas cette feuille : c'est l'hôte qui ouvre la séance à la demande (CV-SEANCE-10).
     */
    data object OpenQuickActions : TodayEvent
    data class Quick(val id: QuickAction.Id) : TodayEvent
    data object ToggleWhy : TodayEvent
    /** Index de segment sous le doigt ; null = doigt levé. */
    data class ScrubSegment(val index: Int?) : TodayEvent
    data class OpenTeaser(val planId: String) : TodayEvent
    data class OpenActivity(val id: String) : TodayEvent
    /** Index de jour du rythme sous le doigt (glisser) ou touché ; null = relâché. */
    data class ScrubRhythm(val index: Int?) : TodayEvent
    data class TapSignal(val key: String) : TodayEvent
    data object RetrySignals : TodayEvent
    /** Le geste du jour : ouvre la fiche de l'exercice. */
    data object TapGesture : TodayEvent
    /** Un objectif du cap ; null = la trajectoire entière. */
    data class TapGoal(val id: String?) : TodayEvent
    data object TapLastActivity : TodayEvent
    data object OpenProgress : TodayEvent
}

enum class HapticKind {
    /** Changement d'élément sous le doigt (jour, segment) : discret. */
    TICK,
    /** Page posée sur un autre jour. */
    PAGE,
    /** Toucher long reconnu. */
    LONG_PRESS,
    /** Effet durable confirmé (favori, matériel, repos). */
    CONFIRM,
}

sealed interface TodayEffect {
    data class Haptic(val kind: HapticKind) : TodayEffect
    data class Announce(val textFr: String) : TodayEffect
    data class OpenPlan(val planId: String) : TodayEffect
    data class OpenQuote(val entryId: String) : TodayEffect
    data class ToggleFavorite(val entryId: String) : TodayEffect
    data class OpenActivity(val id: String) : TodayEffect
    data class OpenMetric(val key: String) : TodayEffect
    data class Navigate(val target: String) : TodayEffect
    /** Fenêtres modales existantes de l'application : `activity`, `pain`, `tests`. */
    data class Modal(val kind: String) : TodayEffect
    data object ToggleRest : TodayEffect
    data object ToggleEquipment : TodayEffect
    data object RetryCalculation : TodayEffect
    data object RetrySignals : TodayEffect
    data class AskAssistant(val promptFr: String) : TodayEffect
    data object Personalize : TodayEffect
    data class OpenExercise(val id: String) : TodayEffect
    /** Un objectif précis, ou la trajectoire entière (`null`). */
    data class OpenGoal(val id: String?) : TodayEffect
    /** La séance ouverte reprend le premier plan (barre de reprise). */
    data object ResumeLive : TodayEffect
}

object TodayReducer {
    fun reduce(scene: TodayScene, ui: TodayUi, event: TodayEvent): Pair<TodayUi, List<TodayEffect>> {
        val page = scene.pages.getOrNull(ui.page)
        return when (event) {
            is TodayEvent.SettlePage -> {
                val target = event.page.coerceIn(0, scene.pages.lastIndex)
                if (target == ui.page) ui to emptyList()
                else ui.copy(page = target, quickActions = false, segmentFocus = null) to listOf(
                    TodayEffect.Haptic(HapticKind.PAGE), TodayEffect.Announce(scene.pages[target].titleFr))
            }
            TodayEvent.TapEpigraph -> page?.epigraph?.let { e -> ui.copy(sheet = e.line.entryId) to listOf(TodayEffect.OpenQuote(e.line.entryId)) } ?: (ui to emptyList())
            TodayEvent.LongPressEpigraph -> page?.epigraph?.let { e ->
                ui to listOf(TodayEffect.Haptic(HapticKind.CONFIRM), TodayEffect.ToggleFavorite(e.line.entryId))
            } ?: (ui to emptyList())
            TodayEvent.TapWeekTitle -> scene.header.weekTitle?.let { ui.copy(sheet = it.entryId) to listOf(TodayEffect.OpenQuote(it.entryId)) } ?: (ui to emptyList())
            TodayEvent.DismissSheet -> ui.copy(sheet = null) to emptyList()
            TodayEvent.TapHero -> when (page) {
                is DayPage.Today -> when (val h = page.hero) {
                    is Hero.Session -> ui to listOf(TodayEffect.OpenPlan(h.planId))
                    is Hero.Live -> ui to listOf(TodayEffect.ResumeLive)
                    is Hero.Rest -> h.next?.let { ui to listOf(TodayEffect.OpenPlan(it.planId)) } ?: (ui to emptyList())
                    is Hero.Start -> ui to listOf(TodayEffect.Modal("tests"))
                    is Hero.Failure -> ui to listOf(TodayEffect.RetryCalculation)
                    is Hero.Empty, is Hero.Computing -> ui to emptyList()
                }
                is DayPage.Next -> page.sessions.firstOrNull()?.let { ui to listOf(TodayEffect.OpenPlan(it.planId)) } ?: (ui to emptyList())
                is DayPage.Past, null -> ui to emptyList()
            }
            // Pendant une séance ouverte, il n'y a pas de réglages : l'appui long ne fait rien (aucune action morte).
            TodayEvent.LongPressHero -> if (page is DayPage.Today && scene.settings.isNotEmpty()) ui.copy(quickActions = true) to listOf(
                TodayEffect.Haptic(HapticKind.LONG_PRESS), TodayEffect.Announce(DayActions.SETTINGS_FR)) else ui to emptyList()
            TodayEvent.DismissQuickActions -> ui.copy(quickActions = false) to emptyList()
            TodayEvent.OpenQuickActions -> if (page is DayPage.Today && scene.settings.isNotEmpty()) ui.copy(quickActions = true) to emptyList() else ui to emptyList()
            is TodayEvent.Quick -> {
                val closed = ui.copy(quickActions = false)
                closed to when (event.id) {
                    QuickAction.Id.OTHER_SPORT -> listOf(TodayEffect.Modal("activity"))
                    QuickAction.Id.PAIN -> listOf(TodayEffect.Modal("pain"))
                    QuickAction.Id.EQUIPMENT -> listOf(TodayEffect.Haptic(HapticKind.CONFIRM), TodayEffect.ToggleEquipment)
                    QuickAction.Id.REST -> listOf(TodayEffect.Haptic(HapticKind.CONFIRM), TodayEffect.ToggleRest)
                    QuickAction.Id.ASK_WHY -> listOf(TodayEffect.AskAssistant("Pourquoi cette séance aujourd'hui ?"))
                    QuickAction.Id.PERSONALIZE -> listOf(TodayEffect.Personalize)
                }
            }
            TodayEvent.ToggleWhy -> ui.copy(why = !ui.why) to emptyList()
            is TodayEvent.ScrubSegment -> {
                val count = ((page as? DayPage.Today)?.hero as? Hero.Session)?.timeline?.segments?.size ?: 0
                val index = event.index?.takeIf { it in 0 until count }
                val effects = buildList {
                    if (index != null && index != ui.segmentFocus) {
                        add(TodayEffect.Haptic(HapticKind.TICK))
                        val seg = ((page as DayPage.Today).hero as Hero.Session).timeline.segments[index]
                        add(TodayEffect.Announce("${seg.nameFr} : ${seg.prescriptionFr}"))
                    }
                }
                // Doigt levé : le segment reste désigné (lecture), un nouveau toucher hors segment l'efface.
                ui.copy(segmentFocus = index ?: ui.segmentFocus.takeIf { event.index == null }) to effects
            }
            is TodayEvent.OpenTeaser -> ui to listOf(TodayEffect.OpenPlan(event.planId))
            is TodayEvent.OpenActivity -> ui to listOf(TodayEffect.OpenActivity(event.id))
            is TodayEvent.ScrubRhythm -> {
                val days = scene.rhythm?.days.orEmpty()
                val index = event.index?.takeIf { it in days.indices }
                if (event.index == null) ui.copy(rhythmFocus = ui.rhythmFocus) to emptyList()
                else if (index == null || index == ui.rhythmFocus) ui to emptyList()
                else ui.copy(rhythmFocus = index) to listOf(TodayEffect.Haptic(HapticKind.TICK), TodayEffect.Announce(days[index].detailFr))
            }
            is TodayEvent.TapSignal -> ui to listOf(TodayEffect.OpenMetric(event.key))
            TodayEvent.RetrySignals -> ui to listOf(TodayEffect.RetrySignals)
            TodayEvent.TapGesture -> scene.gesture?.let { ui to listOf(TodayEffect.OpenExercise(it.exerciseId)) } ?: (ui to emptyList())
            is TodayEvent.TapGoal -> ui to listOf(TodayEffect.OpenGoal(event.id?.takeIf { id -> scene.cap?.goals?.any { it.id == id } == true }))
            TodayEvent.TapLastActivity -> scene.rhythm?.last?.let { ui to listOf(TodayEffect.OpenActivity(it.id)) } ?: (ui to emptyList())
            TodayEvent.OpenProgress -> ui to listOf(TodayEffect.Navigate("progress"))
        }
    }
}
