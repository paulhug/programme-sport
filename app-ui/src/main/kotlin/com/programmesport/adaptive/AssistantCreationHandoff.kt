package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/** Opaque navigation proof only. Never a saved permit, new goal, or adoption receipt. */
internal object AssistantCreationHandoff {
    private const val PREFIX = "v11-create:"
    data class Offer(val conversation: String, val turnId: String, val digest: String, val phrase: String) {
        override fun toString() = "AssistantCreationOffer(REDACTED)"
    }
    fun encode(turn: AssistantTurn, phrase: String): String {
        require(phrase.isNotBlank() && phrase.length <= 4000)
        return PREFIX + buildJsonObject {
            put("conversation", turn.conversation); put("turn", turn.id)
            put("digest", AssistantActionSequences.fingerprint(turn)); put("phrase", phrase)
        }
    }
    fun decode(raw: String?): Offer? = raw?.takeIf { it.startsWith(PREFIX) && it.length <= 26000 }?.let {
        runCatching {
            val value = Json.parseToJsonElement(it.removePrefix(PREFIX)).jsonObject
            require(value.keys == setOf("conversation", "turn", "digest", "phrase"))
            fun string(key: String) = value.getValue(key).jsonPrimitive.also { require(it.isString) }.content
            Offer(string("conversation"), string("turn"), string("digest"), string("phrase")).also { offer ->
                require(offer.conversation.isNotBlank() && offer.conversation.length <= 512 && offer.turnId.isNotBlank() && offer.turnId.length <= 512)
                require(offer.digest.matches(Regex("[a-f0-9]{64}")) && offer.phrase.isNotBlank() && offer.phrase.length <= 4000)
            }
        }.getOrNull()
    }
    suspend fun current(repo: Repository, pack: Pack, offer: Offer, lease: AssistantCommitLease, active: () -> Boolean): Boolean {
        if (!active() || !repo.assistantCommitCurrent(lease)) return false
        val rows = withContext(Dispatchers.IO) { repo.current() }
        if (!active() || !repo.assistantCommitCurrent(lease)) return false
        val turn = rows.singleOrNull { it.kind == "assistant_turn" && it.entity == offer.turnId && !it.deleted }
            ?.let { runCatching { Codec.json.decodeFromString<AssistantTurn>(it.payload) }.getOrNull() } ?: return false
        if (turn.conversation != offer.conversation || turn.confirmed || AssistantActionSequences.fingerprint(turn) != offer.digest) return false
        if (turn.actions.any { it.kind == AssistantActions.OPEN_AMBITION && it.target == offer.phrase })
            return active() && repo.assistantCommitCurrent(lease)
        val world = assistantWorld(Snapshot(rows, true), pack, System.currentTimeMillis())
        val request = AssistantAmbitionCreation.read(turn.userText, world, turn.selectedContext) ?: return false
        if (!request.allowed || request.existing.isNotEmpty() || request.rawPhrase != offer.phrase) return false
        val binding = AssistantExecutableIntent.Destination(AssistantNavigation("ambition", request.rawPhrase)).let { intent ->
            AssistantIntentResolution(intent, "").actionBinding()
        }
        return active() && repo.assistantCommitCurrent(lease) && turn.actions.any { it.kind == AssistantActions.REVIEW && it.target == binding }
    }
}
