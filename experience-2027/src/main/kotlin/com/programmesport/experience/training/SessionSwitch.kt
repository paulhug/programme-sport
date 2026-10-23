package com.programmesport.experience.training

import com.programmesport.experience.today.DayActions

/*
 * « Changer ma séance » (redressement après la bêta 0.46, étendu par CV-SEANCE-3, 4, 7 et 8 de la convergence du
 * 18 octobre 2026) : une question par écran, de grandes tuiles, le fil des réponses, « Garder … » à chaque étape.
 *
 * Sport → pratique (musculation seulement) → type → confirmation ponctuelle (natation, vélo d'intérieur) → durée →
 * matériel (musculation, calisthenics, HYROX) → proposition. Une étape à un seul choix est passée (et dite dans le fil).
 * La proposition vient de l'hôte (moteurs à la demande, raccord Work/Codex) : cette scène ne choisit aucun exercice et
 * n'invente aucune durée, charge ni allure ; elle ordonne les questions, garde les réponses et dit l'état de la
 * proposition. Rien n'est écrit avant « Commencer » ; une confirmation ponctuelle ne change pas le profil.
 *
 * ## Raccord Work/Codex (CW-TRAINING-007)
 *
 * - [SwitchSport] : un par sport de CV-SEANCE-7 (Musculation, Course, Marche, Marche chargée, Vélo d'intérieur,
 *   Natation, HYROX, Mobilité, Escalade) ; [SwitchPractice] pour Musculation · Calisthenics (`SessionKind.STRENGTH` /
 *   `CALISTHENICS`) ; [SwitchConfirmation] pour la natation (`SUPERVISED_POOL`, jamais précochée) et le vélo
 *   (`INDOOR_BIKE`, précochée seulement si le vélo stationnaire est confirmé dans le matériel) ; [SwitchEquipment] avec
 *   le matériel enregistré confirmé et la liste du catalogue (noms sans note technique).
 * - Un refus prévisible ([OnDemandWords.isPredictable]) se calcule par un appel pur dès le choix du sport ou du type et
 *   se pose sur l'option ([SwitchOption.refusal]) : la toucher montre le refus et ses actions, sans durée ni proposition.
 * - [SwitchChoice] → `SessionOnDemandRequest` : `kind` (sport ou pratique), `runKind`/`multisportKind`/`focus` (type),
 *   `minutes`, `poolConfirmed`/`indoorBikeConfirmed` ([SwitchChoice.confirmed], pour cette séance seulement),
 *   `sessionEquipment` ([SwitchChoice.equipment] et [SwitchChoice.onSite]). Rien n'est persisté par ces choix.
 * - [SwitchProposal.Ready] depuis la proposition : titre `OnDemandWords.sessionTitleFr`, durée `PlanDurations`, écart
 *   `OnDemandWords.gapFr`, exercices marquants par `stepTitleFr` + `Prescriptions.lineFr` (charge inconnue :
 *   `Prescriptions.loadFr(load, nomDuMatériel)`), « À savoir » `OnDemandWords.lines`. [SwitchProposal.Refused] depuis
 *   `OnDemandWords.refusal(blockers…)` quand le refus dépend de la durée.
 * - Gestes : [SwitchIntent] ; « Commencer » garde `SessionChangeController`, la revalidation et le jeton de Work.
 */

/** Un choix offert par l'hôte ; indisponible = visible, désactivé, avec sa raison (jamais caché). */
data class SwitchOption(
    val id: String,
    val titleFr: String,
    val detailFr: String? = null,
    val unavailableFr: String? = null,
    /** Refus prévisible (CV-SEANCE-3) : l'option se touche, et montre ce refus avec ses actions au lieu d'avancer. */
    val refusal: RefusalScene2027? = null,
) {
    val available: Boolean get() = unavailableFr == null
}

/** Pratique d'un sport (Musculation · Calisthenics) et ses types. */
data class SwitchPractice(val option: SwitchOption, val types: List<SwitchOption>)

/** Confirmation ponctuelle (CV-SEANCE-4) : elle vaut pour cette séance seulement et n'écrit rien dans le profil. */
data class SwitchConfirmation(
    val kind: OnDemandConfirmation2027,
    /** « Je nage aujourd'hui dans une piscine surveillée ». */
    val labelFr: String,
    /** Sous la case tant qu'elle n'est pas cochée : « Cochez la piscine surveillée pour voir la séance. » */
    val requiredFr: String,
    /** Natation : toujours false. Vélo : true seulement si le vélo stationnaire est confirmé dans le matériel. */
    val preChecked: Boolean = false,
    /** Vélo : « Pour une sortie dehors : Outdoor ». */
    val elsewhereFr: String? = null,
)

