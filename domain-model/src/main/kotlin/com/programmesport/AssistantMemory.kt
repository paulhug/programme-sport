package com.programmesport

import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.Serializable

data class MemoryQuery(
    val text: String = "",
    val kinds: Set<String> = setOf("goal", "goal_program", "pain", "activity", "observation", "test", "benchmark"),
    val from: Long = -62135596800000L,
    val until: Long = 253402300799999L,
    val limit: Int = 30,
    val offset: Int = 0,
    val distanceM: Double? = null,
) {
    init {
        require(text.length <= 1000 && kinds.isNotEmpty() && kinds.all { it in allowedKinds })
        require(from <= until && limit in 1..100 && offset >= 0)
        require(distanceM==null || distanceM.isFinite() && distanceM>0)
    }
    companion object {
        val allowedKinds = setOf("goal", "goal_program", "pain", "activity", "observation", "test", "benchmark", "assistant_turn", "raw_activity", "decision")
        fun tokens(text: String, limit:Int = 20): List<String> = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() }.distinct().take(limit.coerceIn(1,4000))
        fun match(text: String): String = tokens(text).joinToString(" AND ") { "\"$it\"" }

        fun fromNaturalText(text: String, zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
            now: Long = System.currentTimeMillis()): MemoryQuery {
            require(text.length<=1000)
            // Date extraction precedes the bounded FTS term selection: old dates are never
            // lost because a user introduces their question with a long sentence.
            val normalized=Normalizer.normalize(text.lowercase(Locale.ROOT),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
            val distance=Regex("\\b(\\d+(?:[.,]\\d+)?)\\s*(km|kilometres?|m|metres?)\\b").find(normalized)
            val distanceM=distance?.let {it.groupValues[1].replace(',','.').toDoubleOrNull()?.times(if(it.groupValues[2].startsWith("k")) 1000.0 else 1.0)}?.takeIf {it>0 && it.isFinite()}
            val allWords=normalized.split(Regex("[^a-z0-9]+" )).filter {it.isNotBlank()}.distinct()
            val year=Regex("\\b(?:19|20)\\d{2}\\b").findAll(normalized).filterNot {distance?.range?.contains(it.range.first)==true}.map {it.value}.distinct().toList().singleOrNull()?.toInt()
            val months=listOf("janvier","fevrier","mars","avril","mai","juin","juillet","aout","septembre","octobre","novembre","decembre")
            val month=allWords.singleOrNull {it in months}?.let {months.indexOf(it)+1}
            val iso=Regex("\\b(?:19|20)\\d{2}-\\d{2}-\\d{2}\\b").find(normalized)?.value
            val exact=iso?.let {runCatching {java.time.LocalDate.parse(it)}.getOrNull()}
            val today=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val day=exact ?: when {
                "hier" in allWords -> today.minusDays(if("avant" in allWords) 2 else 1)
                "aujourd" in allWords && "hui" in allWords -> today
                else -> null
            }
            val start=day ?: year?.let {java.time.LocalDate.of(it,month ?: 1,1)}
            val end=when {day!=null -> day.plusDays(1);start!=null && month!=null -> start.plusMonths(1);start!=null -> start.plusYears(1);else -> null}
            val pain=allWords.any {it in setOf("douleur","douleurs","blessure","blessures","restriction")}
            val observation=allWords.any {it in setOf("poids","mesure","mesures","hrv","vfc")}
            val activity=allWords.any {it in setOf("course","courses","courir","velo","cyclisme","natation","nager","activite","activites")}
            val ignored=setOf("je","j","ma","mon","mes","le","la","les","l","de","du","des","a","au","aux","en","et","un","une","d","est","sont","depuis","pour","sur","dans","avec","moi","retrouve","retrouver","consulte","consulter","environ","approximativement","anciennes","anciens","ancienne","ancien","montre","montrez","affiche","afficher","historique","derniers","dernieres","dernier","derniere","blessure","blessures","douleur","douleurs","restriction","peux","tu","vous","pouvez","me","mesure","mesures","activite","activites")
            val dateWords=buildSet {
                year?.let {add(it.toString())}
                if(month!=null && year!=null) add(months[month-1])
                if(exact!=null) addAll(tokens(iso!!))
                if(day!=null && exact==null) addAll(setOf("avant","hier","aujourd","hui"))
            }
            val distanceWords=if(distanceM!=null && !pain) tokens(distance!!.value).toSet() else emptySet()
            val query=allWords.filterNot {it in ignored || it in dateWords || it in distanceWords}.take(20).map {
                when(it) {"course","courses","courir" -> "run";"velo","cyclisme" -> "bike";"natation","nager" -> "swim";"poids" -> "weight";"vfc" -> "hrv";else -> it}
            }.joinToString(" ")
            return MemoryQuery(query,kinds=when {pain -> setOf("pain");observation -> if(allWords.any {it in setOf("poids","hrv","vfc")}) setOf("observation") else setOf("observation","test","benchmark");activity || distanceM!=null -> setOf("activity");else -> MemoryQuery().kinds},
                from=start?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: -62135596800000L,
                until=if("depuis" in allWords) 253402300799999L else end?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()?.minus(1) ?: 253402300799999L,
                distanceM=distanceM.takeUnless {pain})
        }
    }
}

