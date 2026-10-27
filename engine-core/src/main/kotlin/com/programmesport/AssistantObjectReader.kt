package com.programmesport

/** Trusted application adapter, not model-provided code. Called with the privacy-filtered snapshot. */
fun interface AssistantObjectReader {
    fun read(selection: AssistantContextSelection, world: AssistantWorld): ObjectReading?
}
data class ObjectFigure(val label: String, val value: String, val number: Double? = null, val unit: String? = null)
data class ObjectReading(val title: String, val shape: String, val figures: List<ObjectFigure>,
    val facts: List<String>, val sources: List<String>, val entities: List<String>, val limits: List<String>, val question: String? = null) {
    val text: String get() = (listOf(title) + figures.map { "${it.label} : ${it.value}" } + facts +
        sources.map { "Source : $it" } + limits).distinct().joinToString("\n")
}
