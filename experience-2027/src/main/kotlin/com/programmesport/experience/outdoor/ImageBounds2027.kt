package com.programmesport.experience.outdoor

/** Bornes lues avant décodage. Une image déclarée énorme n'est pas ouverte. */
object ImageBounds2027 {
    const val MAX_EDGE = 16_000
    const val MAX_PIXELS = 48_000_000L

    fun readable(width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        if (width > MAX_EDGE || height > MAX_EDGE) return false
        return width.toLong() * height.toLong() <= MAX_PIXELS
    }
}
