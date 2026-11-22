package com.programmesport.adaptive

import java.net.HttpURLConnection
import kotlin.coroutines.cancellation.CancellationException

/** One active turn per provider instance. A new turn can never revive an older stop. */
internal class CloudRequestOwnership {
    internal class Ticket
    private var active: Ticket? = null
    private var connection: HttpURLConnection? = null

    @Synchronized fun begin(): Ticket {
        val previous = connection
        val ticket = Ticket()
        active = ticket
        connection = null
        // Retire before disconnect: a blocking/throwing disconnect cannot keep the old owner alive.
        runCatching { previous?.disconnect() }
        return ticket
    }

    @Synchronized fun current(ticket: Ticket): Boolean = active === ticket

    @Synchronized fun connection(ticket: Ticket, next: HttpURLConnection?) {
        if (active !== ticket) {
            if (next != null) {
                runCatching { next.disconnect() }
                throw CancellationException("Tour en ligne remplacé ou arrêté.")
            }
            return // The older finally must not detach the newer connection.
        }
        connection = next
    }

    @Synchronized fun cancel() {
        active = null
        val previous = connection
        connection = null
        runCatching { previous?.disconnect() }
    }
}
