package com.programmesport

import java.time.Instant
import java.time.ZoneId

/** One RAM reference to a programme proposal. It is usable only after its exact source-step receipt. */
object AssistantProgramReferences {
    class Reference internal constructor(val id: String, val beforeName: String, val afterName: String, val sourceStep: Int) {
        override fun toString() = "AssistantProgramReferences.Reference(REDACTED)"
    }
    fun from(review: AssistantProgramChanges.Review, sourceStep: Int): Reference {
        require(sourceStep >= 0 && review.expected.id == review.after.id)
        return Reference(review.expected.id, review.expected.title, review.after.title, sourceStep)
    }
    private fun flat(text: String) = AssistantSignals.flatten(text).replace(Regex("[^a-z0-9]+"), " ").trim()
    fun mentions(text: String, name: String): Boolean {
        val key = flat(name)
        if (key.isBlank()) return false
        val clean = " ${flat(text)} "
        val quoted = Regex("«([^»]*)»|\"([^\"]*)\"").findAll(text).any {
            flat(it.groupValues[1].ifEmpty { it.groupValues[2] }) == key
        }
        if (key in setOf("principal", "autre", "premier", "deuxieme", "troisieme", "dernier", "actuel", "courant")) return quoted
        val reserved = key in setOf("programme", "ce programme", "mon programme", "le programme", "celui ci", "principal", "autre", "premier", "deuxieme", "troisieme", "dernier", "actuel", "courant", "priorite", "description", "echeance", "nom", "pause", "reprise")
        return quoted || if (key.length < 3 || reserved) Regex("\\bprogramme\\s+${Regex.escape(key)}\\b").containsMatchIn(clean)
            else clean.contains(" $key ")
    }
    /** A descriptor such as 'principal' is not a programme identity. */
    fun unqualified(text: String): Boolean {
        val clean = flat(text)
        if (Regex("\\b(?:autre|premier|deuxieme|troisieme|dernier|principal)\\b").containsMatchIn(clean)) return false
        val quotes = Regex("«[^»]*»|\"[^\"]*\"").findAll(text).toList()
        if (quotes.isNotEmpty()) return false
        val tail = Regex("\\b(?:programme|celui ci)\\b(.*)$").find(clean)?.groupValues?.get(1)?.trim()
        if (tail != null && tail.isNotBlank() &&
            !Regex("^(?:en pause|en cours|a\\b|au\\b|de\\b|du\\b|des\\b|actuel\\b|courant\\b|selectionne\\b|ci\\b|la\\b|que je consulte\\b|dont on vient de parler\\b)").containsMatchIn(tail)) return false
        return Regex("\\b(?:ce programme|mon programme|le programme|ce meme programme|celui ci|sa description|sa priorite|son echeance|son nom)\\b").containsMatchIn(clean) ||
            Regex("\\b(?:mets|mettre|passe|reprends|reactive|renomme|retire|modifie|change|fixe) (?:le|lui)\\b").containsMatchIn(clean)
    }
    fun ambiguous(reference: Reference, identityText: String, programs: List<GoalProgram>): Boolean {
        val another = programs.any { it.id != reference.id && (mentions(identityText, it.title) || identityText.split(Regex("\\s+")).contains(it.id)) }
        if (!another) return false
        return mentions(identityText, reference.beforeName) || mentions(identityText, reference.afterName) ||
            Regex("\\b(?:ce programme|mon programme|ce meme programme|celui ci)\\b").containsMatchIn(flat(identityText))
    }
    /** Called with identity text only; a new quoted description/name must not name the source. */
    fun accepts(reference: Reference, identityText: String, programs: List<GoalProgram>): Boolean {
        if (programs.none { it.id == reference.id }) return false
        if (programs.any { it.id != reference.id && (mentions(identityText, it.title) || identityText.split(Regex("\\s+")).contains(it.id)) }) return false
        return mentions(identityText, reference.beforeName) || mentions(identityText, reference.afterName) ||
            identityText.split(Regex("\\s+")).contains(reference.id) || unqualified(identityText)
    }
    /** An explicit neutral child request carries the exact typed value and a separate programme selector. */
    fun request(review: AssistantProgramChanges.Review, zone: ZoneId): String {
        fun quote(value: String): String = if ('»' !in value) "«$value»" else {
            require('"' !in value) { "Ce texte doit être repris explicitement dans une nouvelle demande." }
            "\"$value\""
        }
        return when (review.fields.single()) {
            AssistantProgramChanges.Field.STATUS -> if (review.after.status == GoalProgramStatus.PAUSED)
                "Mets ce programme en pause." else "Reprends ce programme."
            AssistantProgramChanges.Field.TITLE -> "Renomme ce programme ${quote(review.after.title)}."
            AssistantProgramChanges.Field.DESCRIPTION -> review.after.description?.let { "Modifie la description de ce programme à ${quote(it)}." }
                ?: "Retire la description de ce programme."
            AssistantProgramChanges.Field.PRIORITY -> review.after.defaultPriority?.let {
                "Mets la priorité de ce programme à ${java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',')}."
            } ?: "Retire la priorité de ce programme."
            AssistantProgramChanges.Field.DEADLINE -> review.after.defaultDeadline?.let {
                "Fixe l’échéance de ce programme au ${Instant.ofEpochMilli(it).atZone(zone).toLocalDate()}."
            } ?: "Retire l’échéance de ce programme."
        }
    }
}
