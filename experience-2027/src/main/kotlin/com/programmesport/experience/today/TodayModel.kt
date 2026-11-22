package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.Plan
import com.programmesport.anatomy.Highlight
import com.programmesport.editorial.EditorialEntry
import com.programmesport.experience.journal.ActivityOutcome
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

// ---------------------------------------------------------------------------------------------
// Entrées : ce que l'application sait aujourd'hui. Rien n'est inventé en aval de ces données.
// ---------------------------------------------------------------------------------------------

/** Une séance proposée par la trajectoire. Son rang est un ordre indicatif, **pas une date**. */
data class PlannedSession(
    val plan: Plan,
    val estimatedMinutes: Int,
    val intensityFr: String,
    val priorityFr: String,
    val goalsFr: List<String>,
    /** Le créneau peut-il encore bouger (moteur : « Prête à vérifier / Probable / Prévisionnelle ») ; jamais un rendez-vous. */
    val stability: com.programmesport.experience.engines.SlotStability? = null,
)

sealed interface Trajectory {
    data object Computing : Trajectory
    data class Failed(val messageFr: String) : Trajectory
    /** [engineMessageFr] : le message du moteur de recommandation (raison du choix du jour). */
    data class Ready(val sessions: List<PlannedSession>, val engineMessageFr: String? = null) : Trajectory
}

/** Activité réalisée, telle que le journal la connaît. Une durée absente reste absente. */
data class DayActivity(
    val id: String,
    val date: LocalDate,
    val sportFr: String,
    val seconds: Long?,
    /** Données à relire (source douteuse, doublon possible) : exclues des volumes, jamais cachées. */
    val needsReview: Boolean = false,
    /** Clé de sport du journal (`run`, `strength`…) : famille et couleur dans la semaine. */
    val sportKey: String = "",
    /** État du journal. Une séance partielle n'est jamais présentée comme réalisée. */
    val outcome: ActivityOutcome = ActivityOutcome.COMPLETED,
    /** Corrigée après enregistrement : dit à côté de l'état, sans le changer. */
    val corrected: Boolean = false,
)

/** Familles de sport de la semaine : une couleur chacune, jamais un score. */
enum class SportFamily(val labelFr: String) {
    STRENGTH("Musculation"), RUN("Course"), WALK("Marche"), BIKE("Vélo"), SWIM("Natation"), OTHER("Autres");
    companion object {
        fun of(key: String): SportFamily = when (key) {
            "strength", "hyrox", "mobility" -> STRENGTH
            "run" -> RUN
            "walk", "ruck", "hike" -> WALK
            "bike" -> BIKE
            "swim" -> SWIM
            else -> OTHER
        }
    }
}

/** Objectif actif, tel que le journal le connaît (la progression chiffrée reste dans Progrès). */
data class TodayGoal(val id: String, val nameFr: String, val deadline: LocalDate? = null, val programFr: String? = null)

/** Séance ouverte en ce moment (barre de reprise) : le héros la reprend au lieu d'en proposer une autre. */
data class LiveNote(val nameFr: String, val nowFr: String)

/** Repères pédagogiques d'un exercice (guide complet ou fiche essentielle), pour le geste du jour. */
data class GestureFacts(val keyPointsFr: List<String>, val errors: List<Pair<String, String?>>, val tierFr: String)

fun interface GestureSource { fun facts(exerciseId: String): GestureFacts? }

/** Une mesure réellement reçue d'une source santé, avec son instant et sa source. */
data class ObservedSignal(val key: String, val labelFr: String, val valueFr: String, val at: Instant, val sourceFr: String)

sealed interface SignalsInput {
    data object Loading : SignalsInput
    data object Failed : SignalsInput
    data class Ready(val signals: List<ObservedSignal>) : SignalsInput
}

data class TodayInputs(
    val now: ZonedDateTime,
    val trajectory: Trajectory,
    /** L'utilisateur a choisi de se reposer aujourd'hui (réversible). */
    val declined: Boolean = false,
    /** Propositions recalculées sans matériel (réversible). */
    val withoutEquipment: Boolean = false,
    val activities: List<DayActivity> = emptyList(),
    val signals: SignalsInput = SignalsInput.Ready(emptyList()),
    /** Phrase du jour et titre de semaine déjà choisis (et enregistrés) par la bibliothèque éditoriale. */
    val daily: EditorialEntry? = null,
    val weekTitle: EditorialEntry? = null,
    /** Phrases réellement montrées les jours passés (historique), pour la traversée des jours. */
    val pastPhrases: Map<LocalDate, EditorialEntry> = emptyMap(),
    /** Jours dont la phrase montrée n'existe plus dans la bibliothèque (référence conservée, texte retiré). */
    val retiredPhraseDays: Set<LocalDate> = emptySet(),
    val activeGoalsFr: List<String> = emptyList(),
    /** Sections choisies dans « Personnaliser Aujourd'hui » : `week`, `recent`, `trajectory`. */
    val sections: Set<String> = setOf("week", "recent", "trajectory"),
    /** Nom lisible d'un exercice du catalogue (l'identifiant sinon). */
    val exerciseNames: Map<String, String> = emptyMap(),
    /** Nombre de jours passés traversables par balayage (0 = pas de traversée vers le passé). */
    val pastDays: Int = 2,
    /** Objectifs actifs (le cap) ; [activeGoalsFr] reste lu quand cette liste est vide. */
    val goals: List<TodayGoal> = emptyList(),
    val live: LiveNote? = null,
    /**
     * La carte « Faite » : la séance du jour close et sa phrase d'explication (D-14). null quand
     * aucune séance du jour n'est close — rien n'est alors affirmé.
     */
    val doneSession: DoneSessionCard? = null,
)

