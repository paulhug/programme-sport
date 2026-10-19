package com.programmesport.experience.today

/**
 * Les actions du jour autour d'une séance : un nom par action, le même sur Aujourd'hui et sur Entraînement
 * (décisions CV-SEANCE-9 et CV-SEANCE-10, convergence du 18 octobre 2026 ; relais CW-TODAY-003).
 *
 * Avant elles, trois boutons et deux feuilles portaient le même titre : « Changer ma séance » ouvrait tantôt les
 * réglages du jour, tantôt la séance à la demande ; Entraînement disait « Choisir une autre séance » ; le repos
 * s'appelait « Pas aujourd'hui » ou « Me reposer aujourd'hui » ; et, pendant une séance ouverte, le bouton proposait
 * d'en commencer une seconde.
 *
 * | Action | Nom | Où |
 * | --- | --- | --- |
 * | Ouvrir la séance à la demande, une séance est prévue | [CHANGE_FR] | Aujourd'hui, Entraînement ; titre de la feuille |
 * | Ouvrir la séance à la demande, rien n'est prévu | [CHOOSE_FR] | idem |
 * | Revenir à la séance ouverte | [RESUME_FR] | seule action de séance tant qu'elle est ouverte |
 * | Feuille de l'appui long sur la séance du jour | [SETTINGS_FR] | Aujourd'hui (bouton visible et appui long) |
 * | Se reposer, puis revenir | [REST_FR], [REST_UNDO_FR] | Aujourd'hui, feuille à la demande, Coach |
 * | Formulaire d'activité déjà faite | [NOTE_ACTIVITY_FR] | Aujourd'hui (réglages), Entraînement (univers) |
 * | Écarter une proposition du Coach | [DISMISS_PROPOSAL_FR] | Coach (Work) |
 * | Ouvrir l'aperçu de la séance proposée | [VIEW_SESSION_FR] | Aujourd'hui, Entraînement |
 *
 * ## Adaptateur Codex (CW-TODAY-003)
 *
 * Rien à adapter côté données : [entryFor] lit le héros déjà composé ([TodayScene.change],
 * [com.programmesport.experience.training.TrainingHomeScene.change]). L'hôte ne fait que trois choses :
 * - brancher le bouton sur la feuille existante : `Today2027(…, changeSession = { demandGear = withoutEquipment;
 *   sessionChangeOpen = true })` et `TrainingHome2027(…, chooseSession = { demandGear = false; sessionChangeOpen = true })` ;
 * - titrer la feuille par [SessionEntry.sheetTitleFr] (aujourd'hui « Changer ma séance » écrit en dur dans
 *   `SessionChangeSheet.kt:137`), et passer [SessionEntry.plannedFr] comme `plannedFr` de `SessionSwitch.scene`
 *   quand `SessionSwitch2027` remplacera la feuille (CV-SEANCE-7) : `SwitchScene.titleFr` reprend alors le même nom ;
 * - reporter [REST_FR], [REST_UNDO_FR] et [DISMISS_PROPOSAL_FR] dans `SessionChangeSheet.kt:375` (« Pas aujourd'hui »)
 *   et `CoachScreen.kt:157`.
 * Une séance ouverte masque le bouton : [entryFor] rend `null`. Si la feuille est atteinte quand même (Assistant),
 * le refus est celui de CV-SEANCE-3 (« Une séance est déjà en cours… » → « Reprendre la séance »).
 */
object DayActions {
    const val CHANGE_FR = "Changer ma séance"
    const val CHOOSE_FR = "Choisir une séance"
    const val RESUME_FR = "Reprendre la séance"
    const val SETTINGS_FR = "Réglages d'aujourd'hui"
    const val REST_FR = "Me reposer aujourd'hui"
    const val REST_UNDO_FR = "Revoir les propositions"
    const val NOTE_ACTIVITY_FR = "Noter une activité déjà faite"
    const val DISMISS_PROPOSAL_FR = "Écarter pour aujourd'hui"
    const val VIEW_SESSION_FR = "Voir la séance complète"
    const val WHY_FR = "Pourquoi cette séance ?"
    const val WHY_HIDE_FR = "Masquer les raisons"

    /** Le bouton d'ouverture de la séance à la demande : « Changer ma séance » si [plannedFr] est connue, sinon « Choisir une séance ». */
    fun entry(plannedFr: String?): SessionEntry = SessionEntry(if (plannedFr != null) CHANGE_FR else CHOOSE_FR, plannedFr)

    /**
     * Le bouton d'Aujourd'hui, d'après le héros : aucun pendant une séance ouverte (seule « Reprendre la séance »
     * reste), ni pendant le calcul (on ne sait pas encore si une séance est prévue).
     */
    fun entryFor(hero: Hero): SessionEntry? = when (hero) {
        is Hero.Live, is Hero.Computing -> null
        is Hero.Session -> entry(hero.nameFr)
        is Hero.Rest -> entry(hero.next?.nameFr)
        is Hero.Start, is Hero.Empty, is Hero.Failure -> entry(null)
    }
}

/**
 * Le bouton qui ouvre la séance à la demande, et la feuille qu'il ouvre.
 * [plannedFr] : le nom de la séance prévue, que la feuille propose de garder ; null si rien n'est prévu.
 */
data class SessionEntry(val labelFr: String, val plannedFr: String?) {
    /** Le titre de la feuille reprend le bouton (CV-SEANCE-10). */
    val sheetTitleFr: String get() = labelFr
}
