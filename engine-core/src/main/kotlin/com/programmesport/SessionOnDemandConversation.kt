package com.programmesport

/**
 * Demande de séance DEPUIS UNE CONVERSATION — P0 Experience 2027.
 *
 * Recette réelle qui échouait : « Je veux une séance Full Body de 45 minutes » →
 * « J'ai accès à tout le matériel » → « Oui » — l'assistant donnait des
 * considérations générales et redemandait des confirmations sans jamais
 * construire la séance.
 *
 * Ce module fait exactement trois choses, rien d'autre :
 *
 * 1. COMPRENDRE un tour conversationnel et le FUSIONNER dans un état typé qui garde
 *    tout ce qui a déjà été dit : « Oui, j'ai tout » répond à la question MATÉRIAL
 *    posée au tour précédent, il ne relance pas une série équivalente de questions.
 *    Une information déjà donnée n'est JAMAIS redemandée. Rappeler l'état au
 *    suivant (immutabilité) préserve la continuité entre les tours.
 *
 * 2. DÉCIDER quand le nécessaire est réuni : dès que la discipline et une durée
 *    sont connues (la durée peut venir du budget indicatif des réglages), la séance
 *    est calculée par [SessionOnDemand.propose] — le moteur Sport Lab, jamais une
 *    improvisation du modèle. Aucune question n'est posée quand rien ne manque.
 *
 * 3. DIRE la proposition en entier : échauffement, exercices, séries, répétitions
 *    ou durées, repos, tempo, RIR, charges fondées sur les données réellement
 *    disponibles (convention et provenance dites), « poids du corps » explicite,
 *    allures de course en min/km, retour au calme, durée estimée — et
 *    l'explication honnête quand une durée inférieure est prudente.
 *
 * Lois métier (celles du Sport Lab 44, inchangées) :
 * - pure fonction : aucun journal, aucun objectif, aucune préférence modifiée ;
 *   l'enregistrement n'existe QUE via l'acceptation explicite de l'hôte
 *   (SessionOnDemandBridge) ;
 * - le modèle conversationnel EXPLIQUE le rendu de [OnDemandConversationTurn],
 *   il ne recalcule pas et n'invente aucune partie de la prescription ;
 * - limites de volume et restrictions individuelles du moteur appliquées à
 *   l'identique : une durée demandée n'est jamais remplie artificiellement ;
 * - si 45 minutes sont demandées et qu'un volume inférieur est prudent, la durée
 *   inférieure est proposée AVEC son explication, les deux nombres dits.
 */

/** Ce que la conversation a déjà établi. Pur transport, immutable, fusionnable. */
@kotlinx.serialization.Serializable
data class OnDemandConversationState(
    /** Discipline demandée, si elle a été dite. */
    val kind: SessionKind? = null,
    /** Durée demandée en minutes, si elle a été dite. */
    val minutes: Int? = null,
    /** Matériel : null = pas encore discuté ; true = « j'ai tout » ; false = sans matériel. */
    val fullEquipment: Boolean? = null,
    /** Disciplines explicitement écartées aujourd'hui (« pas de course »). */
    val excludedSports: Set<String> = emptySet(),
    /** La question en attente, s'il en reste une — une seule à la fois. */
    val pendingQuestion: OnDemandQuestion? = null,
    /** Horodatage de l'ouverture, informatif pour l'hôte. */
    val startedAt: Long,
    /** Salle équipée revendiquée dans la conversation (« j'ai accès aux machines et aux haltères »). */
    val gymSetup: Boolean = false,
    /** Type de séance demandé (« haut du corps », « tirage »...) — distinct de la discipline. */
    val focus: SessionFocus? = null,
    /** Type de séance de COURSE demandé (« fractionné », « sortie longue »...) — mission 48. */
    /** Matériel déclaré pour la séance courante (ids du catalogue) — ne touche pas l'inventaire permanent. */
    val sessionEquipment: Set<String> = emptySet(),
    val runKind: RunSessionsOnDemand.Kind? = null,
    val multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
)