/** Le matériel d'une séance de musculation, de calisthenics ou HYROX. */
data class SwitchEquipment(
    /** Le matériel enregistré et confirmé, par ses noms ; vide : « Mon matériel enregistré » est désactivé et dit pourquoi. */
    val savedFr: List<String>,
    /** La liste « Choisir sur place » : noms du catalogue, sans note technique. */
    val items: List<SwitchOption>,
)

enum class SwitchEquipmentChoice { NONE, SAVED, ON_SITE }

/** Un sport, ses types de séance et les durées que le moteur sait tenir pour ce sport. */
data class SwitchSport(
    val option: SwitchOption,
    val types: List<SwitchOption>,
    val minutes: List<Int>,
    /** Non vide : l'étape « Pratique » est posée, et ses types remplacent [types]. */
    val practices: List<SwitchPractice> = emptyList(),
    val confirmation: SwitchConfirmation? = null,
    val equipment: SwitchEquipment? = null,
    /** « Autre durée » : bornes de la saisie libre, null pour ne pas la proposer. */
    val otherMinutes: IntRange? = null,
)

/** Les réponses données jusqu'ici (l'hôte les garde, `rememberSaveable`). */
data class SwitchChoice(
    val sport: String? = null,
    val type: String? = null,
    val minutes: Int? = null,
    val practice: String? = null,
    /** La confirmation ponctuelle donnée pour cette séance ; null : pas encore répondu. */
    val confirmed: Boolean? = null,
    val equipment: SwitchEquipmentChoice? = null,
    /** « Choisir sur place » : ce qui est coché, et validé par « Continuer » ([onSiteDone]). */
    val onSite: Set<String> = emptySet(),
    val onSiteDone: Boolean = false,
    /** L'option dont le refus prévisible est montré. */
    val refusedOption: String? = null,
    /** « Autre durée » ouverte. */
    val otherDuration: Boolean = false,
)

sealed interface SwitchProposal {
    /** Le moteur calcule. */
    data object Preparing : SwitchProposal

    data class Ready(
        val titleFr: String,
        /** Durée de la séance (`PlanDurations`), la même que l'aperçu complet et la séance vivante ; dite « ≈ ». */
        val minutes: Int,
        val intensityFr: String?,
        /** Les blocs, dans l'ordre (« Échauffement », « Force », « Retour au calme »). */
        val blocksFr: List<String>,
        /** Trois exercices au plus, les plus marquants, avec leur dose, charge ou allure justifiée. */
        val highlightsFr: List<String>,
        /** Pourquoi cette séance (une phrase), facultatif. */
        val whyFr: String? = null,
        /** L'écart avec la durée choisie (`OnDemandWords.gapFr`), seulement s'il existe ; pas redit s'il est déjà dans [know]. */
        val gapFr: String? = null,
        /** « À savoir » (`OnDemandWords.lines`) ; null ou vide : pas de bloc. */
        val know: OnDemandLines2027? = null,
        /** Le départ a été refusé (revalidation, séance déjà ouverte) : dit au-dessus de « Commencer », inactif. Rien n'est écrit. */
        val startRefusedFr: String? = null,
    ) : SwitchProposal

    /** Aucune séance ne tient dans ces choix ; la raison vient du moteur (forme d'avant CV-SEANCE-3, gardée). */
    data class None(val reasonFr: String) : SwitchProposal

    /** Refus connu après calcul (durée trop courte…), avec ses actions. */
    data class Refused(val scene: RefusalScene2027) : SwitchProposal
}

enum class SwitchStep { SPORT, PRACTICE, TYPE, CONFIRM, DURATION, EQUIPMENT, REFUSED, PROPOSAL }

data class SwitchTile(val id: String, val titleFr: String, val detailFr: String?, val enabled: Boolean, val selected: Boolean)

/** La case de confirmation ponctuelle à l'écran. */
data class SwitchConfirmScene(val labelFr: String, val checked: Boolean, val requiredFr: String?, val elsewhereFr: String?, val continueEnabled: Boolean)

