package com.programmesport

/** Une altitude reçue, ou un trou, avec la phrase de source de cette cellule seulement. */
data class CellAltitude(val zM: Double?, val sourceFr: String) {
    override fun toString() = if (zM == null) "CellAltitude(trou)" else "CellAltitude(z=$zM)"
}