@kotlinx.serialization.Serializable
enum class OnDemandQuestion(val label: String) {
    KIND("Quelle discipline veux-tu travailler aujourd'hui ?"),
    MINUTES("Combien de temps as-tu disponibles ?"),
    ;
}

/** Le rendu d'un tour : UNE question manquante, ou une séance complète, ou un refus justifié. */
sealed interface OnDemandConversationTurn {
    /** Une seule information manque ; UNE question ciblée, jamais une série. */
    data class Ask(val question: OnDemandQuestion, val reason: String) : OnDemandConversationTurn

    /** Tout est réuni : la séance calculée par le moteur, dite en entier. */
    data class Offered(
        val proposal: SessionOnDemandProposal,
        val facts: List<String>,
        val summary: String,
    ) : OnDemandConversationTurn

    /** Le moteur refuse : chaque bloqueur est nommé, aucun n'est inventé. */
    data class Refused(val blockers: List<String>, val summary: String) : OnDemandConversationTurn
}

object SessionOnDemandConversation {

    /** Termes de discipline, du plus spécifique au plus général. */
    private val KIND_WORDS: List<Pair<String, SessionKind>> = listOf(
        "full body" to SessionKind.STRENGTH,
        "musculation" to SessionKind.STRENGTH,
        "muscu" to SessionKind.STRENGTH,
        "renforcement" to SessionKind.STRENGTH,
        "calisthenics" to SessionKind.CALISTHENICS,
        "calistenie" to SessionKind.CALISTHENICS,
        "mobilite" to SessionKind.MOBILITY,
        "etirement" to SessionKind.MOBILITY,
        "assouplissement" to SessionKind.MOBILITY,
        "footing" to SessionKind.RUN,

        "courir" to SessionKind.RUN,
        "course" to SessionKind.RUN,
    )
    private val MULTISPORT_WORDS = listOf(
        "marche avec charge" to SessionKind.RUCK, "marche chargee" to SessionKind.RUCK,
        "rucking" to SessionKind.RUCK, "ruck" to SessionKind.RUCK,
        "randonnee" to SessionKind.WALK, "marche" to SessionKind.WALK, "marcher" to SessionKind.WALK,
        "velo" to SessionKind.BIKE, "cyclisme" to SessionKind.BIKE,
        "natation" to SessionKind.SWIM, "nage" to SessionKind.SWIM, "nager" to SessionKind.SWIM,
        "hyrox" to SessionKind.HYROX, "hybride" to SessionKind.HYROX,
        "escalade" to SessionKind.CLIMB, "grimpe" to SessionKind.CLIMB,
    )
    private val NO_ACCENTS = Regex("[àâäéèêëîïôöùûüç]")
    private fun String.unaccented(): String {
        val base = mapOf(
            'à' to 'a', 'â' to 'a', 'ä' to 'a', 'é' to 'e', 'è' to 'e', 'ê' to 'e', 'ë' to 'e',
            'î' to 'i', 'ï' to 'i', 'ô' to 'o', 'ö' to 'o', 'ù' to 'u', 'û' to 'u', 'ü' to 'u', 'ç' to 'c',
        )
        return buildString { for (c in this@unaccented) append(base[c] ?: c) }
    }
    private val MINUTES = Regex("\\b(\\d{1,3})\\s*(?:min|mn|minutes?)\\b")
    private val HALF_HOUR = Regex("\\bdemi[- ]heure\\b")
    private val ONE_HOUR = Regex("\\b(?:une|1)\\s+heure\\b")
    private val TWO_HOURS = Regex("\\b(?:deux|2)\\s+heures\\b")
    private val NO_RUN = Regex("\\b(?:pas de course|pas courir|pas envie de courir|je ne veux pas courir|sans courir|pas la course)\\b")
    private val HAS_ALL = Regex("\\b(?:j ai tout|jai tout|tout le materiel|j ai tout le materiel|tout est dispo|tout est disponible|j ai acces a tout|j ai acces au materiel|tout le necessaire|avec mon materiel|avec du materiel)\\b")
    private val GYM_SETUP = Regex("\\b(?:salle equipee|salle de sport|salle de musculation|acces aux machines|acces aux halteres|machines et halteres|materiel complet)\\b")
    private val RUN_KIND_WORDS: List<Pair<String, RunSessionsOnDemand.Kind>> = listOf(
        "fractionne court" to RunSessionsOnDemand.Kind.SHORT_INTERVALS,
        "fractionne long" to RunSessionsOnDemand.Kind.LONG_INTERVALS,
        "fractionne" to RunSessionsOnDemand.Kind.SHORT_INTERVALS,
        "fractionn" to RunSessionsOnDemand.Kind.SHORT_INTERVALS,
        "sortie longue" to RunSessionsOnDemand.Kind.LONG_RUN,
        "tempo" to RunSessionsOnDemand.Kind.TEMPO,
        "seuil" to RunSessionsOnDemand.Kind.THRESHOLD,
        "vma" to RunSessionsOnDemand.Kind.VMA,
        "course facile" to RunSessionsOnDemand.Kind.EASY,
        "footing" to RunSessionsOnDemand.Kind.EASY,
    )
    private val FOCUS_WORDS: List<Pair<String, SessionFocus>> = listOf(
        "full body" to SessionFocus.FULL_BODY,
        "haut du corps" to SessionFocus.UPPER_BODY,
        "bas du corps" to SessionFocus.LOWER_BODY,
        "poussee" to SessionFocus.PUSH,
        "push" to SessionFocus.PUSH,
        "tirage" to SessionFocus.PULL,
        "pull" to SessionFocus.PULL,
        "renforcement general" to SessionFocus.GENERAL_STRENGTH,
    )
    /** Matériel de séance courant : mots simples → ids du catalogue. « Avec haltères » n'est pas « salle équipée ».
     *  Les élastiques sont reconnus mais absents du catalogue : le moteur le dira honnêtement. */
    private val EQUIPMENT_WORDS: List<Pair<String, List<String>>> = listOf(
        "bassin surveille" to listOf("pool"),
        "piscine surveillee" to listOf("pool"),
        "velo stationnaire" to listOf("bike"),
        "velo d appartement" to listOf("bike"),
        "halteres" to listOf("dumbbells"),
        "haltere" to listOf("dumbbells"),
        "barre et disques" to listOf("bar20"),
        "barre olympique" to listOf("bar20"),
        "barre" to listOf("bar20"),
        "kettlebell" to listOf("kettlebell"),
        "banc" to listOf("bench"),
        "machines" to listOf(
            "lat_machine", "chest_press_machine", "leg_press_machine", "leg_curl_machine",
            "leg_extension_machine", "cable", "shoulder_machine", "pecdeck_machine",
            "hack_machine", "smith", "calf_machine", "abduction_machine", "adduction_machine",
            "lying_curl_machine", "dual_cable",
        ),
    )
    private val BANDS_ASKED = Regex("\\b(?:elastiques?|bandes? de resistance)\\b")
    private val BODYWEIGHT_CHANGE = Regex("\\b(?:poids du corps|sans materiel|pas de materiel|rien du tout|juste mon corps)\\b")