/** La liste « Choisir sur place ». */
data class SwitchOnSiteScene(val introFr: String, val items: List<SwitchTile>)

/** Les gestes de la feuille ; l'hôte les traduit (moteur, navigation) — l'Experience ne navigue pas. */
sealed interface SwitchIntent {
    data class Tile(val id: String) : SwitchIntent
    data class Confirm(val checked: Boolean) : SwitchIntent
    data object Continue : SwitchIntent
    data class ToggleOnSite(val id: String) : SwitchIntent
    data class OtherMinutes(val minutes: Int) : SwitchIntent
    data object Back : SwitchIntent
}

data class SwitchScene(
    val step: SwitchStep,
    /** Rang de la question posée, sur le nombre de questions de ce parcours (étapes passées d'office exclues). */
    val questionIndex: Int,
    val questionCount: Int,
    val questionFr: String,
    /** « Musculation · Full Body · 45 min » : ce qui est déjà répondu, y compris une étape passée d'office. */
    val crumbFr: String?,
    val tiles: List<SwitchTile>,
    val proposal: SwitchProposal?,
    /** « Garder « Haut du corps » » : la séance prévue reste à un toucher, à chaque étape ; sinon « Fermer sans commencer ». */
    val keepFr: String?,
    /** Libellé du retour : « Fermer » à la première étape, sinon « Étape précédente ». */
    val backFr: String,
    /** « Rien n'est enregistré avant « Commencer »… » : la promesse de la feuille, en tête. */
    val promiseFr: String = SessionSwitch.PROMISE_FR,
    val confirm: SwitchConfirmScene? = null,
    val onSite: SwitchOnSiteScene? = null,
    /** Refus prévisible montré (étape [SwitchStep.REFUSED]). */
    val refusal: RefusalScene2027? = null,
    /** « Autre durée » ouverte : ses bornes. */
    val otherMinutes: IntRange? = null,
    /** « Voir la séance complète » et « Commencer » ne s'affichent qu'avec une proposition prête. */
    val canStart: Boolean = false,
    /**
     * Le titre de la feuille reprend le bouton qui l'ouvre (CV-SEANCE-10, [DayActions.entry]) : « Changer ma séance »
     * quand une séance est prévue, « Choisir une séance » sinon. Montré tant qu'aucune réponse n'est dans le fil.
     */
    val titleFr: String = DayActions.CHANGE_FR,
)

object SessionSwitch {
    const val PROMISE_FR = "Rien n'est enregistré avant « Commencer ». Votre programme et vos objectifs ne changent pas."
    const val CLOSE_FR = "Fermer sans commencer"
    const val OTHER_DURATION_ID = "other"
    const val OTHER_DURATION_FR = "Autre durée"
    const val NO_EQUIPMENT_ID = "none"
    const val SAVED_EQUIPMENT_ID = "saved"
    const val ON_SITE_ID = "onsite"
    const val NO_SAVED_EQUIPMENT_FR = "Aucun matériel enregistré"
    const val ON_SITE_INTRO_FR = "Cochez ce que vous avez sous la main pour cette séance. Votre matériel enregistré ne change pas."
    const val SEE_FULL_FR = "Voir la séance complète"
    const val START_FR = "Commencer"

    /**
     * La carte de proposition tirée de l'aperçu complet (CV-SEANCE-8) : même titre, même durée (`PlanDurations`), mêmes
     * noms d'étape, même ligne de prescription, même « À savoir ». Work n'a qu'à appeler `PlanPreviews.of(plan, …, words,
     * know)` puis cette fonction : la carte et « Voir la séance complète » ne peuvent plus diverger.
     */
    fun ready(preview: PlanPreviewScene, requestedMinutes: Int?, intensityFr: String? = null, whyFr: String? = null): SwitchProposal.Ready =
        SwitchProposal.Ready(
            titleFr = preview.titleFr,
            minutes = preview.minutes,
            intensityFr = intensityFr,
            blocksFr = PlanPreviews.blocksFr(preview),
            highlightsFr = PlanPreviews.highlightsFr(preview),
            whyFr = whyFr,
            gapFr = OnDemandWords.gapFr(requestedMinutes, preview.minutes)?.takeIf { g -> preview.know?.linesFr?.contains(g) != true },
            know = preview.know,
        )

