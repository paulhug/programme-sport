package com.programmesport

/** Display-only decimation. Original samples and numerical calculations never use this view. */
object ChartSampling {
    fun indices(values: List<Double?>, budget: Int = 320): List<Int> {
        require(budget >= 10)
        if (values.size <= budget) return values.indices.toList()
        val groups = (budget - 2) / 5
        val width = (values.size + groups - 1) / groups
        val result = sortedSetOf(0, values.lastIndex)
        var start = 0
        while (start < values.size) {
            val until = minOf(start + width, values.size)
            result += start; result += until - 1
            val finite = (start until until).filter { values[it]?.isFinite() == true }
            finite.minByOrNull { values[it]!! }?.let(result::add)
            finite.maxByOrNull { values[it]!! }?.let(result::add)
            (start until until).firstOrNull { values[it]?.isFinite() != true }?.let(result::add)
            start = until
        }
        return result.toList()
    }
}