/** Which engine actually produced a turn. Recorded per turn so a tester can tell, on the
 *  device, whether the local model was really used instead of inferring it from prose. */
@Serializable
enum class AssistantEngine { LOCAL_MODEL, DETERMINISTIC, GREETING, CLOUD }

/** Why the local model was not used. Each value maps to exactly one verifiable condition;
 *  UNKNOWN exists only so an unforeseen failure is still reported rather than swallowed. */
@Serializable
enum class AssistantFallbackReason {
    NONE,
    MODEL_NOT_INSTALLED,
    LOCAL_MODEL_DISABLED,
    SYSTEM_MEMORY_LOW,
    DEVICE_TOO_HOT,
    MODEL_FILE_ALTERED,
    ENGINE_START_FAILED,
    ENGINE_PROCESS_LOST,
    TIMEOUT,
    MODEL_OUTPUT_REJECTED,
    GREETING_FAST_PATH,
    FOLLOW_UP_FAST_PATH,
    /** Distance, durée, allure : deux grandeurs et une question. Le moteur a fait le calcul —
     *  c'est sa charge, pas celle du modèle, et une conversion exacte vaut mieux qu'une phrase
     *  bien formée qui se trompe de chiffre. Voir PaceQuestions. */
    COMPUTED_ANSWER,
    /** La fenêtre de contexte du profil actif ne peut pas contenir les instructions d'outils
     *  plus le message : le modèle a répondu en conversation, l'extraction est restée
     *  déterministe. Nommée plutôt que subie — voir AssistantPromptBudget. */
    CONTEXT_TOO_SMALL,
    UNKNOWN,
}

/**
 * La famille d'une correction ou d'un refus de la réponse du modèle.
 *
 * Jusqu'à la 0.41, tous les refus s'affichaient sous la même phrase, « Réponse du modèle
 * refusée » — qu'il s'agisse d'une sortie vide, d'un JSON qui ne respectait pas le schéma, d'un
 * outil inconnu, ou d'un garde-fou de liaison. Une phrase qui couvre sept causes n'en nomme
 * aucune, et la recette Galaxy ne pouvait donc rien en tirer. Chaque contrôle porte désormais sa
 * famille, et la couche fautive se lit sans deviner.
 */
@Serializable
enum class AssistantCheckCause {
    /** Affirmation d'une écriture qui n'a pas eu lieu, diagnostic médical, consigne dangereuse. */
    SAFETY,
    /** Sortie tronquée, balises de gabarit, Markdown, répétitions : la forme, pas le fond. */
    INVALID_OUTPUT,
    /** Une structure était attendue et n'a pas été respectée. */
    JSON_SCHEMA,
    /** Un chiffre d'entraînement que le moteur n'a pas fourni : le modèle l'a inventé. */
    BUSINESS_HALLUCINATION,
    /** Rien d'exploitable n'est sorti du modèle. */
    EMPTY_OUTPUT,
    /** L'analyseur a écarté une sortie qui était utilisable : c'est lui qu'il faut corriger. */
    PARSER_TOO_STRICT,
    /** Ce qui a été envoyé au modèle ne lui permettait pas de répondre. */
    PROMPT_INADEQUATE,
}

/**
 * Un contrôle appliqué à la réponse du modèle, tel qu'il s'est réellement passé.
 *
 * [blocking] dit si la réponse du modèle a été écartée en entier ; une correction locale (une
 * phrase retirée, une balise effacée) ne l'est pas. Rien n'est jamais désactivé pour obtenir une
 * réponse : un contrôle qui retire une phrase le dit, avec la règle exacte et ce qui a été vu.
 */
@Serializable
data class AssistantCheck(
    /** L'étape du pipeline : génération, nettoyage, chiffres, sécurité, liaison au moteur. */
    val stage: String,
    /** Identifiant stable de la règle, cherchable dans le code (`reply.claims-write`…). */
    val rule: String,
    val cause: AssistantCheckCause,
    /** Ce qui a été vu, en français, citation comprise quand elle aide. */
    val detail: String,
    /** Ce qui était attendu, quand il y avait une attente précise (schéma, format). */
    val expected: String = "",
    val blocking: Boolean = false,
)

/**
 * Ce qu'une réponse propose de faire ensuite, sous forme d'une petite carte dans le fil.
 *
 * Persisté avec le tour : une carte « Enregistrer » doit survivre à la fermeture de
 * l'application. [kind] est fermé (voir `AssistantActions`), [target] désigne l'objet visé
 * quand il existe (identifiant d'objectif, de séance).
 */
