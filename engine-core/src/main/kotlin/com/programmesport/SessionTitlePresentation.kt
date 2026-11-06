package com.programmesport

/** Visible title only: stored names and all plan comparisons stay unchanged. */
object SessionTitlePresentation {
    fun title(name: String): String = when (name) {
        "Full Body à la demande · prise de repères" -> "Full Body · premiers repères"
        else -> name
    }
}
