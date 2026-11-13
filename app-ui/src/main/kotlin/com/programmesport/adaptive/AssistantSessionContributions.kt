package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.programme.SessionAmbitionContributions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/** Async source comparison stays outside the synchronous object reader. Only filtered facts cross it. */
internal object AssistantSessionContributions {
    data class Prepared(val snapshot: Snapshot, val selection: AssistantContextSelection, val activityId: String,
        val facts: List<String>, val healthAllowed: Boolean) {
        override fun toString() = "AssistantSessionContributions.Prepared(REDACTED)"
    }
    fun requested(text: String, selection: AssistantContextSelection?) = selection?.kind in setOf("session", "activity") &&
        Regex("\\b(?:bilan|contributions?|contribue|contribuer|ambitions?|objectifs?|reperes?|progression|apporte|apport)\\b")
            .containsMatchIn(AssistantSignals.flatten(text)) && !AssistantHealthRequests.safetyQuestion(text)

    fun source(original: String, selection: AssistantContextSelection?, requestedId: String? = null): Pair<String, AssistantContextSelection>? {
        if (requestedId != null && (requestedId.isBlank() || requestedId.length > 256)) return null
        val attached = selection?.takeIf { it.kind in setOf("session", "activity") }?.id
        if (requestedId == null) return attached?.let { it to requireNotNull(selection) }
        val cited = Regex("(?<![A-Za-z0-9_-])${Regex.escape(requestedId)}(?![A-Za-z0-9_-])").containsMatchIn(original)
        if (requestedId != attached && !cited) return null
        return requestedId to (selection?.takeIf { attached == requestedId } ?: AssistantContextSelection("activity", requestedId))
    }

    suspend fun read(repo: Repository, pack: Pack, activityId: String, selection: AssistantContextSelection,
        lease: AssistantCommitLease, forbidHealth: Boolean,
        loader: suspend (String, () -> Boolean) -> SessionAmbitionContributions.Reading = { id, allowed ->
            repo.sessionAmbitionContributions(id, pack, allowed)
        }): Prepared {
        require(selection.kind in setOf("session", "activity") && selection.id == activityId) {
            "Choisis la source exacte du bilan ; aucune association n’est déduite d’un libellé."
        }
        fun current() = repo.assistantCommitCurrent(lease)
        if (!current()) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        val before = withContext(Dispatchers.IO) { repo.current() }
        if (!current()) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        val snapshot = Snapshot(before, true)
        val allowed = snapshot.settings.assistantHealthAccess && !forbidHealth
        val activity = snapshot.activities.singleOrNull { it.id == activityId }
        require(activity == null || allowed || CanonicalActivityProvenance.fromCurrent(before).read(activity).shareableWithoutHealth) {
            "L’accès Santé est désactivé ; cette activité privée n’est pas transmise au modèle."
        }
        val session = selection.takeIf { it.kind == "session" }?.let { selected ->
            requireNotNull(snapshot.sessions.singleOrNull { it.id == selected.id && it.finished != null }) {
                "La séance choisie n’a pas de bilan canonique terminé disponible."
            }
        }
        val reading = withContext(Dispatchers.Default) { loader(activityId) { allowed && current() } }
        if (!current()) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        val after = withContext(Dispatchers.IO) { repo.current() }
        if (!current()) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        require(AssistantActionSequences.heads(before) == AssistantActionSequences.heads(after)) {
            "Les sources, le programme ou l’autorisation Santé ont changé pendant la lecture. Relis le bilan courant."
        }
        if (session != null) require(reading.afterActivity?.let { source ->
            source.id == session.id && source.sources.any { it.recordId == session.id } &&
                source.sets == session.actual && source.state == SessionReducer.activity(session, snapshot.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id).state
        } == true) { "Le bilan de séance et sa réalisation courante doivent être relus ensemble ; aucun réalisé supprimé ou contradictoire n’est repris." }
        val facts = reading.modelFacts(allowed)
        require(facts.size <= 80 && facts.sumOf { it.length } <= 16000) {
            "Ce bilan contient trop de contributions pour une réponse bornée ; consulte ses sources dans le bilan local."
        }
        return Prepared(snapshot, selection, activityId, facts, allowed)
    }