    /**
     * Un tour de conversation. [state] porte TOUT ce qui a été dit ; ce tour le
     * complète et, dès que le nécessaire est réuni, calcule la séance.
     *
     * [settingsBudget] : budget indicatif des réglages — s'il est présent, la durée
     * n'est PAS redemandée quand le sportif ne l'a pas dite.
     *
     * Idempotent : rappeler ce module sur « Oui » après une proposition re-propose
     * la même séance, il ne relance jamais une série de questions.
     */
    fun turn(
        pack: Pack,
        input: Input,
        now: Long,
        state: OnDemandConversationState,
        text: String,
        settingsBudget: Int? = input.settings.coachMaxMinutes,
        /** Tests standardisés (mission 48) — la référence VMA des types course en a besoin. */
        tests: List<TestResult> = emptyList(),
    ): Pair<OnDemandConversationState, OnDemandConversationTurn> {
        val flat = " " + text.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s-]"), " ").replace(Regex("\\s+"), " ").unaccented().trim() + " "
        val merged = merge(state, flat)

        // Il manque la discipline : UNE question, jamais une série. Les éléments déjà
        // donnés (durée, matériel, exclusions) sont conservés dans l'état retourné.
        if (merged.kind == null) {
            val asked = merged.copy(pendingQuestion = OnDemandQuestion.KIND)
            val reason = if (state.kind == null && merged.minutes == null && merged.fullEquipment == null && merged.excludedSports.isEmpty())
                "Aucune demande de séance reconnue dans ce message."
            else "Discipline nécessaire pour construire une séance — le reste est déjà retenu."
            return asked to OnDemandConversationTurn.Ask(OnDemandQuestion.KIND, reason)
        }