@Serializable
data class AssistantAction(val kind: String, val label: String, val target: String? = null)

/** Diagnostic attached to every assistant turn: which engine ran, and if the local model did
 *  not, why exactly. Persisted with the turn (all fields defaulted, so previously stored turns
 *  still decode and no Room migration is needed). */
@Serializable
data class AssistantEngineReport(
    val engine: AssistantEngine = AssistantEngine.DETERMINISTIC,
    val modelId: String = "",
    val reason: AssistantFallbackReason = AssistantFallbackReason.NONE,
    val detail: String = "",
    val latencyMs: Long = 0,
    // --- Cycle 0.42 : ce que la recette doit pouvoir lire sans deviner -----------------------
    /** Le processeur qui a réellement exécuté le modèle : « GPU », « CPU », ou vide. */
    val backend: String = "",
    /** De l'envoi du message au premier fragment affiché, en millisecondes. */
    val firstTokenMs: Long = 0,
    /** Jetons préremplis pour ce tour, et leur débit, tels que le moteur natif les compte. */
    val prefillTokens: Int = 0,
    val prefillTokensPerSecond: Double = 0.0,
    /** Jetons générés pour ce tour, et leur débit. */
    val decodeTokens: Int = 0,
    val decodeTokensPerSecond: Double = 0.0,
    /** Jetons présents dans le contexte de la conversation après ce tour. */
    val contextTokens: Int = 0,
    /** La conversation du moteur a-t-elle été reprise (instructions déjà préremplies) ? */
    val conversationReused: Boolean = false,
    /** Temps d'ouverture du moteur pendant ce tour : non nul seulement à froid. */
    val engineStartMs: Long = 0,
    /** Ce que le moteur déterministe a compris de la demande, en clair. */
    val intent: String = "",
    /** La sortie brute du modèle, avant tout nettoyage, tronquée à 4 000 caractères. */
    val rawOutput: String = "",
    /** Chaque contrôle appliqué à la sortie, dans l'ordre, avec sa cause. */
    val checks: List<AssistantCheck> = emptyList(),
    /** Raw punctuation boundary; null means unmeasured, never a phone qualification. */
    val rawFirstSentenceMs: Long? = null,
) {
    val usedLocalModel: Boolean get() = engine == AssistantEngine.LOCAL_MODEL
}

/** [answer] is the natural-language reply shown in the thread; [receipt] is the technical
 *  summary of what was proposed. They are stored separately so re-opening a conversation shows
 *  the reply, not the receipt — see docs/DIAGNOSTIC-RECETTE-0.33.md, defect D.
 *
 *  [engineFacts] are the lines the deterministic engine handed to the model for this turn —
 *  what « Voir pourquoi » shows. [actions] are the compact cards under the reply. */
@Serializable
data class AssistantTurn(val id: String, val conversation: String, val at: Long,
    val userText: String, val answer: String, val model: String,
    val evidenceIds: List<String> = emptyList(), val confirmed: Boolean = false,
    val receipt: String = "", val engineReport: AssistantEngineReport = AssistantEngineReport(),
    val engineFacts: List<String> = emptyList(), val actions: List<AssistantAction> = emptyList(),
    /** Le recalibrage en cours après ce tour, s'il y en a un : le tour suivant le reprend. */
    val recalibration: RecalibrationState? = null,
    val selectedContext: AssistantContextSelection? = null,
    /** True when automatic model context included health values; null for legacy untyped turns. */
    val healthContextUsed: Boolean? = null)

/**
 * Un recalibrage de charge dialogué, série après série, après une interruption. Le moteur décide
 * chaque charge ([referenceE1rm] est la capacité démontrée AVANT l'interruption, jamais la
 * capacité actuelle) ; l'Assistant demande comment s'est passée la série et transmet.
 */
@Serializable
data class RecalibrationState(
    val exercise: String,
    val exerciseName: String,
    /** 1RM estimé de la meilleure série de référence avant l'interruption, en kg. */
    val referenceE1rm: Double,
    val referenceLabel: String,
    val gapDays: Int,
    /** La charge que la personne vient de faire ou va faire, et ses répétitions prévues. */
    val load: Double,
    val reps: Int,
    /** Numéro de la série de repérage (1 = chauffe). */
    val set: Int,
    val done: Boolean = false,
    /** Estimation actuelle établie par ce recalibrage, en kg de 1RM, quand il est terminé. */
    val currentE1rm: Double? = null,
)

/** User-chosen metadata for a conversation thread; the thread itself stays defined by its
 *  turns. Stored as an ordinary journal entry (kind "conversation_meta") so no schema
 *  migration is needed to rename or archive a conversation. */
@Serializable
data class ConversationMeta(val title: String? = null, val archived: Boolean = false)