    /**
     * L-CL-29 : un refus ne repropose jamais la durée déjà refusée. Le moteur peut redire la même borne (« au moins
     * 16 min » refusé à 16 min, mobilité, CW-ENGINES-003) : sans cette garde, « Voir la séance en 16 min » boucle.
     * [askedMinutes] : la durée de la demande refusée.
     */
    fun withoutRepeatedDuration(r: RefusalScene2027, askedMinutes: Int?): RefusalScene2027 =
        r.copy(actions = r.actions.filter { a -> a.action != OnDemandAction2027.SEE_WITH_MINUTES ||
            (a.minutes != null && (askedMinutes == null || a.minutes > askedMinutes)) })

    /** « 45 min », « 1 h », « 1 h 15 ». */
    fun minutesFr(m: Int): String = when {
        m < 60 -> "$m min"
        m % 60 == 0 -> "${m / 60} h"
        else -> "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
    }

    private fun sportOf(sports: List<SwitchSport>, c: SwitchChoice) = sports.firstOrNull { it.option.id == c.sport }
    private fun practiceOf(s: SwitchSport, c: SwitchChoice) = s.practices.firstOrNull { it.option.id == c.practice }

    /** Les types offerts : ceux de la pratique choisie, sinon ceux du sport. */
    private fun typesOf(s: SwitchSport, c: SwitchChoice): List<SwitchOption>? =
        if (s.practices.isEmpty()) s.types else practiceOf(s, c)?.types

    private fun sole(options: List<SwitchOption>) = options.singleOrNull()?.takeIf { it.available && it.refusal == null }
    private fun solePractice(s: SwitchSport) = s.practices.singleOrNull()?.takeIf { it.option.available && it.option.refusal == null }
    private fun soleMinutes(s: SwitchSport) = s.minutes.singleOrNull()?.takeIf { s.otherMinutes == null }

    /** Complète d'office une étape à un seul choix (une seule pratique, un seul type, une seule durée). */
    fun settle(sports: List<SwitchSport>, c: SwitchChoice): SwitchChoice {
        val s = sportOf(sports, c) ?: return SwitchChoice(refusedOption = c.refusedOption.takeIf { c.sport == null })
        var next = c
        if (s.practices.isNotEmpty() && next.practice == null) solePractice(s)?.let { next = next.copy(practice = it.option.id) }
        val types = typesOf(s, next)
        if (types != null && next.type == null) sole(types)?.let { next = next.copy(type = it.id) }
        if (next.type != null && s.confirmation?.preChecked == true && next.confirmed == null) next = next.copy(confirmed = true)
        if (next.type != null && next.minutes == null && confirmDone(s, next)) soleMinutes(s)?.let { next = next.copy(minutes = it) }
        return next
    }

    private fun confirmDone(s: SwitchSport, c: SwitchChoice) = s.confirmation == null || c.confirmed == true
    private fun equipmentDone(s: SwitchSport, c: SwitchChoice) =
        s.equipment == null || c.equipment == SwitchEquipmentChoice.NONE || c.equipment == SwitchEquipmentChoice.SAVED ||
            c.equipment == SwitchEquipmentChoice.ON_SITE && c.onSiteDone

    private fun optionAt(sports: List<SwitchSport>, c: SwitchChoice, step: SwitchStep, id: String): SwitchOption? = when (step) {
        SwitchStep.SPORT -> sports.firstOrNull { it.option.id == id }?.option
        SwitchStep.PRACTICE -> sportOf(sports, c)?.practices?.firstOrNull { it.option.id == id }?.option
        SwitchStep.TYPE -> sportOf(sports, c)?.let { typesOf(it, c) }?.firstOrNull { it.id == id }
        else -> null
    }

    fun pickSport(sports: List<SwitchSport>, id: String): SwitchChoice {
        val o = sports.firstOrNull { it.option.id == id }?.option
        if (o?.refusal != null) return SwitchChoice(refusedOption = id)
        return settle(sports, SwitchChoice(sport = id))
    }

    fun pickPractice(sports: List<SwitchSport>, c: SwitchChoice, id: String): SwitchChoice {
        val o = optionAt(sports, c, SwitchStep.PRACTICE, id)
        if (o?.refusal != null) return c.copy(refusedOption = id)
        return settle(sports, SwitchChoice(sport = c.sport, practice = id))
    }

