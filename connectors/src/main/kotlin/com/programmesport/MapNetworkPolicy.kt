package com.programmesport

import java.net.URI
import java.net.URL

object MapNetworkPolicy {
    private val routing = setOf("data.geopf.fr", "brouter.de")
    private val tiles = setOf("data.geopf.fr", "tile.openstreetmap.org")

    fun url(value: String, tile: Boolean = false): URL {
        require(value.length <= 32768 && value.none { it.code < 33 || it == '\\' }) {
            "Adresse réseau invalide"
        }
        val uri = URI(value)
        require(
            uri.scheme == "https" &&
                uri.host in (if (tile) tiles else routing) &&
                uri.rawUserInfo == null &&
                uri.fragment == null &&
                uri.port in setOf(-1, 443)
        ) {
            "Adresse réseau non autorisée"
        }
        return uri.toURL()
    }
}
