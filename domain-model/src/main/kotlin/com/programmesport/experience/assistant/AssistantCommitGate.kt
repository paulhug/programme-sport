package com.programmesport.experience.assistant

/**
 * Frontière annulation / écriture d'un tour de l'Assistant (relais Work C04, contrat ASSISTANT-2027).
 *
 * Garantie : **une réponse qui arrive après l'effacement de son fil ne le recrée jamais** — ni après
 * la suppression d'une conversation, ni après l'effacement de la catégorie « Conversations », ni après
 * la réinitialisation des données locales.
 *
 * Règle : chaque envoi ouvre un [Ticket] ; chaque effacement de fils fait avancer une époque et
 * marque ce qu'il efface ; un tour ne s'écrit que si son ticket est encore ouvert et qu'aucun
 * effacement postérieur à son ouverture ne vise son fil. Le raccord Android exécute **l'écriture du
 * tour et l'effacement sous un même verrou** : soit le tour est écrit avant l'effacement (et
 * l'effacement l'emporte avec lui), soit l'effacement passe d'abord et le tour est refusé. Aucun
 * autre ordre n'existe.
 *
 * Rétention : aucune. Rien n'est écrit sur disque ; les identifiants de fils effacés ne sont tenus
 * en mémoire que tant qu'un tour ouvert avant l'effacement est encore en vol, puis oubliés.
 */
class AssistantCommitGate {
    class Ticket internal constructor(val conversation: String, internal val epoch: Long, internal val serial: Long, internal val send: Boolean = true)

    private var epoch = 0L
    private var serial = 0L
    private val open = LinkedHashMap<Long, Ticket>()
    private val erased = HashMap<String, Long>()
    private var allErasedAt = 0L

    @Synchronized fun open(conversation: String, send: Boolean = true): Ticket {
        require(conversation.isNotBlank())
        return Ticket(conversation, epoch, ++serial, send).also { open[it.serial] = it }
    }

    /** Un tour en vol concerne-t-il ce fil (ou n'importe quel fil si [conversation] est `null`) ? */
    @Synchronized fun concerns(conversation: String?): Boolean =
        open.values.any { conversation == null || it.conversation == conversation }

    /** Un tour écrit rend caducs les envois (pas les revues) plus anciens du même fil : une réponse en retard ne s'écrit jamais après lui. */
    @Synchronized fun supersedeOlder(ticket: Ticket) {
        open.values.filter { it.send && it.conversation == ticket.conversation && it.serial < ticket.serial }.forEach { open.remove(it.serial) }
    }

    /** Effacement d'un fil. */
    @Synchronized fun erase(conversation: String) {
        epoch++
        if (open.values.any { it.conversation == conversation }) erased[conversation] = epoch
    }

    /** Effacement de tous les fils (catégorie « Conversations », réinitialisation). */
    @Synchronized fun eraseAll() {
        epoch++
        allErasedAt = epoch
        erased.clear()
    }

    /** Le tour de ce ticket peut-il encore s'écrire ? */
    @Synchronized fun allows(ticket: Ticket): Boolean =
        ticket.serial in open && allErasedAt <= ticket.epoch && (erased[ticket.conversation]?.let { it <= ticket.epoch } ?: true)

    /** Fin du tour (écrit, refusé, échoué ou annulé) : rien n'est retenu au-delà des tours encore en vol. */
    @Synchronized fun close(ticket: Ticket) {
        open.remove(ticket.serial)
        erased.keys.retainAll(open.values.map { it.conversation }.toSet())
    }

    /** Pour les tests et le diagnostic : nombre de fils effacés encore retenus en mémoire. */
    @Synchronized fun retained(): Int = erased.size
}