// ---------------------------------------------------------------------------------------------
// Scène : ce que l'écran dessine. Aucune valeur calculée ici n'est affichée sans sa nature.
// ---------------------------------------------------------------------------------------------

data class TodayScene(
    val header: Header,
    /** Pages traversées par balayage horizontal : jours passés (du plus ancien), aujourd'hui, puis « Ensuite ». */
    val pages: List<DayPage>,
    val todayPage: Int,
    /** Rythme des derniers jours ; null si la section « Ma semaine » est masquée. */
    val rhythm: Rhythm?,
    val signals: SignalsView,
    /** Le geste à revoir avant la prochaine séance ; null sans séance proposée ni fiche. */
    val gesture: GestureFocus?,
    /** Le cap : objectifs suivis et leur échéance ; null si la section est masquée. */
    val cap: Cap?,
    /** Actions rapides du jour (sous l'objet principal et au toucher long). */
    val actions: List<QuickAction>,
    val contentDescriptionFr: String,
)

data class Header(val dateFr: String, val weekFr: String, val weekTitle: Line?)

/** Une phrase et son attribution complète (jamais l'une sans l'autre). */
data class Line(val entryId: String, val textFr: String, val attributionFr: String)

enum class EpigraphSize { LARGE, MEDIUM, SMALL }

data class Epigraph(val line: Line, val size: EpigraphSize, val kindFr: String)

sealed interface DayPage {
    val key: String
    val titleFr: String
    val epigraph: Epigraph?

    /** Un jour passé : ce qui a réellement été fait, et la phrase montrée ce jour-là. */
    data class Past(
        override val key: String,
        val date: LocalDate,
        override val titleFr: String,
        override val epigraph: Epigraph?,
        val activities: List<ActivityLine>,
        val summaryFr: String,
        /** Une phrase a été montrée ce jour-là, mais elle a depuis été retirée de la bibliothèque. */
        val phraseRetired: Boolean = false,
    ) : DayPage

    data class Today(
        override val titleFr: String,
        override val epigraph: Epigraph?,
        val hero: Hero,
        /** Ce qui est déjà enregistré aujourd'hui. */
        val doneToday: List<ActivityLine>,
        /**
         * La carte « Faite » : la séance du jour close, et la phrase qui dit ce qu'elle change.
         * D-14 — la même phrase que celle du bilan, pour la même séance et le même état des données
         * (source unique : `NextAfterSessionBinding`).
         */
        val doneSession: DoneSessionCard? = null,
    ) : DayPage { override val key = "today" }

    /** Les séances suivantes de la trajectoire, sans date inventée. */
    data class Next(
        override val titleFr: String,
        val sessions: List<SessionTeaser>,
        val noteFr: String,
    ) : DayPage {
        override val key = "next"
        override val epigraph: Epigraph? = null
    }
}

data class ActivityLine(val id: String, val sportFr: String, val detailFr: String, val needsReview: Boolean)

/**
 * La carte « Faite » du jour : la séance close, et la phrase déterministe qui dit ce que cette
 * séance change (ou ce qu'elle ne change pas). D-14 — cette phrase est celle du bilan, sans
 * deuxième rédaction : [com.programmesport.experience.training.NextAfterSessionBinding].
 */
data class DoneSessionCard(
    /** La séance close : elle reste son identité, son titre et son journal. */
    val sessionId: String,
    val titleFr: String,
    /** La phrase d'explication, mot pour mot celle du bilan. */
    val changeFr: String,
    /** Sa nature : changé, inchangé, inconnu, en calcul, ou rien de prévu. */
    val change: com.programmesport.experience.training.NextChange,
)

data class SessionTeaser(val planId: String, val nameFr: String, val durationFr: String, val intensityFr: String, val rank: Int,
    /** La justification du Coach, mot pour mot : une proposition garde son identité ET sa raison. */
    val whyFr: List<String> = emptyList())

sealed interface Hero {
    /** La prochaine séance proposée : l'objet principal de l'écran. */
    data class Session(
        val planId: String,
        val overlineFr: String,
        val nameFr: String,
        val durationFr: String,
        val intensityFr: String,
        val priorityFr: String,
        val goalsFr: String,
        val timeline: SessionTimeline,
        val focus: MuscleFocus?,
        val reasonsFr: List<String>,
        val engineMessageFr: String?,
        val withoutEquipment: Boolean,
        /** Une séance est ouverte : l'action principale la reprend. */
        val live: LiveNote? = null,
    ) : Hero