        // Durée : dite, ou budget indicatif des réglages — jamais redemandée si connue.
        if (merged.minutes == null && settingsBudget == null) {
            val asked = merged.copy(pendingQuestion = OnDemandQuestion.MINUTES)
            return asked to OnDemandConversationTurn.Ask(
                OnDemandQuestion.MINUTES,
                "Durée nécessaire : aucune durée dans la conversation ni dans les réglages.",
            )
        }

        // Tout est réuni : le moteur calcule. « J'ai tout » confirme le matériel
        // enregistré ; « sans matériel » force la séance au poids du corps.
        val request = SessionOnDemandRequest(
            kind = merged.kind!!,
            minutes = merged.minutes,
            bodyweightOnly = merged.fullEquipment == false,
            gymSetup = merged.gymSetup,
            focus = merged.focus,
            runKind = merged.runKind,
            multisportKind = merged.multisportKind,
            sessionEquipment = merged.sessionEquipment,
            excludedSports = merged.excludedSports,
            at = now,
        )
        val proposal = SessionOnDemand.propose(pack, input, now, request, tests)
        val done = merged.copy(pendingQuestion = null)
        if (proposal.plan == null) {
            return done to OnDemandConversationTurn.Refused(
                proposal.blockers,
                "Aucune séance n'est possible avec ces éléments : " + proposal.blockers.joinToString(" "),
            )
        }
        val facts = renderFacts(proposal, pack)
        return done to OnDemandConversationTurn.Offered(proposal, facts, summary(proposal))
    }

    /**
     * Fusion d'un tour dans l'état. Chaque information déjà donnée est conservée :
     * une discipline ou une durée explicitement redonnée remplace la précédente ;
     * les champs absents du nouveau message restent conservés, une exclusion explicite l'est durablement
     * pour aujourd'hui.
     */
    internal fun merge(state: OnDemandConversationState, flat: String): OnDemandConversationState {
        var excluded = if (NO_RUN.containsMatchIn(flat)) state.excludedSports + "run" else state.excludedSports

        var kind = state.kind
        run {
            for ((word, value) in MULTISPORT_WORDS + KIND_WORDS) {
                if (!flat.contains(" $word ")) continue
                // « Pas de course » écarte la course même si le mot apparaît :
                // la discipline exclue n'est pas retenue, la recherche continue.
                if (value == SessionKind.RUN && NO_RUN.containsMatchIn(flat)) continue
                if (value == SessionKind.RUN) excluded = excluded - "run"
                kind = value
                break
            }
        }

        // Durée : le DERNIER choix explicite prime sur l'acquis (mission 48) —
        // « fais-moi une course facile de 35 minutes » remplace une durée périmée,
        // la proposition est refaite quand un paramètre change.
        var minutes = state.minutes
        run {
            MINUTES.find(flat)?.let { m -> m.groupValues[1].toIntOrNull()?.let { minutes = it } }
            if (!MINUTES.containsMatchIn(flat)) {
                when {
                    HALF_HOUR.containsMatchIn(flat) -> minutes = 30
                    ONE_HOUR.containsMatchIn(flat) -> minutes = 60
                    TWO_HOURS.containsMatchIn(flat) -> minutes = 120
                }
            }
        }

        var fullEquipment = state.fullEquipment
        if (BODYWEIGHT_CHANGE.containsMatchIn(flat)) {
            fullEquipment = false
        } else if (HAS_ALL.containsMatchIn(flat) || GYM_SETUP.containsMatchIn(flat)) {
            fullEquipment = true
        }
        var gymSetup = state.gymSetup
        when {
            GYM_SETUP.containsMatchIn(flat) -> gymSetup = true
            BODYWEIGHT_CHANGE.containsMatchIn(flat) -> gymSetup = false
        }
        // Type de séance : un choix DISTINCT de la discipline — une modification
        // explicite met à jour, l'acquis sans focus est conservé. Un focus de
        // musculation exprimé SANS discipline porte sa discipline : « haut du
        // corps » signifie musculation, il n'y a pas d'autre discipline possible.
        var focus = state.focus
        for ((word, value) in FOCUS_WORDS) {
            if (Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(flat)) {
                focus = value
                kind = SessionKind.STRENGTH
                break
            }
        }
        if (kind == null && focus != null && focus != SessionFocus.FULL_BODY) kind = SessionKind.STRENGTH
        // Type de séance de course (mission 48) : le DERNIER choix explicite remplace
        // l'acquis — une proposition périmée est refaite quand un paramètre change.
        var multisportKind = if (kind == state.kind) state.multisportKind else null
        val multi = kind in setOf(SessionKind.WALK, SessionKind.BIKE, SessionKind.RUCK, SessionKind.SWIM)
        if (multi) {
            if ("fractionne" in flat || "interval" in flat) multisportKind = MultisportOnDemand.MultisportSessionKind.INTERVALS
            if ("vallonn" in flat) multisportKind = MultisportOnDemand.MultisportSessionKind.HILLY_WALK
            if ("endurance" in flat) multisportKind = MultisportOnDemand.MultisportSessionKind.ENDURANCE
        }
        var runKind = state.runKind
        for ((word, value) in RUN_KIND_WORDS) {
            if (!multi && Regex("\\b${Regex.escape(word)}").containsMatchIn(flat)) {
                runKind = value
                // Un type de course porte sa discipline : la course devient le souhait.
                kind = SessionKind.RUN
                excluded = excluded - "run"
                break
            }
        }
        if (kind != SessionKind.RUN) runKind = null
        if (kind?.sport != "strength") focus = null
        if (!multi) multisportKind = null
        // Matériel de séance : cumulatif sur la conversation, borné au poids du corps
        // sur demande explicite (le changement prime sur l'acquis).
        var sessionEquipment = state.sessionEquipment
        if (BODYWEIGHT_CHANGE.containsMatchIn(flat)) sessionEquipment = emptySet()
        for ((word, ids) in EQUIPMENT_WORDS) {
            if (Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(flat)) sessionEquipment += ids
        }

        return OnDemandConversationState(kind, minutes, fullEquipment, excluded, null, state.startedAt, gymSetup, focus, sessionEquipment, runKind, multisportKind)
    }

    /** Rendu intégral : blocs, exercices, doses, repos, charges avec provenance, allures, retours au calme. */
    internal fun renderFacts(proposal: SessionOnDemandProposal, pack: Pack): List<String> {
        val offered = proposal.plan ?: return emptyList()
        val session = offered.plan
        val facts = mutableListOf<String>()
        facts += "Séance calculée par le moteur : ${session.name}, durée estimée ${offered.estimatedMinutes} min" +
            (proposal.request.minutes?.let { " pour ${it} min demandées" } ?: "") + "."
        val blockLabel = mapOf(
            Block.WARMUP to "Échauffement",
            Block.MAIN to "Exercices principaux",
            Block.CORE to "Tronc",
            Block.MOBILITY to "Mobilité",
            Block.COOLDOWN to "Retour au calme",
        )
        Block.entries.forEach { block ->
            val steps = session.steps.filter { it.block == block }
            if (steps.isNotEmpty()) {
                facts += "${blockLabel.getValue(block)} : " + steps.joinToString(" ; ") { step ->
                    val exercise = pack.exercises.find { it.id == step.exercise }?.fr ?: step.exercise
                    val dose = step.reps?.let { "${step.sets} × $it répétitions" }
                        ?: step.seconds?.let { s -> "${step.sets} × ${HumanDuration.seconds(s.toLong(), HumanDuration.Precision.SECONDS)}" }
                        ?: "${step.sets} série(s)"
                    val perSide = if (step.perSide) " par côté" else ""
                    val rest = if (step.rest > 0) ", repos ${HumanDuration.seconds(step.rest.toLong(), HumanDuration.Precision.SPORT_REST)}" else ""
                    val pace = step.paceLow?.let { low -> ", allure ${pace(low)} à ${pace(step.paceHigh ?: low)}" } ?: ""
                    val tempo = step.tempo?.let { ", tempo $it" } ?: ""
                    val rir = step.rir?.let { ", RIR $it (répétitions en réserve)" } ?: ""
                    "$exercise — $dose$perSide$rest$pace$tempo$rir"
                }
            }
        }
        // Charges : provenance dite pour chaque exercice principal chargé ; le poids du
        // corps est toujours explicite, aucune charge n'est présumée.
        session.steps.filter { it.block == Block.MAIN }.forEach { step ->
            val exercise = pack.exercises.find { it.id == step.exercise }?.fr ?: step.exercise
            if (step.load.kind == LoadKind.BODYWEIGHT) {
                facts += "Charge $exercise : poids du corps. Aucune charge additionnelle présumée."
            } else {
                facts += "Charge $exercise : ${step.load.label()} — provenance : ${loadProvenance(step)}."
            }
        }
        proposal.notices.forEach { facts += "À savoir : $it" }
        return facts
    }

    private fun loadProvenance(step: Step): String = when {
        step.load.kind == LoadKind.EQUIPMENT_UNKNOWN ->
            "charge inconnue typée par l'équipement — aucune donnée initiale ; la charge réellement utilisée sera saisie, jamais estimée ni remplacée par 0 kg"
        // Les plans enregistrés avant le tutoiement (D-16) gardent l'ancienne formule : les deux sont reconnues.
        step.instruction.contains("reprise de ta dernière exposition") || step.instruction.contains("reprise de votre dernière exposition") ->
            "reprise de ta dernière exposition réalisée comparable, aucune extrapolation"
        else -> "méthode de choix explicite (marge en réserve), aucune charge inventée"
    }

    internal fun summary(proposal: SessionOnDemandProposal): String {
        val offered = proposal.plan ?: return "Aucune séance possible."
        val requested = proposal.request.minutes
        return if (requested != null && offered.estimatedMinutes < requested)
            "Je te propose ${offered.plan.name} : ${offered.estimatedMinutes} min en tout — moins que ta demande de $requested min, " +
                "parce que c'est la dose prudente justifiée par tes données réelles. Rien n'est enregistré sans ton accord."
        else
            "Je te propose ${offered.plan.name} : ${offered.estimatedMinutes} min en tout. Rien n'est enregistré sans ton accord."
    }
}
