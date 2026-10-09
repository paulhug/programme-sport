package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.Plan
import com.programmesport.anatomy.Highlight
import com.programmesport.editorial.EditorialEntry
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
)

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
    val context: List<ContextRow>,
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

data class SessionTeaser(val planId: String, val nameFr: String, val durationFr: String, val intensityFr: String, val rank: Int)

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
)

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

data class ContextRow(val kind: Kind, val titleFr: String, val subtitleFr: String, val target: String) {
    enum class Kind { LAST_ACTIVITY, GOALS, TRAINING, HEALTH }
}

data class QuickAction(val id: Id, val labelFr: String, val active: Boolean = false) {
    enum class Id { OTHER_SPORT, PAIN, EQUIPMENT, REST, ASK_WHY, PERSONALIZE }
}
