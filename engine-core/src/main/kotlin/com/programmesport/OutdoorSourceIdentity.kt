package com.programmesport

import java.security.MessageDigest
import kotlinx.serialization.json.*

/** Compatibilité exacte du préimage historique : seul le nouveau null est omis.
 * Un fuseau connu, même UTC, participe à l'empreinte ; aucun repli sur une ancienne empreinte.
 * Ni les frames persistées ni les autres valeurs nulles ni leur ordre ne sont réécrits.
 */
internal object OutdoorSourceIdentity {
    fun fingerprint(metadata: JsonObject, samples: String, marks: String): String {
        val canonical = if (metadata["departureZone"] == JsonNull) JsonObject(metadata.filterKeys { it != "departureZone" }) else metadata
        val digest = MessageDigest.getInstance("SHA-256")
        listOf(canonical.toString(), samples, marks).forEach {
            digest.update(it.toByteArray(Charsets.UTF_8)); digest.update(0.toByte())
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
}