    fun pickType(sports: List<SwitchSport>, c: SwitchChoice, id: String): SwitchChoice {
        val o = optionAt(sports, c, SwitchStep.TYPE, id)
        if (o?.refusal != null) return c.copy(refusedOption = id)
        return settle(sports, c.copy(type = id, minutes = null, confirmed = null, equipment = null, onSite = emptySet(), onSiteDone = false, refusedOption = null))
    }

    fun pickMinutes(c: SwitchChoice, m: Int) = c.copy(minutes = m, otherDuration = false)

    fun pickEquipment(c: SwitchChoice, id: String): SwitchChoice = when (id) {
        NO_EQUIPMENT_ID -> c.copy(equipment = SwitchEquipmentChoice.NONE, onSite = emptySet(), onSiteDone = false)
        SAVED_EQUIPMENT_ID -> c.copy(equipment = SwitchEquipmentChoice.SAVED, onSite = emptySet(), onSiteDone = false)
        ON_SITE_ID -> c.copy(equipment = SwitchEquipmentChoice.ON_SITE, onSiteDone = false)
        else -> c
    }

    fun toggleOnSite(c: SwitchChoice, id: String) = c.copy(onSite = if (id in c.onSite) c.onSite - id else c.onSite + id)

    /**
     * Applique un geste ([SwitchIntent]) ; null : fermer la feuille (retour depuis la première étape). L'hôte ne garde
     * que [SwitchChoice] et l'état de la case de confirmation ([confirmChecked]).
     */
    fun on(sports: List<SwitchSport>, c: SwitchChoice, intent: SwitchIntent, confirmChecked: Boolean = false): SwitchChoice? {
        val step = step(sports, c)
        return when (intent) {
            is SwitchIntent.Tile -> when (step) {
                SwitchStep.SPORT -> pickSport(sports, intent.id)
                SwitchStep.PRACTICE -> pickPractice(sports, c, intent.id)
                SwitchStep.TYPE -> pickType(sports, c, intent.id)
                SwitchStep.DURATION -> if (intent.id == OTHER_DURATION_ID) c.copy(otherDuration = true) else intent.id.toIntOrNull()?.let { pickMinutes(c, it) } ?: c
                SwitchStep.EQUIPMENT -> pickEquipment(c, intent.id)
                else -> c
            }
            is SwitchIntent.Confirm -> c
            SwitchIntent.Continue -> when (step) {
                SwitchStep.CONFIRM -> if (confirmChecked) settle(sports, c.copy(confirmed = true)) else c
                SwitchStep.EQUIPMENT -> if (c.equipment == SwitchEquipmentChoice.ON_SITE) c.copy(onSiteDone = true) else c
                else -> c
            }
            is SwitchIntent.ToggleOnSite -> toggleOnSite(c, intent.id)
            is SwitchIntent.OtherMinutes -> {
                val range = sportOf(sports, c)?.otherMinutes
                if (range != null && intent.minutes in range) pickMinutes(c, intent.minutes) else c
            }
            SwitchIntent.Back -> back(sports, c)
        }
    }

    /** Revient à la dernière question **posée** (une étape passée d'office est passée aussi au retour) ; null : fermer. */
    fun back(sports: List<SwitchSport>, c: SwitchChoice): SwitchChoice? {
        val s = sportOf(sports, c)
        if (c.refusedOption != null) return c.copy(refusedOption = null)
        if (c.otherDuration) return c.copy(otherDuration = false)
        if (s == null) return if (c.sport != null) SwitchChoice() else null
        val types = typesOf(s, c)
        return when {
            s.equipment != null && c.equipment != null -> when {
                c.equipment == SwitchEquipmentChoice.ON_SITE && c.onSiteDone -> c.copy(onSiteDone = false)
                else -> c.copy(equipment = null, onSite = emptySet(), onSiteDone = false)
            }
            c.minutes != null && soleMinutes(s) == null -> c.copy(minutes = null)
            c.confirmed == true && s.confirmation != null && !s.confirmation.preChecked ->
                c.copy(confirmed = null, minutes = null)
            c.type != null && types != null && sole(types) == null -> c.copy(type = null, minutes = null, confirmed = null)
            c.practice != null && solePractice(s) == null -> SwitchChoice(sport = c.sport)
            else -> SwitchChoice()
        }
    }

