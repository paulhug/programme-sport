package com.programmesport.experience.assistant

import com.programmesport.experience.training.Address2027
import com.programmesport.experience.training.OnDemandReport2027
import com.programmesport.experience.training.OnDemandRequest2027
import com.programmesport.experience.training.OnDemandWords
import com.programmesport.experience.training.Refusal2027
import com.programmesport.experience.training.RefusalAction2027
import com.programmesport.experience.training.RefusalContext2027
import com.programmesport.experience.training.SessionSwitch
import java.time.ZoneId

/*
 * Une séance demandée à l'Assistant (CV-SEANCE-11, convergence du 18 octobre 2026). Le moteur reste seul juge :
 * `SessionOnDemandConversation.turn` (Work) pose une question, propose une séance ou la refuse. Ici, l'Experience dit ce
 * tour au tutoiement, de bout en bout, et lui donne **une action par cas** : « Voir la séance » pour une proposition,
 * « Choisir dans la liste » pour une question, l'action de CV-SEANCE-3 pour un refus (ou aucune). Les mots viennent
 * d'[OnDemandWords] ([Address2027.TU]) : mêmes faits, mêmes règles qu'à l'écran « Changer ma séance ». Les phrases du
 * moteur restent reconnues par `OnDemandPhrases`, seul repli en attendant des causes typées.
 *
 * ## Adaptateur Codex / Work
 *
 * - [AssistantSessionTurn2027] depuis `OnDemandConversationTurn` :
 *   - `Ask(question, _)` → [AssistantSessionTurn2027.Ask] (`OnDemandQuestion.KIND`/`MINUTES` par `valueOf(name)`), avec ce
 *     que l'état a déjà retenu (`OnDemandConversationState.kind`, `minutes`…, en [OnDemandRequest2027] dès que `kind` est
 *     connu) ; le `reason` du moteur reste au diagnostic.
 *   - `Offered(proposal, facts, summary)` → [AssistantSessionTurn2027.Offered] avec l'[OnDemandReport2027] construit comme
 *     pour la feuille (CW-TRAINING-007) ; `facts` et `summary` restent au diagnostic (« Séance calculée par le moteur… »
 *     ne s'affiche plus, CV-COMMUN-3).
 *   - `Refused(blockers, _)` → [AssistantSessionTurn2027.Refused] avec `blockers.map { OnDemandPhrases.refusal(it, sessionOpen) }`.
 * - `AssistantOnDemand.plan` : `answer = scene.answerFr` ; une `AssistantAction` par entrée de [AssistantSessionScene2027.actions]
 *   (au lieu de l'unique « Voir et préparer cette séance », servie aux trois cas), `target` = l'état encodé comme aujourd'hui.
 * - Gestes ([AssistantSessionAction2027]) : voir chaque valeur. Après « Commencer » : [AssistantSessionFlow2027].
 */

/** Miroir de `OnDemandQuestion` : ce qui manque pour calculer une séance. */
enum class AssistantSessionQuestion2027 { KIND, MINUTES }

/** Un tour de séance à la demande dans l'Assistant, tel que le moteur l'a rendu. */
sealed interface AssistantSessionTurn2027 {
    /**
     * Une seule information manque. [request] : ce que la conversation a déjà établi quand la discipline est connue
     * (question [AssistantSessionQuestion2027.MINUTES]) ; [minutes] : la durée déjà dite quand c'est la discipline qui manque.
     */
    data class Ask(
        val question: AssistantSessionQuestion2027,
        val request: OnDemandRequest2027? = null,
        val minutes: Int? = null,
        val hyroxGoalFr: String? = null,
    ) : AssistantSessionTurn2027

    /** Une séance calculée, rien d'écrit. */
    data class Offered(val report: OnDemandReport2027, val hyroxGoalFr: String? = null) : AssistantSessionTurn2027

    /** Aucune séance : les refus du moteur, reconnus par `OnDemandPhrases.refusal`. */
    data class Refused(val refusals: List<Refusal2027>, val context: RefusalContext2027 = RefusalContext2027()) : AssistantSessionTurn2027
}

/** Ce que l'hôte ouvre ; l'Experience ne navigue pas, et aucun geste n'écrit avant la confirmation de l'écran ouvert. */
enum class AssistantSessionAction2027 {
    /** La feuille « Changer ma séance », à l'aperçu de la séance proposée ; rien n'est écrit avant « Commencer ». */
    SEE_SESSION,
    /** La feuille « Changer ma séance », préremplie avec ce que la conversation a établi, ouverte à l'étape qui manque. */
    CHOOSE_FROM_LIST,
    /** L'action d'un refus (CV-SEANCE-3), [AssistantSessionButton2027.refusal] : mêmes écrans que depuis la feuille. */
    REFUSAL,
}

data class AssistantSessionButton2027(
    val action: AssistantSessionAction2027,
    val labelFr: String,
    /** [AssistantSessionAction2027.REFUSAL] seulement. */
    val refusal: RefusalAction2027? = null,
)