    /** Repos choisi : la proposition reste à portée, rien n'est perdu. */
    data class Rest(val titleFr: String, val bodyFr: String, val next: SessionTeaser?) : Hero

    /** Rien à proposer encore (historique vide) : première étape réelle. */
    data class Start(val titleFr: String, val bodyFr: String, val actionFr: String) : Hero

    data class Empty(val messageFr: String) : Hero
    data class Computing(val messageFr: String) : Hero
    data class Failure(val messageFr: String, val retryFr: String) : Hero
}

/**
 * Structure de la séance : un segment par étape, largeur proportionnelle au **nombre de séries**
 * (un fait de la prescription), jamais à une durée estimée par exercice qu'on n'a pas.
 */
data class SessionTimeline(val segments: List<Segment>, val blocks: List<BlockSpan>, val totalSets: Int) {
    data class Segment(
        val index: Int,
        val stepId: String,
        val exerciseId: String,
        val nameFr: String,
        val block: Block,
        val sets: Int,
        val start: Float,
        val end: Float,
        /** Prescription exacte (`Step.label()`), affichée au toucher. */
        val prescriptionFr: String,
    )

    data class BlockSpan(val block: Block, val labelFr: String, val start: Float, val end: Float)
}

/**
 * Muscles sollicités par la séance, agrégés depuis le catalogue anatomique (rôles validés par
 * exercice, pondérés par le nombre de séries). [coverage] / [total] : étapes principales dont
 * l'anatomie est connue ; une carte partielle le dit.
 */
data class MuscleFocus(
    val primaryFr: List<String>,
    val secondaryFr: List<String>,
    val highlights: List<Highlight>,
    val coverage: Int,
    val total: Int,
    val descriptionFr: String,
)

/** Rythme des derniers jours : durées **vérifiées** seulement ; une durée inconnue n'est pas un zéro. */
data class Rhythm(
    val days: List<RhythmDay>,
    val activeDays7: Int,
    val verified7Fr: String?,
    val toReview7: Int,
    /** Durée qui correspond à une barre pleine (au moins 45 min, pour qu'une courte sortie ne remplisse pas tout). */
    val scaleSeconds: Long,
    val headlineFr: String,
    val descriptionFr: String,
    /** Jours actifs des 7 jours précédents (jours 8 à 14) : une comparaison, pas un objectif. */
    val previousActiveDays7: Int = 0,
    /** Familles présentes sur les 14 jours, dans l'ordre de la légende. */
    val families: List<SportFamily> = emptyList(),
    /** Dernière activité (« Course · hier · 42 min ») ; null si la section « récent » est masquée. */
    val last: LastActivity? = null,
)

data class LastActivity(val id: String, val textFr: String)

/** Part d'une famille dans la barre d'un jour (durées vérifiées seulement). */
data class RhythmSegment(val family: SportFamily, val seconds: Long, val height: Float)

data class RhythmDay(
    val date: LocalDate,
    val labelFr: String,
    val initialFr: String,
    val isToday: Boolean,
    val count: Int,
    val verifiedSeconds: Long,
    /** Activités sans durée connue : un point, pas une barre. */
    val unknownDuration: Int,
    val toReview: Int,
    /** 0–1 : hauteur de la barre des durées vérifiées. */
    val height: Float,
    val detailFr: String,
    /** La barre découpée par famille de sport, de bas en haut. */
    val segments: List<RhythmSegment> = emptyList(),
    /** Familles des activités sans durée connue (des points, pas des barres). */
    val unknownFamilies: List<SportFamily> = emptyList(),
)

sealed interface SignalsView {
    data object Hidden : SignalsView
    data object Loading : SignalsView
    data class Failed(val retryFr: String) : SignalsView
    /** [secureWindow] : des valeurs de santé sont visibles, la fenêtre doit être protégée (FLAG_SECURE, Work). */
    data class Ready(val cards: List<SignalCard>, val secureWindow: Boolean) : SignalsView
}

enum class Freshness { FRESH, TODAY, OLDER }

data class SignalCard(val key: String, val labelFr: String, val valueFr: String, val whenFr: String, val sourceFr: String, val freshness: Freshness)

/**
 * Le geste du jour : un exercice principal de la prochaine séance et un repère de sa fiche, qui
 * changent d'un jour à l'autre. Rien n'est prescrit ici (la dose est celle de la séance).
 */
data class GestureFocus(
    val exerciseId: String,
    val nameFr: String,
    val keyPointFr: String,
    val errorFr: String?,
    val fixFr: String?,
    val tierFr: String,
    /** « Au programme de votre prochaine séance : 3 séries × 8 répétitions » */
    val whyFr: String,
)

data class Cap(val goals: List<GoalLine>, val inviteFr: String?, val moreFr: String?)

/** [programFr] : le programme qui porte cet objectif, nommé sur l'accueil (recette S21+, G1). */
data class GoalLine(val id: String, val nameFr: String, val deadlineFr: String, val soon: Boolean, val programFr: String? = null)

data class QuickAction(val id: Id, val labelFr: String, val active: Boolean = false) {
    enum class Id { OTHER_SPORT, PAIN, EQUIPMENT, REST, ASK_WHY, PERSONALIZE }
}