    fun step(sports: List<SwitchSport>, c: SwitchChoice): SwitchStep {
        if (c.refusedOption != null) return SwitchStep.REFUSED
        val s = sportOf(sports, c) ?: return SwitchStep.SPORT
        return when {
            s.practices.isNotEmpty() && c.practice == null -> SwitchStep.PRACTICE
            c.type == null -> SwitchStep.TYPE
            !confirmDone(s, c) -> SwitchStep.CONFIRM
            c.minutes == null -> SwitchStep.DURATION
            !equipmentDone(s, c) -> SwitchStep.EQUIPMENT
            else -> SwitchStep.PROPOSAL
        }
    }

    /**
     * Une proposition déjà revue reste affichée pendant le rechargement du catalogue,
     * et tant que l'étape, la demande, la preuve, les faits et le pont n'ont pas changé.
     * Une recréation ne doit pas la jeter pour en calculer une autre à une heure nouvelle.
     */
    fun keepReviewedProposal(
        catalogReady: Boolean,
        atProposal: Boolean,
        demandMatches: Boolean,
        proofMatches: Boolean,
        factsUnchanged: Boolean,
        bridgeReady: Boolean,
    ): Boolean = !catalogReady || (atProposal && demandMatches && proofMatches && factsUnchanged && bridgeReady)

    /** Forme d'avant CV-SEANCE-7, gardée pour les hôtes qui n'ont pas d'étapes nouvelles. */
    fun step(c: SwitchChoice): SwitchStep = when {
        c.sport == null -> SwitchStep.SPORT
        c.type == null -> SwitchStep.TYPE
        c.minutes == null -> SwitchStep.DURATION
        else -> SwitchStep.PROPOSAL
    }

    /** Les questions posées pour ce sport (les étapes à un seul choix ne comptent pas). */
    private fun asked(s: SwitchSport?, c: SwitchChoice): List<SwitchStep> {
        if (s == null) return listOf(SwitchStep.SPORT, SwitchStep.TYPE, SwitchStep.DURATION)
        val types = typesOf(s, c)
        return listOfNotNull(
            SwitchStep.SPORT,
            SwitchStep.PRACTICE.takeIf { s.practices.isNotEmpty() && solePractice(s) == null },
            SwitchStep.TYPE.takeIf { types == null || sole(types) == null },
            SwitchStep.CONFIRM.takeIf { s.confirmation != null && !s.confirmation.preChecked },
            SwitchStep.DURATION.takeIf { soleMinutes(s) == null },
            SwitchStep.EQUIPMENT.takeIf { s.equipment != null },
        )
    }

    private fun questionFr(step: SwitchStep, proposal: SwitchProposal?, s: SwitchSport?): String = when (step) {
        SwitchStep.SPORT -> "Quel sport ?"
        SwitchStep.PRACTICE -> "Quelle pratique ?"
        // Le sport est dans le fil juste au-dessus ; pas de minuscule forcée (« HYROX », « Pilates »).
        SwitchStep.TYPE -> "Quel type de séance ?"
        SwitchStep.CONFIRM -> when (s?.confirmation?.kind) {
            OnDemandConfirmation2027.SUPERVISED_POOL -> "Où nagez-vous aujourd'hui ?"
            else -> "Avez-vous un vélo sous la main ?"
        }
        SwitchStep.DURATION -> "Combien de temps avez-vous ?"
        SwitchStep.EQUIPMENT -> "Avec quel matériel ?"
        SwitchStep.REFUSED -> OnDemandWords.REFUSAL_TITLE_FR
        SwitchStep.PROPOSAL -> when (proposal ?: SwitchProposal.Preparing) {
            is SwitchProposal.Ready -> "Proposition prête"
            is SwitchProposal.None, is SwitchProposal.Refused -> "Rien ne tient dans ces choix"
            SwitchProposal.Preparing -> "Préparation de votre séance…"
        }
    }