/** Le tour dit par l'Assistant : une phrase au tutoiement, ses lignes, et ses actions. */
data class AssistantSessionScene2027(
    /** « Je te propose « Course · tempo » : 38 min. Rien n'est enregistré tant que tu n'as pas touché « Commencer ». » */
    val messageFr: String,
    /** « À savoir » (proposition) ou « Pas de séance guidée pour l'instant » (refus) ; null : pas de bloc. */
    val titleFr: String?,
    /** Les lignes du bloc, au tutoiement ; aucune ne nomme le moteur. */
    val linesFr: List<String>,
    /** « Le moteur indique : « … » », une fois par phrase non reconnue, en petit (ENGINES §2.5). */
    val engineFr: List<String>,
    /** Les phrases du moteur telles quelles, seulement avec les diagnostics développeur. */
    val diagnosticFr: List<String>,
    /** Une action par cas ; vide : aucun bouton. */
    val actions: List<AssistantSessionButton2027>,
) {
    /**
     * La réponse écrite dans le fil (`AssistantTurn.answer`), dans l'ordre de l'écran : la phrase, le titre et ses lignes,
     * puis les citations du moteur. Les diagnostics n'y entrent jamais : le fil se garde et se copie.
     */
    val answerFr: String
        get() = buildList {
            if (messageFr.isNotBlank()) add(messageFr)
            if (titleFr != null && linesFr.isNotEmpty()) add((listOf(titleFr) + linesFr).joinToString("\n"))
            if (engineFr.isNotEmpty()) add(engineFr.joinToString("\n"))
        }.joinToString("\n\n")
}

object AssistantSessionTurns {
    const val SEE_SESSION_FR = "Voir la séance"
    const val CHOOSE_FROM_LIST_FR = "Choisir dans la liste"
    const val START_FR = "Commencer"
    const val NOTHING_SAVED_FR = "Rien n'est enregistré tant que tu n'as pas touché « $START_FR »."
    const val ASK_KIND_FR = "Quelle discipline veux-tu travailler aujourd'hui ?"

    /** « Je te propose « Course · tempo » : 38 min. Rien n'est enregistré tant que tu n'as pas touché « Commencer ». » */
    fun offerFr(titleFr: String, minutes: Int?): String =
        "Je te propose « ${titleFr.trim()} »" + (minutes?.takeIf { it > 0 }?.let { " : ${SessionSwitch.minutesFr(it)}" } ?: "") + ". $NOTHING_SAVED_FR"

    /** La question qui manque, et ce qui est déjà retenu : rien de ce qui a été dit n'est redemandé. */
    fun askFr(ask: AssistantSessionTurn2027.Ask): String = when (ask.question) {
        AssistantSessionQuestion2027.KIND ->
            ASK_KIND_FR + (ask.minutes?.takeIf { it > 0 }?.let { " Je garde tes ${SessionSwitch.minutesFr(it)}." } ?: "")
        AssistantSessionQuestion2027.MINUTES -> ask.request
            ?.let { "Combien de temps as-tu pour « ${OnDemandWords.sessionTitleFr(it, ask.hyroxGoalFr)} » ?" }
            ?: "Combien de temps as-tu aujourd'hui ?"
    }

    fun scene(turn: AssistantSessionTurn2027, zone: ZoneId, now: Long, diagnostics: Boolean = false): AssistantSessionScene2027 = when (turn) {
        is AssistantSessionTurn2027.Ask -> AssistantSessionScene2027(
            askFr(turn), null, emptyList(), emptyList(), emptyList(),
            listOf(AssistantSessionButton2027(AssistantSessionAction2027.CHOOSE_FROM_LIST, CHOOSE_FROM_LIST_FR)),
        )
        is AssistantSessionTurn2027.Offered -> {
            val know = OnDemandWords.lines(turn.report, zone, now, diagnostics, Address2027.TU)
            AssistantSessionScene2027(
                offerFr(OnDemandWords.sessionTitleFr(turn.report.request, turn.hyroxGoalFr), turn.report.estimatedMinutes),
                know.titleFr.takeIf { know.linesFr.isNotEmpty() }, know.linesFr, know.engineFr, know.diagnosticFr,
                listOf(AssistantSessionButton2027(AssistantSessionAction2027.SEE_SESSION, SEE_SESSION_FR)),
            )
        }
        is AssistantSessionTurn2027.Refused -> {
            val r = OnDemandWords.refusal(turn.refusals, turn.context, diagnostics, Address2027.TU)
            AssistantSessionScene2027(
                "", r.titleFr, r.linesFr, r.engineFr, r.diagnosticFr,
                r.actions.map { AssistantSessionButton2027(AssistantSessionAction2027.REFUSAL, it.labelFr, it) },
            )
        }
    }
}

/**
 * Après « Commencer » dans la feuille ouverte depuis l'Assistant (CV-SEANCE-11) : la séance vivante s'ouvre, pas le
 * Coach (`navigate("coach")` disparaît). « Retour » depuis la séance vivante ramène à la conversation, intacte : le même
 * fil, la même position de lecture (le tour qui portait la proposition), le brouillon gardé ([AssistantDraftPolicy] :
 * quitter l'écran le garde), quelle que soit la durée de la séance ([AssistantResume] ne s'applique pas à ce retour).
 */
object AssistantSessionFlow2027 {
    enum class AfterStart { OPEN_LIVE_SESSION }

    /** Où mène « Retour » depuis une séance commencée dans l'Assistant. */
    enum class BackTo { SAME_CONVERSATION_SAME_POSITION }

    val AFTER_START = AfterStart.OPEN_LIVE_SESSION
    val BACK = BackTo.SAME_CONVERSATION_SAME_POSITION

    /** Le brouillon survit à l'aller-retour vers la séance vivante. */
    val KEEPS_DRAFT: Boolean get() = AssistantDraftPolicy.keeps(AssistantDraftPolicy.Event.SCREEN_LEFT)
}