    /** Activity never consumes raw Copilot prose; session receives only the same modelFacts projection. */
    fun reader(delegate: AssistantObjectReader?, prepared: Prepared): AssistantObjectReader = AssistantObjectReader { selection, world ->
        if (selection.kind !in setOf("session", "activity") || selection.id != prepared.selection.id || selection.kind != prepared.selection.kind)
            delegate?.read(selection, world)
        else {
            val facts = prepared.facts.ifEmpty { listOf("Aucun fait de contribution partageable dans ce contexte. Une valeur non renseignée n’est ni zéro ni une réussite.") }
            val limits = listOf("Comparaison de cette activité et de son vrai prédécesseur enregistré, sous le même contexte de programme ACTUEL. Aucun état global passé n’est reconstruit.",
                "Aucune cible n’est marquée atteinte et aucun programme n’est modifié par cette lecture.")
            if (selection.kind == "activity") ObjectReading("Contributions de l’activité choisie", "activity", emptyList(), facts,
                listOf("Journal canonique de l’activité explicitement choisie ; révisions relues dans le dépôt."), listOf("activity:${prepared.activityId}"), limits)
            else delegate?.read(selection, world)?.let { base -> base.copy(facts = base.facts + facts,
                sources = base.sources + "Réalisation canonique liée par son identifiant de séance ; vrai prédécesseur enregistré.", limits = base.limits + limits) }
        }
    }
}

/** Same actual async source and projection, also available to backends that support tools. */
internal class AssistantSessionContributionsTool(private val repo: Repository, private val pack: Pack,
    private val original: String, private val selection: AssistantContextSelection?, private val lease: AssistantCommitLease,
    private val forbidHealth: Boolean) : ExternalTool {
    override val spec = ToolSpec("lire_contributions_seance",
        "Relit le bilan de l’activité explicitement choisie et son vrai prédécesseur : contributions factuelles aux ambitions dans leur contexte actuel. " +
            "Sans accord Santé, les ambitions corporelles ou composites corporelles entières sont exclues. Jamais de réussite, dose ou historique global inventé.",
        buildJsonObject {
            put("type", "object"); putJsonObject("properties") {
                putJsonObject("activity_id") { put("type", "string"); put("description", "Identifiant exact choisi en contexte ou cité littéralement dans la demande ; jamais deviné.") }
            }; put("additionalProperties", false)
        })
    override suspend fun run(arguments: JsonObject): ToolOutput {
        if (arguments.keys.any { it != "activity_id" }) return ToolOutput("Précise uniquement la source de séance à relire.")
        if (arguments.containsKey("activity_id") && (arguments["activity_id"] as? JsonPrimitive)?.isString != true)
            return ToolOutput("L’identifiant choisi doit être une chaîne exacte ; aucune source n’est devinée.")
        val id = (arguments["activity_id"] as? JsonPrimitive)?.contentOrNull
        val source = AssistantSessionContributions.source(original, selection, id)
            ?: return ToolOutput("Choisis la séance ou l’activité avec + Contexte ; aucun identifiant ni bilan n’est deviné.")
        return try {
            val prepared = AssistantSessionContributions.read(repo, pack, source.first, source.second, lease, forbidHealth)
            ToolOutput((listOf("Contributions factuelles — vraie révision d’activité et son prédécesseur, programmes dans leur état actuel.") +
                prepared.facts.ifEmpty { listOf("Aucun fait partageable dans ce contexte ; absence de mesure ≠ zéro.") } +
                "Aucune écriture, réussite ou adaptation automatique.").joinToString("\n"))
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: IllegalArgumentException) { ToolOutput("Les sources du bilan ou l’autorisation ont changé ou sont indisponibles ; aucun avant/après n’est transmis. Relis le bilan courant.") }
        catch (_: Exception) { ToolOutput("Le bilan canonique n’est pas disponible ; aucun avant/après n’est inventé.") }
    }
}
