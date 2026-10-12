package com.programmesport

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

object AssistantPrivacyPolicy {
    fun privateQuestion(text: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val normalized = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        val personal = Regex("\\b(mon|ma|mes|moi|je|me)\\b|\\bj['’]").containsMatchIn(normalized)
        val health = Regex("\\b(sommeil|tension|pouls|glycemie|palpitations?|symptomes?|sante|douleurs?|blessures?|poids|temperature|medicaments?|diagnostic|traitement)\\b|frequence cardiaque")
            .containsMatchIn(normalized)
        return personal && (health || AssistantHealthRequests.safetyQuestion(text)) ||
            AssistantHealthRequests.parse(text, now, zone) != null
    }
    fun privateTurn(turn: AssistantTurn): Boolean = turn.selectedContext?.kind == "health_metric" ||
        privateQuestion(turn.userText) || turn.engineFacts.contains(AssistantHealthAnalysis.VERSION) ||
        turn.engineFacts.contains(AssistantHealthMetricAnalysis.VERSION)
    fun visibleHealth(history: List<AssistantTurn>, visibleIds: Set<String>?): Boolean =
        history.any { (visibleIds == null || it.id in visibleIds) && privateTurn(it) }
}
