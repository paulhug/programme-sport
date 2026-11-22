package com.programmesport.adaptive

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** RAM only: stable source identities survive configuration changes, never a measurement or saved-state payload. */
internal class ProgressPointSelectionMemory {
    private val mutable = MutableStateFlow<Map<String, String>>(emptyMap())
    val state = mutable.asStateFlow()

    fun select(series: String, pointId: String?) {
        mutable.update { previous ->
            val next = LinkedHashMap(previous)
            next.remove(series)
            if (pointId != null) next[series] = pointId
            while (next.size > 128) next.remove(next.keys.first())
            next.toMap()
        }
    }
    fun clear() { mutable.value = emptyMap() }
}

/** null means follow the latest point. A removed explicit selection never falls back to another record. */
internal object ProgressPointSelection {
    fun resolve(reading: AmbitionProgressReading, selectedId: String?): AmbitionProgressPoint? =
        if (selectedId == null) reading.points.lastOrNull() else reading.points.singleOrNull { it.id == selectedId }

    fun neighbor(reading: AmbitionProgressReading, selectedId: String?, offset: Int): AmbitionProgressPoint? {
        val current = resolve(reading, selectedId) ?: return null
        val index = reading.points.indexOfFirst { it.id == current.id }
        return reading.points.getOrNull(index + offset)
    }
}
