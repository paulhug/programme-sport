package com.programmesport.experience.training

/*
 * « Changer ma séance » sans assistant (redressement après la bêta 0.46) :
 * Aujourd'hui → Changer ma séance → Sport → type → durée → proposition prête.
 * Trois touchers au plus ; une étape à un seul choix possible est passée (et dite dans le fil). La proposition
 * vient de l'hôte (moteur de Mistral Sport, raccord Cursor) : cette scène ne choisit aucun exercice et n'invente
 * aucune durée — elle ordonne les questions, garde les réponses et dit l'état de la proposition.
 */

/** Un choix offert par l'hôte ; indisponible = visible, désactivé, avec sa raison (jamais caché). */
data class SwitchOption(val id: String, val titleFr: String, val detailFr: String? = null, val unavailableFr: String? = null) {
    val available: Boolean get() = unavailableFr == null
}

/** Un sport, ses types de séance et les durées que le moteur sait tenir pour ce sport. */
data class SwitchSport(val option: SwitchOption, val types: List<SwitchOption>, val minutes: List<Int>)

/** Les réponses données jusqu'ici (l'hôte les garde, `rememberSaveable`). */
data class SwitchChoice(val sport: String? = null, val type: String? = null, val minutes: Int? = null)

sealed interface SwitchProposal {
    /** Le moteur calcule. */
    data object Preparing : SwitchProposal

    data class Ready(
        val titleFr: String,
        /** Durée estimée par le moteur (pas la durée demandée) ; dite telle quelle. */
        val minutes: Int,
        val intensityFr: String?,
        /** Les blocs, dans l'ordre (« Échauffement », « Force », « Retour au calme »). */
        val blocksFr: List<String>,
        /** Trois exercices au plus, les plus marquants. */
        val highlightsFr: List<String>,
        /** Pourquoi cette séance (une phrase du moteur), facultatif. */
        val whyFr: String? = null,
    ) : SwitchProposal

    /** Aucune séance ne tient dans ces choix ; la raison vient du moteur. */
    data class None(val reasonFr: String) : SwitchProposal
}

enum class SwitchStep { SPORT, TYPE, DURATION, PROPOSAL }

data class SwitchTile(val id: String, val titleFr: String, val detailFr: String?, val enabled: Boolean, val selected: Boolean)

data class SwitchScene(
    val step: SwitchStep,
    /** 1 à 3 pour les questions ; 3 sur la proposition (elle ne compte pas comme une question). */
    val questionIndex: Int,
    val questionCount: Int,
    val questionFr: String,
    /** « Musculation · Full Body · 45 min » : ce qui est déjà répondu, y compris une étape passée d'office. */
    val crumbFr: String?,
    val tiles: List<SwitchTile>,
    val proposal: SwitchProposal?,
    /** « Garder Haut du corps — force » : la séance prévue reste à un toucher, à chaque étape. */
    val keepFr: String?,
    /** Libellé du retour : « Fermer » à la première étape, sinon « Étape précédente ». */
    val backFr: String,
)

object SessionSwitch {
    /** « 45 min », « 1 h », « 1 h 15 ». */
    fun minutesFr(m: Int): String = when {
        m < 60 -> "$m min"
        m % 60 == 0 -> "${m / 60} h"
        else -> "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
    }

    private fun sportOf(sports: List<SwitchSport>, c: SwitchChoice) = sports.firstOrNull { it.option.id == c.sport }
    private fun soleType(s: SwitchSport) = s.types.filter { it.available }.singleOrNull()?.takeIf { s.types.size == 1 }
    private fun soleMinutes(s: SwitchSport) = s.minutes.singleOrNull()

    /** Complète d'office une étape à un seul choix (un seul type, une seule durée). */
    fun settle(sports: List<SwitchSport>, c: SwitchChoice): SwitchChoice {
        val s = sportOf(sports, c) ?: return c.copy(type = null, minutes = null)
        var next = c
        if (next.type == null) soleType(s)?.let { next = next.copy(type = it.id) }
        if (next.type != null && next.minutes == null) soleMinutes(s)?.let { next = next.copy(minutes = it) }
        return next
    }

    fun pickSport(sports: List<SwitchSport>, id: String) = settle(sports, SwitchChoice(sport = id))
    fun pickType(sports: List<SwitchSport>, c: SwitchChoice, id: String) = settle(sports, c.copy(type = id, minutes = null))
    fun pickMinutes(c: SwitchChoice, m: Int) = c.copy(minutes = m)

    /** Revient à la dernière question **posée** (une étape passée d'office est passée aussi au retour) ; null : fermer. */
    fun back(sports: List<SwitchSport>, c: SwitchChoice): SwitchChoice? {
        val s = sportOf(sports, c)
        return when {
            c.minutes != null && s != null && soleMinutes(s) == null -> c.copy(minutes = null)
            c.type != null && s != null && soleType(s) == null -> c.copy(type = null, minutes = null)
            c.sport != null -> SwitchChoice()
            else -> null
        }
    }

    fun step(c: SwitchChoice): SwitchStep = when {
        c.sport == null -> SwitchStep.SPORT
        c.type == null -> SwitchStep.TYPE
        c.minutes == null -> SwitchStep.DURATION
        else -> SwitchStep.PROPOSAL
    }

    fun scene(sports: List<SwitchSport>, choice: SwitchChoice, proposal: SwitchProposal?, plannedFr: String?): SwitchScene {
        val c = settle(sports, choice)
        val s = sportOf(sports, c)
        val type = s?.types?.firstOrNull { it.id == c.type }
        val step = step(c)
        val crumb = listOfNotNull(s?.option?.titleFr, type?.titleFr, c.minutes?.let(::minutesFr)).joinToString(" · ").ifEmpty { null }
        val tiles = when (step) {
            SwitchStep.SPORT -> sports.map { SwitchTile(it.option.id, it.option.titleFr, it.option.unavailableFr ?: it.option.detailFr, it.option.available, false) }
            SwitchStep.TYPE -> s!!.types.map { SwitchTile(it.id, it.titleFr, it.unavailableFr ?: it.detailFr, it.available, false) }
            SwitchStep.DURATION -> s!!.minutes.map { SwitchTile(it.toString(), minutesFr(it), null, true, false) }
            SwitchStep.PROPOSAL -> emptyList()
        }
        val question = when (step) {
            SwitchStep.SPORT -> "Quel sport ?"
            // Le sport est dans le fil juste au-dessus ; pas de minuscule forcée (« HYROX », « Pilates »).
            SwitchStep.TYPE -> "Quel type de séance ?"
            SwitchStep.DURATION -> "Combien de temps avez-vous ?"
            SwitchStep.PROPOSAL -> when (proposal ?: SwitchProposal.Preparing) {
                is SwitchProposal.Ready -> "Proposition prête"
                is SwitchProposal.None -> "Rien ne tient dans ces choix"
                SwitchProposal.Preparing -> "Préparation de votre séance…"
            }
        }
        val index = when (step) { SwitchStep.SPORT -> 1; SwitchStep.TYPE -> 2; SwitchStep.DURATION, SwitchStep.PROPOSAL -> 3 }
        val shown = if (step == SwitchStep.PROPOSAL) proposal ?: SwitchProposal.Preparing else null
        return SwitchScene(step, index, 3, question, crumb, tiles, shown, plannedFr?.let { "Garder $it" },
            if (step == SwitchStep.SPORT) "Fermer" else "Étape précédente")
    }
}