    /**
     * La scène. [confirmChecked] : la case de confirmation telle que l'hôte la garde avant « Continuer » (non cochée par
     * défaut, sauf vélo précoché). [plannedFr] : la séance prévue que l'on peut garder ; null : « Fermer sans commencer ».
     */
    fun scene(sports: List<SwitchSport>, choice: SwitchChoice, proposal: SwitchProposal?, plannedFr: String?, confirmChecked: Boolean = false): SwitchScene {
        val c = settle(sports, choice)
        val s = sportOf(sports, c)
        val practice = s?.let { practiceOf(it, c) }
        val types = s?.let { typesOf(it, c) }
        val type = types?.firstOrNull { it.id == c.type }
        val step = step(sports, c)
        val equipmentFr = when (c.equipment) {
            SwitchEquipmentChoice.NONE -> "Sans matériel"
            SwitchEquipmentChoice.SAVED -> "Mon matériel"
            SwitchEquipmentChoice.ON_SITE -> if (c.onSiteDone) "Matériel sur place" else null
            null -> null
        }
        val crumb = listOfNotNull(s?.option?.titleFr, practice?.option?.titleFr?.takeIf { it != s?.option?.titleFr }, type?.titleFr, c.minutes?.let(::minutesFr), equipmentFr)
            .joinToString(" · ").ifEmpty { null }
        fun tile(o: SwitchOption) = SwitchTile(o.id, o.titleFr, o.unavailableFr ?: o.detailFr, o.available, false)
        val tiles = when (step) {
            SwitchStep.SPORT -> sports.map { tile(it.option) }
            SwitchStep.PRACTICE -> s!!.practices.map { tile(it.option) }
            SwitchStep.TYPE -> types.orEmpty().map(::tile)
            SwitchStep.DURATION -> s!!.minutes.map { SwitchTile(it.toString(), minutesFr(it), null, true, false) } +
                listOfNotNull(s.otherMinutes?.let { SwitchTile(OTHER_DURATION_ID, OTHER_DURATION_FR, null, true, c.otherDuration) })
            SwitchStep.EQUIPMENT -> s!!.equipment!!.let { e ->
                listOf(
                    SwitchTile(NO_EQUIPMENT_ID, "Sans matériel", null, true, c.equipment == SwitchEquipmentChoice.NONE),
                    SwitchTile(SAVED_EQUIPMENT_ID, "Mon matériel enregistré",
                        if (e.savedFr.isEmpty()) NO_SAVED_EQUIPMENT_FR else e.savedFr.joinToString(" · "), e.savedFr.isNotEmpty(),
                        c.equipment == SwitchEquipmentChoice.SAVED),
                    SwitchTile(ON_SITE_ID, "Choisir sur place", null, true, c.equipment == SwitchEquipmentChoice.ON_SITE),
                )
            }
            else -> emptyList()
        }
        val refused = c.refusedOption?.let { id ->
            (sports.firstOrNull { it.option.id == id }?.option
                ?: s?.practices?.firstOrNull { it.option.id == id }?.option
                ?: types?.firstOrNull { it.id == id })?.refusal
        }
        val confirmation = s?.confirmation
        val confirm = if (step == SwitchStep.CONFIRM && confirmation != null) {
            val checked = confirmChecked || confirmation.preChecked
            SwitchConfirmScene(confirmation.labelFr, checked, confirmation.requiredFr.takeIf { !checked }, confirmation.elsewhereFr, checked)
        } else null
        val onSite = if (step == SwitchStep.EQUIPMENT && c.equipment == SwitchEquipmentChoice.ON_SITE)
            SwitchOnSiteScene(ON_SITE_INTRO_FR, s!!.equipment!!.items.map { SwitchTile(it.id, it.titleFr, it.unavailableFr ?: it.detailFr, it.available, it.id in c.onSite) })
        else null
        val questions = asked(s, c)
        val index = when (step) {
            SwitchStep.REFUSED, SwitchStep.PROPOSAL -> questions.size
            else -> (questions.indexOf(step) + 1).coerceAtLeast(1)
        }
        val shown = if (step == SwitchStep.PROPOSAL) proposal ?: SwitchProposal.Preparing else null
        val planned = plannedFr?.trim()?.takeIf { it.isNotEmpty() }
        return SwitchScene(
            step = step, questionIndex = index, questionCount = questions.size, questionFr = questionFr(step, shown, s),
            crumbFr = crumb, tiles = tiles, proposal = shown,
            keepFr = planned?.let { "Garder « $it »" } ?: CLOSE_FR,
            backFr = if (step == SwitchStep.SPORT) "Fermer" else "Étape précédente",
            confirm = confirm, onSite = onSite, refusal = refused.takeIf { step == SwitchStep.REFUSED },
            otherMinutes = s?.otherMinutes?.takeIf { step == SwitchStep.DURATION && c.otherDuration },
            canStart = shown is SwitchProposal.Ready,
            titleFr = DayActions.entry(planned).sheetTitleFr,
        )
    }
}
